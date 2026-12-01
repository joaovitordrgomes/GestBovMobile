package br.com.alura.gestbov.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter

/**
 * Paleta do GestBov nos temas claro e escuro.
 *
 * Os nomes antigos (Background, Surface, TextPrimary...) continuam valendo e agora
 * trocam sozinhos com o tema: quem os lê dentro de uma tela recompõe quando o
 * celular muda de claro para escuro. O [GestBovTheme] liga/desliga [ModoTema.escuro].
 *
 * Regra de uso:
 *  - fundos, textos e bordas neutros -> Background, Surface, TextPrimary, TextSecondary, Border;
 *  - texto/ícone em verde sobre fundo neutro -> AccentText / AccentIcon (claros no escuro);
 *  - fundo verde "de marca" com texto branco -> PrimaryGreen / DarkGreen / ForestGreen
 *    (iguais nos dois temas) e o conteúdo por cima em OnBrand;
 *  - fundo verde-claro suave -> SageSurface.
 */
object ModoTema {
    var escuro by mutableStateOf(false)
}

/**
 * Escolhe o tom pelo tema. Com [Aparencia.altoContraste] usa as variantes "Alto"
 * (mais escuras no claro, mais claras no escuro); sem elas, o tom normal.
 */
private fun tom(
    claro: Color,
    escuro: Color,
    claroAlto: Color = claro,
    escuroAlto: Color = escuro
): Color {
    val alto = Aparencia.altoContraste
    return if (ModoTema.escuro) {
        if (alto) escuroAlto else escuro
    } else {
        if (alto) claroAlto else claro
    }
}

// ----------------------------------------------------------- verdes da marca (fixos)
val ForestGreen = Color(0xFF224422)
val PrimaryGreen = Color(0xFF2F6B3A)
val DarkGreen = Color(0xFF1E5C2E)
val LightGreen = Color(0xFFF7F7F7)   // texto claro sobre fundo verde escuro
val SageGreen = Color(0XFFE4EBDD)    // texto claro-esverdeado sobre fundo verde escuro
val OnBrand = Color(0xFFFFFFFF)      // conteúdo sobre PrimaryGreen / DarkGreen

val TextLightPrimary = Color(0xFFFFFFFF)
val TextLightSecondary = Color(0xFFA19F9F)

// ---------------------------------------------------------------- neutros (trocam)
val Background: Color get() = tom(Color(0xFFF4EFE7), Color(0xFF0F140F))
val Surface: Color get() = tom(Color(0xFFFFFFFF), Color(0xFF192019))
/** Variação suave da superfície (cartão de login, faixas internas). */
val SurfaceSoft: Color get() = tom(Color(0xFFF7F7F7), Color(0xFF222B23))
val TextPrimary: Color get() = tom(Color(0xFF1E1E1E), Color(0xFFECEFEA), Color(0xFF000000), Color(0xFFFFFFFF))
val TextSecondary: Color get() = tom(Color(0xFF6B6B6B), Color(0xFFA9B2A8), Color(0xFF383838), Color(0xFFD5DBD3))
val Border: Color get() = tom(Color(0xFFE6E1D8), Color(0xFF334034), Color(0xFF7A7568), Color(0xFF7F9382))

// --------------------------------------------------------- verdes que dependem do tema
/** Texto e ícones em verde escuro (no tema escuro viram verde claro, legível). */
val AccentText: Color get() = tom(Color(0xFF1E5C2E), Color(0xFF8FD6A0), Color(0xFF0F3F1C), Color(0xFFB5EEC1))
/** Verde de destaque para ícones, bordas em foco e indicadores. */
val AccentIcon: Color get() = tom(Color(0xFF2F6B3A), Color(0xFF6FCF86), Color(0xFF1E5C2E), Color(0xFF8FE3A3))
/** Fundo verde-claro suave (chips, ícone em destaque, painéis). */
val SageSurface: Color get() = tom(Color(0XFFE4EBDD), Color(0xFF263528))

// ---------------------------------------------------------------- avisos e situações
val SuccessBg: Color get() = tom(Color(0xFFD9F2DD), Color(0xFF1C3A24))
val SuccessText: Color get() = tom(Color(0xFF1E7A34), Color(0xFF7FDB95), Color(0xFF0F5A22), Color(0xFFA5F0B6))
val WarningBg: Color get() = tom(Color(0xFFFBEFC9), Color(0xFF3F3513))
val WarningText: Color get() = tom(Color(0xFF8A6D1A), Color(0xFFF0CE6A), Color(0xFF5E4600), Color(0xFFFFE08A))
val InfoBg: Color get() = tom(Color(0xFFE3ECF7), Color(0xFF1B2D42))
val InfoText: Color get() = tom(Color(0xFF2C5A8C), Color(0xFF8DBCEB), Color(0xFF173A63), Color(0xFFB8D8F7))
val DangerBg: Color get() = tom(Color(0xFFF8E1DE), Color(0xFF45201C))
val DangerText: Color get() = tom(Color(0xFFA33A2E), Color(0xFFF2998E), Color(0xFF7D1F15), Color(0xFFFFB8AE))

/** O logo é verde escuro: no tema escuro ele é pintado de verde bem claro para aparecer. */
fun logoFiltro(): ColorFilter? =
    if (ModoTema.escuro) ColorFilter.tint(Color(0xFFDDEFE0)) else null

// -------------------------------------------------- valores usados nos esquemas do Material
internal val EscuroPrimary = Color(0xFF6FCF86)
internal val EscuroOnPrimary = Color(0xFF0A2412)
internal val EscuroPrimaryContainer = Color(0xFF1E5C2E)
internal val EscuroSurfaceAlta = Color(0xFF263028)
