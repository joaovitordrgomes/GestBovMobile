package br.com.alura.gestbov.ui

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.alura.gestbov.api.AnimalDto
import br.com.alura.gestbov.api.ApiClient
import br.com.alura.gestbov.api.CriarPesagemRequest
import br.com.alura.gestbov.api.LoteCriarRequest
import br.com.alura.gestbov.api.LoteDto
import br.com.alura.gestbov.api.LoginRequest
import br.com.alura.gestbov.api.PastoCriarRequest
import br.com.alura.gestbov.api.PastoDto
import br.com.alura.gestbov.api.UsuarioDto
import br.com.alura.gestbov.api.garantirSucesso
import br.com.alura.gestbov.api.mensagemDaApi
import br.com.alura.gestbov.api.mensagemDeLogin
import br.com.alura.gestbov.api.paraAnimalLocal
import br.com.alura.gestbov.api.paraAtualizarRequest
import br.com.alura.gestbov.api.paraCriarRequest
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.Sessao
import br.com.alura.gestbov.data.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** Dados repetidos em todos os animais de um cadastro em lote. */
data class DadosComuns(
    val raca: String,
    val sexo: String,
    val categoria: String,
    val lote: String,
    val origem: String?,
    val pasto: String = "",
    val protocoloEntrada: String = ""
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
    private var persistir = false

    private val api = ApiClient.criar(
        tokenProvider = { _sessao.value?.token },
        aoNaoAutorizado = { sessaoExpirada() }
    )

    // ------------------------------------------------------------- sincronia
    // Preferência própria da sincronia (o logout não limpa ela).
    private val prefsSync = app.getSharedPreferences("gestbov_sync", Context.MODE_PRIVATE)
    private var sincronizando = false
    private var cacheLotes: List<LoteDto>? = null
    private var cachePastos: List<PastoDto>? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val animais: StateFlow<List<Animal>> = _sessao
        .map { it?.fazendaId }
        .distinctUntilChanged()
        .flatMapLatest { fazendaId ->
            if (fazendaId == null) flowOf(emptyList())
            else db.animalDao().observar(fazendaId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        val salva = store.carregar()
        _sessao.value = salva
        persistir = salva != null
        _pronto.value = true
        if (salva != null) {
            revalidarSessao()
            sincronizar()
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

    fun logout() {
        persistir = false
        store.limpar()
        _sessao.value = null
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
        val fazendaId = _sessao.value?.fazendaId ?: return
        viewModelScope.launch {
            val dao = db.animalDao()
            val jaTem = dao.listar(fazendaId).map { it.brinco.lowercase() }.toSet()
            val duplicados = mutableListOf<String>()
            val erros = mutableListOf<String>()
            val paraGravar = mutableListOf<Animal>()

            for (item in itens) {
                if (item.brinco.lowercase() in jaTem) {
                    duplicados += item.brinco
                    continue
                }

                val local = Animal(
                    fazendaId = fazendaId,
                    brinco = item.brinco,
                    raca = comuns.raca,
                    sexo = comuns.sexo,
                    categoria = comuns.categoria,
                    lote = comuns.lote,
                    pesoAtual = item.peso,
                    origem = comuns.origem,
                    rfid = item.rfid,
                    sisbov = item.sisbov,
                    pai = item.pai,
                    matriz = item.matriz,
                    nome = item.nome.orEmpty(),
                    pasto = comuns.pasto,
                    protocoloEntrada = comuns.protocoloEntrada,
                    observacoes = item.observacoes.orEmpty(),
                    dataNascimento = item.dataNascimento
                )

                try {
                    val criado = criarNoBanco(local)
                    paraGravar += local.copy(remotoId = criado?.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpException) {
                    if (e.code() == 409) {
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
                    if (confirmado?.id != null) {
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

    /** Devolve null se salvou, ou a mensagem de erro. */
    fun salvarEdicao(animal: Animal, onResultado: (String?) -> Unit) {
        viewModelScope.launch {
            val dao = db.animalDao()
            val remotoId = animal.remotoId

            // animal só no aparelho (offline): mantém o comportamento de sempre
            if (remotoId == null) {
                try {
                    dao.atualizar(animal)
                    onResultado(null)
                } catch (e: SQLiteConstraintException) {
                    onResultado("Já existe um animal com o brinco ${animal.brinco}.")
                }
                return@launch
            }

            val original = dao.porId(animal.id)
            try {
                val loteId = resolverLote(animal.lote)
                val pastoId = resolverPasto(animal.pasto)
                val paiId = animal.pai?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }
                val maeId = animal.matriz?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }

                api.atualizarAnimal(
                    remotoId,
                    animal.paraAtualizarRequest(loteId, pastoId, paiId, maeId)
                )

                // peso atual na base anda por pesagem (mesmo caminho do site)
                val pesoNovo = animal.pesoAtual
                if (pesoNovo != null && pesoNovo != original?.pesoAtual) {
                    api.registrarPesagem(
                        remotoId,
                        CriarPesagemRequest(
                            data = System.currentTimeMillis().paraDataApi(),
                            peso = pesoNovo
                        )
                    )
                }

                dao.atualizar(animal)
                onResultado(null)
            } catch (e: SQLiteConstraintException) {
                onResultado("Já existe um animal com o brinco ${animal.brinco}.")
            } catch (e: HttpException) {
                onResultado("A base recusou a alteração (erro ${e.code()}). Confira os dados.")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResultado("Sem conexão com a base. Nada foi alterado; tente de novo com internet.")
            }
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
                    api.excluirAnimalRemoto(remotoId)
                } catch (e: HttpException) {
                    onResultado("A base recusou a exclusão (erro ${e.code()}).")
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    onResultado("Sem conexão com a base. O animal continua lá; tente de novo.")
                    return@launch
                }
            }
            db.animalDao().excluir(animal)
            onResultado(null)
        }
    }

    // ------------------------------------------------------- rotinas internas

    /**
     * Puxa o rebanho da fazenda no banco e guarda no aparelho (a base é a fonte
     * de verdade), descarta os animais de teste da 1ª sincronização e sobe o que
     * tiver sido cadastrado offline. Sem rede? Mantém o cache do aparelho.
     */
    fun sincronizar() {
        val fazendaId = _sessao.value?.fazendaId ?: return
        if (sincronizando) return
        viewModelScope.launch {
            sincronizando = true
            try {
                val dao = db.animalDao()

                // 1) rebanho da fazenda lá na base (só os ativos)
                val remotos = buscarTodosAnimais()

                // 1ª sincronização desta fazenda: os animais que só estavam no
                // aparelho eram dados de teste e podem sumir (decisão do usuário).
                if (!prefsSync.getBoolean("limpeza_$fazendaId", false)) {
                    dao.excluirLocaisSemRemoto(fazendaId)
                    prefsSync.edit().putBoolean("limpeza_$fazendaId", true).apply()
                }

                // lotes e pastos da base, para resolver nome -> id nos cadastros
                cacheLotes = runCatching { api.listarLotes() }.getOrNull()
                cachePastos = runCatching { api.listarPastos() }.getOrNull()

                // 2) grava no aparelho (mesclando com o que já existe)
                val locais = dao.listar(fazendaId)
                for (dto in remotos) {
                    val base = locais.find { it.remotoId != null && it.remotoId == dto.id }
                        ?: locais.find { it.brinco.equals(dto.brinco, ignoreCase = true) }
                    val local = dto.paraAnimalLocal(fazendaId, base)
                    if (base != null) dao.atualizar(local)
                    else dao.inserirIgnorandoDuplicados(listOf(local))
                }

                // 3) o que sumiu da base (vendido/excluído lá) sai do aparelho
                val idsRemotos = remotos.mapNotNull { it.id }.toSet()
                for (l in locais) {
                    if (l.remotoId != null && l.remotoId !in idsRemotos) dao.excluir(l)
                }

                // 4) cadastros feitos offline: sobem agora
                for (pendente in dao.listar(fazendaId).filter { it.remotoId == null }) {
                    try {
                        val criado = criarNoBanco(pendente)
                        if (criado?.id != null) {
                            dao.atualizar(pendente.copy(remotoId = criado.id))
                        }
                    } catch (_: Exception) {
                        // continua local; tenta de novo na próxima sincronização
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // sem rede / base dormindo: o aparelho mantém o cache atual
            } finally {
                sincronizando = false
            }
        }
    }

    /** Todos os animais ativos da fazenda (paginando; a base limita a 200/página). */
    private suspend fun buscarTodosAnimais(): List<AnimalDto> {
        val todos = mutableListOf<AnimalDto>()
        var pagina = 1
        while (pagina <= 50) {
            val resposta = api.listarAnimais(status = "ativo", page = pagina, pageSize = 200)
            todos += resposta.items
            val total = resposta.total ?: todos.size
            if (resposta.items.isEmpty() || todos.size >= total) break
            pagina++
        }
        return todos
    }

    /** Nome do lote -> id na base. Se não existir, cria (mesmo caminho do site). */
    private suspend fun resolverLote(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val lotes = cacheLotes ?: api.listarLotes().also { cacheLotes = it }
        lotes.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        api.criarLote(LoteCriarRequest(alvo))
        cacheLotes = api.listarLotes()
        return cacheLotes?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
    }

    /** Nome do pasto -> id na base. Se não existir, cria (mesmo caminho do site). */
    private suspend fun resolverPasto(nome: String): String? {
        val alvo = nome.trim()
        if (alvo.isEmpty()) return null
        val pastos = cachePastos ?: api.listarPastos().also { cachePastos = it }
        pastos.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id?.let { return it }
        api.criarPasto(PastoCriarRequest(alvo))
        cachePastos = api.listarPastos()
        return cachePastos?.firstOrNull { it.nome.equals(alvo, ignoreCase = true) }?.id
    }

    /** Brinco/RFID/SISBOV -> id na base (para apontar pai e mãe). Null se não achar. */
    private suspend fun idPorCodigo(codigo: String): String? =
        api.buscarPorCodigo(codigo.trim()).firstOrNull()?.id

    /**
     * POST /animais + confirmação buscando pelo brinco (a resposta do POST pode
     * vir em formato inesperado; a busca devolve o animal com o id).
     */
    private suspend fun criarNoBanco(animal: Animal): AnimalDto? {
        val loteId = resolverLote(animal.lote)
        val pastoId = resolverPasto(animal.pasto)
        val paiId = animal.pai?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }
        val maeId = animal.matriz?.takeIf { it.isNotBlank() }?.let { idPorCodigo(it) }
        api.criarAnimal(animal.paraCriarRequest(loteId, pastoId, paiId, maeId))
        return api.buscarPorCodigo(animal.brinco).firstOrNull()
    }

    companion object {
        private const val TAG = "GestBovViewModel"
    }
}