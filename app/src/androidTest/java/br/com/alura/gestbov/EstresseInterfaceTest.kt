package br.com.alura.gestbov

import android.util.Log
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.ui.AnimaisScreen
import br.com.alura.gestbov.ui.BRINCO_MAX_DIGITOS
import br.com.alura.gestbov.ui.CadastroAnimaisScreen
import br.com.alura.gestbov.ui.DadosComuns
import br.com.alura.gestbov.ui.HistoricoScreen
import br.com.alura.gestbov.ui.ItemBrinco
import br.com.alura.gestbov.ui.ResultadoCadastro
import br.com.alura.gestbov.ui.theme.GestBovTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.measureTimeMillis

/**
 * Testes de interface com estresse. Cada tela é montada sozinha com dados falsos:
 * nada vai para a rede nem para o banco real do app.
 * Os tempos medidos saem no logcat com a tag "EstresseUI".
 */
@RunWith(AndroidJUnit4::class)
class EstresseInterfaceTest {

    @get:Rule
    val rule = createComposeRule()

    private val fazenda = "fazenda-teste"

    private fun animal(i: Int) = Animal(
        id = i.toLong(),
        fazendaId = fazenda,
        brinco = "A%05d".format(i),
        raca = if (i % 2 == 0) "Nelore" else "Angus",
        sexo = if (i % 2 == 0) Sexo.MACHO else Sexo.FEMEA,
        categoria = if (i % 2 == 0) "Boi" else "Vaca",
        lote = "Lote ${i % 25}",
        pasto = "Pasto ${i % 10}",
        pesoAtual = 200.0 + (i % 400),
        remotoId = "r$i"
    )

    // ================================================================ LOGIN

    private fun botaoEntrar() = rule.onNode(hasText("Entrar") and hasClickAction())
    private fun campoEmail() = rule.onAllNodes(hasSetTextAction())[0]
    private fun campoSenha() = rule.onAllNodes(hasSetTextAction())[1]

    @Test
    fun login_botaoEntrarDesabilitadoComCamposVaziosOuSoEspacos() {
        rule.setContent { GestBovTheme { LoginScreen() } }
        botaoEntrar().assertIsNotEnabled()
        campoEmail().performTextInput("    ")
        campoSenha().performTextInput("   ")
        botaoEntrar().assertIsNotEnabled()
    }

    @Test
    fun login_entradaGigante_unicode_e_injecao_naoTravam() {
        var recebido: Triple<String, String, Boolean>? = null
        rule.setContent {
            GestBovTheme { LoginScreen(onLoginClick = { e, s, k -> recebido = Triple(e, s, k) }) }
        }
        val emailGigante = "a".repeat(5_000) + "@x.com"
        val senhaLonga = "x".repeat(3_000) // a API aceita só 72 bytes
        val senhaEstranha = "' OR 1=1;-- 🐄 çã" // < 72 bytes, com emoji e acento
        val t = measureTimeMillis {
            campoEmail().performTextInput("  $emailGigante  ")
            campoSenha().performTextInput(senhaLonga)
            rule.waitForIdle()
        }
        Log.i(TAG, "login: digitar 8k caracteres levou $t ms")
        val aceitouLonga = runCatching { botaoEntrar().assertIsEnabled() }.isSuccess
        Log.i(TAG, "login: senha de 3000 caracteres colada -> " +
                if (aceitouLonga) "aceita" else "IGNORADA sem nenhum aviso")
        campoSenha().performTextInput(senhaEstranha)
        botaoEntrar().assertIsEnabled().performClick()
        assertEquals("e-mail deve chegar sem espaços", emailGigante, recebido?.first)
        assertEquals("senha deve chegar intacta", senhaEstranha, recebido?.second)
    }

    @Test
    fun login_carregandoBloqueiaBotao_e_mostraErro() {
        rule.setContent {
            GestBovTheme { LoginScreen(carregando = true, erroLogin = "E-mail ou senha incorretos.") }
        }
        rule.onNodeWithText("E-mail ou senha incorretos.").assertIsDisplayed()
        campoEmail().performTextInput("a@b.com")
        campoSenha().performTextInput("123")
        val habilitados = rule.onAllNodes(hasText("Entrar") and hasClickAction() and isEnabled())
            .fetchSemanticsNodes()
        assertTrue("Entrar clicável durante o carregamento", habilitados.isEmpty())
    }

    @Test
    fun login_cliqueRepetido20xChamaLogin20x() {
        var chamadas = 0
        rule.setContent { GestBovTheme { LoginScreen(onLoginClick = { _, _, _ -> chamadas++ }) } }
        campoEmail().performTextInput("a@b.com")
        campoSenha().performTextInput("123")
        repeat(20) { botaoEntrar().performClick() }
        Log.i(TAG, "login: 20 cliques -> $chamadas chamadas (o ViewModel é quem barra repetição)")
        assertEquals(20, chamadas)
    }

    // ============================================================== ANIMAIS

    @Test
    fun animais_listaVazia_mostraEstadoVazio() {
        rule.setContent { GestBovTheme { AnimaisScreen(emptyList(), {}, {}, {}) } }
        rule.onNodeWithText("Nenhum animal cadastrado").assertIsDisplayed()
    }

    @Test
    fun animais_dezMilAnimais_buscaEFiltros() {
        val rebanho = (1..10_000).map { animal(it) }
        var aberto: Animal? = null
        val tMontar = measureTimeMillis {
            rule.setContent { GestBovTheme { AnimaisScreen(rebanho, {}, {}, { aberto = it }) } }
            rule.waitForIdle()
        }
        Log.i(TAG, "animais: montar tela com 10.000 animais levou $tMontar ms")

        val busca = rule.onNode(hasSetTextAction())
        val tBusca = measureTimeMillis {
            busca.performTextInput("A09999")
            rule.waitForIdle()
        }
        Log.i(TAG, "animais: busca em 10.000 levou $tBusca ms")
        // [0] = o próprio campo de busca, [1] = a linha da tabela
        rule.onAllNodesWithText("A09999")[1].assertIsDisplayed().performClick()
        assertEquals("A09999", aberto?.brinco)

        busca.performTextReplacement("ZZZ-nao-existe")
        rule.onNodeWithText("Nenhum animal encontrado").assertIsDisplayed()

        // caracteres que quebram regex / SQL LIKE
        for (termo in listOf("%", "_", "'", "\"", "(*[", "\\", "🐄", " ".repeat(50), "x".repeat(2_000))) {
            busca.performTextReplacement(termo)
            rule.waitForIdle()
        }
        assertTrue("limite de tempo para montar 10k animais", tMontar < 15_000)
    }

    @Test
    fun animais_digitacaoRapida_200Teclas() {
        val rebanho = (1..10_000).map { animal(it) }
        rule.setContent { GestBovTheme { AnimaisScreen(rebanho, {}, {}, {}) } }
        val busca = rule.onNode(hasSetTextAction())
        val t = measureTimeMillis {
            repeat(200) { i -> busca.performTextInput(('0' + i % 10).toString()) }
            rule.waitForIdle()
        }
        Log.i(TAG, "animais: 200 teclas com 10k na lista: $t ms (${t / 200} ms/tecla)")
        assertTrue("cada tecla demorou demais: ${t / 200} ms", t / 200 < 500)
    }

    // ============================================================= CADASTRO

    private val hoje = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).format(Date())

    private fun montarCadastro(
        existentes: Set<String> = setOf("B001"),
        onSalvar: (DadosComuns, List<ItemBrinco>, (ResultadoCadastro) -> Unit) -> Unit =
            { _, itens, r -> r(ResultadoCadastro(itens.size, emptyList())) }
    ) {
        rule.setContent {
            GestBovTheme {
                CadastroAnimaisScreen(
                    brincosExistentes = existentes,
                    lotesExistentes = listOf("Lote 1"),
                    onVoltar = {},
                    onSalvar = onSalvar
                )
            }
        }
    }

    private fun rolarAte(m: SemanticsMatcher) {
        rule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(m)
        rule.waitForIdle()
    }

    private fun campoBrinco(): SemanticsNodeInteraction {
        rolarAte(hasText("Brinco *"))
        return rule.onAllNodes(hasSetTextAction())[0]
    }

    /** Rola até o rótulo e devolve o campo com o texto [atual] (ou o placeholder, se vazio). */
    private fun campo(rotulo: String, atual: String): SemanticsNodeInteraction {
        rolarAte(hasText(rotulo))
        return rule.onNode(hasSetTextAction() and hasText(atual))
    }

    private fun botaoCadastrar() = rule.onNode(hasText("Cadastrar") and hasClickAction())

    @Test
    fun cadastro_semBrinco_naoDeixaSalvar() {
        montarCadastro()
        botaoCadastrar().assertIsNotEnabled()
        campoBrinco().performTextInput("     ")
        botaoCadastrar().assertIsNotEnabled()
    }

    @Test
    fun cadastro_brincoDuplicado_emVariasGrafias() {
        // o campo só aceita dígitos: letras e espaços somem ao digitar
        montarCadastro(existentes = setOf("1001"))
        val liberados = mutableListOf<String>()
        for (v in listOf("1001", "  1001  ", "10-01")) {
            campoBrinco().performTextReplacement(v)
            rule.waitForIdle()
            val bloqueou = runCatching { botaoCadastrar().assertIsNotEnabled() }.isSuccess
            Log.i(TAG, "cadastro: brinco duplicado '$v' -> ${if (bloqueou) "bloqueado" else "LIBERADO"}")
            if (!bloqueou) liberados += v
        }
        assertTrue("duplicados liberados: $liberados", liberados.isEmpty())
    }

    @Test
    fun cadastro_pesosInvalidos() {
        montarCadastro()
        campoBrinco().performTextInput("NOVO1")
        botaoCadastrar().assertIsEnabled()
        val aceitos = mutableListOf<String>()
        var atual = "Ex.: 250"
        for (p in listOf("abc", "-5", "0", "0,0", "1.000,5", "Infinity", "NaN", "1e308",
                "99999999", "0x1p8", "12kg")) {
            campo("Peso de entrada (kg)", atual).performTextReplacement(p)
            atual = p
            rule.waitForIdle()
            val habilitado = runCatching { botaoCadastrar().assertIsEnabled() }.isSuccess
            Log.i(TAG, "cadastro: peso '$p' -> ${if (habilitado) "ACEITO" else "recusado"}")
            if (habilitado) aceitos += p
        }
        Log.i(TAG, "cadastro: pesos absurdos aceitos = $aceitos")
        assertTrue("pesos absurdos aceitos: $aceitos", aceitos.isEmpty())
    }

    @Test
    fun cadastro_datasDeEntradaInvalidas() {
        montarCadastro()
        campoBrinco().performTextInput("NOVO2")
        var atual = hoje
        val aceitas = mutableListOf<String>()
        for (d in listOf("31/02/2026", "00/01/2026", "1/1/2026", "01/01/2999", "01/01/0001", "aa/bb/cccc")) {
            campo("Data de entrada", atual).performTextReplacement(d)
            atual = d
            rule.waitForIdle()
            val ok = runCatching { botaoCadastrar().assertIsEnabled() }.isSuccess
            Log.i(TAG, "cadastro: data de entrada '$d' -> ${if (ok) "ACEITA" else "recusada"}")
            if (ok) aceitas += d
        }
        assertTrue("datas absurdas aceitas: $aceitas", aceitas.isEmpty())
    }

    @Test
    fun cadastro_duploCliqueRapido_naoDuplicaEnvio() {
        var chamadas = 0
        var pendente: ((ResultadoCadastro) -> Unit)? = null
        montarCadastro(onSalvar = { _, _, r -> chamadas++; pendente = r }) // base "lenta"
        campoBrinco().performTextInput("NOVO3")
        repeat(10) { runCatching { botaoCadastrar().performClick() } }
        rule.waitForIdle()
        assertEquals("10 cliques rápidos devem gerar 1 envio", 1, chamadas)
        rule.runOnIdle { pendente?.invoke(ResultadoCadastro(0, emptyList(), erro = "x")) }
    }

    /** A base recusou (validação) e devolveu erro: o usuário fica sabendo? */
    @Test
    fun cadastro_erroDaBase_apareceParaOUsuario() {
        val msg = "Peso de entrada acima do permitido pela base"
        montarCadastro(onSalvar = { _, itens, r ->
            r(ResultadoCadastro(itens.size, emptyList(), erro = msg, pendentes = 1))
        })
        campoBrinco().performTextInput("NOVO4")
        rule.onNodeWithText("Salvar e cadastrar outro").performClick()
        rule.waitForIdle()
        val mostrou = rule.onAllNodesWithText(msg, substring = true).fetchSemanticsNodes().isNotEmpty()
        Log.i(TAG, "cadastro: erro da base mostrado na tela? $mostrou")
        assertTrue("a mensagem de erro da base não aparece na tela", mostrou)
    }

    @Test
    fun cadastro_cemAnimaisEmSequencia() {
        var salvos = 0
        montarCadastro(existentes = emptySet(), onSalvar = { _, itens, r ->
            salvos += itens.size; r(ResultadoCadastro(itens.size, emptyList()))
        })
        val t = measureTimeMillis {
            for (i in 1..100) {
                campoBrinco().performTextInput("SEQ$i")
                campo("Peso de entrada (kg)", "Ex.: 250").performTextInput("${200 + i}")
                rule.onNodeWithText("Salvar e cadastrar outro").performClick()
                rule.waitForIdle()
            }
        }
        Log.i(TAG, "cadastro: 100 animais em sequência em $t ms")
        assertEquals(100, salvos)
        rule.onNodeWithText("100 animais cadastrados nesta sessão").assertExists()
        campoBrinco().performTextInput("seq50")
        botaoCadastrar().assertIsNotEnabled()
    }

    @Test
    fun cadastro_brincoDe5000Caracteres() {
        var recebido: String? = null
        montarCadastro(onSalvar = { _, itens, r ->
            recebido = itens.first().brinco; r(ResultadoCadastro(1, emptyList()))
        })
        campoBrinco().performTextInput("9".repeat(5_000))
        botaoCadastrar().performClick()
        rule.waitForIdle()
        Log.i(TAG, "cadastro: brinco de 5000 dígitos chegou com ${recebido?.length} dígitos")
        assertEquals("o campo deve cortar no limite", BRINCO_MAX_DIGITOS, recebido?.length)
    }

    // ============================================================ HISTÓRICO

    @Test
    fun historico_vinteMilEventos_eFiltros() {
        val tipos = listOf(TipoEvento.PESAGEM, TipoEvento.APLICACAO, TipoEvento.ENTRADA,
            TipoEvento.SAIDA, TipoEvento.TRANSFERENCIA)
        val agora = System.currentTimeMillis()
        val eventos = (1..20_000).map {
            Evento(it.toLong(), fazenda, tipos[it % 5], "A%05d".format(it % 3000),
                "Evento $it", "detalhe $it", agora - it * 3_600_000L)
        }
        val t = measureTimeMillis {
            rule.setContent { GestBovTheme { HistoricoScreen(eventos, {}) } }
            rule.waitForIdle()
        }
        Log.i(TAG, "histórico: montar 20.000 eventos levou $t ms")
        val tFiltros = measureTimeMillis {
            repeat(5) {
                for (f in listOf("Pesagem", "Aplicação", "Entrada", "Saída", "Transferência", "Todos")) {
                    if (rule.onAllNodesWithText(f).fetchSemanticsNodes().isNotEmpty()) {
                        rule.onAllNodesWithText(f)[0].performClick()
                    }
                }
                rule.waitForIdle()
            }
        }
        Log.i(TAG, "histórico: 30 trocas de filtro em $tFiltros ms")
        assertTrue(t < 15_000)
    }

    private companion object {
        const val TAG = "EstresseUI"
    }
}
