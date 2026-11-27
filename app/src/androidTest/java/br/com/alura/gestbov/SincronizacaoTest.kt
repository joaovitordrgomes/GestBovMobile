package br.com.alura.gestbov

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.alura.gestbov.api.ApiClient
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.SessionStore
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.ui.DadosAplicacao
import br.com.alura.gestbov.ui.DadosComuns
import br.com.alura.gestbov.ui.GestBovViewModel
import br.com.alura.gestbov.ui.ItemBrinco
import br.com.alura.gestbov.ui.ResultadoCadastro
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Sincronização do ViewModel contra uma base FALSA (MockWebServer em localhost).
 * Não toca no servidor real, no banco real (usa Room em memória) nem na sessão
 * real do aparelho (arquivos de preferência próprios dos testes).
 */
@RunWith(AndroidJUnit4::class)
class SincronizacaoTest {

    // =================================================================== base falsa

    /** Imita a API: guarda animais, aplicações e permite simular falhas. */
    private class BaseFalsa : Dispatcher() {
        val gson = Gson()
        val animais: MutableMap<String, JsonObject> = Collections.synchronizedMap(LinkedHashMap())
        private val seq = AtomicInteger()

        /** true = a rede "caiu": a conexão fecha antes de responder. */
        @Volatile var fora = false
        @Volatile var naoAutorizado = false
        @Volatile var ignorarPaginacao = false
        @Volatile var atrasoMs = 0L
        /** Depois de N aplicações aceitas a rede cai (-1 = nunca). */
        @Volatile var aplicacoesAteCair = -1
        @Volatile var recusar422: Set<String> = emptySet()

        val aplicacoes: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val postsAnimais: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val getsAnimaisAtivos = AtomicInteger()

        fun animal(brinco: String, status: String = "ativo"): JsonObject {
            val id = "a-${seq.incrementAndGet()}"
            return JsonObject().apply {
                addProperty("id", id); addProperty("brinco", brinco); addProperty("sexo", "macho")
                addProperty("raca", "Nelore"); addProperty("categoria", "boi"); addProperty("status", status)
                addProperty("created_at", "2026-11-01T10:00:00+00:00")
            }.also { animais[id] = it }
        }

        private fun json(code: Int, corpo: Any) =
            MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json")
                .setBody(if (corpo is String) corpo else gson.toJson(corpo))
                .apply { if (atrasoMs > 0) setHeadersDelay(atrasoMs, TimeUnit.MILLISECONDS) }

        private fun caiu() = MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)

        override fun dispatch(request: RecordedRequest): MockResponse {
            if (fora) return caiu()
            val url = request.requestUrl!!
            val caminho = url.encodedPath.trimEnd('/')
            val metodo = request.method
            if (naoAutorizado && caminho != "/auth/login") return json(401, """{"detail":"token expirado"}""")

            return when {
                metodo == "POST" && caminho == "/auth/login" -> json(200, mapOf(
                    "access_token" to "token-de-teste", "usuario" to USUARIO))
                caminho == "/users/me" -> json(200, USUARIO)

                metodo == "GET" && caminho == "/animais" -> {
                    if (url.queryParameter("status") != "ativo") return json(200, mapOf("items" to emptyList<Any>()))
                    getsAnimaisAtivos.incrementAndGet()
                    val ativos = synchronized(animais) { animais.values.filter { it["status"].asString == "ativo" } }
                    if (ignorarPaginacao) {
                        // API "quebrada": ignora page e não manda total
                        json(200, mapOf("items" to ativos.take(200)))
                    } else {
                        val pagina = url.queryParameter("page")?.toInt() ?: 1
                        val tamanho = url.queryParameter("page_size")?.toInt() ?: 200
                        val itens = ativos.drop((pagina - 1) * tamanho).take(tamanho)
                        json(200, mapOf("items" to itens, "total" to ativos.size))
                    }
                }
                metodo == "GET" && caminho.startsWith("/animais/codigo/") -> {
                    val c = caminho.substringAfterLast('/')
                    json(200, synchronized(animais) { animais.values.filter { it["brinco"].asString == c } })
                }
                metodo == "POST" && caminho == "/animais" -> {
                    val corpo = JsonParser.parseString(request.body.readUtf8()).asJsonObject
                    val brinco = corpo["brinco"].asString
                    postsAnimais += brinco
                    when {
                        brinco in recusar422 ->
                            json(422, """{"detail":[{"msg":"peso_entrada fora do permitido"}]}""")
                        synchronized(animais) { animais.values.any { it["brinco"].asString == brinco } } ->
                            json(409, """{"detail":"Já existe um animal com este brinco"}""")
                        else -> json(201, animal(brinco))
                    }
                }
                metodo == "POST" && caminho.matches(Regex("/animais/[^/]+/aplicacoes")) -> {
                    if (aplicacoesAteCair >= 0 && aplicacoes.size >= aplicacoesAteCair) {
                        fora = true
                        return caiu()
                    }
                    aplicacoes += caminho.split('/')[2]
                    json(201, "{}")
                }
                caminho == "/lotes" || caminho == "/pastos" ->
                    if (metodo == "GET") json(200, "[]") else json(201, "{}")
                caminho == "/parceiros" -> json(200, """{"items":[]}""")
                caminho == "/movimentacoes" -> json(200, """{"items":[]}""")
                caminho == "/estoque/itens" -> json(200, "[]")
                else -> json(404, """{"detail":"rota falsa inexistente: $metodo $caminho"}""")
            }
        }

        companion object {
            val USUARIO = mapOf(
                "id" to "u-teste", "email" to "teste@gestbov.test", "name" to "Teste",
                "fazenda" to mapOf("id" to FAZENDA, "nome" to "Fazenda Falsa")
            )
        }
    }

    // ======================================================================= setup

    private lateinit var server: MockWebServer
    private lateinit var base: BaseFalsa
    private lateinit var db: AppDatabase
    private lateinit var vm: GestBovViewModel
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun preparar() {
        base = BaseFalsa()
        server = MockWebServer().apply { dispatcher = base; start() }
        ApiClient.urlBase = server.url("/").toString()
        ApiClient.timeoutSegundos = 3
        SessionStore.arquivo = PREFS_SESSAO
        GestBovViewModel.arquivoSync = PREFS_SYNC
        limparPrefs()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        AppDatabase.usarEmTestes(db)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = GestBovViewModel(app) }
    }

    @After
    fun limpar() {
        runCatching { server.shutdown() }
        ApiClient.urlBase = ApiClient.BASE_URL
        ApiClient.timeoutSegundos = 60
        SessionStore.arquivo = "gestbov_sessao"
        GestBovViewModel.arquivoSync = "gestbov_sync"
        AppDatabase.usarEmTestes(null)
        db.close()
        limparPrefs()
    }

    private fun limparPrefs() {
        for (p in listOf(PREFS_SESSAO, PREFS_SYNC)) {
            app.getSharedPreferences(p, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun esperar(msg: String, timeoutMs: Long = 20_000, cond: () -> Boolean) {
        val fim = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < fim) {
            if (cond()) return
            Thread.sleep(50)
        }
        fail("tempo esgotado esperando: $msg")
    }

    private fun locais() = runBlocking { db.animalDao().listar(FAZENDA) }
    private fun pendentesLocais() = locais().count { it.remotoId == null }
    private fun filaAplicacoes() = runBlocking { db.aplicacaoPendenteDao().contar(FAZENDA).first() }

    private fun entrar() {
        vm.login("teste@gestbov.test", "123", manterConectado = false)
        esperar("login") { vm.sessao.value != null }
        esperar("1ª sincronização") { !vm.enviando.value && base.getsAnimaisAtivos.get() > 0 }
    }

    private fun cadastrar(vararg brincos: String): ResultadoCadastro {
        var r: ResultadoCadastro? = null
        vm.cadastrarAnimais(
            DadosComuns(raca = "Nelore", sexo = Sexo.MACHO, categoria = "Boi", lote = "", origem = null),
            brincos.map { ItemBrinco(it, peso = 300.0) }
        ) { r = it }
        esperar("resultado do cadastro") { r != null }
        esperar("sincronização que o cadastro dispara") { !vm.enviando.value }
        return r!!
    }

    // ======================================================================= testes

    @Test
    fun rebanhoGrande_paginado_eSaidasDaBase() {
        repeat(450) { base.animal("%04d".format(it + 1)) }
        entrar()
        esperar("450 animais no aparelho") { locais().size == 450 }
        assertTrue("todos com id da base", locais().all { it.remotoId != null })
        assertEquals("3 páginas de 200", 3, base.getsAnimaisAtivos.get())

        // 10 vendidos no site: saem do aparelho na próxima sincronização
        synchronized(base.animais) { base.animais.values.take(10).forEach { it.addProperty("status", "vendido") } }
        vm.sincronizar()
        esperar("saídas aplicadas") { locais().size == 440 }
    }

    @Test
    fun cadastroOffline_sobeUmaVezSo_mesmoComVariasSincronizacoes() {
        entrar()
        base.fora = true
        val r = cadastrar("7001", "7002", "7003")
        assertEquals(3, r.cadastrados)
        assertEquals(3, r.pendentes)
        assertEquals(3, pendentesLocais())

        base.fora = false
        repeat(5) { vm.sincronizar() } // usuário apertando "sincronizar" sem parar
        esperar("fila de animais vazia") { pendentesLocais() == 0 }
        Log.i(TAG, "POSTs de animais: ${base.postsAnimais}")
        for (b in listOf("7001", "7002", "7003")) {
            assertEquals("brinco $b enviado uma vez só", 1, base.postsAnimais.count { it == b })
        }
        assertEquals(3, base.animais.size)
    }

    @Test
    fun loteDeAplicacoes_redeCaiNoMeio_restoVaiParaFila_eSobeSemDuplicar() {
        repeat(100) { base.animal("%04d".format(it + 1)) }
        entrar()
        esperar("100 animais") { locais().size == 100 }

        base.aplicacoesAteCair = 37
        val item = ItemSanitario("item-1", "Ivermectina 1%", "vermifugo", "ml", 35, 1_000.0)
        vm.aplicarEmLote(DadosAplicacao(item, 2.0, "Subcutânea", "L123"), locais())
        esperar("lote concluído", 60_000) { vm.lote.value.concluido }

        val estado = vm.lote.value
        Log.i(TAG, "lote: feitos=${estado.feitos} salvos=${estado.salvos} falhas=${estado.falhas}")
        assertEquals("enviadas antes de cair", 37, estado.feitos)
        assertEquals("guardadas no aparelho", 63, estado.salvos)
        assertTrue("nenhuma falha: tudo foi enviado ou guardado", estado.falhas.isEmpty())
        assertEquals(63, filaAplicacoes())

        base.aplicacoesAteCair = -1
        base.fora = false
        vm.sincronizar()
        esperar("fila de aplicações vazia", 60_000) { filaAplicacoes() == 0 }
        assertEquals("100 aplicações na base", 100, base.aplicacoes.size)
        assertEquals("nenhum animal recebeu duas doses", 100, base.aplicacoes.toSet().size)
    }

    /**
     * A internet volta: o Android avisa numa thread própria (onAvailable) e o usuário
     * mexe no app ao mesmo tempo. Cada aplicação da fila tem que subir UMA vez só,
     * senão a base dá baixa em dobro no estoque.
     */
    @Test
    fun filaDeAplicacoes_sincronizacoesSimultaneas_naoDuplicaDose() {
        repeat(20) { base.animal("%04d".format(it + 1)) }
        entrar()
        esperar("20 animais") { locais().size == 20 }

        base.fora = true
        val item = ItemSanitario("item-1", "Vacina aftosa", "vacina", "ml", 0, null)
        vm.aplicarEmLote(DadosAplicacao(item, 5.0, "Intramuscular", null), locais())
        esperar("lote concluído") { vm.lote.value.concluido }
        assertEquals(20, filaAplicacoes())

        base.fora = false
        (1..5).map { Thread { vm.sincronizar() }.apply { start() } }.forEach { it.join() }
        esperar("fila vazia", 60_000) { filaAplicacoes() == 0 && !vm.enviando.value }
        Thread.sleep(1_500) // deixa terminar qualquer envio atrasado
        Log.i(TAG, "aplicações recebidas pela base: ${base.aplicacoes.size} (esperado 20)")
        assertEquals("cada aplicação sobe uma vez só", 20, base.aplicacoes.size)
    }

    /** Logout apaga tudo da fazenda do aparelho, mesmo com uma sincronização no meio. */
    @Test
    fun logout_apagaDadosDaFazenda_eSincronizacaoNaoRegrava() {
        repeat(300) { base.animal("%04d".format(it + 1)) }
        entrar()
        esperar("300 animais") { locais().size == 300 }
        base.fora = true
        cadastrar("7777") // 1 pendente na fila
        base.fora = false
        base.atrasoMs = 400 // sincronização lenta: o logout acontece no meio dela
        vm.sincronizar()
        Thread.sleep(200)

        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm.logout() }
        esperar("dados apagados") {
            locais().isEmpty() && filaAplicacoes() == 0 &&
                runBlocking { db.eventoDao().observar(FAZENDA).first().isEmpty() }
        }
        Thread.sleep(2_000) // tempo para uma sincronização "fantasma" regravar algo
        assertEquals("nada voltou depois do logout", 0, locais().size)
        assertNull(vm.sessao.value)
        assertTrue(vm.carencias.value.isEmpty())
    }

    @Test
    fun tokenVencidoNoMeio_voltaProLogin_eMantemDadosOffline() {
        entrar()
        base.fora = true
        cadastrar("8001")
        base.fora = false
        base.naoAutorizado = true
        vm.sincronizar()
        esperar("sessão encerrada") { vm.sessao.value == null }
        assertTrue(vm.erroLogin.value.orEmpty().contains("expirou"))
        assertEquals("o animal offline continua no aparelho", 1, pendentesLocais())
    }

    @Test
    fun brincoQueJaExisteNaBase_vendido_eAvisadoComoDuplicado() {
        base.animal("5000", status = "vendido") // existe na base, mas não está ativo
        entrar()
        val r = cadastrar("5000")
        Log.i(TAG, "cadastro de brinco já existente: $r; local=${locais().map { it.brinco to it.remotoId }}")
        assertEquals("deve voltar como duplicado", listOf("5000"), r.duplicados)
        assertEquals(0, r.cadastrados)
    }

    @Test
    fun baseRecusaComValidacao_usuarioEAvisado() {
        base.recusar422 = setOf("6000")
        entrar()
        val r = cadastrar("6000")
        Log.i(TAG, "cadastro recusado (422): $r")
        assertNotNull("o erro da base precisa chegar à tela", r.erro)
        assertTrue(r.erro!!.contains("peso_entrada"))
        assertEquals("fica no aparelho para corrigir", 1, pendentesLocais())

        vm.sincronizar()
        esperar("sincronização") { !vm.enviando.value }
        esperar("erro de envio exposto") { vm.erroEnvio.value != null }
        assertTrue(vm.erroEnvio.value!!.contains("6000"))
    }

    @Test
    fun apiIgnoraPaginacao_sincronizacaoTermina() {
        repeat(250) { base.animal("%04d".format(it + 1)) }
        base.ignorarPaginacao = true
        vm.login("teste@gestbov.test", "123", manterConectado = false)
        esperar("login") { vm.sessao.value != null }
        esperar("sincronização terminar mesmo com a API quebrada", 120_000) {
            !vm.enviando.value && base.getsAnimaisAtivos.get() > 1
        }
        Log.i(TAG, "API sem paginação: ${base.getsAnimaisAtivos.get()} requisições")
        assertEquals("sem duplicar o rebanho", 200, locais().size)
    }

    @Test
    fun servidorLento_dentroDoLimiteFunciona_acimaViraOffline() {
        base.atrasoMs = 1_500 // "acordando", mas dentro do timeout de 3 s
        entrar()
        base.atrasoMs = 5_000 // além do timeout: tratado como sem rede
        val r = cadastrar("9001")
        assertEquals(1, r.cadastrados)
        assertEquals("fica pendente, sem travar", 1, r.pendentes)
        assertNull(r.erro)
        assertFalse(vm.enviando.value)
    }

    private companion object {
        const val TAG = "SincronizacaoTest"
        const val FAZENDA = "faz-teste"
        const val PREFS_SESSAO = "teste_gestbov_sessao"
        const val PREFS_SYNC = "teste_gestbov_sync"
    }
}
