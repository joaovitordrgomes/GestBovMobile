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

/** Nomes já cadastrados na base, para os campos do cadastro de animal. */
data class ListasCadastro(
    val fazendaId: String? = null,
    val lotes: List<String> = emptyList(),
    val pastos: List<String> = emptyList(),
    val protocolos: List<String> = emptyList(),
    /** Por que a lista de protocolos da base não veio (null = veio, ou ainda não tentou). */
    val erroProtocolos: String? = null
)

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
    val dataEntrada: Long? = null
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

class GestBovViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val store = SessionStore(app)

    private val _sessao = MutableStateFlow<Sessao?>(null)
    val sessao: StateFlow<Sessao?> = _sessao.asStateFlow()

    private val _carregando = MutableStateFlow(false)
    val carregando: StateFlow<Boolean> = _carregando.asStateFlow()

    private val _erroLogin = MutableStateFlow<String?>(null)
    val erroLogin: StateFlow<String?> = _erroLogin.asStateFlow()

    /** false só até a sessão salva ser lida (instantâneo, sem rede). */
    private val _pronto = MutableStateFlow(false)
    val pronto: StateFlow<Boolean> = _pronto.asStateFlow()

    /** true quando a sessão atual foi gravada no aparelho ("Manter conectado"). */
    @Volatile
    private var persistir = false

    /** Bastão RS420 (Bluetooth SPP). Vive aqui para a conexão não cair ao trocar de tela. */
    val bastao = BastaoBluetooth(app, viewModelScope)
    val balanca = BalancaBluetooth(app, viewModelScope)

    init {
        // Bastão ou balança em uso => serviço em primeiro plano, para a tela bloqueada não derrubar as conexões
        viewModelScope.launch {
            combine(bastao.estado, balanca.estado) { b, c -> textoServicoCampo(b.status, c.status) }
                .distinctUntilChanged()
                .collect { texto ->
                    if (texto != null) ServicoCampo.iniciarOuAtualizar(app, texto) else ServicoCampo.parar(app)
                }
        }
    }

    private val api = ApiClient.criar(
        tokenProvider = { _sessao.value?.token },
        aoNaoAutorizado = { sessaoExpirada() }
    )

    // ------------------------------------------------------------- sincronia
    // Preferência própria da sincronia (o logout não limpa ela).
    private val prefsSync = app.getSharedPreferences(arquivoSync, Context.MODE_PRIVATE)
    // Atômico e marcado ANTES de iniciar: sincronizar() é chamado também pela thread do
    // aviso de rede (onAvailable). Com um Boolean comum, duas sincronizações rodavam juntas
    // e a fila de aplicações subia em dobro (baixa dupla no estoque).
    private val sincronizando = java.util.concurrent.atomic.AtomicBoolean(false)
    private var jobSync: Job? = null

    private val _enviando = MutableStateFlow(false)

    /** true enquanto a sincronização está rodando (a faixa mostra "Enviando…"). */
    val enviando: StateFlow<Boolean> = _enviando.asStateFlow()

    private val _ultimaSincronizacao = MutableStateFlow(
        prefsSync.getLong("ultima_sincronizacao", 0L).takeIf { it > 0L }
    )

    /** Quando a última sincronização terminou sem falha de rede (millis). null = nunca. */
    val ultimaSincronizacao: StateFlow<Long?> = _ultimaSincronizacao.asStateFlow()

    private val _erroEnvio = MutableStateFlow<String?>(null)

    /** Por que um animal não subiu na última sincronização (null = nenhum problema). */
    val erroEnvio: StateFlow<String?> = _erroEnvio.asStateFlow()

    private val _errosAnimais = MutableStateFlow<Map<Long, String>>(emptyMap())

    /** Motivo da recusa por animal ainda não enviado (id local -> motivo). */
    val errosAnimais: StateFlow<Map<Long, String>> = _errosAnimais.asStateFlow()
    private var cacheLotes: List<LoteDto>? = null
    private var cachePastos: List<PastoDto>? = null
    private var cacheParceiros: List<ParceiroRemoto>? = null
    /** Protocolos da base (id + nome): o cadastro do animal envia o id. */
    private var cacheProtocolos: List<ProtocoloRemoto>? = null

    // ------------------------------------------- listas do cadastro (lotes, pastos, protocolos)

    private val _listasCadastro = MutableStateFlow(ListasCadastro())

    /**
     * Lotes, pastos e protocolos já cadastrados na base. Abre com o que ficou guardado no
     * aparelho (funciona sem internet) e é atualizado quando a base responde.
     */
    val listasCadastro: StateFlow<ListasCadastro> = _listasCadastro.asStateFlow()

    private fun nomesGuardados(chave: String, fazendaId: String): List<String> =
        prefsSync.getStringSet("${chave}_$fazendaId", emptySet()).orEmpty().toList()

    private fun guardarNomes(chave: String, fazendaId: String, nomes: List<String>) {
        prefsSync.edit().putStringSet("${chave}_$fazendaId", nomes.toSet()).apply()
    }

    private fun List<String>.limpo(): List<String> =
        map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

    private fun publicarListas(
        fazendaId: String,
        lotes: List<String>? = null,
        pastos: List<String>? = null,
        protocolos: List<String>? = null
    ) {
        if (_sessao.value?.fazendaId != fazendaId) return
        _listasCadastro.update { atual ->
            atual.copy(
                lotes = lotes?.limpo() ?: atual.lotes,
                pastos = pastos?.limpo() ?: atual.pastos,
                protocolos = protocolos?.limpo() ?: atual.protocolos
            )
        }
    }

    /**
     * Traz da base os lotes, pastos e protocolos (a tela de cadastro chama ao abrir).
     * Cada lista é independente: se uma falhar, as outras seguem e a antiga continua valendo.
     */
    private var listasBuscadasEm = 0L

    fun atualizarListasCadastro(forcar: Boolean = false) {
        val fazendaId = _sessao.value?.fazendaId ?: return
        // 1) o que já está guardado no aparelho aparece na hora
        if (_listasCadastro.value.fazendaId != fazendaId) {
            _listasCadastro.value = ListasCadastro(
                fazendaId = fazendaId,
                lotes = nomesGuardados("lotes_nomes", fazendaId).limpo(),
                pastos = nomesGuardados("pastos_nomes", fazendaId).limpo(),
                protocolos = nomesGuardados("protocolos_nomes", fazendaId).limpo()
            )
        }
        // 2) e depois a base (abrir o cadastro de novo em menos de 2 min usa o que já veio)
        val agora = System.currentTimeMillis()
        if (!forcar && agora - listasBuscadasEm < LISTAS_FRESCAS_MS) return
        listasBuscadasEm = agora
        viewModelScope.launch {
            runCatching { api.listarLotes() }.getOrNull()?.let { lista ->
                cacheLotes = lista
                val nomes = lista.filter { it.ativo != false }.mapNotNull { it.nome }
                guardarNomes("lotes_nomes", fazendaId, nomes)
                publicarListas(fazendaId, lotes = nomes)
            }
            runCatching { api.listarPastos() }.getOrNull()?.let { lista ->
                cachePastos = lista
                val nomes = lista.filter { it.ativo != false }.mapNotNull { it.nome }
                guardarNomes("pastos_nomes", fazendaId, nomes)
                publicarListas(fazendaId, pastos = nomes)
            }
            val (remotos, erro) = buscarProtocolosNaBase()
            if (remotos != null) {
                guardarNomes("protocolos_nomes", fazendaId, remotos)
                // versões antigas guardavam no aparelho protocolos que a base nunca aceitou
                // (só com o nome): somem da lista, só vale o que está na base
                guardarNomes("protocolos_locais", fazendaId, emptyList())
                publicarListas(fazendaId, protocolos = remotos)
                _listasCadastro.update { it.copy(erroProtocolos = null) }
            } else {
                _listasCadastro.update { it.copy(erroProtocolos = erro) }
            }
        }
    }

    /** Motivo da falha para mostrar na tela: a mensagem da base ou "sem conexão". */
    private fun descreverFalha(e: Exception): String = when (e) {
        is HttpException -> e.mensagemDaApi() ?: "A base recusou a operação (erro ${e.code()})."
        else -> "sem conexão com a base"
    }

    /** GET /protocolos. Devolve os nomes (ou null) e, se falhou, o motivo para mostrar na tela. */
    private suspend fun buscarProtocolosNaBase(): Pair<List<String>?, String?> = try {
        val lista = api.listarProtocolos().paraProtocolos()
        cacheProtocolos = lista
        lista.map { it.nome } to null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Protocolos: GET /protocolos falhou: $e")
        null to descreverFalha(e)
    }

    /**
     * Cadastra um protocolo na base: nome + os produtos do estoque com a dose de cada um
     * (a base recusa protocolo sem item). Só vale se a base aceitar: sem internet ou com
     * recusa, nada fica guardado e o motivo volta em [onResultado].
     *
     * [itens]: pares (id do produto no estoque, dose na unidade de aplicação).
     * [onResultado]: (nome salvo, null) quando deu certo; (null, motivo) quando não.
     */
    fun cadastrarProtocolo(
        nome: String,
        itens: List<Pair<String, Double>>,
        onResultado: (String?, String?) -> Unit
    ) {
        val fazendaId = _sessao.value?.fazendaId
        if (fazendaId == null) {
            onResultado(null, "Sessão expirada. Entre novamente.")
            return
        }
        val alvo = nome.trim().replace(Regex("\\s+"), " ")
        if (alvo.length < 2) {
            onResultado(null, "Digite o nome do protocolo.")
            return
        }
        if (itens.isEmpty()) {
            onResultado(null, "Escolha pelo menos um produto e a dose dele.")
            return
        }
        _listasCadastro.value.protocolos.firstOrNull { it.equals(alvo, ignoreCase = true) }?.let {
            onResultado(null, "Já existe um protocolo com este nome.")
            return
        }
        viewModelScope.launch {
            try {
                api.criarProtocolo(
                    ProtocoloCriarRequest(
                        nome = alvo,
                        itens = itens.map { (itemId, dose) -> ProtocoloItemRequest(itemId, dose) }
                    )
                ).garantirSucesso()
                cacheProtocolos = null // o id do novo vem na próxima busca
                guardarNomes("protocolos_nomes", fazendaId, nomesGuardados("protocolos_nomes", fazendaId) + alvo)
                publicarListas(fazendaId, protocolos = _listasCadastro.value.protocolos + alvo)
                onResultado(alvo, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                Log.w(TAG, "POST /protocolos recusou (HTTP ${e.code()}): ${e.mensagemDaApi()}")
                onResultado(null, e.mensagemDaApi() ?: "A base recusou a operação (erro ${e.code()}).")
            } catch (e: Exception) {
                Log.w(TAG, "POST /protocolos falhou: $e")
                onResultado(null, "Sem conexão com a base. Para cadastrar um protocolo novo é preciso internet.")
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val animais: StateFlow<List<Animal>> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(emptyList())
            else db.animalDao().observar(fazendaId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ------------------------------------------------------------ conexão

    /**
     * Animais gravados só no aparelho, esperando internet para subir
     * (os que ainda não têm id na base).
     */
    val pendentesAnimais: StateFlow<Int> = animais
        .map { lista -> lista.count { it.remotoId == null } }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** Aplicações de manejo feitas sem internet, na fila para subir. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pendentesAplicacoes: StateFlow<Int> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(0)
            else db.aplicacaoPendenteDao().contar(fazendaId)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** Pesagens de animais da base feitas no curral, na fila para subir. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pendentesPesagens: StateFlow<Int> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(0)
            else db.pesagemPendenteDao().contar(fazendaId)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** Anotações de campo (doente, bicheira...) que ainda não subiram para a base. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pendentesAnotacoes: StateFlow<Int> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(0)
            else db.anotacaoCampoDao().contarPendentes(fazendaId)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** As últimas anotações (enviadas ou não), para a tela de Anotações de campo. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val anotacoesCampo: StateFlow<List<AnotacaoCampo>> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(emptyList())
            else db.anotacaoCampoDao().observarRecentes(fazendaId, LIMITE_ANOTACOES_NA_TELA)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Anotações de campo de um animal (a ficha mostra), sem o corte das "recentes" da fazenda. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun anotacoesDoAnimal(animalId: Long): Flow<List<AnotacaoCampo>> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(emptyList())
            else db.anotacaoCampoDao().observarDoAnimal(fazendaId, animalId, LIMITE_ANOTACOES_POR_ANIMAL)
        }

    /** Tudo que está só no aparelho esperando a base. */
    val pendentes: StateFlow<Int> =
        combine(pendentesAnimais, pendentesAplicacoes, pendentesPesagens, pendentesAnotacoes) { a, b, c, d -> a + b + c + d }
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    // ------------------------------------------------------- backup dos pendentes

    private val backup = BackupPendentes(app)

    /** true depois de gravar um backup com registros (só então um backup vazio pode sobrescrevê-lo). */
    private var backupComRegistros = false

    /**
     * A cada mudança no que está só no celular (2 s depois da última, para não gravar a cada
     * tecla), regrava o arquivo de backup. Sem sessão não grava: depois de um logout o último
     * backup fica intacto e pode ser restaurado.
     */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun observarBackup() {
        viewModelScope.launch {
            combine(
                _sessao.map { it?.fazendaId }.distinctUntilChanged(),
                animais.map { lista -> lista.filter { it.remotoId == null } }.distinctUntilChanged(),
                pendentesAplicacoes,
                pendentesPesagens
            ) { fazendaId, _, _, _ -> fazendaId }
                .debounce(2_000)
                .collect { fazendaId -> if (fazendaId != null) gravarBackup(fazendaId) }
        }
    }

    private suspend fun gravarBackup(fazendaId: String) {
        try {
            val animaisLocais = db.animalDao().listar(fazendaId).filter { it.remotoId == null }
            val aplicacoes = db.aplicacaoPendenteDao().listar(fazendaId)
            val pesagensFila = db.pesagemPendenteDao().listar(fazendaId)
            val vazio = animaisLocais.isEmpty() && aplicacoes.isEmpty() && pesagensFila.isEmpty()
            // backup vazio só substitui um que tinha registros (= eles subiram): um celular que
            // nunca teve pendências não apaga o backup antigo de uma instalação anterior
            if (vazio && !backupComRegistros) return
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                backup.gravar(
                    BackupPendentes.Conteudo(
                        fazendaId = fazendaId,
                        geradoEm = System.currentTimeMillis(),
                        animais = animaisLocais,
                        aplicacoes = aplicacoes,
                        pesagens = pesagensFila
                    )
                )
            }
            if (ok) backupComRegistros = !vazio
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backup: falhou: $e")
        }
    }

    /**
     * Devolve para a fila o que estava num backup (ex.: depois de reinstalar o app).
     * Animal com brinco que já existe no celular é pulado. Aplicação volta marcada como
     * "talvez enviada": antes de reenviar, o app confere na base pela marca ref: (não duplica
     * a baixa no estoque). [onResultado] recebe a frase para mostrar ao usuário.
     */
    fun restaurarBackup(uri: Uri, onResultado: (String) -> Unit) {
        val fazendaId = _sessao.value?.fazendaId
        if (fazendaId == null) {
            onResultado("Entre na conta antes de restaurar.")
            return
        }
        viewModelScope.launch {
            val conteudo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { backup.ler(uri) }
            if (conteudo == null) {
                onResultado("Esse arquivo não é um backup do GestBov.")
                return@launch
            }
            if (conteudo.fazendaId != fazendaId) {
                onResultado("Esse backup é de outra fazenda. Entre com a conta daquela fazenda para restaurar.")
                return@launch
            }
            try {
                val dao = db.animalDao()
                val fila = db.aplicacaoPendenteDao()
                var animaisNovos = 0
                var aplicacoesNovas = 0
                var pulados = 0
                db.withTransaction {
                    val brincos = dao.listar(fazendaId).map { it.brinco.trim().lowercase() }.toSet()
                    val novos = conteudo.animais.filter { it.brinco.trim().lowercase() !in brincos }
                    pulados += conteudo.animais.size - novos.size
                    val ids = dao.inserirIgnorandoDuplicados(
                        novos.map { it.copy(id = 0, fazendaId = fazendaId, remotoId = null) }
                    )
                    animaisNovos = ids.count { it != -1L }
                }

                // o id local do animal muda entre instalações: liga pelo brinco
                val porBrinco = dao.listar(fazendaId).associateBy { it.brinco.trim().lowercase() }
                val chavesNaFila = fila.listar(fazendaId).map { it.chave }.filter { it.isNotBlank() }.toSet()
                // aplicações já na base, por animal (busca uma vez por animal, fora da transação)
                val naBase = mutableMapOf<String, List<AplicacaoSanitaria>?>()
                for (p in conteudo.aplicacoes) {
                    val animal = porBrinco[p.brinco.trim().lowercase()]
                    if (animal == null || (p.chave.isNotBlank() && p.chave in chavesNaFila)) {
                        pulados++
                        continue
                    }
                    if (p.chave.isNotBlank()) {
                        // com chave: volta "talvez enviada" e o envio confere a marca ref: na base
                        fila.inserir(p.copy(id = 0, fazendaId = fazendaId, animalId = animal.id, talvezEnviada = true))
                        aplicacoesNovas++
                        continue
                    }
                    // Sem chave (feita antes da versão 10): confere AGORA na base por produto,
                    // data e dose. Animal que nunca subiu não pode ter a aplicação lá.
                    val remotoId = animal.remotoId
                    val jaNaBase = if (remotoId == null) false else {
                        val lista = naBase.getOrPut(remotoId) {
                            try {
                                api.listarAplicacoes(remotoId).paraAplicacoes()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null // sem internet: não dá para conferir
                            }
                        }
                        if (lista == null) {
                            pulados++ // não arrisca baixa dupla no estoque; restaure de novo com internet
                            continue
                        }
                        val dia = p.dataMillis.paraDataApi()
                        lista.any { ap ->
                            ap.data == dia && ap.produto.equals(p.itemNome, ignoreCase = true) &&
                                    ap.dose?.let { kotlin.math.abs(it - p.dose) < 1e-6 } == true
                        }
                    }
                    if (jaNaBase) {
                        pulados++
                        continue
                    }
                    fila.inserir(
                        p.copy(id = 0, fazendaId = fazendaId, animalId = animal.id,
                            chave = novaChaveAplicacao(), talvezEnviada = false)
                    )
                    aplicacoesNovas++
                }
                // pesagens na fila: ligam ao animal pelo brinco; a chave evita repetir as que já voltaram
                var pesagensNovas = 0
                val filaPeso = db.pesagemPendenteDao()
                val chavesPeso = filaPeso.listar(fazendaId).map { it.chave }.filter { it.isNotBlank() }.toSet()
                for (p in conteudo.pesagens) {
                    val animal = porBrinco[p.brinco.trim().lowercase()]
                    if (animal == null || (p.chave.isNotBlank() && p.chave in chavesPeso)) {
                        pulados++
                        continue
                    }
                    filaPeso.inserir(p.copy(id = 0, fazendaId = fazendaId, animalId = animal.id))
                    pesagensNovas++
                }
                onResultado(
                    "Restaurados: $animaisNovos ${if (animaisNovos == 1) "animal" else "animais"}, " +
                            "$aplicacoesNovas ${if (aplicacoesNovas == 1) "aplicação" else "aplicações"} e " +
                            "$pesagensNovas ${if (pesagensNovas == 1) "pesagem" else "pesagens"}" +
                            (if (pulados > 0) " ($pulados já estavam no celular/na base, ou precisam de internet para conferir)." else ".")
                )
                if (animaisNovos + aplicacoesNovas + pesagensNovas > 0) sincronizar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Backup: restaurar falhou: $e")
                onResultado("Não foi possível restaurar o backup.")
            }
        }
    }

    private val conectividade: ConnectivityManager? =
        app.getSystemService(ConnectivityManager::class.java)

    private val _online = MutableStateFlow(true)

    /** false = aparelho sem internet. Sem a permissão de rede, assume true (não mostra falso aviso). */
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val redeCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val estavaOffline = !_online.value
            _online.value = true
            // voltou a internet: sobe o que ficou no aparelho
            if (estavaOffline && pendentes.value > 0) sincronizar()
        }

        override fun onLost(network: Network) {
            _online.value = false
        }
    }

    init {
        try {
            val cm = conectividade
            if (cm != null) {
                cm.registerDefaultNetworkCallback(redeCallback)
                _online.value = cm.getNetworkCapabilities(cm.activeNetwork)
                    ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }
        } catch (e: Exception) {
            // sem ACCESS_NETWORK_STATE (ou sem rede monitorável): não mostra aviso falso
            Log.w(TAG, "Não consegui monitorar a conexão: $e")
            _online.value = true
        }
    }

    /** Fornecedores da fazenda (os do site entram na sincronização). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val fornecedores: StateFlow<List<Fornecedor>> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(emptyList())
            else db.fornecedorDao().observar(fazendaId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Cadastra o fornecedor só com o nome: grava no aparelho na hora e tenta
     * criar no site. [onResultado] recebe o fornecedor; se o site estiver
     * fora do ar ele fica salvo aqui (aviso na 2ª posição) e sobe depois.
     * Fornecedor null = não foi possível cadastrar (2ª posição é o motivo).
     */
    fun cadastrarFornecedor(nome: String, onResultado: (Fornecedor?, String?) -> Unit) {
        val fazendaId = _sessao.value?.fazendaId
        if (fazendaId == null) {
            onResultado(null, "Sessão expirada. Entre novamente.")
            return
        }
        val alvo = nome.trim().replace(Regex("\\s+"), " ")
        if (alvo.length < 2) {
            onResultado(null, "Digite o nome do fornecedor.")
            return
        }
        viewModelScope.launch {
            val dao = db.fornecedorDao()
            dao.buscarPorNome(fazendaId, alvo)?.let {
                onResultado(it, null)
                return@launch
            }
            val id = dao.inserir(Fornecedor(fazendaId = fazendaId, nome = alvo))
            val salvo = dao.buscar(id, fazendaId) ?: dao.buscarPorNome(fazendaId, alvo)
            if (salvo == null) {
                onResultado(null, "Não foi possível salvar o fornecedor.")
                return@launch
            }
            val aviso = try {
                resolverParceiro(alvo)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Fornecedor não subiu para o site: $e")
                "Fornecedor salvo no aparelho; vai para o site quando houver conexão."
            }
            onResultado(salvo, aviso)
        }
    }

    /** Histórico da fazenda (mais recente primeiro). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val eventos: StateFlow<List<Evento>> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(emptyList())
            else db.eventoDao().observar(fazendaId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        observarBackup()
        val salva = store.carregar()
        _sessao.value = salva
        persistir = salva != null
        _pronto.value = true
        if (salva != null) {
            revalidarSessao()
            sincronizar()
        }
    }

    init {
        // anotações feitas antes de o histórico passar a guardá-las: entram uma vez só
        viewModelScope.launch {
            _sessao.map { it?.fazendaId }.distinctUntilChanged().collect { fazendaId ->
                if (fazendaId != null) completarHistoricoComAnotacoes(fazendaId)
            }
        }
    }

    private suspend fun completarHistoricoComAnotacoes(fazendaId: String) {
        val chave = "anotacoes_no_historico_$fazendaId"
        if (prefsSync.getBoolean(chave, false)) return
        try {
            val lista = db.anotacaoCampoDao().listarDaFazenda(fazendaId)
            if (lista.isNotEmpty()) db.eventoDao().inserirOuSubstituir(lista.map { it.comoEvento() })
            prefsSync.edit().putBoolean(chave, true).apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Histórico: não consegui incluir as anotações antigas: $e")
        }
    }

    // ---------------------------------------------------------------- login

    fun login(email: String, senha: String, manterConectado: Boolean) {
        if (_carregando.value) return
        viewModelScope.launch {
            _carregando.value = true
            _erroLogin.value = null
            try {
                val resposta = api.login(LoginRequest(email.trim(), senha))
                val sessao = Sessao(resposta.accessToken, resposta.usuario)
                persistir = manterConectado
                if (manterConectado) store.salvar(sessao) else store.limpar()
                _sessao.value = sessao
                sincronizar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _erroLogin.value = e.mensagemDeLogin()
            } finally {
                _carregando.value = false
            }
        }
    }

    fun limparErro() {
        _erroLogin.value = null
    }

    /**
     * Sai da conta e apaga do aparelho tudo o que é da fazenda (animais, histórico,
     * fornecedores, fila offline e caches): a base continua com os dados e eles voltam
     * no próximo login.
     *
     * Se ainda há registros só no aparelho (animais sem id na base, aplicações e pesagens na
     * fila), a função NÃO sai a menos que [confirmado] seja true (a tela só passa true depois do
     * aviso "Sair e apagar"); devolve false e nada é apagado. Confirmado, o backup é regravado
     * na hora (o automático espera 2 s) antes de apagar, para o "Restaurar backup" ter tudo.
     *
     * @return true = saiu; false = há pendências e faltou a confirmação.
     */
    fun logout(confirmado: Boolean = false): Boolean {
        val haviaPendentes = pendentes.value > 0
        if (haviaPendentes && !confirmado) return false
        val fazendaId = _sessao.value?.fazendaId
        backupComRegistros = false
        bastao.desconectar(esquecer = false)
        balanca.desconectar(esquecer = false)
        persistir = false
        store.limpar()
        _sessao.value = null
        if (fazendaId != null) apagarDadosLocais(fazendaId, salvarBackupAntes = haviaPendentes)
        return true
    }

    private fun apagarDadosLocais(fazendaId: String, salvarBackupAntes: Boolean) {
        val emAndamento = listOfNotNull(jobSync, jobHistorico, jobLote, jobFicha)
        viewModelScope.launch {
            // uma sincronização no meio regravaria os dados logo depois de apagar
            emAndamento.forEach { it.cancelAndJoin() }
            // o backup automático espera 2 s depois da última mudança: grava o estado final agora,
            // antes de apagar (se falhar, o aviso de "registros perdidos" já foi dado ao usuário)
            if (salvarBackupAntes) gravarBackup(fazendaId)
            try {
                db.withTransaction {
                    db.animalDao().apagarDaFazenda(fazendaId)
                    db.eventoDao().apagarDaFazenda(fazendaId)
                    db.fornecedorDao().apagarDaFazenda(fazendaId)
                    db.loteDao().apagarDaFazenda(fazendaId)
                    db.aplicacaoPendenteDao().apagarDaFazenda(fazendaId)
                    db.pesagemPendenteDao().apagarDaFazenda(fazendaId)
                    db.anotacaoCampoDao().apagarDaFazenda(fazendaId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Logout: não consegui apagar os dados locais: $e")
            }
            prefsSync.edit()
                .remove("historico_completo_$fazendaId")
                .remove("itens_sanitarios_$fazendaId")
                .apply()
            _carencias.value = emptyMap()
            _ficha.value = FichaSanitaria()
            _lote.value = EstadoLoteAplicacao()
            itensCache = emptyMap()
            cacheLotes = null
            cachePastos = null
            cacheParceiros = null
            cacheProtocolos = null
            synchronized(cacheFichas) { cacheFichas.clear() }
            itensBuscadosEm = 0L
            listasBuscadasEm = 0L
            prefsSync.edit()
                .remove("lotes_nomes_$fazendaId")
                .remove("pastos_nomes_$fazendaId")
                .remove("protocolos_nomes_$fazendaId")
                .remove("protocolos_locais_$fazendaId")
                .apply()
            _listasCadastro.value = ListasCadastro()
        }
    }

    /** Chamado pelo interceptor quando a API responde 401: o token de 8h venceu. */
    private fun sessaoExpirada() {
        persistir = false
        store.limpar()
        _sessao.value = null
        _erroLogin.value = "Sua sessão expirou. Entre novamente."
    }

    /** Ao reabrir o app com sessão salva: atualiza o perfil (GET /users/me). Offline não derruba. */
    private fun revalidarSessao() {
        viewModelScope.launch {
            try {
                atualizarUsuario(api.me())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // sem rede / servidor acordando: segue com os dados salvos.
                // Se foi 401, o interceptor já encerrou a sessão.
            }
        }
    }

    private fun atualizarUsuario(usuario: UsuarioDto) {
        _sessao.update { it?.copy(usuario = usuario) }
        if (persistir) _sessao.value?.let { store.salvar(it) }
    }

    // ------------------------------------------------------------ histórico

    private fun evento(
        tipo: String,
        brinco: String,
        titulo: String,
        detalhe: String? = null,
        quando: Long = System.currentTimeMillis(),
        comHora: Boolean = true
    ): Evento? {
        val fazendaId = _sessao.value?.fazendaId ?: return null
        return Evento(
            fazendaId = fazendaId,
            tipo = tipo,
            brinco = brinco,
            titulo = titulo,
            detalhe = detalhe?.takeIf { it.isNotBlank() },
            dataHora = quando,
            comHora = comHora
        )
    }

    /** O histórico nunca pode derrubar a operação principal: falha aqui só vai para o log. */
    private suspend fun registrarEventos(eventos: List<Evento>) {
        if (eventos.isEmpty()) return
        try {
            db.eventoDao().inserir(eventos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Histórico: não consegui gravar: $e")
        }
    }

    private fun Double.pesoTexto(): String =
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", this).trimEnd('0').trimEnd(',')

    /** Mudou lote, pasto ou peso? Cada mudança vira um registro. */
    private fun eventosDaEdicao(original: Animal?, novo: Animal): List<Evento> {
        if (original == null) return emptyList()
        val lista = mutableListOf<Evento?>()
        val loteAntes = original.lote.trim()
        val loteDepois = novo.lote.trim()
        if (loteAntes != loteDepois) {
            lista += evento(
                TipoEvento.TRANSFERENCIA, novo.brinco, "Transferência de lote",
                "${loteAntes.ifBlank { "sem lote" }} → ${loteDepois.ifBlank { "sem lote" }}"
            )
        }
        val pastoAntes = original.pasto.trim()
        val pastoDepois = novo.pasto.trim()
        if (pastoAntes != pastoDepois) {
            lista += evento(
                TipoEvento.TRANSFERENCIA, novo.brinco, "Transferência de pasto",
                "${pastoAntes.ifBlank { "sem pasto" }} → ${pastoDepois.ifBlank { "sem pasto" }}"
            )
        }
        val peso = novo.pesoAtual
        if (peso != null && peso != original.pesoAtual) {
            lista += evento(
                TipoEvento.PESAGEM, novo.brinco, "Pesagem registrada",
                "${peso.pesoTexto()} kg" +
                        (original.pesoAtual?.let { " (antes: ${it.pesoTexto()} kg)" } ?: "")
            )
        }
        return lista.filterNotNull()
    }

    /** Aplicação lançada com data de hoje guarda a hora; data passada, só o dia. */
    private fun quandoDaAplicacao(data: Long): Pair<Long, Boolean> {
        val inicioHoje = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return if (data >= inicioHoje) System.currentTimeMillis() to true else data to false
    }

    // ------------------------------------------- histórico vindo da base

    private val sincronizandoHistorico = java.util.concurrent.atomic.AtomicBoolean(false)
    private var jobHistorico: Job? = null

    private val _carregandoHistorico = MutableStateFlow(false)

    /** true enquanto o histórico desce da base (a tela mostra o esqueleto se ainda estiver vazia). */
    val carregandoHistorico: StateFlow<Boolean> = _carregandoHistorico.asStateFlow()

    /**
     * Traz o histórico da fazenda (GET /movimentacoes) para o Room. Na 1ª vez volta
     * no tempo em janelas de 365 dias; depois renova só os últimos 60 dias.
     * Falhou no meio (sem rede)? Não marca como completo e tenta de novo depois.
     */
    fun sincronizarHistorico(animaisAtivos: List<AnimalDto>? = null) {
        val fazendaId = _sessao.value?.fazendaId ?: return
        if (!sincronizandoHistorico.compareAndSet(false, true)) return
        jobHistorico = viewModelScope.launch {
            _carregandoHistorico.value = true
            try {
                val chave = "historico_completo_$fazendaId"
                val completo = prefsSync.getBoolean(chave, false)
                val diasPorJanela = if (completo) 60 else 364
                val maxJanelas = if (completo) 1 else 15

                var ate = Calendar.getInstance()
                var vazias = 0
                for (i in 0 until maxJanelas) {
                    val de = (ate.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -diasPorJanela) }
                    val deTxt = de.timeInMillis.paraDataApi()
                    val ateTxt = ate.timeInMillis.paraDataApi()

                    val itens = buscarMovimentacoes(deTxt, ateTxt)
                    gravarJanelaHistorico(fazendaId, deTxt, ateTxt, itens)

                    vazias = if (itens.isEmpty()) vazias + 1 else 0
                    if (vazias >= 2) break
                    ate = (de.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                }
                if (animaisAtivos != null) gravarCadastrosNoHistorico(fazendaId, animaisAtivos)
                if (!completo) prefsSync.edit().putBoolean(chave, true).apply()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Histórico: não consegui sincronizar: $e")
            } finally {
                sincronizandoHistorico.set(false)
                _carregandoHistorico.value = false
            }
        }
    }

    private suspend fun gravarCadastrosNoHistorico(fazendaId: String, ativos: List<AnimalDto>) {
        val outros = listOf("vendido", "morto").flatMap { status ->
            runCatching { buscarTodosAnimais(status) }.getOrDefault(emptyList())
        }
        val dao = db.eventoDao()
        val comEntrada = dao.brincosComEntradaRemota(fazendaId).map { it.lowercase() }.toSet()

        val eventos = (ativos + outros).mapNotNull { a ->
            val id = a.id ?: return@mapNotNull null
            val brinco = a.brinco?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (brinco.lowercase() in comEntrada) return@mapNotNull null

            val hora = a.criadoEm?.let {
                runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull()
            }
            val (quando, comHora) = when {
                hora != null -> hora to true
                else -> (a.criadoEm ?: a.dataEntrada)?.take(10)?.deDataParaMillis()
                    ?.let { it to false } ?: return@mapNotNull null
            }
            Evento(
                fazendaId = fazendaId,
                tipo = TipoEvento.ENTRADA,
                brinco = brinco,
                titulo = "Animal cadastrado",
                detalhe = listOfNotNull(
                    a.raca?.takeIf { it.isNotBlank() },
                    a.categoria?.takeIf { it.isNotBlank() },
                    a.loteNome?.takeIf { it.isNotBlank() }?.let { "Lote $it" },
                    a.pesoEntrada?.let { "${it.pesoTexto()} kg" }
                ).joinToString(" · ").takeIf { it.isNotBlank() },
                dataHora = quando,
                comHora = comHora,
                remotoId = "cadastro:$id"
            )
        }

        val brincos = eventos.map { it.brinco.lowercase() }.toSet()
        db.withTransaction {
            // o "Animal cadastrado" local sai quando a base já tem o animal
            val locais = dao.cadastrosLocais(fazendaId)
                .filter { it.brinco.lowercase() in brincos }
                .map { it.id }
            if (locais.isNotEmpty()) dao.excluirPorIds(locais)
            dao.inserirOuSubstituir(eventos)
        }
    }

    private suspend fun buscarMovimentacoes(de: String, ate: String): List<MovimentacaoDto> {
        val todas = mutableListOf<MovimentacaoDto>()
        var cursor: String? = null
        do {
            val pagina = api.listarMovimentacoes(de = de, ate = ate, cursor = cursor)
            todas += pagina.items
            cursor = pagina.proximoCursor
        } while (cursor != null && todas.size < 20_000)
        return todas
    }

    private fun chaveDoEvento(e: Evento) =
        "${e.tipo}|${e.brinco.lowercase()}|${e.dataHora.paraDataApi()}"

    private suspend fun gravarJanelaHistorico(
        fazendaId: String, de: String, ate: String, itens: List<MovimentacaoDto>
    ) {
        val ini = de.deDataParaMillis() ?: return
        val fim = (ate.deDataParaMillis() ?: return) + 86_400_000L - 1
        val remotos = itens.mapNotNull { it.paraEvento(fazendaId) }
        val cobertos = remotos.map { chaveDoEvento(it) }.toSet()
        db.withTransaction {
            val dao = db.eventoDao()
            dao.apagarRemotosDoPeriodo(fazendaId, ini, fim)   // o que foi excluído na base some
            val locaisRepetidos = dao.locaisDoPeriodo(fazendaId, ini, fim)
                .filter { chaveDoEvento(it) in cobertos }
                .map { it.id }
            if (locaisRepetidos.isNotEmpty()) dao.excluirPorIds(locaisRepetidos)
            // Também substitui eventos locais que tenham o mesmo remotoId (mesmo com datas divergentes)
            val remotosIds = remotos.mapNotNull { it.remotoId }.toSet()
            if (remotosIds.isNotEmpty()) {
                val locaisMesmoRemoto = dao.locaisDoPeriodo(fazendaId, ini, fim)
                    .filter { it.remotoId != null && it.remotoId in remotosIds }
                    .map { it.id }
                if (locaisMesmoRemoto.isNotEmpty()) dao.excluirPorIds(locaisMesmoRemoto)
            }
            dao.inserirOuSubstituir(remotos)
        }
    }

    private fun MovimentacaoDto.paraEvento(fazendaId: String): Evento? {
        val tipo = tipo ?: return null
        val id = id ?: return null
        val diaTxt = data ?: return null
        val brinco = animal?.brinco?.takeIf { it.isNotBlank() } ?: return null
        val r = resumo

        // aconteceu hoje/no dia do registro: usa a hora; data diferente: só o dia
        val criado = criadoEm?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
        val (quando, comHora) = when {
            criado != null && criado.paraDataApi() == diaTxt -> criado to true
            else -> (diaTxt.deDataParaMillis() ?: return null) to false
        }

        val (titulo, base) = when (tipo) {
            TipoEvento.PESAGEM ->
                "Pesagem registrada" to listOfNotNull(r?.peso?.let { "${it.pesoTexto()} kg" })
            TipoEvento.APLICACAO ->
                "Aplicação de ${r?.itemNome ?: "medicamento"}" to listOfNotNull(
                    r?.dose?.let { "${it.pesoTexto()} ${r?.unidade.orEmpty()}".trim() }
                )
            TipoEvento.ENTRADA ->
                "Entrada no rebanho" to listOfNotNull(
                    r?.loteDestino?.nome?.let { "Lote $it" },
                    r?.parceiro?.nome,
                    r?.valor?.let { "R$ ${it.pesoTexto()}" }
                )
            TipoEvento.SAIDA ->
                "Saída do rebanho" to listOfNotNull(
                    r?.parceiro?.nome,
                    r?.valor?.let { "R$ ${it.pesoTexto()}" }
                )
            TipoEvento.TRANSFERENCIA ->
                "Transferência de lote" to listOf(
                    "${r?.loteOrigem?.nome ?: "sem lote"} → ${r?.loteDestino?.nome ?: "sem lote"}"
                )
            else -> return null
        }
        val detalhe = (base + listOfNotNull(registradoPorNome?.let { "por $it" }))
            .joinToString(" · ").takeIf { it.isNotBlank() }

        return Evento(
            fazendaId = fazendaId, tipo = tipo, brinco = brinco, titulo = titulo,
            detalhe = detalhe, dataHora = quando, comHora = comHora,
            remotoId = "$tipo:$id"
        )
    }

    // -------------------------------------------------------------- animais

    /**
     * Cadastra vários animais de uma vez **no banco da fazenda** (POST /animais;
     * a base associa à fazenda do token). Brincos já existentes são ignorados e
     * devolvidos. Sem conexão, o animal fica no aparelho e sobe na próxima
     * sincronização.
     */
    fun cadastrarAnimais(
        comuns: DadosComuns,
        itens: List<ItemBrinco>,
        onResultado: (ResultadoCadastro) -> Unit
    ) {
        val fazendaId = _sessao.value?.fazendaId
        if (fazendaId == null) {
            // sem resposta a tela ficaria presa em "Salvando…" para sempre
            onResultado(
                ResultadoCadastro(0, emptyList(), erro = "Sessão expirada. Entre novamente.")
            )
            return
        }
        viewModelScope.launch {
            val dao = db.animalDao()
            val existentes = dao.listar(fazendaId)
            val jaTem = existentes.map { it.brinco.lowercase() }.toSet()
            val rfidsEmUso = existentes
                .mapNotNull { a -> a.rfid?.trim()?.takeIf { it.isNotEmpty() }?.let { it to a.brinco } }
                .toMap().toMutableMap()
            val duplicados = mutableListOf<String>()
            val erros = mutableListOf<String>()
            val paraGravar = mutableListOf<Animal>()
            // brincos que subiram com protocolo: a base aplicou os produtos
            val comProtocolo = mutableListOf<Animal>()

            for (item in itens) {
                if (item.brinco.lowercase() in jaTem) {
                    duplicados += item.brinco
                    continue
                }
                val rfidItem = item.rfid?.trim().orEmpty()
                if (rfidItem.isEmpty()) {
                    erros += "Informe o RFID do brinco ${item.brinco}."
                    continue
                }
                val donoDoRfid = rfidsEmUso[rfidItem]
                if (donoDoRfid != null) {
                    erros += "O RFID $rfidItem já é do brinco $donoDoRfid."
                    continue
                }
                rfidsEmUso[rfidItem] = item.brinco

                val local = Animal(
                    fazendaId = fazendaId,
                    brinco = item.brinco,
                    raca = comuns.raca,
                    sexo = comuns.sexo,
                    categoria = comuns.categoria,
                    lote = comuns.lote,
                    pesoAtual = item.peso,
                    origem = comuns.origem,
                    fornecedorId = comuns.fornecedorId,
                    rfid = item.rfid,
                    sisbov = item.sisbov,
                    pai = item.pai,
                    matriz = item.matriz,
                    nome = item.nome.orEmpty(),
                    pasto = comuns.pasto,
                    protocoloEntrada = comuns.protocoloEntrada,
                    observacoes = item.observacoes.orEmpty(),
                    dataNascimento = item.dataNascimento,
                    criadoEm = comuns.dataEntrada ?: System.currentTimeMillis()
                )

                try {
                    val criado = criarNoBanco(local)
                    paraGravar += local.copy(remotoId = criado?.id)
                    if (local.protocoloEntrada.isNotBlank()) comProtocolo += local
                } catch (e: CancellationException) {
                    throw e
                } catch (e: RecusaLocal) {
                    erros += e.message ?: "Protocolo de entrada inválido."
                    paraGravar += local
                } catch (e: HttpException) {
                    val msgBase = e.mensagemDaApi()
                    if (local.protocoloEntrada.isNotBlank() && msgBase?.ehRecusaDeEstoque() == true) {
                        // sem saldo para o protocolo: a base recusou o animal inteiro
                        Log.w(TAG, "POST /animais recusou por estoque: $msgBase")
                        erros += motivoSemEstoque(local.protocoloEntrada, msgBase)
                        paraGravar += local
                    } else if (e.code() == 409) {
                        // brinco repetido na fazenda
                        duplicados += item.brinco
                    } else {
                        // a base recusou o dado (validação): avisa o usuário e
                        // salva no aparelho para ele corrigir depois
                        Log.w(TAG, "POST /animais recusou (HTTP ${e.code()}): ${e.mensagemDaApi()}")
                        erros += e.mensagemDaApi()
                            ?: "A base recusou o cadastro (erro ${e.code()})."
                        paraGravar += local
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Falha ao cadastrar ${item.brinco}; fica local: $e")
                    // rede caiu no meio: confere se mesmo assim foi criado lá
                    val confirmado = runCatching {
                        api.buscarPorCodigo(item.brinco).firstOrNull()
                    }.getOrNull()
                    if (confirmado?.id != null && mesmoCadastro(local, confirmado)) {
                        paraGravar += local.copy(remotoId = confirmado.id)
                    } else {
                        paraGravar += local // offline: sobe na próxima sincronização
                    }
                }
            }

            val ids = dao.inserirIgnorandoDuplicados(paraGravar)
            val repetidos = paraGravar.filterIndexed { i, _ -> ids[i] == -1L }
                .map { it.brinco }
            val pendentes = paraGravar.count { it.remotoId == null }
            registrarEventos(eventosDeProtocolo(comProtocolo))
            registrarEventos(
                paraGravar.filterIndexed { i, _ -> ids[i] != -1L }.mapNotNull { a ->
                    evento(
                        TipoEvento.ENTRADA, a.brinco, "Animal cadastrado",
                        listOfNotNull(
                            a.raca.takeIf { it.isNotBlank() },
                            a.categoria.takeIf { it.isNotBlank() },
                            a.lote.takeIf { it.isNotBlank() }?.let { "Lote $it" },
                            a.pesoAtual?.let { "${it.pesoTexto()} kg" }
                        ).joinToString(" · ")
                    )
                }
            )
            onResultado(
                ResultadoCadastro(
                    cadastrados = ids.count { it != -1L },
                    duplicados = duplicados + repetidos,
                    erro = erros.firstOrNull(),
                    pendentes = pendentes
                )
            )
            // se sobrou algo só no aparelho, tenta subir já (a rede pode ter voltado)
            if (pendentes > 0) sincronizar()
        }
    }

    /**
     * Grava uma pesagem no animal (tela de Pesagem). Devolve null se deu certo, ou a mensagem de erro.
     *
     * Funciona SEM internet: no curral o sinal é ruim e esperar a base (até 60 s) travaria cada
     * animal. Animal que já está na base: o peso muda no celular na hora e a pesagem entra na
     * fila ([PesagemPendente]); se houver rede ela sobe em segundo plano, senão sobe na próxima
     * sincronização. Animal só no aparelho: atualiza o peso local e sobe junto com o cadastro.
     */
    fun registrarPesagem(animal: Animal, peso: Double, onResultado: (String?) -> Unit) {
        viewModelScope.launch {
            if (peso <= 0.0 || peso > PESO_MAXIMO_KG) {
                onResultado("Peso inválido: informe um valor entre 0 e ${PESO_MAXIMO_KG.toInt()} kg.")
                return@launch
            }
            val fazendaId = _sessao.value?.fazendaId
            if (fazendaId == null) {
                onResultado("Sessão expirada. Entre novamente.")
                return@launch
            }
            val dao = db.animalDao()
            try {
                // Tudo numa transação: o animal é lido, o peso é gravado e a pesagem entra na fila sem
                // a sincronização poder mexer no meio. Só a coluna do peso muda (UPDATE direto), então
                // nenhum outro campo do animal é sobrescrito por uma cópia velha.
                var pesoAnterior: Double? = null
                var brinco = ""
                var naBase = false
                val achou = db.withTransaction {
                    val original = dao.porId(animal.id) ?: return@withTransaction false
                    pesoAnterior = original.pesoAtual
                    brinco = original.brinco
                    naBase = original.remotoId != null
                    dao.atualizarPeso(original.id, peso)
                    // animal da base: o peso também entra na fila (tudo ou nada). Animal só no
                    // aparelho: o peso sobe junto com o cadastro.
                    if (naBase) {
                        db.pesagemPendenteDao().inserir(
                            PesagemPendente(
                                fazendaId = fazendaId,
                                animalId = original.id,
                                brinco = original.brinco,
                                peso = peso,
                                dataMillis = System.currentTimeMillis(),
                                chave = novaChaveAplicacao()
                            )
                        )
                    }
                    true
                }
                if (!achou) {
                    onResultado("Animal não encontrado neste aparelho. Atualize a lista e tente de novo.")
                    return@launch
                }
                // toda pesagem vira registro no histórico (mesmo com o peso igual ao anterior)
                registrarEventos(
                    listOfNotNull(
                        evento(
                            TipoEvento.PESAGEM, brinco, "Pesagem registrada",
                            "${peso.pesoTexto()} kg" +
                                    (pesoAnterior?.let { " (antes: ${it.pesoTexto()} kg)" } ?: "")
                        )
                    )
                )
                onResultado(null)
                if (naBase) {
                    // com rede, já sobe agora (o peão segue para o próximo animal sem esperar)
                    if (_online.value) enviarPesagensPendentes(fazendaId)
                } else if (_online.value) {
                    sincronizar()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onResultado("Não consegui gravar a pesagem: ${e.message ?: "erro desconhecido"}")
            }
        }
    }

    /**
     * Fila de pesagens (envio, recusa, reenvio). A lógica está em [FilaPesagens], que tem testes;
     * aqui só ligamos ela à base, ao Room e ao histórico. Lazy: [api] é criado depois deste ponto.
     */
    private val filaPesagens by lazy {
        FilaPesagens(
            dao = db.pesagemPendenteDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = { remotoId, dataMillis, peso, chave ->
                api.registrarPesagem(
                    remotoId,
                    CriarPesagemRequest(data = dataMillis.paraDataApi(), peso = peso),
                    chave
                ).garantirSucesso()
            },
            conferidor = ConferidorPesagem { remotoId, p -> pesagemJaNaBase(remotoId, p) },
            aoRecusar = { p, motivo ->
                // a base recusar (animal excluído, dado inválido...) é definitivo: o motivo vai para o histórico
                registrarEventos(
                    listOfNotNull(
                        evento(
                            TipoEvento.PESAGEM, p.brinco,
                            "Pesagem NÃO registrada: ${p.peso.pesoTexto()} kg",
                            "A base recusou o envio ($motivo)."
                        )
                    )
                )
            }
        )
    }

    /**
     * A base já tem esta pesagem? Não existe GET de pesagens, então olha a linha do tempo do dia
     * (só do tipo pesagem): mesmo animal, mesma data e mesmo peso. Lança exceção se a base não
     * respondeu, e quem chama deixa a pesagem esperando em vez de arriscar duplicar.
     */
    private suspend fun pesagemJaNaBase(remotoId: String, p: PesagemPendente): Boolean {
        val dia = p.dataMillis.paraDataApi()
        var cursor: String? = null
        var paginas = 0
        do {
            val pagina = api.listarMovimentacoes(
                de = dia, ate = dia, tipos = TipoEvento.PESAGEM, cursor = cursor
            )
            val achou = pagina.items.any { m ->
                m.tipo == TipoEvento.PESAGEM && m.animal?.id == remotoId && m.data == dia &&
                        m.resumo?.peso?.let { kotlin.math.abs(it - p.peso) < 0.05 } == true
            }
            if (achou) return true
            cursor = pagina.proximoCursor
            paginas++
        } while (cursor != null && paginas < MAX_PAGINAS_CONFERENCIA)
        return false
    }

    /** Sobe as pesagens da fila (da mais antiga para a mais nova, com a data original). */
    private suspend fun enviarPesagensPendentes(fazendaId: String) = filaPesagens.enviar(fazendaId)

    // ------------------------------------------------------- anotações de campo

    /**
     * Fila das anotações de campo (envio, espera, recusa). A lógica está em [FilaAnotacoes];
     * aqui só ligamos ela à base e ao Room. Lazy: [api] é criado depois deste ponto.
     */
    private val filaAnotacoes by lazy {
        FilaAnotacoes(
            dao = db.anotacaoCampoDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = EnviadorAnotacao { a, remotoId ->
                api.criarAnotacaoCampo(
                    CriarAnotacaoCampoRequest(
                        tipo = a.tipo,
                        urgente = a.urgente,
                        observacao = a.observacao.trim().ifBlank { null },
                        animalId = remotoId,
                        brinco = a.brinco?.takeIf { it.isNotBlank() },
                        data = a.dataMillis.paraDataApi(),
                        registradoEm = a.dataMillis.paraInstanteApi()
                    ),
                    // mesma chave em todo reenvio. Anotação antiga sem chave ganha uma fixa (do id),
                    // para um timeout seguido de reenvio não gravar duas vezes
                    a.chave.ifBlank {
                        UUID.nameUUIDFromBytes("anotacao-${a.fazendaId}-${a.id}".toByteArray()).toString()
                    }
                ).garantirSucesso()
            }
        )
    }

    private suspend fun enviarAnotacoesPendentes(fazendaId: String): ResultadoEnvioAnotacoes {
        val resultado = filaAnotacoes.enviar(fazendaId)
        // o que já subiu há mais de 14 dias sai do aparelho (a base guarda)
        db.anotacaoCampoDao().apagarEnviadasAntigas(
            fazendaId, System.currentTimeMillis() - DIAS_GUARDAR_ANOTACOES_ENVIADAS * 24L * 60 * 60 * 1000
        )
        return resultado
    }

    /**
     * Guarda uma anotação de campo no celular (funciona sem internet). Anotação sobre um animal
     * ([EscopoAnotacao.ANIMAL]) exige o [animal]; a geral (cerca caída, pasto...) não tem animal.
     * Devolve null se salvou, ou a mensagem de erro. Ela só sobe para a base quando o peão toca em Enviar ([enviarAnotacoes]) ou na
     * próxima sincronização.
     */
    fun registrarAnotacao(
        escopo: EscopoAnotacao,
        animal: Animal?,
        tipo: TipoAnotacao?,
        urgente: Boolean,
        observacao: String,
        onResultado: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val erro = RegrasAnotacao.validar(escopo, animal != null, tipo, observacao)
            if (erro != null || tipo == null) {
                onResultado(erro ?: "Escolha o que você viu.")
                return@launch
            }
            val fazendaId = _sessao.value?.fazendaId
            if (fazendaId == null) {
                onResultado("Sessão expirada. Entre novamente.")
                return@launch
            }
            try {
                val agora = System.currentTimeMillis()
                val anotacao = AnotacaoCampo(
                    fazendaId = fazendaId,
                    animalId = animal?.id,
                    brinco = animal?.brinco,
                    tipo = tipo.codigo,
                    urgente = urgente,
                    observacao = observacao.trim(),
                    dataMillis = agora,
                    criadoEm = agora,
                    chave = UUID.randomUUID().toString()
                )
                db.anotacaoCampoDao().inserir(anotacao)
                // também vai para o histórico (linha do tempo da fazenda e do animal)
                registrarEventos(listOf(anotacao.comoEvento()))
                onResultado(null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onResultado("Não consegui salvar a anotação: ${e.message ?: "erro desconhecido"}")
            }
        }
    }

    /** O peão errou: tira do celular uma anotação que ainda não foi enviada. */
    fun excluirAnotacaoPendente(id: Long) {
        viewModelScope.launch {
            try {
                val dao = db.anotacaoCampoDao()
                val anotacao = dao.porId(id)
                // só tira do histórico se a anotação saiu mesmo (a já enviada não pode ser apagada)
                if (dao.excluirPendente(id) > 0 && anotacao != null) {
                    db.eventoDao().excluirPorRemotoId(anotacao.fazendaId, anotacao.chaveNoHistorico())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Anotação: não consegui excluir $id: $e")
            }
        }
    }

    /** Anotação recusada pela base: volta para a fila para tentar de novo (ex.: depois do site ser atualizado). */
    fun tentarAnotacaoDeNovo(id: Long) {
        viewModelScope.launch {
            try {
                db.anotacaoCampoDao().reabrirRecusada(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Anotação: não consegui reabrir $id: $e")
            }
        }
    }

    /** Botão "Enviar": sobe as anotações pendentes para a base e conta o que aconteceu. */
    fun enviarAnotacoes(onResultado: (ResultadoEnvioAnotacoes?) -> Unit) {
        val fazendaId = _sessao.value?.fazendaId
        if (fazendaId == null) {
            onResultado(null)
            return
        }
        viewModelScope.launch {
            try {
                onResultado(enviarAnotacoesPendentes(fazendaId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Anotações: envio falhou: $e")
                onResultado(null)
            }
        }
    }

    /** Devolve null se salvou, ou a mensagem de erro. */
    fun salvarEdicao(animal: Animal, onResultado: (String?) -> Unit) {
        viewModelScope.launch { onResultado(gravarEdicao(animal, sincronizarDepois = true)) }
    }

    /**
     * O que o [salvarEdicao] faz, em forma de suspend: devolve null se salvou, ou a mensagem de
     * erro. [sincronizarDepois] = false no "mover vários" (sincroniza uma vez só no fim).
     */
    private suspend fun gravarEdicao(animal: Animal, sincronizarDepois: Boolean): String? {
        val dao = db.animalDao()
        val remotoId = animal.remotoId

        // brinco e RFID não podem repetir (nem ficar sem RFID) — vale offline e online
        val rfidEditado = animal.rfid?.trim().orEmpty()
        if (rfidEditado.isEmpty()) {
            return "Informe o RFID do animal."
        }
        val outros = dao.listar(animal.fazendaId).filter { it.id != animal.id }
        outros.firstOrNull { it.brinco.trim().equals(animal.brinco.trim(), ignoreCase = true) }?.let {
            return "Já existe um animal com o brinco ${animal.brinco}."
        }
        outros.firstOrNull { it.rfid?.trim() == rfidEditado }?.let {
            return "O RFID $rfidEditado já é do brinco ${it.brinco}."
        }

        // animal só no aparelho (offline): mantém o comportamento de sempre
        if (remotoId == null) {
            try {
                val antes = dao.porId(animal.id)
                dao.atualizar(animal)
                registrarEventos(eventosDaEdicao(antes, animal))
                // corrigido: limpa o motivo antigo e tenta enviar de novo
                _errosAnimais.update { it - animal.id }
                if (sincronizarDepois && _online.value) sincronizar()
                return null
            } catch (e: SQLiteConstraintException) {
                return "Já existe um animal com o brinco ${animal.brinco}."
            }
        }

        val original = dao.porId(animal.id)
        try {
            val loteId = resolverLote(animal.lote)
            val pastoId = resolverPasto(animal.pasto)
            val paiId = animal.pai?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }
            val maeId = animal.matriz?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }

            // sem garantirSucesso um 409/422 passava como sucesso: o celular mudava, a base
            // não, e a próxima sincronização desfazia a edição sem avisar
            api.atualizarAnimal(
                remotoId,
                animal.paraAtualizarRequest(loteId, pastoId, paiId, maeId)
            ).garantirSucesso()

            // peso atual na base anda por pesagem (mesmo caminho do site)
            val pesoNovo = animal.pesoAtual
            if (pesoNovo != null && pesoNovo != original?.pesoAtual) {
                api.registrarPesagem(
                    remotoId,
                    CriarPesagemRequest(
                        data = System.currentTimeMillis().paraDataApi(),
                        peso = pesoNovo
                    )
                ).garantirSucesso()
            }

            dao.atualizar(animal)
            registrarEventos(eventosDaEdicao(original, animal))
            return null
        } catch (e: SQLiteConstraintException) {
            return "Já existe um animal com o brinco ${animal.brinco}."
        } catch (e: RecusaLocal) {
            return "A alteração não foi salva: ${e.message}"
        } catch (e: HttpException) {
            Log.w(TAG, "PATCH /animais recusou (HTTP ${e.code()}): ${e.mensagemDaApi()}")
            return (
                "A base recusou a alteração: " +
                        (e.mensagemDaApi() ?: "erro ${e.code()}. Confira os dados (brinco ou RFID repetido?).")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Animal já enviado: a base é a fonte de verdade e a sincronização sobrescreve o
            // celular com o que está lá. Salvar só aqui fazia a edição sumir sem aviso.
            return (
                "Sem conexão com a base: a alteração NÃO foi salva. " +
                        "Este animal já está na base; edite de novo quando houver internet."
            )
        }
    }

    /**
     * "Mover vários": leva todos os [animais] para o [destino] (lote e/ou pasto), um por um,
     * pelo mesmo caminho da edição do animal (base + histórico de transferência).
     * [aoAndar] recebe quantos já foram tentados, para a barra de progresso.
     * Se a internet cair no meio, para de tentar (cada tentativa esperaria o tempo limite) e
     * os que sobraram voltam como falha com o mesmo motivo: dá para tentar de novo depois.
     */
    fun moverVarios(
        animais: List<Animal>,
        destino: DestinoMover,
        aoAndar: (feitos: Int, total: Int) -> Unit,
        onResultado: (ResultadoMoverVarios) -> Unit
    ) {
        viewModelScope.launch {
            val dao = db.animalDao()
            val movidos = mutableListOf<Animal>()
            val jaEstavam = mutableListOf<Animal>()
            val falhas = mutableListOf<FalhaMover>()
            var semConexao: String? = null
            var algumSoNoAparelho = false
            animais.forEachIndexed { i, lido ->
                // cadastro atual (a sincronização pode ter mudado o animal desde a leitura)
                val atual = dao.porId(lido.id)
                when {
                    atual == null -> falhas += FalhaMover(lido, "O animal não está mais no aparelho.")
                    semConexao != null -> falhas += FalhaMover(atual, semConexao!!)
                    atual.jaEstaNoDestino(destino) -> jaEstavam += atual
                    else -> {
                        val novo = atual.comDestino(destino)
                        val erro = gravarEdicao(novo, sincronizarDepois = false)
                        when {
                            erro == null -> {
                                movidos += novo
                                if (novo.remotoId == null) algumSoNoAparelho = true
                            }
                            else -> {
                                falhas += FalhaMover(atual, erro)
                                if (erro.startsWith("Sem conexão")) {
                                    semConexao = "Sem conexão com a base: não foi movido. Tente de novo quando houver internet."
                                }
                            }
                        }
                    }
                }
                aoAndar(i + 1, animais.size)
            }
            if (algumSoNoAparelho && _online.value) sincronizar()
            onResultado(ResultadoMoverVarios(movidos, jaEstavam, falhas))
        }
    }

    /** Desfaz o último cadastro feito na tela de cadastro, localizando-o pelo brinco. */
    fun desfazerCadastroPorBrinco(brinco: String, onResultado: (String?) -> Unit) {
        viewModelScope.launch {
            val fazendaId = _sessao.value?.fazendaId
            if (fazendaId == null) {
                onResultado("Sessão expirada. Entre novamente.")
                return@launch
            }
            val animal = db.animalDao().listar(fazendaId)
                .firstOrNull { it.brinco.equals(brinco.trim(), ignoreCase = true) }
            if (animal == null) {
                onResultado("O animal não foi encontrado no aparelho.")
                return@launch
            }
            excluirAnimal(animal, onResultado)
        }
    }

    /**
     * Exclui do banco (DELETE /animais/{id}) e depois do aparelho. Animal só
     * local sai direto. [onResultado] recebe null quando deu certo.
     */
    fun excluirAnimal(animal: Animal, onResultado: (String?) -> Unit) {
        viewModelScope.launch {
            val remotoId = animal.remotoId
            if (remotoId != null) {
                try {
                    api.excluirAnimalRemoto(remotoId).garantirSucesso()
                } catch (e: HttpException) {
                    // 404 = já não existe na base: só falta tirar do celular
                    if (e.code() != 404) {
                        onResultado(e.mensagemDaApi() ?: "A base recusou a exclusão (erro ${e.code()}).")
                        return@launch
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    onResultado("Sem conexão com a base. O animal continua lá; tente de novo.")
                    return@launch
                }
            }
            db.animalDao().excluir(animal)
            // aplicações desse animal na fila não têm mais para onde ir: saem junto
            // (antes falhavam no envio e apareciam como "NÃO registrada" no histórico)
            db.aplicacaoPendenteDao().excluirDoAnimal(animal.id)
            db.pesagemPendenteDao().excluirDoAnimal(animal.id)
            _errosAnimais.update { it - animal.id }
            registrarEventos(
                listOfNotNull(
                    evento(
                        TipoEvento.SAIDA, animal.brinco, "Saída do rebanho",
                        "Animal excluído · " + listOf(animal.raca, animal.categoria)
                            .filter { it.isNotBlank() }.joinToString(" · ")
                    )
                )
            )
            onResultado(null)
        }
    }

    /**
     * Descarta do celular os animais que a base recusou (os que aparecem com erro na faixa).
     * Só mexe em animal que nunca subiu (sem id na base): nada é apagado na base. As aplicações
     * na fila desses animais saem junto, porque sem o animal na base não teriam para onde ir.
     * Devolve quantos animais foram removidos.
     */
    fun descartarNaoEnviados(onConcluido: (Int) -> Unit = {}) {
        val fazendaId = _sessao.value?.fazendaId ?: return
        viewModelScope.launch {
            val dao = db.animalDao()
            val comErro = _errosAnimais.value.keys
            val alvos = dao.listar(fazendaId).filter { it.id in comErro && it.remotoId == null }
            if (alvos.isNotEmpty()) {
                val ids = alvos.map { it.id }.toSet()
                val aplicacoes = db.aplicacaoPendenteDao()
                aplicacoes.listar(fazendaId).filter { it.animalId in ids }.forEach { aplicacoes.excluir(it.id) }
                alvos.forEach { dao.excluir(it) }
                _errosAnimais.update { it - ids }
                if (_errosAnimais.value.isEmpty()) _erroEnvio.value = null
            }
            onConcluido(alvos.size)
        }
    }

    // ------------------------------------------------------------- carência

    /**
     * Animais em carência agora: id na base -> data final (yyyy-MM-dd; "" = a base
     * disse que está em carência mas não informou até quando). Só em memória: a
     * carência é calculada na base e muda com o tempo, então vem a cada sincronização.
     */
    private val _carencias = MutableStateFlow<Map<String, String>>(emptyMap())
    val carencias: StateFlow<Map<String, String>> = _carencias.asStateFlow()

    /** Atualiza a carência de um animal (null/vencida/false = sai da lista). */
    private fun registrarCarencia(remotoId: String, emCarencia: Boolean?, ate: String?) {
        val hoje = System.currentTimeMillis().paraDataApi()
        val fim = ate?.take(10)?.takeIf { it.isNotBlank() }
        val ativa = when {
            emCarencia == false -> false
            fim != null -> fim >= hoje
            else -> emCarencia == true
        }
        _carencias.update { atual ->
            if (ativa) atual + (remotoId to (fim ?: "")) else atual - remotoId
        }
    }

    // ---------------------------------------------------------------- ficha

    private val _ficha = MutableStateFlow(FichaSanitaria())
    val ficha: StateFlow<FichaSanitaria> = _ficha.asStateFlow()
    private var jobFicha: Job? = null

    /**
     * Cache das fichas já abertas (id local -> quando buscou + o que veio). LinkedHashMap
     * com accessOrder = true + removeEldestEntry = um LRU: guarda as 50 fichas usadas por
     * último e joga fora a mais antiga. Reabrir uma ficha mostra na hora o que já se sabia.
     */
    private val cacheFichas = object : LinkedHashMap<Long, Pair<Long, FichaSanitaria>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Pair<Long, FichaSanitaria>>?) =
            size > 50
    }

    /**
     * Busca na base a carência, o fornecedor e o histórico sanitário. Cancela a
     * busca anterior: abrir a ficha de A e logo a de B não deixa A sobrescrever B.
     */
    /**
     * [forcar] = false (abrir a ficha): se a busca tem menos de 1 min, usa o cache e nem vai
     * à base. Mais velha: mostra o cache na hora e atualiza por trás. true = botão de
     * recarregar e depois de aplicar (os dados mudaram com certeza).
     */
    fun carregarFicha(animal: Animal, forcar: Boolean = false) {
        jobFicha?.cancel()
        val remotoId = animal.remotoId
        if (remotoId == null) {
            _ficha.value = FichaSanitaria(animalId = animal.id, semSincronia = true)
            return
        }
        val emCache = cacheFichas[animal.id]
        if (!forcar && emCache != null && System.currentTimeMillis() - emCache.first < FICHA_FRESCA_MS) {
            _ficha.value = emCache.second
            return
        }
        // mesma ficha recarregando (ou já vista antes): mantém o que já tem na tela enquanto busca
        val anterior = _ficha.value.takeIf { it.animalId == animal.id } ?: emCache?.second
        _ficha.value = (anterior ?: FichaSanitaria(animalId = animal.id))
            .copy(carregando = true, erro = null)

        jobFicha = viewModelScope.launch {
            // as duas chamadas são independentes: uma falhar não apaga a outra
            val detalhe = runCatching { api.detalheAnimal(remotoId).paraDetalheAnimal() }
            val aplicacoes = runCatching { api.listarAplicacoes(remotoId).paraAplicacoes() }
            detalhe.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            aplicacoes.exceptionOrNull()?.let {
                if (it is CancellationException) throw it
                Log.w(TAG, "GET aplicacoes falhou: $it")
            }
            // Se ambas as chamadas falharam, mantém o estado anterior para não perder
            // carência e histórico já conhecidos.
            val detalheFinal = if (detalhe.isSuccess) detalhe.getOrNull() else anterior?.detalhe
            val aplicacoesFinal = (if (aplicacoes.isSuccess) aplicacoes.getOrNull() else anterior?.aplicacoes) ?: emptyList()
            _ficha.value = FichaSanitaria(
                animalId = animal.id,
                detalhe = detalheFinal,
                aplicacoes = aplicacoesFinal,
                erro = if (aplicacoes.isFailure && aplicacoesFinal.isEmpty()) {
                    "Não foi possível carregar o histórico sanitário. Verifique a internet."
                } else null
            )
            // só guarda no cache o que veio da base (falha total não substitui o que se sabia)
            if (detalhe.isSuccess && aplicacoes.isSuccess) {
                cacheFichas[animal.id] = System.currentTimeMillis() to _ficha.value
            }
            // a lista de animais mostra o selo de carência com o mesmo cálculo da ficha
            if (detalhe.isSuccess || aplicacoes.isSuccess) {
                registrarCarencia(remotoId, emCarencia = null, ate = _ficha.value.carenciaAte)
            }
        }
    }

    /** Produtos aplicáveis do estoque (medicamento, vacina, vermífugo). */
    private var itensCache: Map<String, ItemSanitario> = emptyMap()

    private val gson = Gson()

    /** true = a lista de produtos veio do aparelho (sem internet): o saldo pode estar defasado. */
    private val _itensDesatualizados = MutableStateFlow(false)
    val itensDesatualizados: StateFlow<Boolean> = _itensDesatualizados.asStateFlow()

    private fun salvarItensCache(fazendaId: String, itens: List<ItemSanitario>) {
        prefsSync.edit().putString("itens_sanitarios_$fazendaId", gson.toJson(itens)).apply()
    }

    private fun lerItensCache(fazendaId: String): List<ItemSanitario> =
        runCatching {
            gson.fromJson<List<ItemSanitario>>(
                prefsSync.getString("itens_sanitarios_$fazendaId", null),
                object : TypeToken<List<ItemSanitario>>() {}.type
            )
        }.getOrNull().orEmpty()

    /** Aplicou sem internet: abate do saldo guardado, para o próximo lote já contar com isso. */
    private fun descontarSaldoCache(fazendaId: String, itemId: String, dose: Double) {
        val atual = lerItensCache(fazendaId)
        if (atual.isEmpty()) return
        val novo = atual.map {
            val saldo = it.saldoAplicacao
            if (it.id == itemId && saldo != null) it.copy(saldoAplicacao = saldo - dose) else it // pode ficar negativo
        }
        salvarItensCache(fazendaId, novo)
        itensCache = novo.associateBy { it.id }
    }

    /** Quando a lista de produtos veio da base (0 = nunca, ou invalidada por uma aplicação). */
    private var itensBuscadosEm = 0L

    fun carregarItensSanitarios(onResultado: (Result<List<ItemSanitario>>) -> Unit) {
        val fazendaId = _sessao.value?.fazendaId
        // buscou há menos de 5 min (e nada foi aplicado desde então): devolve da memória,
        // sem esperar a rede. Manejo, aplicação e protocolo abrem com os produtos na hora.
        if (itensCache.isNotEmpty() && !_itensDesatualizados.value &&
            System.currentTimeMillis() - itensBuscadosEm < ITENS_FRESCOS_MS
        ) {
            onResultado(Result.success(itensCache.values.sortedBy { it.nome.lowercase() }))
            return
        }
        viewModelScope.launch {
            val r = try {
                val lista = api.listarItensEstoque().paraItensSanitarios()
                itensBuscadosEm = System.currentTimeMillis()
                itensCache = lista.associateBy { it.id }
                if (fazendaId != null) salvarItensCache(fazendaId, lista)
                _itensDesatualizados.value = false
                Result.success(lista)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // sem internet: usa o estoque da última vez que carregou (permite aplicar offline)
                val guardado = fazendaId?.let { lerItensCache(it) }.orEmpty()
                if (guardado.isNotEmpty()) {
                    itensCache = guardado.associateBy { it.id }
                    _itensDesatualizados.value = true
                    Result.success(guardado)
                } else {
                    Result.failure(e)
                }
            }
            onResultado(r)
        }
    }

    /**
     * Registra a aplicação na base (precisa de internet: a baixa no estoque e a
     * carência são calculadas lá). [onResultado] recebe null quando deu certo.
     */
    fun aplicarMedicamento(
        animal: Animal,
        itemId: String,
        dose: Double,
        data: Long,
        observacao: String?,
        onResultado: (String?) -> Unit
    ) {
        val remotoId = animal.remotoId
        if (remotoId == null) {
            onResultado("Este animal ainda não subiu para a base. Sincronize com internet antes.")
            return
        }
        viewModelScope.launch {
            try {
                api.criarAplicacao(
                    remotoId,
                    CriarAplicacaoRequest(itemId, dose, data.paraDataApi(), observacao)
                ).garantirSucesso()
                val produto = itensCache[itemId]
                val (quando, comHora) = quandoDaAplicacao(data)
                registrarEventos(
                    listOfNotNull(
                        evento(
                            TipoEvento.APLICACAO, animal.brinco,
                            "Aplicação de ${produto?.nome ?: "medicamento"}",
                            listOfNotNull(
                                "${dose.pesoTexto()} ${produto?.unidadeAplicacao.orEmpty()}".trim(),
                                observacao?.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            quando, comHora
                        )
                    )
                )
                onResultado(null)
                itensBuscadosEm = 0L // o saldo do produto mudou
                carregarFicha(animal, forcar = true) // histórico e carência novos
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                onResultado(e.mensagemDaApi() ?: "A base recusou a aplicação (erro ${e.code()}).")
            } catch (_: Exception) {
                onResultado("Sem conexão com a base. Confira no histórico do animal se a aplicação entrou antes de tentar de novo.")
            }
        }
    }

    // ----------------------------------------------- aplicação em lote (curral)

    private val _lote = MutableStateFlow(EstadoLoteAplicacao())
    val lote: StateFlow<EstadoLoteAplicacao> = _lote.asStateFlow()
    private var jobLote: Job? = null

    /** O que está sendo aplicado e quem ainda falta: base do "tentar de novo". */
    private var dadosLote: DadosAplicacao? = null
    private var animaisDoLote: List<Animal> = emptyList()

    /**
     * Aplica o mesmo produto em vários animais. A base só tem a rota por animal,
     * então envia um por vez (cada um dá baixa no estoque e calcula a carência lá).
     * Quem falhar fica em [EstadoLoteAplicacao.falhas]; quem deu certo não é reenviado.
     */
    fun aplicarEmLote(dados: DadosAplicacao, animais: List<Animal>) {
        if (_lote.value.aplicando || animais.isEmpty()) return
        dadosLote = dados
        animaisDoLote = animais
        executarLote(dados, animais)
    }

    /** Reenvia só os animais que falharam na última rodada. */
    fun tentarNovamenteLote() {
        val dados = dadosLote ?: return
        if (_lote.value.aplicando) return
        val ids = _lote.value.falhas.map { it.animalId }.toSet()
        val pendentes = animaisDoLote.filter { it.id in ids }
        if (pendentes.isEmpty()) return
        animaisDoLote = pendentes
        executarLote(dados, pendentes)
    }

    /** Zera o estado (ao concluir ou fechar o resultado). */
    fun fecharLote() {
        if (_lote.value.aplicando) return
        dadosLote = null
        animaisDoLote = emptyList()
        _lote.value = EstadoLoteAplicacao()
    }

    private fun executarLote(dados: DadosAplicacao, animais: List<Animal>) {
        val agora = System.currentTimeMillis()
        val data = agora.paraDataApi()
        // a base não tem campo de via/lote do produto: vão na observação
        val observacao = listOfNotNull(
            "Via: ${dados.via}",
            dados.loteProduto?.let { "Lote do produto: $it" }
        ).joinToString(" · ")

        _lote.value = EstadoLoteAplicacao(aplicando = true, total = animais.size)
        jobLote?.cancel()
        jobLote = viewModelScope.launch {
            val falhas = mutableListOf<FalhaAplicacao>()
            var feitos = 0
            var salvos = 0
            // sem internet (ou rede que caiu no meio): o resto vai para a fila do aparelho
            var semRede = !_online.value
            for (animal in animais) {
                val remotoId = animal.remotoId
                // um código por aplicação: vai junto no envio e na fila, para não duplicar
                val chave = novaChaveAplicacao()
                if (remotoId == null || semRede) {
                    // offline, ou animal que ainda só existe no aparelho: guarda e sobe depois
                    if (guardarAplicacao(animal, dados, observacao, agora, chave, talvezEnviada = false)) salvos++
                    else falhas += FalhaAplicacao(animal.id, animal.brinco, "Não foi possível salvar no aparelho.")
                } else {
                    try {
                        api.criarAplicacao(
                            remotoId,
                            CriarAplicacaoRequest(
                                dados.item.id, dados.dosePorAnimal, data,
                                observacaoComChave(observacao, chave)
                            ),
                            chave
                        ).garantirSucesso()
                        feitos++
                        registrarEventos(
                            listOfNotNull(
                                evento(
                                    TipoEvento.APLICACAO, animal.brinco,
                                    "Aplicação de ${dados.item.nome}",
                                    listOfNotNull(
                                        "${dados.dosePorAnimal.pesoTexto()} ${dados.item.unidadeAplicacao}".trim(),
                                        dados.via,
                                        dados.loteProduto?.let { "Lote do produto $it" }
                                    ).joinToString(" · ")
                                )
                            )
                        )
                        val dias = dados.item.carenciaDias ?: 0
                        if (dias > 0) {
                            val fim = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dias) }
                            registrarCarencia(remotoId, emCarencia = null, ate = fim.timeInMillis.paraDataApi())
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: HttpException) {
                        falhas += FalhaAplicacao(
                            animal.id, animal.brinco,
                            e.mensagemDaApi() ?: "A base recusou (erro ${e.code()})."
                        )
                    } catch (_: Exception) {
                        // a rede caiu: este e os próximos ficam na fila do aparelho.
                        // Este pode ter chegado na base sem a resposta voltar: fica marcado
                        // para conferir antes de reenviar.
                        semRede = true
                        if (guardarAplicacao(animal, dados, observacao, agora, chave, talvezEnviada = true)) salvos++
                        else falhas += FalhaAplicacao(animal.id, animal.brinco, "Sem conexão com a base.")
                    }
                }
                _lote.value = _lote.value.copy(feitos = feitos, salvos = salvos, falhas = falhas.toList())
            }
            itensBuscadosEm = 0L // saldo dos produtos mudou na base
            _lote.value = EstadoLoteAplicacao(
                aplicando = false,
                concluido = true,
                total = animais.size,
                feitos = feitos,
                falhas = falhas.toList(),
                salvos = salvos
            )
        }
    }

    /**
     * Guarda a aplicação na fila do aparelho (sem internet). Já entra no histórico e na
     * carência como se tivesse subido; o estoque só baixa na base quando ela for enviada.
     * Devolve false se não deu para gravar.
     */
    private suspend fun guardarAplicacao(
        animal: Animal,
        dados: DadosAplicacao,
        observacao: String,
        quando: Long,
        chave: String,
        talvezEnviada: Boolean
    ): Boolean {
        val fazendaId = _sessao.value?.fazendaId ?: return false
        return try {
            db.aplicacaoPendenteDao().inserir(
                AplicacaoPendente(
                    fazendaId = fazendaId,
                    animalId = animal.id,
                    brinco = animal.brinco,
                    itemId = dados.item.id,
                    itemNome = dados.item.nome,
                    dose = dados.dosePorAnimal,
                    dataMillis = quando,
                    observacao = observacao,
                    chave = chave,
                    talvezEnviada = talvezEnviada
                )
            )
            registrarEventos(
                listOfNotNull(
                    evento(
                        TipoEvento.APLICACAO, animal.brinco,
                        "Aplicação de ${dados.item.nome}",
                        listOfNotNull(
                            "${dados.dosePorAnimal.pesoTexto()} ${dados.item.unidadeAplicacao}".trim(),
                            dados.via,
                            dados.loteProduto?.let { "Lote do produto $it" },
                            "aguardando envio"
                        ).joinToString(" · ")
                    )
                )
            )
            val dias = dados.item.carenciaDias ?: 0
            val remotoId = animal.remotoId
            if (dias > 0 && remotoId != null) {
                val fim = Calendar.getInstance().apply { timeInMillis = quando; add(Calendar.DAY_OF_YEAR, dias) }
                registrarCarencia(remotoId, emCarencia = null, ate = fim.timeInMillis.paraDataApi())
            }
            descontarSaldoCache(fazendaId, dados.item.id, dados.dosePorAnimal)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Não consegui guardar a aplicação de ${animal.brinco}: $e")
            false
        }
    }

    /**
     * Sobe as aplicações feitas offline, da mais antiga para a mais nova, com a data
     * original. Rede ou base fora do ar: para e tenta na próxima sincronização.
     * A base recusar (animal excluído, produto sem saldo...) é definitivo: sai da fila e
     * o motivo aparece no histórico.
     */
    private suspend fun enviarAplicacoesPendentes(fazendaId: String) = filaAplicacoes.enviar(fazendaId)

    /**
     * Fila de aplicações (envio, conferência, recusa). A lógica está em [FilaAplicacoes]; aqui só
     * ligamos ela à base, ao Room e ao histórico. Lazy: [api] é criado depois deste ponto.
     */
    private val filaAplicacoes by lazy {
        FilaAplicacoes(
            dao = db.aplicacaoPendenteDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = { remotoId, p ->
                api.criarAplicacao(
                    remotoId,
                    CriarAplicacaoRequest(
                        p.itemId, p.dose, p.dataMillis.paraDataApi(),
                        if (p.chave.isBlank()) p.observacao.ifBlank { null }
                        else observacaoComChave(p.observacao, p.chave)
                    ),
                    p.chave.ifBlank { null }
                ).garantirSucesso()
            },
            conferidor = { remotoId, chave ->
                api.listarAplicacoes(remotoId).paraAplicacoes()
                    .any { it.observacao?.contains(marcaDaChave(chave)) == true }
            },
            aoRecusar = { p, motivo -> registrarRecusaAplicacao(p, motivo) }
        )
    }

    private fun novaChaveAplicacao(): String = UUID.randomUUID().toString().take(8)

    private fun marcaDaChave(chave: String) = "ref:$chave"

    /** Acrescenta a marca à observação (a base guarda e devolve esse campo). */
    private fun observacaoComChave(observacao: String?, chave: String): String =
        listOfNotNull(observacao?.takeIf { it.isNotBlank() }, marcaDaChave(chave))
            .joinToString(" · ")

    private suspend fun registrarRecusaAplicacao(p: AplicacaoPendente, motivo: String) {
        registrarEventos(
            listOfNotNull(
                evento(
                    TipoEvento.APLICACAO, p.brinco,
                    "Aplicação NÃO registrada: ${p.itemNome}",
                    "A base recusou o envio ($motivo)."
                )
            )
        )
    }

    // ------------------------------------------------------- rotinas internas

    /**
     * Puxa o rebanho da fazenda no banco e guarda no aparelho (a base é a fonte
     * de verdade), descarta os animais de teste da 1ª sincronização e sobe o que
     * tiver sido cadastrado offline. Sem rede? Mantém o cache do aparelho.
     */
    /**
     * Para as telas que sincronizam ao abrir (Animais, Manejo): pula se a última
     * sincronização foi há menos de 2 minutos e não há nada esperando envio. Abrir e
     * fechar a lista várias vezes seguidas não refaz todo o download do rebanho.
     */
    fun sincronizarSeDesatualizado() {
        val ultima = _ultimaSincronizacao.value ?: 0L
        val recente = System.currentTimeMillis() - ultima < 2 * 60_000L
        if (recente && pendentes.value == 0) return
        sincronizar()
    }

    fun sincronizar() {
        val fazendaId = _sessao.value?.fazendaId ?: return
        if (!sincronizando.compareAndSet(false, true)) return
        jobSync = viewModelScope.launch {
            _enviando.value = true
            _erroEnvio.value = null
            try {
                val dao = db.animalDao()

                // 1) rebanho da fazenda lá na base (só os ativos)
                val remotos = buscarTodosAnimais()

                // lotes e pastos da base, para resolver nome -> id nos cadastros
                cacheLotes = runCatching { api.listarLotes() }.getOrNull()
                cachePastos = runCatching { api.listarPastos() }.getOrNull()
                sincronizarFornecedores(fazendaId)
                atualizarListasCadastro(forcar = true)

                // 2) grava no aparelho (mesclando com o que já existe)
                // Desempenho: antes cada animal era gravado sozinho, e cada gravação fazia a
                // lista da tela ser relida e redesenhada (500 animais = 500 redesenhos, travando
                // a troca de tela). Agora: mapas para achar o par em O(1), só grava o que mudou
                // e tudo numa transação (a tela é avisada uma vez só, no fim).
                val locais = dao.listar(fazendaId)
                val porRemoto = locais.filter { it.remotoId != null }.associateBy { it.remotoId }
                val porBrinco = locais.associateBy { it.brinco.trim().lowercase() }
                // pesagem offline ainda não enviada: a base não sabe desse peso, então puxar o rebanho
                // não pode devolver o peso antigo (a mais recente da fila vence)
                val pesoNaFila = db.pesagemPendenteDao().listar(fazendaId).associate { it.animalId to it.peso }
                db.withTransaction {
                    val novos = mutableListOf<Animal>()
                    for (dto in remotos) {
                        val base = dto.id?.let { porRemoto[it] }
                            ?: dto.brinco?.trim()?.lowercase()?.let { porBrinco[it] }
                        // Cadastro offline (sem remotoId) com o mesmo brinco de OUTRO animal que subiu
                        // pelo site: não sobrescreve. Os dados do celular ficam intactos e o conflito
                        // é avisado no passo 4 (antes, os dados do site apagavam os do celular).
                        if (base != null && base.remotoId == null && !mesmoCadastro(base, dto)) continue
                        val local = dto.paraAnimalLocal(fazendaId, base).let { l ->
                            val naFila = base?.let { pesoNaFila[it.id] }
                            if (naFila != null) l.copy(pesoAtual = naFila) else l
                        }
                        if (base == null) novos += local
                        else if (local != base) dao.atualizar(local)
                    }
                    if (novos.isNotEmpty()) dao.inserirIgnorandoDuplicados(novos)
                }

                // 3) o que sumiu da base (vendido/excluído lá) sai do aparelho
                val idsRemotos = remotos.mapNotNull { it.id }.toSet()
                _carencias.update { it.filterKeys { id -> id in idsRemotos } }
                for (dto in remotos) {
                    val id = dto.id ?: continue
                    // só mexe quando a base informou (lista sem esses campos não apaga o que já se sabe)
                    if (dto.emCarencia != null || dto.carenciaAte != null) {
                        registrarCarencia(id, dto.emCarencia, dto.carenciaAte)
                    }
                }
                val saidas = mutableListOf<Evento>()
                // Proteção: lista vazia ou cortada (página vazia, limite de páginas) NÃO prova que o
                // rebanho saiu da base. Nesses casos não apaga nada; e nunca apaga animal que ainda
                // tem aplicação ou pesagem esperando envio.
                val listaSuspeita = listagemAnimaisTruncada ||
                        (remotos.isEmpty() && locais.any { it.remotoId != null })
                val comPendencia: Set<Long> =
                    db.aplicacaoPendenteDao().listar(fazendaId).map { it.animalId }.toSet() +
                            db.pesagemPendenteDao().listar(fazendaId).map { it.animalId }.toSet()
                val sairam = if (listaSuspeita) emptyList() else locais.filter {
                    it.remotoId != null && it.remotoId !in idsRemotos && it.id !in comPendencia
                }
                if (sairam.isNotEmpty()) {
                    db.withTransaction { sairam.forEach { dao.excluir(it) } }
                    sairam.forEach { l ->
                        evento(
                            TipoEvento.SAIDA, l.brinco, "Saída do rebanho",
                            "Vendido, morto ou excluído na base"
                        )?.let { saidas += it }
                    }
                }
                registrarEventos(saidas)

                // 4) cadastros feitos offline: sobem agora
                var erroEnvio: String? = null
                val errosPorAnimal = mutableMapOf<Long, String>()
                for (pendente in dao.listar(fazendaId).filter { it.remotoId == null }) {
                    try {
                        val criado = criarNoBanco(pendente)
                        if (criado?.id != null) {
                            // relê do banco: o usuário pode ter editado o animal durante o envio
                            val atual = dao.porId(pendente.id) ?: pendente
                            dao.atualizar(atual.copy(remotoId = criado.id))
                            if (pendente.protocoloEntrada.isNotBlank()) {
                                registrarEventos(eventosDeProtocolo(listOf(pendente)))
                            }
                        } else {
                            val motivo = "a base criou o animal mas não devolveu o cadastro."
                            errosPorAnimal[pendente.id] = motivo
                            erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: RecusaLocal) {
                        val motivo = e.message ?: "protocolo de entrada inválido."
                        errosPorAnimal[pendente.id] = motivo
                        erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                    } catch (e: HttpException) {
                        val msgBase = e.mensagemDaApi()
                        if (pendente.protocoloEntrada.isNotBlank() && msgBase?.ehRecusaDeEstoque() == true) {
                            val motivo = motivoSemEstoque(pendente.protocoloEntrada, msgBase)
                            errosPorAnimal[pendente.id] = motivo
                            erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                            continue
                        }
                        // 409 = o brinco já existe na base: só vincula o id em vez de ficar preso na fila
                        val existente = if (e.code() == 409) {
                            runCatching { api.buscarPorCodigo(pendente.brinco).firstOrNull() }.getOrNull()
                        } else null
                        // 409 sem animal com esse brinco: o conflito pode ser o RFID
                        val donoRfid = if (e.code() == 409 && existente == null) {
                            pendente.rfid?.trim()?.takeIf { it.isNotEmpty() }?.let { r ->
                                runCatching { api.buscarPorCodigo(r).firstOrNull() }.getOrNull()
                            }
                        } else null
                        if (existente?.id != null && mesmoCadastro(pendente, existente)) {
                            // reenvio de algo que já tinha subido: só vincula
                            dao.atualizar(pendente.copy(remotoId = existente.id))
                        } else if (existente?.id != null) {
                            val motivo = "já existe outro animal com esse brinco na base (cadastrado no site). " +
                                    "Os dados do celular foram mantidos: edite o brinco para enviar."
                            errosPorAnimal[pendente.id] = motivo
                            erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                        } else if (donoRfid != null) {
                            val motivo = "o RFID ${pendente.rfid} já é do brinco ${donoRfid.brinco} na base. " +
                                    "Os dados do celular foram mantidos: corrija o RFID para enviar."
                            errosPorAnimal[pendente.id] = motivo
                            erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                        } else {
                            Log.w(TAG, "Envio de ${pendente.brinco} recusado (HTTP ${e.code()}): ${e.mensagemDaApi()}")
                            val motivo = if (e.code() == 409) {
                                "já existe na base (talvez vendido ou inativo) e não deu para vincular."
                            } else {
                                e.mensagemDaApi() ?: "a base recusou o cadastro (erro ${e.code()})."
                            }
                            errosPorAnimal[pendente.id] = motivo
                            erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                        }
                    } catch (_: IOException) {
                        // Sem rede (ou servidor sem resposta): os próximos também falhariam, cada um
                        // esperando até o timeout. Para o laço e tenta de novo na próxima sincronização.
                        break
                    } catch (_: Exception) {
                        // erro só deste animal: continua local e segue para o próximo
                    }
                }
                _erroEnvio.value = erroEnvio
                _errosAnimais.value = errosPorAnimal
                enviarAplicacoesPendentes(fazendaId)
                enviarPesagensPendentes(fazendaId)
                runCatching { enviarAnotacoesPendentes(fazendaId) }
                    .onFailure { if (it is CancellationException) throw it }
                sincronizarHistorico(remotos)
                val pesagensAguardando =
                    db.pesagemPendenteDao().contar(fazendaId).first()

                if (pesagensAguardando > 0) {
                    _erroEnvio.value =
                        "Não consegui enviar $pesagensAguardando ${if (pesagensAguardando == 1) "pesagem" else "pesagens"}. Os registros continuam salvos no aparelho; vou tentar novamente mais tarde."
                } else {
                    // Só marca como concluída quando a fila de pesagens também foi enviada.
                    val agora = System.currentTimeMillis()
                    prefsSync.edit().putLong("ultima_sincronizacao", agora).apply()
                    _ultimaSincronizacao.value = agora
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A fila continua salva no aparelho; não escondemos a falha do usuário.
                Log.w(TAG, "Falha ao sincronizar a fazenda $fazendaId", e)
                _erroEnvio.value = "Não consegui sincronizar. Os dados pendentes continuam salvos no aparelho; vou tentar novamente mais tarde."
            } finally {
                sincronizando.set(false)
                _enviando.value = false
            }
        }
    }

    /**
     * true se o animal do aparelho e o da base são o mesmo cadastro (caso de um envio que
     * subiu mas a resposta se perdeu). Brinco igual com dados diferentes é outro animal.
     */
    private fun mesmoCadastro(local: Animal, dto: AnimalDto): Boolean {
        fun n(t: String?) = t?.trim()?.lowercase().orEmpty()
        return sexoLocalDe(dto.sexo).let { it == null || it == local.sexo } &&
                n(dto.raca) == n(local.raca) &&
                n(dto.rfid) == n(local.rfid) &&
                n(dto.sisbov) == n(local.sisbov) &&
                n(dto.nome) == n(local.nome)
    }

    /** true se a última busca do rebanho parou pelo limite de páginas (lista incompleta). */
    @Volatile
    private var listagemAnimaisTruncada = false

    private suspend fun buscarTodosAnimais(status: String = "ativo"): List<AnimalDto> {
        val todos = mutableListOf<AnimalDto>()
        listagemAnimaisTruncada = false
        var pagina = 1
        var totalConhecido: Int? = null
        while (true) {
            val resposta = api.listarAnimais(status = status, page = pagina, pageSize = 200)
            val itens = resposta.items
            todos += itens
            // Se a base informou o total, usamos para parar quando alcançarmos.
            // Se não informou, paramos quando uma página vier vazia.
            totalConhecido = resposta.total ?: totalConhecido
            if (itens.isEmpty()) break
            if (totalConhecido != null && todos.size >= totalConhecido) break
            // trava de segurança: se a API ignorar `page` e não mandar `total`,
            // a mesma página viria para sempre (loop infinito e memória crescendo)
            if (pagina >= MAX_PAGINAS_ANIMAIS) {
                Log.w(TAG, "Paginação de animais parou em $pagina páginas (${todos.size} itens)")
                listagemAnimaisTruncada = true
                break
            }
            pagina++
        }
        // páginas repetidas não duplicam o rebanho (sem id: compara o registro inteiro)
        return todos.distinctBy { it.id ?: it }
    }

    /** Nome do lote -> id na base. Se não existir, cria (mesmo caminho do site). */
    private suspend fun resolverLote(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val lotes = cacheLotes ?: api.listarLotes().also { cacheLotes = it }
        lotes.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        try {
            api.criarLote(LoteCriarRequest(alvo)).garantirSucesso()
        } catch (e: HttpException) {
            // 409 = alguém criou o mesmo lote agora há pouco (site/outro celular): segue e busca o id
            if (e.code() != 409) throw e
        }
        cacheLotes = api.listarLotes()
        // antes: não achou -> null, e o animal subia SEM lote, sem ninguém saber
        return cacheLotes?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
            ?: throw RecusaLocal("o lote \"$alvo\" não pôde ser criado na base. Confira o nome do lote e tente de novo.")
    }

    /**
     * Nome do protocolo -> id na base. Diferente de lote e pasto, NÃO cria: protocolo
     * precisa dos produtos e doses. Não achou nem depois de buscar de novo -> [RecusaLocal].
     */
    private suspend fun resolverProtocolo(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        fun achar(lista: List<ProtocoloRemoto>?) =
            lista?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
        achar(cacheProtocolos)?.let { return it }
        val lista = api.listarProtocolos().paraProtocolos().also { cacheProtocolos = it }
        return achar(lista) ?: throw RecusaLocal(
            "o protocolo \"$alvo\" não existe mais na base (desativado ou excluído). " +
                    "Escolha outro ou envie sem protocolo."
        )
    }

    /** Histórico local de "protocolo aplicado"; some quando as aplicações reais chegam da base. */
    private fun eventosDeProtocolo(animais: List<Animal>): List<Evento> = animais.mapNotNull { a ->
        evento(
            TipoEvento.APLICACAO, a.brinco,
            "Protocolo de entrada: ${a.protocoloEntrada}",
            "Produtos aplicados e baixados do estoque pela base"
        )
    }

    /**
     * A base recusou o animal por falta de estoque do protocolo: tira o protocolo e envia
     * de novo. Só para animal que ainda não subiu (sem id na base).
     */
    fun enviarSemProtocolo(animalId: Long, onResultado: (String?) -> Unit = {}) {
        viewModelScope.launch {
            val dao = db.animalDao()
            val animal = dao.porId(animalId)
            if (animal == null) {
                onResultado("Animal não encontrado.")
                return@launch
            }
            if (animal.remotoId == null) {
                dao.atualizar(animal.copy(protocoloEntrada = ""))
                _errosAnimais.update { it - animalId }
                if (_errosAnimais.value.isEmpty()) _erroEnvio.value = null
            }
            onResultado(null)
            sincronizar()
        }
    }

    /** Nome do pasto -> id na base. Se não existir, cria (mesmo caminho do site). */
    private suspend fun resolverPasto(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val pastos = cachePastos ?: api.listarPastos().also { cachePastos = it }
        pastos.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        try {
            api.criarPasto(PastoCriarRequest(alvo)).garantirSucesso()
        } catch (e: HttpException) {
            if (e.code() != 409) throw e
        }
        cachePastos = api.listarPastos()
        return cachePastos?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
            ?: throw RecusaLocal("o pasto \"$alvo\" não pôde ser criado na base. Confira o nome do pasto e tente de novo.")
    }

    /** Nome do fornecedor -> id na base. Se não existir, cria (mesmo caminho do site). */
    private suspend fun resolverParceiro(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val lista = cacheParceiros ?: api.listarParceiros().paraParceiros().also { cacheParceiros = it }
        lista.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        api.criarParceiro(ParceiroCriarRequest(alvo)).garantirSucesso()
        cacheParceiros = api.listarParceiros().paraParceiros()
        return cacheParceiros?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
    }

    /** Traz os fornecedores do site e sobe os que só existem no aparelho. */
    private suspend fun sincronizarFornecedores(fazendaId: String) {
        try {
            val remotos = api.listarParceiros().paraParceiros().also { cacheParceiros = it }
            val dao = db.fornecedorDao()
            for (r in remotos) {
                if (dao.buscarPorNome(fazendaId, r.nome) == null) {
                    dao.inserir(Fornecedor(fazendaId = fazendaId, nome = r.nome))
                }
            }
            for (local in dao.listar(fazendaId)) {
                if (remotos.none { it.nome.equals(local.nome, ignoreCase = true) }) {
                    resolverParceiro(local.nome)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fornecedores: não consegui sincronizar: $e")
        }
    }

    /** Brinco/RFID/SISBOV -> id na base (para apontar pai e mãe). Null se não achar. */
    private suspend fun idPorCodigo(codigo: String): String? =
        api.buscarPorCodigo(codigo.trim()).firstOrNull()?.id

    /**
     * POST /animais + confirmação buscando pelo brinco (a resposta do POST pode
     * vir em formato inesperado; a busca devolve o animal com o id).
     */
    private suspend fun criarNoBanco(animal: Animal): AnimalDto? {
        // primeiro o protocolo: se ele não existe mais, nada é criado na base (nem lote/pasto)
        val protocoloId = resolverProtocolo(animal.protocoloEntrada)
        val loteId = resolverLote(animal.lote)
        val pastoId = resolverPasto(animal.pasto)
        val paiId = animal.pai?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }
        val maeId = animal.matriz?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }
        // O animal não tem coluna de fornecedor na base (fica no registro de compra);
        // por isso o vínculo animal-fornecedor ainda não é enviado.
        // sem garantirSucesso um 409/422 passava como sucesso: o duplicado era vinculado
        // em silêncio e o erro de validação nunca chegava ao usuário
        api.criarAnimal(animal.paraCriarRequest(loteId, pastoId, paiId, maeId, protocoloId)).garantirSucesso()
        return api.buscarPorCodigo(animal.brinco).firstOrNull()
    }

    // ------------------------------------------------------------ cache das telas
    // Antes cada tela calculava isto com remember() ao abrir. Só que o remember morre quando
    // a tela sai (AnimatedContent descarta a tela antiga), então TODA abertura recalculava,
    // na thread da interface. Aqui o cálculo roda em Dispatchers.Default (fora da interface),
    // só quando os dados mudam, e fica guardado num StateFlow: a tela abre com o valor pronto.
    // Ficam no fim da classe porque dependem de animais, eventos, carencias... já criados.

    /** flowOn = onde o cálculo roda; stateIn(Eagerly) = calcula já e guarda o último valor. */
    private fun <T> Flow<T>.emCache(inicial: T): StateFlow<T> =
        flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, inicial)

    /** Números do rebanho da tela inicial. */
    val resumoRebanho: StateFlow<ResumoRebanho> =
        combine(animais, carencias, eventos) { a, c, e -> calcularResumo(a, c, e) }
            .emCache(ResumoRebanho())

    /** Card "Hoje" da tela inicial. */
    val resumoDia: StateFlow<ResumoDia> =
        combine(eventos, pendentes, errosAnimais) { e, p, erros -> calcularResumoDia(e, p, erros.size) }
            .emCache(ResumoDia())

    /** Última pesagem de cada animal (brinco em minúsculas -> millis), para o filtro da lista. */
    val ultimaPesagem: StateFlow<Map<String, Long>> = eventos
        .map { lista ->
            lista.asSequence()
                .filter { it.tipo == TipoEvento.PESAGEM }
                .groupBy { it.brinco.trim().lowercase() }
                .mapValues { (_, l) -> l.maxOf { it.dataHora } }
        }
        .emCache(emptyMap())

    /** Brincos, RFIDs, fêmeas e machos: o que o cadastro confere a cada animal digitado. */
    val indiceRebanho: StateFlow<IndiceRebanho> = animais.map { IndiceRebanho.de(it) }.emCache(IndiceRebanho())

    /** Lotes e pastos da base + os que estão nos animais, sem repetir, em ordem. */
    val nomesLotes: StateFlow<List<String>> =
        combine(listasCadastro, animais) { l, a -> nomesUnicos(l.lotes + a.map { it.lote }) }.emCache(emptyList())
    val nomesPastos: StateFlow<List<String>> =
        combine(listasCadastro, animais) { l, a -> nomesUnicos(l.pastos + a.map { it.pasto }) }.emCache(emptyList())

    /** Histórico já agrupado por mês (formatar data de milhares de eventos era o que travava). */
    val historicoPorMes: StateFlow<List<MesHistorico>> = eventos.map { agruparPorMes(it) }.emCache(emptyList())

    private fun nomesUnicos(lista: List<String>): List<String> =
        lista.map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

    override fun onCleared() {
        runCatching { conectividade?.unregisterNetworkCallback(redeCallback) }
        // Cancela jobs pendentes de ficha e lote para evitar vazamento de memória
        jobFicha?.cancel()
        jobLote?.cancel()
        // viewModelScope já é cancelado, mas o socket precisa ser fechado à mão
        bastao.desconectar(esquecer = false)
        balanca.desconectar(esquecer = false)
        ServicoCampo.parar(getApplication<Application>())
    }

    companion object {
        private const val TAG = "GestBovViewModel"
        private const val LIMITE_ANOTACOES_NA_TELA = 40
        private const val LIMITE_ANOTACOES_POR_ANIMAL = 30
        private const val DIAS_GUARDAR_ANOTACOES_ENVIADAS = 14

        /** Só os testes trocam, para não mexer nas preferências reais do aparelho. */
        @androidx.annotation.VisibleForTesting
        @Volatile
        var arquivoSync: String = "gestbov_sync"

        private const val FICHA_FRESCA_MS = 60_000L
        private const val ITENS_FRESCOS_MS = 5 * 60_000L
        private const val LISTAS_FRESCAS_MS = 2 * 60_000L

        /** 500 páginas x 200 = 100 mil animais: bem acima de qualquer fazenda. */
        private const val MAX_PAGINAS_ANIMAIS = 500

        /** Conferir uma pesagem na linha do tempo do dia: 50 páginas x 200 = 10 mil registros. */
        private const val MAX_PAGINAS_CONFERENCIA = 50
    }
}