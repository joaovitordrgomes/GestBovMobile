package br.com.alura.gestbov.ui

import android.util.Log
import br.com.alura.gestbov.api.GestBovApi
import br.com.alura.gestbov.api.garantirSucesso
import br.com.alura.gestbov.api.paraInstanteApi
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.ArquivosFoto
import br.com.alura.gestbov.data.DepositoFotos
import br.com.alura.gestbov.data.EnviadorFoto
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.FilaFotos
import br.com.alura.gestbov.data.FotoPesagem
import br.com.alura.gestbov.data.PosicaoFoto
import br.com.alura.gestbov.data.ResultadoEnvioFotos
import br.com.alura.gestbov.data.TipoEvento
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Liga a fila de fotos da pesagem ([FilaFotos], onde estão as regras) à base, ao Room e aos
 * arquivos. Fica fora de [EnvioPendentes] de propósito: foto demora, e não pode segurar a
 * sincronização das pesagens.
 *
 * [api] deve vir de ApiClient.criarParaFotos (limite de tempo maior).
 */
class EnvioFotos(
    private val db: AppDatabase,
    private val api: GestBovApi,
    private val arquivos: ArquivosFoto,
    /** A base recusou: vira notificação (o motivo vai para o histórico e fica na foto). */
    private val aoRecusarRegistro: (descricao: String) -> Unit = {}
) {
    private val fila = FilaFotos(
        dao = db.fotoPesagemDao(),
        deposito = object : DepositoFotos {
            override fun existe(nome: String): Boolean = arquivos.arquivo(nome).length() > 0L
            override suspend fun preparar(nome: String): Boolean =
                withContext(Dispatchers.IO) { arquivos.preparar(nome) }
            override suspend fun apagar(nome: String) =
                withContext(Dispatchers.IO) { arquivos.apagar(nome) }
        },
        remotoIdDoAnimal = { db.animalDao().porId(it)?.remotoId },
        temPesagemNaFila = { db.pesagemPendenteDao().contar(it).first() > 0 },
        enviador = EnviadorFoto { foto, animalRemotoId ->
            api.enviarFoto(
                animalId = animalRemotoId,
                chave = foto.chave,
                arquivo = MultipartBody.Part.createFormData(
                    "arquivo", foto.arquivo, arquivos.arquivo(foto.arquivo).asRequestBody(JPEG)
                ),
                // foto nova vai sem posição: a base marca depois (migration 044)
                posicao = foto.posicao.takeIf { it.isNotBlank() }?.comoCampo(),
                tiradaEm = foto.tiradaEm.paraInstanteApi().comoCampo(),
                pesoKg = foto.peso?.toString()?.comoCampo(),
                pesagemId = foto.pesagemId?.comoCampo(),
                inclinacao = foto.inclinacao?.toString()?.comoCampo(),
                rotacao = foto.rotacao?.toString()?.comoCampo()
            ).garantirSucesso()
        }
    )

    suspend fun enviar(fazendaId: String, podeContinuar: () -> Boolean = { true }): ResultadoEnvioFotos {
        val r = fila.enviar(fazendaId, podeContinuar)
        if (r.recusadas.isNotEmpty()) {
            registrarRecusas(r.recusadas)
            val primeira = r.recusadas.first()
            aoRecusarRegistro(
                if (r.recusadas.size == 1) "Foto do brinco ${primeira.brinco}"
                else "${r.recusadas.size} fotos da pesagem"
            )
        }
        return r
    }

    /** O histórico nunca derruba o envio: falha aqui só vai para o log. */
    private suspend fun registrarRecusas(fotos: List<FotoPesagem>) {
        try {
            db.eventoDao().inserir(
                fotos.map { f ->
                    Evento(
                        fazendaId = f.fazendaId,
                        tipo = TipoEvento.FOTO,
                        brinco = f.brinco,
                        titulo = PosicaoFoto.rotuloDe(f.posicao)
                            ?.let { "Foto NÃO enviada: ${it.lowercase()}" } ?: "Foto NÃO enviada",
                        detalhe = f.erroEnvio,
                        dataHora = System.currentTimeMillis(),
                        comHora = true
                    )
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("EnvioFotos", "Histórico: não consegui gravar: $e")
        }
    }

    /** Campo de texto do formulário. String direta iria como JSON (com aspas) por causa do Gson. */
    private fun String.comoCampo(): RequestBody = toRequestBody(TEXTO)

    private companion object {
        val JPEG = "image/jpeg".toMediaType()
        val TEXTO = "text/plain".toMediaType()
    }
}
