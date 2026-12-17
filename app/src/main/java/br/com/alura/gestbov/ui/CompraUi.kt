package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import br.com.alura.gestbov.ui.theme.spLimitado

/** "CP-0012 · Fornecedor X · 16/12" */
private fun CompraResumo.linha(): String =
    listOfNotNull(rotulo, fornecedor, dataCurta).joinToString(" · ")

/** "Faltam 28 de 40", "12 cadastrados"... (soma os que ainda estão só no celular). */
private fun CompraResumo.andamento(noCelular: Int): String {
    val total = cadastrados + noCelular
    val faltam = faltam(noCelular)
    return when {
        prevista == null -> if (total == 1) "1 cadastrado" else "$total cadastrados"
        acimaDoPrevisto(noCelular) -> "$total de $prevista: passou do previsto"
        faltam == 0 -> "Compra completa: $total de $prevista"
        else -> "Faltam $faltam de $prevista"
    }
}

/**
 * Topo do cadastro: de qual compra são os animais. Com compra, o preço de cada um a base
 * calcula, e o contador mostra quantos faltam chegar.
 */
@Composable
fun CartaoCompra(
    compra: CompraResumo?,
    noCelular: Int,
    atualizada: Boolean,
    temCompras: Boolean,
    onEscolher: () -> Unit,
    onTirar: () -> Unit,
    /** "Quebra de transporte: 3,2% ..." (null = sem dados para calcular). */
    quebra: String? = null
) {
    val forma = RoundedCornerShape(16.dp)
    if (compra == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(forma)
                .border(1.dp, Border, forma)
                .clickable(enabled = temCompras, onClick = onEscolher)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Compra", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    if (temCompras) "Sem compra. Animal comprado? Escolha a compra lançada no site."
                    else "Nenhuma compra lançada no site (ou sem internet para buscar).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (temCompras) TextButton(onClick = onEscolher, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Escolher", color = AccentText)
            }
        }
        return
    }
    val completa = compra.faltam(noCelular) == 0 && !compra.acimaDoPrevisto(noCelular)
    val acima = compra.acimaDoPrevisto(noCelular)
    val (fundo, cor) = when {
        acima -> WarningBg to WarningText
        completa -> SuccessBg to SuccessText
        else -> SageSurface to TextPrimary
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(fundo, forma)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(compra.linha(), style = MaterialTheme.typography.titleSmall, color = TextSecondary)
        Text(
            compra.andamento(noCelular),
            fontSize = spLimitado(24f),
            fontWeight = FontWeight.Bold,
            color = cor
        )
        quebra?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
        if (compra.exigePeso) {
            Text("Compra por kg/@: o peso de entrada é obrigatório.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        if (!atualizada) {
            Text(
                "Sem internet: contagem da última vez que o celular falou com a base.",
                style = MaterialTheme.typography.bodySmall,
                color = WarningText
            )
        }
        LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onEscolher, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("Trocar compra", color = AccentText)
            }
            TextButton(onClick = onTirar, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("Sem compra", color = TextSecondary)
            }
        }
    }
}

/** Lista das compras que ainda recebem animais (com "mostrar todas" para as outras). */
@Composable
fun EscolherCompraDialog(
    compras: List<CompraResumo>,
    noCelular: Map<String, Int>,
    hoje: String,
    atual: String?,
    onEscolher: (CompraResumo?) -> Unit,
    onFechar: () -> Unit
) {
    var todas by remember { mutableStateOf(false) }
    val abertas = compras.filter { it.aberta(noCelular[it.id] ?: 0, hoje) }
    val lista = if (todas || abertas.isEmpty()) compras else abertas
    AlertDialogPadrao(
        onDismissRequest = onFechar,
        title = { Text("De qual compra são os animais?") },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (lista.isEmpty()) Text("Nenhuma compra lançada no site.", color = TextSecondary)
                lista.forEach { c ->
                    val escolhida = c.id == atual
                    val forma = RoundedCornerShape(14.dp)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(forma)
                            .background(if (escolhida) SageSurface else Surface)
                            .border(1.dp, Border, forma)
                            .clickable { onEscolher(c) }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            c.linha(),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (escolhida) AccentText else TextPrimary
                        )
                        Text(c.andamento(noCelular[c.id] ?: 0), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                if (!todas && abertas.isNotEmpty() && abertas.size < compras.size) {
                    TextButton(onClick = { todas = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Mostrar também as completas (${compras.size - abertas.size})", color = AccentText)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
        dismissButton = { TextButton(onClick = { onEscolher(null) }) { Text("Sem compra") } }
    )
}
