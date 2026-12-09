package br.com.alura.gestbov.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Preferências de uso do app, guardadas no celular (não somem ao sair da conta):
 *  - tamanho da letra (1 = normal, 1.15 = grande, 1.3 = muito grande);
 *  - alto contraste, para ler no sol;
 *  - salvar o animal sozinho ao ler o brinco com o bastão no cadastro;
 *  - falar o brinco e o peso na pesagem (voz do Android), desligado por padrão;
 *  - quantos segundos o peão tem para desfazer uma pesagem ou aplicação antes de ela ser gravada.
 *
 * Os valores são estados do Compose: quem os lê dentro de uma tela recompõe quando mudam.
 */
object Aparencia {
    private const val ARQUIVO = "gestbov_aparencia"
    private var prefs: SharedPreferences? = null

    const val FONTE_NORMAL = 1f
    const val FONTE_GRANDE = 1.15f
    const val FONTE_MUITO_GRANDE = 1.3f

    /** Opções de tempo para desfazer (de luva, 3 s costuma ser pouco). */
    val OPCOES_SEGUNDOS_DESFAZER = listOf(3, 5, 8, 10)
    const val SEGUNDOS_DESFAZER_PADRAO = 5

    var escalaFonte by mutableStateOf(FONTE_NORMAL)
        private set
    var altoContraste by mutableStateOf(false)
        private set
    var salvarAoLerBastao by mutableStateOf(false)
        private set
    var falarPesagem by mutableStateOf(false)
        private set
    var segundosDesfazer by mutableStateOf(SEGUNDOS_DESFAZER_PADRAO)
        private set

    /** Chamar no onCreate de cada Activity, antes do setContent. */
    fun iniciar(contexto: Context) {
        if (prefs != null) return
        val p = contexto.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
        prefs = p
        escalaFonte = p.getFloat("escala_fonte", FONTE_NORMAL)
        altoContraste = p.getBoolean("alto_contraste", false)
        salvarAoLerBastao = p.getBoolean("salvar_ao_ler_bastao", false)
        falarPesagem = p.getBoolean("falar_pesagem", false)
        segundosDesfazer = p.getInt("segundos_desfazer", SEGUNDOS_DESFAZER_PADRAO)
            .coerceIn(OPCOES_SEGUNDOS_DESFAZER.first(), OPCOES_SEGUNDOS_DESFAZER.last())
    }

    fun definirEscalaFonte(valor: Float) {
        escalaFonte = valor
        prefs?.edit()?.putFloat("escala_fonte", valor)?.apply()
    }

    fun definirAltoContraste(valor: Boolean) {
        altoContraste = valor
        prefs?.edit()?.putBoolean("alto_contraste", valor)?.apply()
    }

    fun definirSalvarAoLerBastao(valor: Boolean) {
        salvarAoLerBastao = valor
        prefs?.edit()?.putBoolean("salvar_ao_ler_bastao", valor)?.apply()
    }

    fun definirSegundosDesfazer(valor: Int) {
        val v = valor.coerceIn(OPCOES_SEGUNDOS_DESFAZER.first(), OPCOES_SEGUNDOS_DESFAZER.last())
        segundosDesfazer = v
        prefs?.edit()?.putInt("segundos_desfazer", v)?.apply()
    }

    fun definirFalarPesagem(valor: Boolean) {
        falarPesagem = valor
        prefs?.edit()?.putBoolean("falar_pesagem", valor)?.apply()
    }
}
