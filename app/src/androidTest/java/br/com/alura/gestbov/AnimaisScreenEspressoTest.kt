package br.com.alura.gestbov

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.ui.AnimaisScreen
import br.com.alura.gestbov.ui.theme.GestBovTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Lista de animais com um rebanho falso: não depende de login nem do servidor. */
@RunWith(AndroidJUnit4::class)
class AnimaisScreenEspressoTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val rebanho = listOf(
        Animal(id = 1, fazendaId = "f", brinco = "1001", raca = "Nelore", sexo = Sexo.MACHO, categoria = "Boi", lote = "Lote 1"),
        Animal(id = 2, fazendaId = "f", brinco = "1002", raca = "Angus", sexo = Sexo.FEMEA, categoria = "Vaca", lote = "Lote 2"),
        Animal(id = 3, fazendaId = "f", brinco = "2001", raca = "Gir", sexo = Sexo.FEMEA, categoria = "Novilha", lote = "Lote 2")
    )

    private fun montar() {
        composeRule.setContent { GestBovTheme { AnimaisScreen(rebanho, {}, {}, {}) } }
    }

    private fun busca() = composeRule.onNode(hasSetTextAction())

    @Test
    fun telaAnimaisExibeBuscaETabela() {
        montar()

        composeRule.onNodeWithText("Brinco, nome, RFID ou lote").assertIsDisplayed()
        composeRule.onNodeWithText("1001").assertIsDisplayed()
        composeRule.onNodeWithText("2001").assertIsDisplayed()
    }

    @Test
    fun buscarAnimalPeloBrinco() {
        montar()

        busca().performTextInput("2001")
        // [0] é o próprio campo de busca, [1] a linha da tabela
        assertEquals(2, composeRule.onAllNodesWithText("2001").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("1001").fetchSemanticsNodes().size)
    }

    @Test
    fun buscaSemResultadoMostraAviso() {
        montar()

        busca().performTextInput("9999")
        composeRule.onNodeWithText("Nenhum animal encontrado").assertIsDisplayed()
    }

    @Test
    fun limparFiltrosRemoveBusca() {
        montar()

        busca().performTextInput("9999")
        composeRule.onNodeWithText("Limpar filtros").performClick()
        composeRule.onNodeWithText("1001").assertIsDisplayed()
    }
}
