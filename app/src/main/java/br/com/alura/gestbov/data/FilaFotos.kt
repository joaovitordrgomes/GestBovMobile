package br.com.alura.gestbov.data

import br.com.alura.gestbov.api.codigoDaBase
import br.com.alura.gestbov.api.detalheOriginal
import br.com.alura.gestbov.api.ehSemPermissao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import retrofit2.HttpException

/** Manda uma foto para a base. Lança [HttpException] se ela recusar e outra exceção se não houver rede. */
fun interface EnviadorFoto {
    suspend fun enviar(foto: FotoPesagem, animalRemotoId: String)
}

/** O que a fila precisa dos arquivos ([ArquivosFoto]); separado para a fila não depender do Android. */
interface DepositoFotos {
    fun existe(nome: String): Boolean

    /** Deixa a foto em condições de envio (sem GPS, abaixo de 10 MB). false = não deu. */
    suspend fun preparar(nome: String): Boolean
    suspend fun apagar(nome: String)
}

/** Como terminou uma rodada de envio de fotos. */
data class ResultadoEnvioFotos(
    val enviadas: Int = 0,
    /** Recusadas nesta rodada, já com o motivo em [FotoPesagem.erroEnvio]. */
    val recusadas: List<FotoPesagem> = emptyList(),
    /** true = parou por falta de rede ou base fora do ar: espere antes de chamar de novo. */
    val falhou: Boolean = false
)

/**
 * Envio da fila de fotos da pesagem ([FotoPesagem] em [EstadoFoto.PENDENTE]).
 *
 * Regras:
 *  - uma foto por vez, da mais antiga para a mais nova, sempre com a mesma chave (Idempotency-Key);
 *  - só com a fila de pesagens vazia: foto é pesada e nunca passa na frente de uma pesagem.
 *    Confere de novo antes de cada foto;
 *  - a foto só vai depois que a pesagem dela subiu e o app sabe o id. Exceção: animal que não
 *    estava na base ao pesar ([FotoPesagem.semPesagem]) vai só com o peso, depois do cadastro;
 *  - 201 ou 409 foto_ja_registrada = enviada: sai da fila e o arquivo é apagado;
 *  - 409 de outro motivo (animal_inativo), 403, 404, 422 e outros 4xx de dado: recusada. Guarda o
 *    "detail" da base, não reenvia, e o arquivo fica até o usuário descartar;
 *  - 401 (login): para e espera, como as outras filas;
 *  - 5xx, 408, 429 e timeout: para, e a foto espera cada vez mais (1, 2, 4... até 32 min);
 *  - duas chamadas ao mesmo tempo (app + segundo plano) não enviam em dobro: a segunda sai.
 */
class FilaFotos(
    private val dao: FotoPesagemDao,
    private val deposito: DepositoFotos,
    private val remotoIdDoAnimal: suspend (animalId: Long) -> String?,
    private val temPesagemNaFila: suspend (fazendaId: String) -> Boolean,
    private val enviador: EnviadorFoto,
    private val agora: () -> Long = { System.currentTimeMillis() }
) {

    /** [podeContinuar] é conferido antes de cada foto (ex.: saiu do Wi-Fi, saiu da conta). */
    suspend fun enviar(fazendaId: String, podeContinuar: () -> Boolean = { true }): ResultadoEnvioFotos {
        if (!TRAVA.tryLock()) return ResultadoEnvioFotos()
        try {
            return rodada(fazendaId, podeContinuar)
        } finally {
            TRAVA.unlock()
        }
    }

    private suspend fun rodada(fazendaId: String, podeContinuar: () -> Boolean): ResultadoEnvioFotos {
        var enviadas = 0
        val recusadas = mutableListOf<FotoPesagem>()

        suspend fun recusar(foto: FotoPesagem, motivo: String) {
            dao.marcarRecusada(foto.id, motivo)
            recusadas += foto.copy(estado = EstadoFoto.RECUSADA, erroEnvio = motivo)
        }

        suspend fun concluir(foto: FotoPesagem) {
            // primeiro o registro: se o app fechar aqui, sobra só um arquivo, que a limpeza apaga
            dao.excluir(foto.id)
            deposito.apagar(foto.arquivo)
            enviadas++
        }

        // A pesagem (ou o animal) saiu do celular sem passar pelo envio: a foto esperaria para sempre
        for (foto in dao.listarSemDestino(fazendaId)) {
            recusar(
                foto,
                if (foto.semPesagem) "O animal desta foto não está mais no rebanho."
                else "A pesagem desta foto não está mais no celular."
            )
        }

        while (podeContinuar() && !temPesagemNaFila(fazendaId)) {
            val foto = dao.proxima(fazendaId, agora()) ?: break
            val animalRemotoId = foto.animalRemotoId ?: remotoIdDoAnimal(foto.animalId) ?: break

            if (!deposito.existe(foto.arquivo)) {
                recusar(foto, "O arquivo da foto não está mais no celular.")
                continue
            }
            if (!deposito.preparar(foto.arquivo)) {
                recusar(foto, "Não consegui preparar a foto para o envio.")
                continue
            }

            try {
                enviador.enviar(foto, animalRemotoId)
                concluir(foto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                val codigo = e.code()
                when {
                    codigoHttpEhConflito(codigo) && e.codigoDaBase() == CODIGO_JA_REGISTRADA -> concluir(foto)
                    codigoHttpEhConflito(codigo) || codigoHttpEhDefinitivo(codigo) || e.ehSemPermissao() ->
                        recusar(foto, e.detalheOriginal())
                    codigo == 401 || codigo == 403 -> // login: a foto espera a pessoa entrar de novo
                        return ResultadoEnvioFotos(enviadas, recusadas, falhou = true)
                    else -> {
                        adiar(foto)
                        return ResultadoEnvioFotos(enviadas, recusadas, falhou = true)
                    }
                }
            } catch (e: Exception) {
                // o pedido nem saiu (sem rede): não conta como tentativa, para subir logo que voltar
                if (envioPodeTerSidoGravado(e)) adiar(foto)
                return ResultadoEnvioFotos(enviadas, recusadas, falhou = true)
            }
        }
        return ResultadoEnvioFotos(enviadas, recusadas)
    }

    private suspend fun adiar(foto: FotoPesagem) =
        dao.adiar(foto.id, agora() + esperaDaFoto(foto.tentativas))

    private companion object {
        const val CODIGO_JA_REGISTRADA = "foto_ja_registrada"

        /** Uma só para o aparelho: o app e o envio em segundo plano criam cada um a sua fila. */
        val TRAVA = Mutex()
    }
}

/** Espera antes de tentar de novo: 1, 2, 4, 8, 16 e no máximo 32 minutos. */
fun esperaDaFoto(tentativasAnteriores: Int): Long =
    60_000L shl tentativasAnteriores.coerceIn(0, 5)
