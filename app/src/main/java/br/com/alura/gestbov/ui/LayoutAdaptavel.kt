package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.letraGrande

/**
 * Peças de layout que se ajustam à letra grande (ver theme/LetraGrande.kt).
 *
 * [LinhaOuColuna]: itens lado a lado que, com letra grande, passam a ficar um embaixo do
 * outro, cada um com a largura toda. Dentro dele, use `Modifier.parte()` em cada item no lugar
 * de `Modifier.weight(1f)`: vira weight na linha e fillMaxWidth na coluna.
 *
 * [LinhaQuebravel]: botões ou chips em sequência. Com letra normal é igual a uma Row; quando
 * não cabem, o que sobra desce para a linha de baixo em vez de espremer ou cortar o texto.
 */
interface LinhaOuColunaScope {
    /** Peso na linha (dividindo a largura); largura toda quando empilhado. */
    fun Modifier.parte(peso: Float = 1f): Modifier
}

private class EscopoLinha(private val row: RowScope, private val mesmaAltura: Boolean) : LinhaOuColunaScope {
    override fun Modifier.parte(peso: Float): Modifier = with(row) {
        this@parte.weight(peso).let { if (mesmaAltura) it.fillMaxHeight() else it }
    }
}

private object EscopoColuna : LinhaOuColunaScope {
    override fun Modifier.parte(peso: Float): Modifier = this.fillMaxWidth()
}

@Composable
fun LinhaOuColuna(
    modifier: Modifier = Modifier,
    espaco: Dp = 10.dp,
    /** Na linha, todos os itens com a altura do mais alto (cartões). */
    mesmaAltura: Boolean = false,
    empilhar: Boolean = letraGrande(),
    alinhamentoVertical: Alignment.Vertical = Alignment.Top,
    conteudo: @Composable LinhaOuColunaScope.() -> Unit
) {
    if (empilhar) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(espaco)
        ) { EscopoColuna.conteudo() }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .then(if (mesmaAltura) Modifier.height(IntrinsicSize.Max) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(espaco),
            verticalAlignment = alinhamentoVertical
        ) { EscopoLinha(this, mesmaAltura).conteudo() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinhaQuebravel(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(4.dp),
    conteudo: @Composable () -> Unit
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement
    ) { conteudo() }
}
