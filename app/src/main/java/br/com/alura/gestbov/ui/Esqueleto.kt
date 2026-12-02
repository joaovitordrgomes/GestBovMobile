package br.com.alura.gestbov.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.Surface

/**
 * Opacidade que pulsa (0,35 ↔ 0,9): o "brilho" do esqueleto. Uma transição infinita
 * só existe enquanto o esqueleto está na tela; quando os dados chegam, ela some junto.
 */
@Composable
private fun brilhoEsqueleto(): Float {
    val transicao = rememberInfiniteTransition(label = "esqueleto")
    val brilho by transicao.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "brilho"
    )
    return brilho
}

@Composable
private fun Barra(largura: Float, altura: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth(largura)
            .height(altura.dp)
            .background(Border, RoundedCornerShape(6.dp))
    )
}

/** Linhas simples (título + detalhe), para listas dentro de um card (ex.: histórico sanitário). */
@Composable
fun EsqueletoLinhas(quantidade: Int = 3, modifier: Modifier = Modifier) {
    val brilho = brilhoEsqueleto()
    Column(
        modifier = modifier.fillMaxWidth().alpha(brilho),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        repeat(quantidade) { i ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Barra(if (i % 2 == 0) 0.55f else 0.45f, 14)
                Barra(0.8f, 11)
            }
        }
    }
}

/** Cartões com ícone (mesmo formato das linhas do histórico da fazenda). */
@Composable
fun EsqueletoCartoes(quantidade: Int = 6, modifier: Modifier = Modifier) {
    val brilho = brilhoEsqueleto()
    val forma = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier.fillMaxWidth().alpha(brilho),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(quantidade) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Surface, forma)
                    .border(1.dp, Border, forma)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(40.dp).background(Border, RoundedCornerShape(12.dp)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Barra(0.6f, 14)
                    Barra(0.85f, 11)
                }
                Box(Modifier.width(36.dp).height(12.dp).background(Border, RoundedCornerShape(6.dp)))
            }
        }
    }
}
