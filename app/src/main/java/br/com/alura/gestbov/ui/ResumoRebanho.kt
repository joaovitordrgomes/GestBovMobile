package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.letraGrande
import br.com.alura.gestbov.ui.theme.spLimitado
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Mesma janela do filtro "Sem pesagem há 30+ dias" da lista de animais. */
const val DIAS_ALERTA_PESAGEM = 30

/**
 * Números da tela inicial.
 *
 * @property totalAnimais animais do rebanho (ativos no aparelho).
 * @property emCarencia animais do rebanho que ainda estão em carência.
 * @property diasDesdeUltimaPesagem dias corridos desde a pesagem mais recente da
 * fazenda; null = nenhuma pesagem registrada.
 */
data class ResumoRebanho(
    val totalAnimais: Int = 0,
    val emCarencia: Int = 0,
    val diasDesdeUltimaPesagem: Int? = null
)

/**
 * Calcula o resumo a partir do que o ViewModel já expõe.
 *
 * - Carência: conta só quem ainda está no rebanho (o mapa vem da base e pode
 *   guardar ids de animais que saíram entre uma sincronização e outra).
 * - Última pesagem: dia civil local, não 24h corridas (pesou ontem às 18h = "há 1 dia").
 */
fun calcularResumo(
    animais: List<Animal>,
    carencias: Map<String, String>,
    eventos: List<Evento>,
    agora: Long = System.currentTimeMillis(),
    zona: ZoneId = ZoneId.systemDefault()
): ResumoRebanho {
    val idsNoRebanho = animais.mapNotNull { it.remotoId }.toHashSet()
    val emCarencia = carencias.keys.count { it in idsNoRebanho }

    val ultima = eventos.asSequence()
        .filter { it.tipo == TipoEvento.PESAGEM }
        .maxOfOrNull { it.dataHora }
    val dias = ultima?.let {
        val dia = Instant.ofEpochMilli(it).atZone(zona).toLocalDate()
        val hoje = Instant.ofEpochMilli(agora).atZone(zona).toLocalDate()
        // data no futuro (relógio do aparelho errado) não vira número negativo
        ChronoUnit.DAYS.between(dia, hoje).toInt().coerceAtLeast(0)
    }
    return ResumoRebanho(animais.size, emCarencia, dias)
}

/** "128 animais" / "1 animal". */
fun textoAnimais(n: Int) = "$n ${if (n == 1) "animal" else "animais"}"

/** "3 em carência" (invariável). */
fun textoCarencia(n: Int) = "$n em carência"

/** "última pesagem hoje" / "…ontem" / "…há 12 dias" / "sem pesagens". */
fun textoUltimaPesagem(dias: Int?) = when (dias) {
    null -> "sem pesagens"
    0 -> "última pesagem hoje"
    1 -> "última pesagem ontem"
    else -> "última pesagem há $dias dias"
}

/**
 * Faixa com os três números logo abaixo da saudação. Cada tile mostra o número
 * grande e o rótulo embaixo ("128" + "animais"). Carência > 0 e pesagem antiga
 * (ou inexistente) ganham o tom de aviso usado na faixa de conexão.
 */
@Composable
fun ResumoRebanhoRow(
    resumo: ResumoRebanho,
    modifier: Modifier = Modifier
) {
    val dias = resumo.diasDesdeUltimaPesagem
    val pesagemAtrasada = dias == null || dias >= DIAS_ALERTA_PESAGEM
    // Letra grande: continua uma linha só (empilhar deixava a tela inicial comprida demais);
    // os textos ficam curtos e o número cresce pouco (ver TileResumo)
    val grande = letraGrande()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(if (grande) 8.dp else 10.dp)
    ) {
        TileResumo(
            numero = resumo.totalAnimais.toString(),
            rotulo = if (resumo.totalAnimais == 1) "animal" else "animais",
            descricao = textoAnimais(resumo.totalAnimais),
            modifier = Modifier.weight(1f)
        )
        TileResumo(
            numero = resumo.emCarencia.toString(),
            rotulo = if (grande) "carência" else "em carência",
            descricao = textoCarencia(resumo.emCarencia),
            alerta = resumo.emCarencia > 0,
            modifier = Modifier.weight(1f)
        )
        TileResumo(
            numero = when {
                dias == null -> "—"
                dias == 0 -> "hoje"
                dias == 1 -> "ontem"
                grande -> "$dias"          // "12" + "dias sem pesar": "12 dias" não cabia
                else -> "$dias dias"
            },
            rotulo = when {
                dias == null || dias <= 1 -> if (grande) "pesagem" else "última pesagem"
                grande -> "dias sem pesar"
                else -> "desde a última pesagem"
            },
            descricao = textoUltimaPesagem(dias),
            alerta = pesagemAtrasada,
            modifier = Modifier.weight(1.15f)
        )
    }
}

@Composable
private fun TileResumo(
    numero: String,
    rotulo: String,
    descricao: String,
    modifier: Modifier = Modifier,
    alerta: Boolean = false
) {
    val forma = RoundedCornerShape(18.dp)
    val fundo: Color = if (alerta) WarningBg else Surface
    val corNumero: Color = if (alerta) WarningText else AccentText
    val corRotulo: Color = if (alerta) WarningText else TextSecondary
    val grande = letraGrande()

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(fundo, forma)
            .border(1.dp, Border, forma)
            // o leitor de tela fala a frase inteira ("3 em carência"), não "3" e "em carência"
            .semantics(mergeDescendants = true) { contentDescription = descricao }
            .padding(horizontal = if (grande) 10.dp else 14.dp, vertical = if (grande) 10.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = numero,
            style = MaterialTheme.typography.headlineMedium,
            // o número cresce só até 1,15: com 1,5 "1248" já não cabia no terço da tela
            fontSize = spLimitado(22f),
            lineHeight = spLimitado(28f),
            color = corNumero,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = rotulo,
            style = MaterialTheme.typography.labelMedium,
            lineHeight = 15.sp,
            color = corRotulo,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
