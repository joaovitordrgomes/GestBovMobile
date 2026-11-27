package br.com.alura.gestbov

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alura.gestbov.ui.theme.GestBovTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tela de login montada sozinha: não depende do splash, de sessão salva nem do servidor. */
@RunWith(AndroidJUnit4::class)
class LoginScreenEspressoTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun campoEmail() = composeRule.onNode(hasSetTextAction() and hasText("seu@email.com"))
    private fun campoSenha() = composeRule.onNode(hasSetTextAction() and hasText("Digite sua senha"))

    @Test
    fun loginScreenExibeCamposEmailESenha() {
        composeRule.setContent { GestBovTheme { LoginScreen() } }

        composeRule.onNodeWithText("Email").assertIsDisplayed()
        composeRule.onNodeWithText("Senha").assertIsDisplayed()
        composeRule.onNode(hasText("Entrar") and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun preencherCamposLogin() {
        var recebido: Pair<String, String>? = null
        composeRule.setContent {
            GestBovTheme { LoginScreen(onLoginClick = { e, s, _ -> recebido = e to s }) }
        }

        campoEmail().performTextInput("usuario@fazenda.com")
        campoSenha().performTextInput("senha123")
        composeRule.onNodeWithText("usuario@fazenda.com").assertExists()

        composeRule.onNode(hasText("Entrar") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals("usuario@fazenda.com" to "senha123", recebido)
    }

    @Test
    fun botaoEsqueciSenhaChamaOCallback() {
        var chamou = false
        composeRule.setContent { GestBovTheme { LoginScreen(onForgotPasswordClick = { chamou = true }) } }

        composeRule.onNodeWithText("Esqueci a senha?").performClick()
        assertEquals(true, chamou)
    }
}
