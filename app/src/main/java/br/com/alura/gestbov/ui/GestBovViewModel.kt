package br.com.alura.gestbov.ui

import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.alura.gestbov.api.ApiClient
import br.com.alura.gestbov.api.LoginRequest
import br.com.alura.gestbov.api.UsuarioDto
import br.com.alura.gestbov.api.mensagemDeLogin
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
    val duplicados: List<String>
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
        if (salva != null) revalidarSessao()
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

    /** Cadastra vários animais de uma vez. Brincos já existentes são ignorados e devolvidos. */
    fun cadastrarAnimais(
        comuns: DadosComuns,
        itens: List<ItemBrinco>,
        onResultado: (ResultadoCadastro) -> Unit
    ) {
        val fazendaId = _sessao.value?.fazendaId ?: return
        viewModelScope.launch {
            val novos = itens.map {
                Animal(
                    fazendaId = fazendaId,
                    brinco = it.brinco,
                    raca = comuns.raca,
                    sexo = comuns.sexo,
                    categoria = comuns.categoria,
                    lote = comuns.lote,
                    pesoAtual = it.peso,
                    origem = comuns.origem,
                    rfid = it.rfid,
                    sisbov = it.sisbov,
                    pai = it.pai,
                    matriz = it.matriz,
                    nome = it.nome.orEmpty(),
                    pasto = comuns.pasto,
                    protocoloEntrada = comuns.protocoloEntrada,
                    observacoes = it.observacoes.orEmpty(),
                    dataNascimento = it.dataNascimento
                )
            }
            val ids = db.animalDao().inserirIgnorandoDuplicados(novos)
            val duplicados = novos.filterIndexed { i, _ -> ids[i] == -1L }.map { it.brinco }
            onResultado(ResultadoCadastro(ids.count { it != -1L }, duplicados))
        }
    }

    /** Devolve null se salvou, ou a mensagem de erro. */
    fun salvarEdicao(animal: Animal, onResultado: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                db.animalDao().atualizar(animal)
                onResultado(null)
            } catch (e: SQLiteConstraintException) {
                onResultado("Já existe um animal com o brinco ${animal.brinco}.")
            }
        }
    }

    fun excluirAnimal(animal: Animal) {
        viewModelScope.launch { db.animalDao().excluir(animal) }
    }
}
