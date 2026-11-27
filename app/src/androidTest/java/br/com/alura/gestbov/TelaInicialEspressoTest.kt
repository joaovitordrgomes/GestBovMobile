package br.com.alura.gestbov

import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alura.gestbov.ui.theme.GestBovTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tela inicial montada sozinha: não precisa de usuário logado nem do servidor. */
@RunWith(AndroidJUnit4::class)
class TelaInicialEspressoTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var abriuAnimais = false

    private fun montar() {
        composeRule.setContent {
            GestBovTheme {
                TelaInicialScreen(
                    nomeUsuario = "Teste",
                    onAbrirAnimais = { abriuAnimais = true },
                    onAbrirManejo = {},
                    onAbrirHistorico = {},
                    onSair = {}
                )
            }
        }
    }

    /** Os cards ficam numa LazyColumn: os de baixo só existem depois de rolar até eles. */
    private fun rolarAte(texto: String) =
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(texto))

    @Test
    fun telaInicialExibeCards() {
        montar()

        for (card in listOf("Manejo sanitário", "Pesagem", "Ver e Cadastrar Animais", "Histórico")) {
            rolarAte(card)
            composeRule.onNodeWithText(card).assertExists()
        }
    }

    @Test
    fun cardCadastroAbreListaAnimais() {
        montar()

        rolarAte("Ver e Cadastrar Animais")
        composeRule.onNodeWithText("Ver e Cadastrar Animais").performClick()
        assertTrue(abriuAnimais)
    }
}
