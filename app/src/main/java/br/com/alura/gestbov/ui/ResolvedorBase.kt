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
import android.content.SharedPreferences
import android.util.Log
import br.com.alura.gestbov.api.GestBovApi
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


/**
 * Nome -> id na base (lote, pasto, fornecedor, protocolo) e código -> id do animal, com as
 * listas guardadas em memória. Lote, pasto e fornecedor que não existem são criados (mesmo
 * caminho do site); protocolo não.
 *
 * Saiu do GestBovViewModel para ser usado também pela sincronização e pela fila de
 * transferências. As listas ([lotes], [pastos]...) são preenchidas por quem já as baixou
 * (sincronização, listas do cadastro) e zeradas no logout.
 */
class ResolvedorBase(private val api: GestBovApi) {
    var lotes: List<LoteDto>? = null
    var pastos: List<PastoDto>? = null
    var parceiros: List<ParceiroRemoto>? = null
    var protocolos: List<ProtocoloRemoto>? = null

    fun limpar() {
        lotes = null; pastos = null; parceiros = null; protocolos = null
    }

    /** Nome do lote -> id na base. Se não existir, cria (mesmo caminho do site). */
    suspend fun lote(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val lista = lotes ?: api.listarLotes().also { lotes = it }
        lista.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        try {
            api.criarLote(LoteCriarRequest(alvo)).garantirSucesso()
        } catch (e: HttpException) {
            // 409 = alguém criou o mesmo lote agora há pouco (site/outro celular): segue e busca o id
            if (e.code() != 409) throw e
        }
        lotes = api.listarLotes()
        // antes: não achou -> null, e o animal subia SEM lote, sem ninguém saber
        return lotes?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
            ?: throw RecusaLocal("o estágio \"$alvo\" não pôde ser criado na base. Confira o nome do estágio e tente de novo.")
    }

    /** Nome do pasto -> id na base. Se não existir, cria (mesmo caminho do site). */
    suspend fun pasto(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val lista = pastos ?: api.listarPastos().also { pastos = it }
        lista.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        try {
            api.criarPasto(PastoCriarRequest(alvo)).garantirSucesso()
        } catch (e: HttpException) {
            if (e.code() != 409) throw e
        }
        pastos = api.listarPastos()
        return pastos?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
            ?: throw RecusaLocal("o pasto \"$alvo\" não pôde ser criado na base. Confira o nome do pasto e tente de novo.")
    }

    /** Nome do fornecedor -> id na base. Se não existir, cria (mesmo caminho do site). */
    suspend fun parceiro(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val lista = parceiros ?: api.listarParceiros().paraParceiros().also { parceiros = it }
        lista.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        api.criarParceiro(ParceiroCriarRequest(alvo)).garantirSucesso()
        parceiros = api.listarParceiros().paraParceiros()
        return parceiros?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
    }

    /**
     * Nome do protocolo -> id na base. Diferente de lote e pasto, NÃO cria: protocolo
     * precisa dos produtos e doses. Não achou nem depois de buscar de novo -> [RecusaLocal].
     */
    suspend fun protocolo(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        fun achar(lista: List<ProtocoloRemoto>?) =
            lista?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
        achar(protocolos)?.let { return it }
        val lista = api.listarProtocolos().paraProtocolos().also { protocolos = it }
        return achar(lista) ?: throw RecusaLocal(
            "o protocolo \"$alvo\" não existe mais na base (desativado ou excluído). " +
                    "Escolha outro ou envie sem protocolo."
        )
    }

    /** Brinco/RFID/SISBOV -> id na base (para apontar pai e mãe). Null se não achar. */
    suspend fun idPorCodigo(codigo: String): String? =
        api.buscarPorCodigo(codigo.trim()).firstOrNull()?.id
}
