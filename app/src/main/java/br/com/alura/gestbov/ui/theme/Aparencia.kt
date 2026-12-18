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

    /** "?" começa embaixo à esquerda: no meio da direita ficava em cima dos botões "Adicionar"/X. */
    const val AJUDA_X_PADRAO = 0f
    const val AJUDA_Y_PADRAO = 0.84f

    const val FONTE_NORMAL = 1f
    const val FONTE_GRANDE = 1.15f
    const val FONTE_MUITO_GRANDE = 1.3f

    /** Opções de tempo para desfazer (de luva, 3 s costuma ser pouco). */
    val OPCOES_SEGUNDOS_DESFAZER = listOf(3, 5, 8, 10)
    const val SEGUNDOS_DESFAZER_PADRAO = 5

    /** Peso de saída (abate) usado na previsão da ficha. */
    const val PESO_ABATE_PADRAO = 540
    const val PESO_ABATE_MINIMO = 300
    const val PESO_ABATE_MAXIMO = 900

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
    /** Mandar o que ficou no celular quando a internet voltar, mesmo com o app fechado. */
    var envioSegundoPlano by mutableStateOf(true)
        private set
    /** Fotos da pesagem também pelos dados móveis. Desligado = só no Wi-Fi. */
    var fotosDadosMoveis by mutableStateOf(false)
        private set
    /** Peso de saída para abate (kg): a ficha prevê quando o animal chega nele. */
    var pesoAbateKg by mutableStateOf(PESO_ABATE_PADRAO)
        private set
    /** Notificação: registros só no celular há mais de 1 dia. */
    var avisoParados by mutableStateOf(true)
        private set
    /** Notificação: a base recusou um registro (pesagem, aplicação, cadastro...). */
    var avisoRecusas by mutableStateOf(true)
        private set
    /** Notificação: animais que saíram da carência. */
    var avisoCarencia by mutableStateOf(true)
        private set
    /** Botão "?" flutuante de ajuda. Arrastar até a lixeira desliga; Configurações religa. */
    var botaoAjuda by mutableStateOf(true)
        private set
    /** Onde o "?" foi deixado (fração da tela: 0 = esquerda/topo, 1 = direita/baixo). */
    var ajudaX by mutableStateOf(AJUDA_X_PADRAO)
        private set
    var ajudaY by mutableStateOf(AJUDA_Y_PADRAO)
        private set
    /** Gerente/admin vendo o app como outro cargo vê (nome de um PerfilTelas; "" = o próprio). */
    var verComo by mutableStateOf("")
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
        envioSegundoPlano = p.getBoolean("envio_segundo_plano", true)
        fotosDadosMoveis = p.getBoolean("fotos_dados_moveis", false)
        avisoParados = p.getBoolean("aviso_parados", true)
        pesoAbateKg = p.getInt("peso_abate_kg", PESO_ABATE_PADRAO).coerceIn(PESO_ABATE_MINIMO, PESO_ABATE_MAXIMO)
        avisoRecusas = p.getBoolean("aviso_recusas", true)
        avisoCarencia = p.getBoolean("aviso_carencia", true)
        botaoAjuda = p.getBoolean("botao_ajuda", true)
        ajudaX = p.getFloat("ajuda_x", AJUDA_X_PADRAO).coerceIn(0f, 1f)
        ajudaY = p.getFloat("ajuda_y", AJUDA_Y_PADRAO).coerceIn(0f, 1f)
        verComo = p.getString("ver_como", null)
            ?: if (p.getBoolean("ver_como_campo", false)) "CAMPO" else ""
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

    fun definirPesoAbate(kg: Int) {
        val v = kg.coerceIn(PESO_ABATE_MINIMO, PESO_ABATE_MAXIMO)
        pesoAbateKg = v
        prefs?.edit()?.putInt("peso_abate_kg", v)?.apply()
    }

    fun definirAvisoParados(valor: Boolean) {
        avisoParados = valor
        prefs?.edit()?.putBoolean("aviso_parados", valor)?.apply()
    }

    fun definirAvisoRecusas(valor: Boolean) {
        avisoRecusas = valor
        prefs?.edit()?.putBoolean("aviso_recusas", valor)?.apply()
    }

    fun definirAvisoCarencia(valor: Boolean) {
        avisoCarencia = valor
        prefs?.edit()?.putBoolean("aviso_carencia", valor)?.apply()
    }

    fun definirEnvioSegundoPlano(valor: Boolean) {
        envioSegundoPlano = valor
        prefs?.edit()?.putBoolean("envio_segundo_plano", valor)?.apply()
    }

    fun definirFotosDadosMoveis(valor: Boolean) {
        fotosDadosMoveis = valor
        prefs?.edit()?.putBoolean("fotos_dados_moveis", valor)?.apply()
    }

    fun definirBotaoAjuda(valor: Boolean) {
        botaoAjuda = valor
        prefs?.edit()?.putBoolean("botao_ajuda", valor)?.apply()
    }

    /** Guarda onde o "?" foi solto (vale também depois de fechar o app). */
    fun definirPosicaoAjuda(x: Float, y: Float) {
        ajudaX = x.coerceIn(0f, 1f)
        ajudaY = y.coerceIn(0f, 1f)
        prefs?.edit()?.putFloat("ajuda_x", ajudaX)?.putFloat("ajuda_y", ajudaY)?.apply()
    }

    fun definirVerComo(perfil: String) {
        verComo = perfil
        prefs?.edit()?.putString("ver_como", perfil)?.remove("ver_como_campo")?.apply()
    }

    fun definirFalarPesagem(valor: Boolean) {
        falarPesagem = valor
        prefs?.edit()?.putBoolean("falar_pesagem", valor)?.apply()
    }
}
