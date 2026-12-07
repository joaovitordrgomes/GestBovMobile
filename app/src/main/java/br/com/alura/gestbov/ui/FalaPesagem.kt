package br.com.alura.gestbov.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import br.com.alura.gestbov.ui.theme.Aparencia
import java.util.Locale

// ------------------------------------------------------------------------ a voz

/**
 * Voz do Android (TextToSpeech) em português. Só é criada na primeira vez que precisa falar COM
 * a opção ligada: quem não usa a voz nunca carrega o motor. Se o aparelho não tem voz em
 * português, não fala nada (e o app segue normal).
 */
class FalaPesagem(contexto: Context) {
    private val app = contexto.applicationContext
    private var motor: TextToSpeech? = null
    private var pronto = false
    private var falhou = false
    private var aguardando: String? = null

    /** Fala [texto] se a opção "Narrador por voz" estiver ligada; uma fala nova corta a anterior. */
    fun falar(texto: String) {
        if (!Aparencia.falarPesagem || falhou) return
        if (motor == null) criarMotor()
        if (pronto) dizer(texto) else aguardando = texto
    }

    private fun criarMotor() {
        motor = try {
            TextToSpeech(app) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    falhou = true
                    return@TextToSpeech
                }
                val r = motor?.setLanguage(Locale.forLanguageTag("pt-BR"))
                if (r == null || r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.w(TAG, "Sem voz em português neste aparelho")
                    falhou = true
                    return@TextToSpeech
                }
                pronto = true
                aguardando?.let { dizer(it) }
                aguardando = null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Não consegui iniciar a voz: $e")
            falhou = true
            null
        }
    }

    private fun dizer(texto: String) {
        runCatching { motor?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "gestbov-pesagem") }
    }

    fun encerrar() {
        runCatching { motor?.stop() }
        runCatching { motor?.shutdown() }
        motor = null
        pronto = false
        aguardando = null
    }

    /**
     * Libera a voz alguns segundos depois: a tela pode sair logo após falar (o bastão abre a ficha
     * na hora), e cortar a frase no meio atrapalharia mais do que ajudaria.
     */
    fun encerrarDepois(ms: Long = 4_000) {
        if (motor == null) return
        Handler(Looper.getMainLooper()).postDelayed({ encerrar() }, ms)
    }

    private companion object {
        const val TAG = "FalaPesagem"
    }
}

/** A voz da tela: criada junto com ela e liberada pouco depois que ela sai. */
@Composable
fun rememberFalaPesagem(): FalaPesagem {
    val contexto = LocalContext.current
    val fala = remember { FalaPesagem(contexto) }
    DisposableEffect(fala) { onDispose { fala.encerrarDepois() } }
    return fala
}
