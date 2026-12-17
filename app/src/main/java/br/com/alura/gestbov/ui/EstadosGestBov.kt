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


// Estados e dados que o GestBovViewModel expõe para as telas (antes ficavam no topo do ViewModel).

/** Nomes já cadastrados na base, para os campos do cadastro de animal. */
data class ListasCadastro(
    val fazendaId: String? = null,
    val lotes: List<String> = emptyList(),
    val pastos: List<String> = emptyList(),
    val protocolos: List<String> = emptyList(),
    /** Por que a lista de protocolos da base não veio (null = veio, ou ainda não tentou). */
    val erroProtocolos: String? = null,
    /** Faixa de peso de cada estágio (só os que têm peso mínimo ou máximo no site). */
    val faixas: List<FaixaEstagio> = emptyList()
)

/** Estágio com a faixa de peso lançada no site (null = sem limite daquele lado). */
data class FaixaEstagio(val nome: String, val pesoMin: Double?, val pesoMax: Double?, val numero: Int? = null) {
    fun cobre(kg: Double): Boolean = (pesoMin == null || kg >= pesoMin) && (pesoMax == null || kg <= pesoMax)
}

/** Estágios cuja faixa cobre o [kg], na ordem do estágio. Vazio = nenhum. */
fun estagiosPeloPeso(faixas: List<FaixaEstagio>, kg: Double): List<FaixaEstagio> =
    faixas.filter { it.cobre(kg) }.sortedWith(compareBy({ it.numero ?: Int.MAX_VALUE }, { it.pesoMin ?: 0.0 }))

/** Animal em que a aplicação em lote não deu certo, com o motivo para mostrar na tela. */
data class FalhaAplicacao(val animalId: Long, val brinco: String, val motivo: String)

/** Andamento da aplicação em lote (manejo no curral). Vive no ViewModel: sobrevive à rotação. */
data class EstadoLoteAplicacao(
    val aplicando: Boolean = false,
    val concluido: Boolean = false,
    val total: Int = 0,
    val feitos: Int = 0,
    val falhas: List<FalhaAplicacao> = emptyList(),
    /** Aplicações guardadas no aparelho (sem internet) que sobem na sincronização. */
    val salvos: Int = 0
)

/** Dados repetidos em todos os animais de um cadastro em lote. */
data class DadosComuns(
    val raca: String,
    val sexo: String,
    val categoria: String,
    val lote: String,
    val origem: String?,
    val pasto: String = "",
    val protocoloEntrada: String = "",
    /** Fornecedor (local) escolhido quando a origem é compra. */
    val fornecedorId: Long? = null,
    /** Data de entrada (meia-noite local, em ms). null = agora. */
    val dataEntrada: Long? = null,
    /** Compra do site de onde vêm estes animais (id na base). null = sem compra. */
    val compraId: String? = null
)

data class ItemBrinco(
    val brinco: String,
    val peso: Double?,
    val rfid: String? = null,
    val sisbov: String? = null,
    val pai: String? = null,
    val matriz: String? = null,
    val nome: String? = null,
    val dataNascimento: Long? = null,
    val observacoes: String? = null
)

data class ResultadoCadastro(
    val cadastrados: Int,
    val duplicados: List<String>,
    /** Motivo da recusa da base (não é duplicado); o animal fica no aparelho. */
    val erro: String? = null,
    /** Animais gravados só no aparelho, esperando internet para subir. */
    val pendentes: Int = 0
)

/** Estado da ficha: o que vem da base na hora (o resto já está no Room). */
data class FichaSanitaria(
    val animalId: Long? = null,
    val carregando: Boolean = false,
    /** Animal só no aparelho (cadastrado offline): ainda não tem histórico na base. */
    val semSincronia: Boolean = false,
    val detalhe: DetalheAnimal? = null,
    val aplicacoes: List<AplicacaoSanitaria> = emptyList(),
    val erro: String? = null
) {
    /**
     * Fim da carência: o que a base calculou ou, se ela não mandou, a maior
     * carencia_ate das aplicações que ainda não venceu (yyyy-MM-dd compara como texto).
     */
    val carenciaAte: String?
        get() {
            val hoje = System.currentTimeMillis().paraDataApi()
            detalhe?.carenciaAte?.let { return it.takeIf { it >= hoje } }
            if (detalhe?.emCarencia == false) return null
            return aplicacoes.mapNotNull { it.carenciaAte }.filter { it >= hoje }.maxOrNull()
        }
}

/** Conjuntos prontos para o cadastro conferir brinco, RFID, pai e matriz sem varrer a lista. */
data class IndiceRebanho(
    val brincos: Set<String> = emptySet(),
    val femeas: Set<String> = emptySet(),
    val machos: Set<String> = emptySet(),
    /** RFID -> brinco do dono. */
    val rfids: Map<String, String> = emptyMap()
) {
    companion object {
        fun de(animais: List<Animal>) = IndiceRebanho(
            brincos = animais.map { it.brinco }.toSet(),
            femeas = animais.filter { it.sexo == br.com.alura.gestbov.data.Sexo.FEMEA }.map { it.brinco }.toSet(),
            machos = animais.filter { it.sexo == br.com.alura.gestbov.data.Sexo.MACHO }.map { it.brinco }.toSet(),
            rfids = animais.mapNotNull { a ->
                a.rfid?.trim()?.takeIf { it.isNotEmpty() }?.let { it to a.brinco }
            }.toMap()
        )
    }
}
