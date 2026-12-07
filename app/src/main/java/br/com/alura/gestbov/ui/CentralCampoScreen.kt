package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import java.util.Locale

private data class AlertaCampo(val titulo: String, val detalhe: String, val brinco: String? = null)

/** Tela exclusiva para consultar e controlar os dispositivos de campo. */
@Composable
fun CentralCampoScreen(
    bastao: BastaoBluetooth,
    balanca: BalancaBluetooth,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier.statusBarsPadding()
) {
    val estadoBastao by bastao.estado.collectAsState()
    val estadoBalanca by balanca.estado.collectAsState()
    val pesoAoVivo by balanca.aoVivo.collectAsState()
    val ultimaLeituraBastao by bastao.ultimaComunicacao.collectAsState()
    val ultimaLeituraBalanca by balanca.ultimaComunicacao.collectAsState()

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BotaoCircular(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", onVoltar)
                Column(Modifier.weight(1f)) {
                    Text("Dispositivos", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("Conexões dos equipamentos de campo", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Bastão RFID", style = MaterialTheme.typography.titleMedium, color = AccentText)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Sensors, null, tint = AccentIcon, modifier = Modifier.size(26.dp))
                        Column(Modifier.weight(1f)) {
                            val nome = estadoBastao.nome ?: if (bastao.enderecoSalvo != null) "Dispositivo salvo" else "Nenhum dispositivo configurado"
                            Text(nome, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(statusBluetooth(estadoBastao.status), ultimaLeituraBastao?.let { "Última leitura ${tempoRelativo(it)}" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (estadoBastao.status == StatusBastao.CONECTADO) SuccessText else TextSecondary
                            )
                        }
                        BotaoBastao(bastao, compacto = true)
                    }
                    androidx.compose.material3.HorizontalDivider(color = Border)
                    Text("Balança", style = MaterialTheme.typography.titleMedium, color = AccentText)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Scale, null, tint = AccentIcon, modifier = Modifier.size(26.dp))
                        Column(Modifier.weight(1f)) {
                            val nome = estadoBalanca.nome ?: if (balanca.enderecoSalvo != null) "Dispositivo salvo" else "Nenhum dispositivo configurado"
                            Text(nome, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val pesoInfo = pesoAoVivo?.let { "Peso recebido: ${"%.1f".format(Locale.forLanguageTag("pt-BR"), it.kg)} kg" }
                            val comunicacao = ultimaLeituraBalanca?.let { "Última comunicação ${tempoRelativo(it)}" }
                            Text(
                                listOfNotNull(statusBluetooth(estadoBalanca.status), pesoInfo, comunicacao).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (estadoBalanca.status == StatusBastao.CONECTADO) SuccessText else TextSecondary
                            )
                        }
                        BotaoBalanca(balanca, compacto = true)
                    }
                    Text(
                        "A informação de bateria não é fornecida pelo protocolo destes dispositivos.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

/** Alertas operacionais ficam em uma tela própria, sem misturar com os controles Bluetooth. */
@Composable
fun AlertasScreen(
    animais: List<Animal>,
    carencias: Map<String, String>,
    errosAnimais: Map<Long, String>,
    pendentesAnimais: Int,
    pendentesAplicacoes: Int,
    pendentesPesagens: Int,
    online: Boolean,
    erroSincronizacao: String?,
    bastao: BastaoBluetooth,
    balanca: BalancaBluetooth,
    onSincronizar: () -> Unit,
    onAbrirFicha: (Animal) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier.statusBarsPadding()
) {
    val estadoBastao by bastao.estado.collectAsState()
    val estadoBalanca by balanca.estado.collectAsState()
    val alertas = buildList {
        animais.filter { it.remotoId?.let(carencias::containsKey) == true }.forEach { animal ->
            val ate = animal.remotoId?.let(carencias::get)
            add(AlertaCampo("Animal em carência", "Período de carência até ${ate ?: "data não informada"}.", animal.brinco))
        }
        errosAnimais.forEach { (id, motivo) ->
            val animal = animais.firstOrNull { it.id == id }
            add(AlertaCampo("Cadastro recusado na sincronização", motivo, animal?.brinco))
        }
        if (!online) add(AlertaCampo("Sem conexão com a internet", "As operações permanecem salvas no aparelho e aguardam sincronização."))
        if (erroSincronizacao != null) add(AlertaCampo("Falha na sincronização", erroSincronizacao))
        if (bastao.disponivel && bastao.enderecoSalvo != null && estadoBastao.status != StatusBastao.CONECTADO) {
            add(AlertaCampo("Bastão RFID desconectado", estadoBastao.mensagem ?: "O bastão salvo não está conectado."))
        }
        if (balanca.disponivel && balanca.enderecoSalvo != null && estadoBalanca.status != StatusBastao.CONECTADO) {
            add(AlertaCampo("Balança desconectada", estadoBalanca.mensagem ?: "A balança salva não está conectada."))
        }
        if (pendentesAnimais + pendentesAplicacoes + pendentesPesagens > 0) {
            val itens = listOfNotNull(
                pendentesAnimais.takeIf { it > 0 }?.let { "$it animais" },
                pendentesAplicacoes.takeIf { it > 0 }?.let { "$it aplicações" },
                pendentesPesagens.takeIf { it > 0 }?.let { "$it pesagens" }
            )
            add(AlertaCampo("Operações aguardando envio", "${itens.joinToString(", ")} aguardando sincronização."))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BotaoCircular(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", onVoltar)
                Column(Modifier.weight(1f)) {
                    Text("Alertas", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("Avisos importantes da operação", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Text(alertas.size.toString(), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            }
        }

        if (alertas.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = SageSurface), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.CloudUpload, null, tint = SuccessText)
                        Column {
                            Text("Tudo em ordem", style = MaterialTheme.typography.titleSmall, color = SuccessText)
                            Text("Nenhum alerta operacional no momento.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        } else {
            items(alertas) { alerta ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = WarningBg),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(alerta.titulo, style = MaterialTheme.typography.titleSmall, color = WarningText)
                        Text(alerta.detalhe, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        alerta.brinco?.let { brinco ->
                            val animal = animais.firstOrNull { it.brinco.equals(brinco, true) }
                            if (animal != null) TextButton(onClick = { onAbrirFicha(animal) }) {
                                Text("Abrir ficha · $brinco", color = AccentText)
                            } else Text("Brinco: $brinco", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                    }
                }
            }
        }

        if (pendentesAnimais + pendentesAplicacoes + pendentesPesagens > 0) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Surface), border = androidx.compose.foundation.BorderStroke(1.dp, Border), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(if (online) Icons.Outlined.CloudUpload else Icons.Outlined.CloudOff, null, tint = AccentIcon)
                        Column(Modifier.weight(1f)) {
                            Text("Sincronização", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("$pendentesAnimais animais · $pendentesAplicacoes aplicações · $pendentesPesagens pesagens", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = onSincronizar, enabled = online) { Text("Enviar", color = AccentText) }
                    }
                }
            }
        }
    }
}

private fun statusBluetooth(status: StatusBastao): String = when (status) {
    StatusBastao.CONECTADO -> "Conectado"
    StatusBastao.CONECTANDO -> "Conectando…"
    StatusBastao.RECONECTANDO -> "Reconectando…"
    StatusBastao.BLUETOOTH_DESLIGADO -> "Bluetooth desligado"
    StatusBastao.SEM_PERMISSAO -> "Permissão necessária"
    StatusBastao.DESCONECTADO -> "Desconectado"
}

private fun tempoRelativo(millis: Long): String {
    val segundos = ((System.currentTimeMillis() - millis).coerceAtLeast(0L) / 1_000L)
    return when {
        segundos < 5 -> "agora"
        segundos < 60 -> "há ${segundos}s"
        segundos < 3_600 -> "há ${segundos / 60} min"
        else -> "há ${segundos / 3_600} h"
    }
}
