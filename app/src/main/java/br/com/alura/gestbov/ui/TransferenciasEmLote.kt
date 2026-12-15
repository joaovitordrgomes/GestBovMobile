package br.com.alura.gestbov.ui

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.ConnectivityManager
import br.com.alura.gestbov.data.AplicacaoPendente
import br.com.alura.gestbov.data.ConferidorPesagem
import br.com.alura.gestbov.data.FilaAplicacoes
import br.com.alura.gestbov.data.FilaPesagens
import br.com.alura.gestbov.data.AnotacaoCampo
import br.com.alura.gestbov.data.chaveNoHistorico
import br.com.alura.gestbov.data.comoEvento
import br.com.alura.gestbov.data.EnviadorAnotacao
import br.com.alura.gestbov.data.EscopoAnotacao
import br.com.alura.gestbov.data.FilaAnotacoes
import br.com.alura.gestbov.data.RegrasAnotacao
import br.com.alura.gestbov.data.ResultadoEnvioAnotacoes
import br.com.alura.gestbov.data.TipoAnotacao
import br.com.alura.gestbov.api.CriarAnotacaoCampoRequest
import br.com.alura.gestbov.api.paraInstanteApi
import br.com.alura.gestbov.data.PesagemPendente
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.combine
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import java.util.UUID
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.alura.gestbov.api.AnimalDto
import br.com.alura.gestbov.api.AplicacaoSanitaria
import br.com.alura.gestbov.api.CriarAplicacaoRequest
import br.com.alura.gestbov.api.DetalheAnimal
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.api.paraAplicacoes
import br.com.alura.gestbov.api.paraDetalheAnimal
import br.com.alura.gestbov.api.paraItensSanitarios
import br.com.alura.gestbov.api.ApiClient
import br.com.alura.gestbov.api.CriarPesagemRequest
import br.com.alura.gestbov.api.LoteCriarRequest
import br.com.alura.gestbov.api.LoteDto
import br.com.alura.gestbov.api.LoginRequest
import br.com.alura.gestbov.api.PastoCriarRequest
import br.com.alura.gestbov.api.ParceiroCriarRequest
import br.com.alura.gestbov.api.ParceiroRemoto
import br.com.alura.gestbov.api.paraParceiros
import br.com.alura.gestbov.api.paraNomes
import br.com.alura.gestbov.api.ProtocoloRemoto
import br.com.alura.gestbov.api.RecusaLocal
import br.com.alura.gestbov.api.ehRecusaDeEstoque
import br.com.alura.gestbov.api.motivoSemEstoque
import br.com.alura.gestbov.api.paraProtocolos
import br.com.alura.gestbov.api.ProtocoloCriarRequest
import br.com.alura.gestbov.api.ProtocoloItemRequest
import br.com.alura.gestbov.api.origemParaApi
import br.com.alura.gestbov.api.PastoDto
import br.com.alura.gestbov.api.UsuarioDto
import br.com.alura.gestbov.api.garantirSucesso
import br.com.alura.gestbov.api.mensagemDaApi
import br.com.alura.gestbov.api.mensagemDeLogin
import br.com.alura.gestbov.api.paraAnimalLocal
import br.com.alura.gestbov.api.paraAtualizarRequest
import br.com.alura.gestbov.api.paraCriarRequest
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.api.sexoLocalDe
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.campo.ServicoCampo
import br.com.alura.gestbov.campo.textoServicoCampo
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.DestinoMover
import br.com.alura.gestbov.data.FalhaMover
import br.com.alura.gestbov.data.ResultadoMoverVarios
import br.com.alura.gestbov.data.comDestino
import br.com.alura.gestbov.data.jaEstaNoDestino
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.Fornecedor
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.BackupPendentes
import android.net.Uri
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import br.com.alura.gestbov.data.Sessao
import br.com.alura.gestbov.data.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import androidx.room.withTransaction
import br.com.alura.gestbov.api.MovimentacaoDto
import br.com.alura.gestbov.api.deDataParaMillis
import br.com.alura.gestbov.balanca.BalancaBluetooth
import java.time.OffsetDateTime
import kotlinx.coroutines.flow.first
import android.content.SharedPreferences
import br.com.alura.gestbov.api.GestBovApi
import br.com.alura.gestbov.api.AtualizarAnimalRequest
import br.com.alura.gestbov.data.mesmoLote
import br.com.alura.gestbov.data.EnviadorTransferencia
import br.com.alura.gestbov.data.FilaTransferencias
import br.com.alura.gestbov.data.TransferenciaPendente
import br.com.alura.gestbov.data.guardar

/**
 * "Mover vários" e o "Desfazer" dele (antes ficava no GestBovViewModel).
 *
 * Funciona sem internet, como a pesagem: o animal muda no celular na hora e, se já está na
 * base, a troca de lote/pasto entra na fila ([TransferenciaPendente]) e sobe sozinha quando
 * houver rede ([fila]). Animal que só existe no celular não precisa de fila: o cadastro dele
 * sobe já com o lote novo na próxima sincronização.
 */
class TransferenciasEmLote(
    private val db: AppDatabase,
    /** Fila de envio (EnvioPendentes.kt): o ViewModel e o envio em segundo plano usam a mesma. */
    val fila: FilaTransferencias,
    /** "Transferência de lote/pasto" no histórico de cada animal (mesmo texto da edição). */
    private val eventosDaEdicao: (antes: Animal?, depois: Animal) -> List<Evento>,
    private val registrarEventos: suspend (List<Evento>) -> Unit
) {
    /** Leva todos os [animais] para o [destino]. Não usa a rede: o envio é da [fila]. */
    suspend fun mover(
        animais: List<Animal>,
        destino: DestinoMover,
        aoAndar: (feitos: Int, total: Int) -> Unit
    ): ResultadoMoverVarios {
        val dao = db.animalDao()
        val movidos = mutableListOf<Animal>()
        val anteriores = mutableListOf<Animal>()
        val jaEstavam = mutableListOf<Animal>()
        val falhas = mutableListOf<FalhaMover>()
        animais.forEachIndexed { i, lido ->
            // cadastro atual (a sincronização pode ter mudado o animal desde a leitura)
            val atual = dao.porId(lido.id)
            when {
                atual == null -> falhas += FalhaMover(lido, "O animal não está mais no aparelho.")
                atual.jaEstaNoDestino(destino) -> jaEstavam += atual
                else -> {
                    val novo = atual.comDestino(destino)
                    val erro = aplicar(atual, novo, destino.lote, destino.pasto)
                    if (erro == null) {
                        movidos += novo
                        anteriores += atual
                    } else {
                        falhas += FalhaMover(atual, erro)
                    }
                }
            }
            aoAndar(i + 1, animais.size)
        }
        return ResultadoMoverVarios(movidos, jaEstavam, falhas, anteriores)
    }

    /**
     * Devolve cada animal para o lote e o pasto de [anteriores] (o "Desfazer" do resultado).
     * Só mexe no campo que mudou. Animal da base que estava SEM lote (ou sem pasto) não volta
     * a ficar sem pelo app: a base não aceita tirar o lote por aqui. Esse vai para as falhas.
     */
    suspend fun desfazer(
        anteriores: List<Animal>,
        aoAndar: (feitos: Int, total: Int) -> Unit
    ): ResultadoMoverVarios {
        val dao = db.animalDao()
        val movidos = mutableListOf<Animal>()
        val antes = mutableListOf<Animal>()
        val jaEstavam = mutableListOf<Animal>()
        val falhas = mutableListOf<FalhaMover>()
        anteriores.forEachIndexed { i, ant ->
            val atual = dao.porId(ant.id)
            val mudouLote = atual != null && !mesmoLote(atual.lote, ant.lote)
            val mudouPasto = atual != null && !atual.pasto.trim().equals(ant.pasto.trim(), ignoreCase = true)
            val ficariaSem = atual != null && atual.remotoId != null &&
                    ((mudouLote && ant.lote.isBlank()) || (mudouPasto && ant.pasto.isBlank()))
            when {
                atual == null -> falhas += FalhaMover(ant, "O animal não está mais no aparelho.")
                !mudouLote && !mudouPasto -> jaEstavam += atual
                ficariaSem -> falhas += FalhaMover(
                    atual,
                    "Antes estava sem ${if (mudouLote && ant.lote.isBlank()) "lote" else "pasto"}: " +
                            "tirar pelo app não é aceito pela base. Ajuste no site."
                )
                else -> {
                    val novo = atual.copy(
                        lote = if (mudouLote) ant.lote else atual.lote,
                        pasto = if (mudouPasto) ant.pasto else atual.pasto
                    )
                    val erro = aplicar(
                        atual, novo,
                        lote = if (mudouLote) ant.lote else null,
                        pasto = if (mudouPasto) ant.pasto else null
                    )
                    if (erro == null) {
                        movidos += novo
                        antes += atual
                    } else {
                        falhas += FalhaMover(atual, erro)
                    }
                }
            }
            aoAndar(i + 1, anteriores.size)
        }
        return ResultadoMoverVarios(movidos, jaEstavam, falhas, antes)
    }

    /**
     * Grava o animal no celular e, se ele já está na base, põe a troca na fila (numa transação
     * só: nunca fica o celular mudado sem a fila, ou o contrário). Devolve null ou o erro.
     * [lote]/[pasto] null = esse campo não muda.
     */
    private suspend fun aplicar(antes: Animal, novo: Animal, lote: String?, pasto: String?): String? {
        try {
            db.withTransaction {
                db.animalDao().atualizar(novo)
                if (novo.remotoId != null) {
                    db.transferenciaPendenteDao().guardar(
                        TransferenciaPendente(
                            fazendaId = novo.fazendaId,
                            animalId = novo.id,
                            brinco = novo.brinco,
                            lote = lote?.trim()?.takeIf { it.isNotEmpty() },
                            pasto = pasto?.trim()?.takeIf { it.isNotEmpty() }
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return "Não consegui gravar no aparelho (${e.message ?: e.javaClass.simpleName})."
        }
        registrarEventos(eventosDaEdicao(antes, novo))
        return null
    }
}
