package br.com.alura.gestbov.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private val LightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = Color.White,

    secondary = DarkGreen,
    onSecondary = Color.White,

    tertiary = LightGreen,
    onTertiary = DarkGreen,

    background = Color(0xFFF4EFE7),
    onBackground = Color(0xFF1E1E1E),

    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E1E1E),

    outline = Color(0xFFE6E1D8)
)

private val DarkColorScheme = darkColorScheme(
    primary = EscuroPrimary,
    onPrimary = EscuroOnPrimary,
    primaryContainer = EscuroPrimaryContainer,
    onPrimaryContainer = Color(0xFFD3F2DA),

    secondary = Color(0xFF8FD6A0),
    onSecondary = EscuroOnPrimary,
    secondaryContainer = Color(0xFF263528),
    onSecondaryContainer = Color(0xFFD3F2DA),

    tertiary = Color(0xFF8FD6A0),
    onTertiary = EscuroOnPrimary,

    background = Color(0xFF0F140F),
    onBackground = Color(0xFFECEFEA),

    surface = Color(0xFF192019),
    onSurface = Color(0xFFECEFEA),
    surfaceVariant = Color(0xFF222B23),
    onSurfaceVariant = Color(0xFFA9B2A8),
    surfaceTint = EscuroPrimary,

    // menus, diálogos, calendário e folhas inferiores usam estes tons
    surfaceContainerLowest = Color(0xFF0F140F),
    surfaceContainerLow = Color(0xFF151B15),
    surfaceContainer = Color(0xFF192019),
    surfaceContainerHigh = EscuroSurfaceAlta,
    surfaceContainerHighest = Color(0xFF2D382F),

    outline = Color(0xFF4A594C),
    outlineVariant = Color(0xFF334034),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

/**
 * Segue o tema do celular (claro/escuro). Também avisa a paleta própria do app
 * ([ModoTema]), que é lida por Background, Surface, TextPrimary etc.
 */
@Composable
fun GestBovTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // antes do conteúdo: assim a primeira tela já nasce na paleta certa
    if (ModoTema.escuro != darkTheme) ModoTema.escuro = darkTheme

    val base = if (darkTheme) DarkColorScheme else LightColorScheme
    // alto contraste: bordas e textos secundários mais fortes em todos os componentes do Material
    val esquema = if (Aparencia.altoContraste) {
        base.copy(
            outline = if (darkTheme) Color(0xFF9DB09F) else Color(0xFF4A4A4A),
            onSurfaceVariant = if (darkTheme) Color(0xFFD5DBD3) else Color(0xFF2E2E2E)
        )
    } else base

    // tamanho da letra escolhido em "Aparência" (multiplica o do sistema), com teto: sem ele
    // "Muito grande" + letra grande no celular passava de 1,6 e as telas quebravam (LetraGrande.kt)
    val densidade = LocalDensity.current
    val densidadeApp = Density(
        density = densidade.density,
        fontScale = escalaLetraEfetiva(densidade.fontScale, Aparencia.escalaFonte)
    )

    CompositionLocalProvider(LocalDensity provides densidadeApp) {
        MaterialTheme(
            colorScheme = esquema,
            typography = Typography
        ) {
            // texto sem cor definida (fora de Surface/Scaffold) nunca fica preto no escuro
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                content = content
            )
        }
    }
}
