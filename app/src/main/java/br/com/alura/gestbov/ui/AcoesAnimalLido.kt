package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.InfoBg
import br.com.alura.gestbov.ui.theme.InfoText
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.letraGrande
import br.com.alura.gestbov.ui.theme.spLimitado

/** O que fazer com o animal lido pelo bastão na tela inicial. */
enum class AcaoAnimalLido(val titulo: String, val descricao: String, val icone: ImageVector) {
    FICHA("Abrir ficha", "Dados, histórico e edição", Icons.Outlined.Description),
    PESAR("Pesar", "Abre a pesagem já com ele", Icons.Outlined.Scale),
    MANEJO("Manejo sanitário", "Aplicar vacina ou remédio nele", Icons.Outlined.HealthAndSafety),
    MOVER("Mover de estágio ou pasto", "Começa a lista com ele", Icons.Outlined.SwapHoriz),
    ANOTACAO("Anotação de campo", "Registrar algo sobre ele", Icons.Outlined.EditNote)
}

/** As ações que este perfil vê na janela do animal lido. */
fun acoesDoPerfil(perfil: PerfilTelas): List<AcaoAnimalLido> = AcaoAnimalLido.entries.filter {
    when (it) {
        AcaoAnimalLido.FICHA -> true
        AcaoAnimalLido.PESAR -> perfil.pesagem
        AcaoAnimalLido.MANEJO -> perfil.manejo
        AcaoAnimalLido.MOVER -> perfil.mover
        AcaoAnimalLido.ANOTACAO -> perfil.anotacoes
    }
}

/**
 * Passou o bastão na tela inicial: mostra o animal e o peão escolhe o que fazer.
 * Ler outro brinco com a folha aberta troca o animal (quem chama atualiza [animal]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcoesAnimalLidoSheet(
    animal: Animal,
    /** Etiquetas de carência, pesagem, anotação... ([avisosDoAnimal]). */
    avisos: List<AvisoAnimal> = emptyList(),
    /** Só as ações que o cargo usa (ver [PerfilTelas]). */
    acoes: List<AcaoAnimalLido> = AcaoAnimalLido.entries,
    onEscolher: (AcaoAnimalLido) -> Unit,
    onFechar: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onFechar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface
    ) {
        LetraDoAppEmJanela {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Cabecalho(animal)
                if (avisos.isNotEmpty()) Etiquetas(avisos)
                acoes.forEach { acao ->
                    OpcaoAcao(acao) { onEscolher(acao) }
                }
                Text(
                    "Passe o bastão em outro animal para trocar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
                TextButton(
                    onClick = onFechar,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Fechar", color = AccentText) }
            }
        }
    }
}

@Composable
private fun Cabecalho(animal: Animal) {
    val detalhes = buildList {
        animal.lote.trim().takeIf { it.isNotEmpty() }?.let { add(br.com.alura.gestbov.data.rotuloEstagio(it)) }
        animal.pasto.trim().takeIf { it.isNotEmpty() }?.let { add("Pasto $it") }
        animal.pesoAtual?.let { add("${"%.0f".format(it)} kg") }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageSurface, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text("Animal lido", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        Text(
            text = "Brinco ${animal.brinco}",
            fontSize = spLimitado(26f),
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        animal.nome.trim().takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (detalhes.isNotEmpty()) {
            Text(
                detalhes.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 3
            )
        }
    }
}

@Composable
private fun OpcaoAcao(acao: AcaoAnimalLido, onClick: () -> Unit) {
    val grande = letraGrande()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(SageSurface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(acao.icone, contentDescription = null, tint = AccentText, modifier = Modifier.size(26.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                acao.titulo,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                acao.descricao,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = if (grande) 3 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = TextSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Etiquetas(avisos: List<AvisoAnimal>) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        avisos.forEach { aviso ->
            val (fundo, cor, icone) = when (aviso.nivel) {
                NivelAviso.PERIGO -> Triple(DangerBg, DangerText, Icons.Outlined.ErrorOutline)
                NivelAviso.ATENCAO -> Triple(WarningBg, WarningText, Icons.Outlined.WarningAmber)
                NivelAviso.INFO -> Triple(InfoBg, InfoText, Icons.Outlined.Info)
            }
            Row(
                modifier = Modifier
                    .background(fundo, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(18.dp))
                Text(
                    aviso.texto,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (aviso.nivel == NivelAviso.INFO) FontWeight.Normal else FontWeight.SemiBold,
                    color = cor
                )
            }
        }
    }
}
