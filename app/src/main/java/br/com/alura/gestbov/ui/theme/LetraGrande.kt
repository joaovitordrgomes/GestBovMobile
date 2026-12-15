package br.com.alura.gestbov.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Letra grande sem quebrar a tela.
 *
 * O tamanho escolhido em "Aparência" multiplica o do sistema. Sem teto, "Muito grande" (1,3)
 * com o celular também em letra grande (1,3) dava 1,69: os cartões lado a lado cortavam texto,
 * o brinco grande virava "BR01…" e botões ficavam espremidos.
 *
 * Regras usadas nas telas:
 *  - [escalaLetraEfetiva]: teto de [ESCALA_MAXIMA] para a soma app × sistema (se o próprio
 *    sistema já passar disso, vale o do sistema: acessibilidade do Android manda);
 *  - [letraGrande]: a partir de [LIMITE_LETRA_GRANDE] o que fica lado a lado passa a ser
 *    empilhado (LinhaOuColuna) e cartões viram linha (ícone à esquerda);
 *  - [spLimitado]: números e brincos que já são enormes (visor da balança, brinco lido)
 *    crescem só até [ESCALA_MAXIMA_NUMEROS], para continuar cabendo numa linha.
 */
const val ESCALA_MAXIMA = 1.5f
const val LIMITE_LETRA_GRANDE = 1.25f
const val ESCALA_MAXIMA_NUMEROS = 1.15f

/** Escala final da letra a partir da do sistema e da escolhida no app. */
fun escalaLetraEfetiva(sistema: Float, app: Float): Float =
    minOf(sistema * app, maxOf(sistema, ESCALA_MAXIMA))

/** true quando a letra está grande o bastante para empilhar o que fica lado a lado. */
@Composable
@ReadOnlyComposable
fun letraGrande(): Boolean = LocalDensity.current.fontScale >= LIMITE_LETRA_GRANDE

/**
 * Tamanho em sp que acompanha a letra grande só até [maximo]. Use em textos que já são
 * gigantes por natureza (ex.: 56 sp do peso), para não estourarem a largura da tela.
 */
@Composable
@ReadOnlyComposable
fun spLimitado(valor: Float, maximo: Float = ESCALA_MAXIMA_NUMEROS): TextUnit {
    val escala = LocalDensity.current.fontScale
    return if (escala <= maximo) valor.sp else (valor * maximo / escala).sp
}

/** Mesmo que [spLimitado], partindo de um TextUnit do tema (ex.: displayLarge.fontSize). */
@Composable
@ReadOnlyComposable
fun spLimitado(valor: TextUnit, maximo: Float = ESCALA_MAXIMA_NUMEROS): TextUnit =
    spLimitado(valor.value, maximo)

/**
 * Diálogos e folhas inferiores abrem numa janela própria do Android, que volta para a letra
 * do SISTEMA e perde a escolhida em "Aparência" (no Samsung o texto do "Desfazer" ficava bem
 * menor que o resto do app). Envolver o conteúdo da janela com isto devolve a letra do app.
 * Só usar DENTRO de diálogo/folha: fora deles a letra do app já está aplicada.
 */
@Composable
fun LetraDoAppEmJanela(conteudo: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(d.density, escalaLetraEfetiva(d.fontScale, Aparencia.escalaFonte)),
        content = conteudo
    )
}
