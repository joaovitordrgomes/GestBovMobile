package br.com.alura.gestbov.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.R

/**
 * Tipografia única do GestBov. As telas não definem tamanho nem peso: escolhem um
 * papel com `style = MaterialTheme.typography.<papel>` e a cor vem das cores do tema.
 *
 * Famílias:
 *  - Rubik   -> números, títulos, botões e etiquetas (forte, boa para ler de relance);
 *  - Inter   -> textos corridos, campos, legendas e avisos (neutra, legível em tamanho pequeno);
 *  - Esteban -> só nos títulos grandes dos cartões da tela inicial (toque de marca).
 *
 * Papéis (tamanho · peso):
 *  displayLarge 44 · displayMedium 32 · displaySmall 26   -> número da leitura, contadores, título da lista
 *  headlineLarge 26 · headlineMedium 22 · headlineSmall 20 -> título de tela e de folha inferior
 *  titleLarge 24 (Esteban) · titleMedium 16 · titleSmall 15 -> título de cartão, brinco, botões grandes
 *  bodyLarge 15 · bodyMedium 14 · bodySmall 13             -> texto, campos, legendas
 *  labelLarge 13 · labelMedium 13 · labelSmall 11          -> selo, cabeçalho de seção, nota
 *
 * Modo escuro: letra clara sobre fundo escuro "engorda" e parece maior. Por isso, no escuro,
 * os pesos de SemiBold para cima descem um degrau e o espaço entre letras sobe um pouco.
 */
val Rubik = FontFamily(
    Font(R.font.rubik)
)

val Inter = FontFamily(
    Font(R.font.inter)
)

val Esteban = FontFamily(
    Font(R.font.esteban)
)

private fun pesoPara(base: FontWeight, escuro: Boolean): FontWeight =
    if (escuro && base.weight >= 600) FontWeight(base.weight - 100) else base

private fun estilo(
    familia: FontFamily,
    peso: FontWeight,
    tamanho: Float,
    escuro: Boolean,
    espaco: Float = 0f
) = TextStyle(
    fontFamily = familia,
    fontWeight = pesoPara(peso, escuro),
    fontSize = tamanho.sp,
    letterSpacing = (espaco + if (escuro) 0.15f else 0f).sp
)

private fun escala(escuro: Boolean) = Typography(
    displayLarge = estilo(Rubik, FontWeight.Bold, 44f, escuro),
    displayMedium = estilo(Rubik, FontWeight.Bold, 32f, escuro),
    displaySmall = estilo(Rubik, FontWeight.Bold, 26f, escuro),

    headlineLarge = estilo(Rubik, FontWeight.ExtraBold, 26f, escuro),
    headlineMedium = estilo(Rubik, FontWeight.Bold, 22f, escuro),
    headlineSmall = estilo(Rubik, FontWeight.SemiBold, 20f, escuro),

    titleLarge = estilo(Esteban, FontWeight.Normal, 24f, escuro),
    titleMedium = estilo(Rubik, FontWeight.Bold, 16f, escuro),
    titleSmall = estilo(Rubik, FontWeight.SemiBold, 15f, escuro),

    bodyLarge = estilo(Inter, FontWeight.Normal, 15f, escuro),
    bodyMedium = estilo(Inter, FontWeight.Normal, 14f, escuro),
    bodySmall = estilo(Inter, FontWeight.Normal, 13f, escuro),

    labelLarge = estilo(Rubik, FontWeight.SemiBold, 13f, escuro),
    labelMedium = estilo(Inter, FontWeight.Medium, 13f, escuro),
    labelSmall = estilo(Inter, FontWeight.Medium, 11f, escuro, espaco = 0.4f)
)

private val TipografiaClara = escala(escuro = false)
private val TipografiaEscura = escala(escuro = true)

/** Segue o tema (claro/escuro). Lida dentro de uma tela, recompõe quando o tema muda. */
val Typography: Typography
    get() = if (ModoTema.escuro) TipografiaEscura else TipografiaClara

/** Texto digitado nos campos grandes (luva, sol, olhar de relance): maior que o corpo. */
val Typography.campo: TextStyle
    get() = bodyLarge.copy(fontSize = 18.sp)
