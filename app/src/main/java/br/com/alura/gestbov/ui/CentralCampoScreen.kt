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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import java.util.Locale

/** Tela exclusiva para consultar e controlar os dispositivos de campo. */
@Composable
fun CentralCampoScreen(
    bastao: BastaoBluetooth,
    balanca: BalancaBluetooth,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier.statusBarsPadding()
) {
    val estadoBastao by bastao.estado.collectAsStateWithLifecycle()
    val estadoBalanca by balanca.estado.collectAsStateWithLifecycle()
    val pesoAoVivo by balanca.aoVivo.collectAsStateWithLifecycle()
    val ultimaLeituraBastao by bastao.ultimaComunicacao.collectAsStateWithLifecycle()
    val ultimaLeituraBalanca by balanca.ultimaComunicacao.collectAsStateWithLifecycle()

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
                modifier = Modifier.alvoTour("central.equipamentos"),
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
    eventos: List<br.com.alura.gestbov.data.Evento> = emptyList(),
    onSincronizar: () -> Unit,
    onAbrirFicha: (Animal) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier.statusBarsPadding()
) {
    val estadoBastao by bastao.estado.collectAsStateWithLifecycle()
    val estadoBalanca by balanca.estado.collectAsStateWithLifecycle()
    val alertas = montarAlertas(
        animais, carencias, errosAnimais,
        pendentesAnimais, pendentesAplicacoes, pendentesPesagens,
        online, erroSincronizacao,
        bastao, estadoBastao, balanca, estadoBalanca,
        eventos
    )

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
                    Text(
                        text = when (val n = alertas.quePedemAtencao()) {
                            0 -> "Nada pedindo atenção"
                            1 -> "1 pede atenção"
                            else -> "$n pedem atenção"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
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
                CardAlerta(alerta, animais, onAbrirFicha)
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
                        TextButton(onClick = onSincronizar, enabled = online, modifier = Modifier.heightIn(min = 48.dp)) { Text("Enviar", color = AccentText) }
                    }
                }
            }
        }
    }
}

/** Cor, ícone e rótulo falado de cada gravidade (a cor nunca é a única pista). */
private data class EstiloAlerta(val fundo: Color, val cor: Color, val icone: ImageVector, val rotulo: String)

@Composable
private fun estiloDe(g: Gravidade): EstiloAlerta = when (g) {
    Gravidade.CRITICA -> EstiloAlerta(DangerBg, DangerText, Icons.Outlined.Error, "Urgente")
    Gravidade.ATENCAO -> EstiloAlerta(WarningBg, WarningText, Icons.Outlined.Warning, "Atenção")
    Gravidade.INFO -> EstiloAlerta(SageSurface, AccentText, Icons.Outlined.Info, "Informação")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardAlerta(alerta: AlertaCampo, animais: List<Animal>, onAbrirFicha: (Animal) -> Unit) {
    val estilo = estiloDe(alerta.gravidade)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = estilo.fundo),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${estilo.rotulo}: ${alerta.titulo}"
                }
            ) {
                Icon(estilo.icone, contentDescription = null, tint = estilo.cor, modifier = Modifier.size(20.dp))
                Text(alerta.titulo, style = MaterialTheme.typography.titleSmall, color = estilo.cor)
            }
            Text(alerta.detalhe, style = MaterialTheme.typography.bodySmall, color = TextPrimary)

            if (alerta.animais.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    alerta.animais.forEach { item ->
                        val texto = item.ate?.let { "${item.animal.brinco} · até ${it.dataCarenciaBr()}" } ?: item.animal.brinco
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .background(Surface, RoundedCornerShape(12.dp))
                                .border(1.dp, Border, RoundedCornerShape(12.dp))
                                .clickable(onClickLabel = "Abrir ficha de ${item.animal.brinco}") { onAbrirFicha(item.animal) }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(texto, style = MaterialTheme.typography.labelLarge, color = AccentText)
                        }
                    }
                }
            }

            alerta.brinco?.let { brinco ->
                val animal = animais.firstOrNull { it.brinco.equals(brinco, true) }
                if (animal != null) TextButton(onClick = { onAbrirFicha(animal) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Abrir ficha · $brinco", color = AccentText)
                } else Text("Brinco: $brinco", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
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