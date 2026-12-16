package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.spLimitado
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela

/** Quantos resultados aparecem dentro do teclado (o resto fica na lista). */
private const val MAXIMO_NO_TECLADO = 3

/** Mais que isso não ajuda a achar brinco e só enche o visor. */
private const val MAXIMO_DIGITOS = 8

/**
 * Brinco termina com [digitos]? Compara o texto do brinco e também só os números dele, então
 * "BR-01-123" aparece digitando 123 (a mesma regra da busca da lista de animais).
 */
fun brincoTerminaCom(brinco: String, digitos: String): Boolean {
    if (digitos.isEmpty()) return false
    return brinco.trim().endsWith(digitos, ignoreCase = true) ||
            brinco.filter { it.isDigit() }.endsWith(digitos)
}

/**
 * Teclado numérico grande para achar o animal pelos últimos dígitos do brinco, usável de luva:
 * teclas de 72 dp, visor grande e os primeiros resultados logo acima das teclas.
 * Cada tecla atualiza a busca da lista na hora ([onDigitos]); tocar num resultado abre a ficha.
 * [resultados] já vem filtrado pela tela (brincos que terminam com os dígitos).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TecladoFinalBrinco(
    digitos: String,
    onDigitos: (String) -> Unit,
    resultados: List<Animal>,
    onAbrirFicha: (Animal) -> Unit,
    onFechar: () -> Unit
) {
    val haptico = LocalHapticFeedback.current
    fun tecla(acao: () -> Unit) {
        haptico.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        acao()
    }

    ModalBottomSheet(
        onDismissRequest = onFechar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface
    ) {
        LetraDoAppEmJanela {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()) // celular pequeno: rola em vez de cortar
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Final do brinco", style = MaterialTheme.typography.titleMedium, color = TextSecondary)

            // visor
            Text(
                text = if (digitos.isEmpty()) "…" else "…$digitos",
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SageSurface, RoundedCornerShape(16.dp))
                    .padding(vertical = 10.dp),
                fontSize = spLimitado(44f), // já é grande: com letra grande cresce pouco
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = TextPrimary,
                maxLines = 1
            )

            Resultados(digitos, resultados, onAbrirFicha, onFechar)

            // teclas: 1 2 3 / 4 5 6 / 7 8 9 / Limpar 0 ⌫
            val linhas = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
            linhas.forEach { linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    linha.forEach { d ->
                        Tecla(Modifier.weight(1f), onClick = {
                            tecla { if (digitos.length < MAXIMO_DIGITOS) onDigitos(digitos + d) }
                        }) { Text(d, fontSize = spLimitado(32f), fontWeight = FontWeight.SemiBold, color = TextPrimary) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tecla(Modifier.weight(1f), habilitada = digitos.isNotEmpty(), onClick = { tecla { onDigitos("") } }) {
                    Text("Limpar", style = MaterialTheme.typography.titleMedium, color = AccentText)
                }
                Tecla(Modifier.weight(1f), onClick = {
                    tecla { if (digitos.length < MAXIMO_DIGITOS) onDigitos(digitos + "0") }
                }) { Text("0", fontSize = spLimitado(32f), fontWeight = FontWeight.SemiBold, color = TextPrimary) }
                Tecla(Modifier.weight(1f), habilitada = digitos.isNotEmpty(), onClick = {
                    tecla { onDigitos(digitos.dropLast(1)) }
                }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = "Apagar último dígito",
                        tint = TextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Button(
                onClick = onFechar,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
            ) {
                Text(
                    text = when {
                        digitos.isEmpty() -> "Fechar"
                        else -> "Ver na lista (${resultados.size})"
                    },
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
            }
    }
}

/** Resultado na hora: nenhum, um (destaque para abrir a ficha) ou os primeiros da lista. */
@Composable
private fun Resultados(
    digitos: String,
    resultados: List<Animal>,
    onAbrirFicha: (Animal) -> Unit,
    onFechar: () -> Unit
) {
    when {
        digitos.isEmpty() -> Text(
            "Digite os últimos números do brinco.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        resultados.isEmpty() -> Text(
            "Nenhum brinco termina em $digitos.",
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary
        )

        else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (resultados.size == 1) "1 animal" else "${resultados.size} animais",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            resultados.take(MAXIMO_NO_TECLADO).forEach { a ->
                val unico = resultados.size == 1
                val forma = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .background(if (unico) SuccessBg else Surface, forma)
                        .border(1.dp, if (unico) SuccessText else Border, forma)
                        .clickable { onFechar(); onAbrirFicha(a) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // brinco em cima, lote/pasto embaixo: lado a lado, com letra grande, o lote
                    // empurrava o brinco para fora
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            a.brinco,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (unico) SuccessText else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            listOf(a.lote, a.pasto).map { it.trim() }.filter { it.isNotEmpty() }
                                .joinToString(" · ").ifEmpty { "sem estágio" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        if (unico) "  Abrir ›" else "  ›",
                        style = MaterialTheme.typography.titleSmall,
                        color = AccentText
                    )
                }
            }
            if (resultados.size > MAXIMO_NO_TECLADO) {
                Text(
                    "e mais ${resultados.size - MAXIMO_NO_TECLADO}: digite mais um número ou veja na lista.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun Tecla(
    modifier: Modifier,
    habilitada: Boolean = true,
    onClick: () -> Unit,
    conteudo: @Composable () -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(72.dp)
            .background(if (habilitada) SageSurface else Surface, forma)
            .border(1.dp, Border, forma)
            .clickable(enabled = habilitada, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { conteudo() }
}
