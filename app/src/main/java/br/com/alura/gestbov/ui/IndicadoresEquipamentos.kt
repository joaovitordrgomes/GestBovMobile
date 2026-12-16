package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText

/**
 * Duas pílulas lado a lado: o bastão e a balança, cada uma com o estado da conexão
 * (verde = conectado, amarelo = precisa de atenção, neutro = nunca configurado).
 * Quem passa `null` não mostra aquela pílula.
 */
@Composable
fun IndicadoresEquipamentos(
    bastao: BastaoBluetooth?,
    balanca: BalancaBluetooth?,
    modifier: Modifier = Modifier,
    /** Um embaixo do outro (janelas estreitas, como Configurações). */
    empilhar: Boolean = false
) {
    @Composable
    fun Pilulas(mod: Modifier) {
        if (bastao != null) {
            val estado by bastao.estado.collectAsStateWithLifecycle()
            PilulaEquipamento(
                nome = "Bastão",
                icone = Icons.Outlined.Sensors,
                status = estado.status,
                disponivel = bastao.disponivel,
                temSalvo = bastao.enderecoSalvo != null,
                modifier = mod
            )
        }
        if (balanca != null) {
            val estado by balanca.estado.collectAsStateWithLifecycle()
            PilulaEquipamento(
                nome = "Balança",
                icone = Icons.Outlined.Scale,
                status = estado.status,
                disponivel = balanca.disponivel,
                temSalvo = balanca.enderecoSalvo != null,
                modifier = mod
            )
        }
    }
    if (empilhar) {
        androidx.compose.foundation.layout.Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pilulas(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pilulas(Modifier.weight(1f))
        }
    }
}

@Composable
private fun PilulaEquipamento(
    nome: String,
    icone: ImageVector,
    status: StatusBastao,
    disponivel: Boolean,
    temSalvo: Boolean,
    modifier: Modifier = Modifier
) {
    val rotulo: String
    val fundo: Color
    val cor: Color
    when {
        !disponivel -> { rotulo = "Sem Bluetooth"; fundo = Surface; cor = TextSecondary }
        status == StatusBastao.CONECTADO -> { rotulo = "Conectado"; fundo = SuccessBg; cor = SuccessText }
        status == StatusBastao.CONECTANDO || status == StatusBastao.RECONECTANDO ->
            { rotulo = "Conectando…"; fundo = WarningBg; cor = WarningText }
        status == StatusBastao.BLUETOOTH_DESLIGADO ->
            { rotulo = "Bluetooth desligado"; fundo = WarningBg; cor = WarningText }
        status == StatusBastao.SEM_PERMISSAO ->
            { rotulo = "Sem permissão"; fundo = WarningBg; cor = WarningText }
        temSalvo -> { rotulo = "Desconectado"; fundo = WarningBg; cor = WarningText }
        else -> { rotulo = "Não configurado"; fundo = Surface; cor = TextSecondary }
    }
    val forma = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .background(fundo, forma)
            .border(1.dp, if (fundo == Surface) Border else fundo, forma)
            // o leitor de tela fala "Bastão: Conectado" de uma vez
            .semantics(mergeDescendants = true) { contentDescription = "$nome: $rotulo" }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(22.dp))
        Column {
            Text(
                text = nome,
                style = MaterialTheme.typography.labelLarge,
                color = cor,
                maxLines = 1
            )
            Text(
                text = rotulo,
                style = MaterialTheme.typography.labelSmall,
                color = cor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
