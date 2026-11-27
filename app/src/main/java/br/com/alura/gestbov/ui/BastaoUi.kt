package br.com.alura.gestbov.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import androidx.core.app.ActivityCompat
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import android.content.ContextWrapper
import android.content.Context
import android.app.Activity

/**
 * Recebe cada brinco lido enquanto esta tela estiver na composição.
 * Saiu da tela → o LaunchedEffect é cancelado → a tela para de ouvir.
 * rememberUpdatedState: o callback mais novo é usado sem reiniciar a coleta
 * (senão cada recomposição recriaria o collect e poderia perder leitura).
 */
@Composable
fun OuvirBastao(bastao: BastaoBluetooth?, aoLer: (String) -> Unit) {
    if (bastao == null) return
    val callback by rememberUpdatedState(aoLer)
    val haptico = LocalHapticFeedback.current
    LaunchedEffect(bastao) {
        bastao.leituras.collect { codigo ->
            haptico.performHapticFeedback(HapticFeedbackType.LongPress) // peão sente que leu
            callback(codigo)
        }
    }
}

/** Pílula de status no cabeçalho; tocar abre a folha de conexão. */
@Composable
fun BotaoBastao(bastao: BastaoBluetooth?, modifier: Modifier = Modifier) {
    if (bastao == null || !bastao.disponivel) return
    val estado by bastao.estado.collectAsState()
    var aberto by rememberSaveable { mutableStateOf(false) }

    IndicadorBastao(estado = estado, onClick = { aberto = true }, modifier = modifier)

    if (aberto) {
        ConexaoBastaoSheet(bastao = bastao, estado = estado, onDismiss = { aberto = false })
    }
}

private data class Visual(val texto: String, val fundo: Color, val cor: Color)

private fun EstadoBastao.visual(): Visual = when (status) {
    StatusBastao.CONECTADO -> Visual("Bastão", SuccessBg, SuccessText)
    StatusBastao.CONECTANDO, StatusBastao.RECONECTANDO -> Visual("Conectando…", WarningBg, WarningText)
    StatusBastao.BLUETOOTH_DESLIGADO -> Visual("BT desligado", WarningBg, WarningText)
    StatusBastao.SEM_PERMISSAO, StatusBastao.DESCONECTADO -> Visual("Bastão", Surface, TextSecondary)
}

@Composable
private fun IndicadorBastao(estado: EstadoBastao, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val v = estado.visual()
    val forma = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .background(v.fundo, forma)
            .border(1.dp, if (v.fundo == Surface) Border else v.fundo, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = when (estado.status) {
                StatusBastao.CONECTADO -> Icons.Outlined.BluetoothConnected
                StatusBastao.BLUETOOTH_DESLIGADO -> Icons.Outlined.BluetoothDisabled
                else -> Icons.Outlined.Bluetooth
            },
            contentDescription = null,
            tint = v.cor,
            modifier = Modifier.size(18.dp)
        )
        Text(v.texto, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = v.cor, maxLines = 1)
        // bolinha: verde = pronto para ler
        Box(
            Modifier
                .size(8.dp)
                .background(
                    if (estado.status == StatusBastao.CONECTADO) SuccessText else Border,
                    CircleShape
                )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConexaoBastaoSheet(
    bastao: BastaoBluetooth,
    estado: EstadoBastao,
    onDismiss: () -> Unit
) {
    // "versao" muda → a lista de pareados é lida de novo (depois de permitir, ligar BT, voltar das config.)
    var versao by remember { mutableIntStateOf(0) }
    val temPermissao = remember(versao, estado.status) { bastao.temPermissao() }
    val ligado = remember(versao, estado.status) { bastao.bluetoothLigado() }
    val pareados = remember(versao, temPermissao, ligado) { bastao.pareados() }

    // Depois de recusar (normalmente 2x), o Android não mostra mais o pedido: o botão
    // ficava sem fazer nada. Aí o único caminho é a tela de permissões do app.
    val contexto = LocalContext.current
    var bloqueadoPeloSistema by remember { mutableStateOf(false) }

    // Android 12+: BLUETOOTH_CONNECT é permissão de execução (o usuário aceita na hora)
    val pedirPermissao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        val activity = contexto.activityOuNull()
        bloqueadoPeloSistema = !concedida && activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity, Manifest.permission.BLUETOOTH_CONNECT
                )
        versao++
    }

    val abrirPermissoesDoApp = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { versao++ } // voltou: talvez tenha liberado

    val ligarBluetooth = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { versao++ }

    val abrirConfiguracoes = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { versao++ } // voltou das configurações: talvez tenha pareado

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Bastão leitor", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkGreen)

            LinhaStatus(estado)

            when {
                !temPermissao && bloqueadoPeloSistema -> {
                    Text(
                        "A permissão de Bluetooth foi recusada. Para usar o bastão, abra as " +
                                "configurações do app, toque em Permissões > Dispositivos por perto " +
                                "e escolha Permitir.",
                        fontSize = 14.sp, color = TextPrimary
                    )
                    BotaoPrincipal("Abrir configurações do app") {
                        runCatching {
                            abrirPermissoesDoApp.launch(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", contexto.packageName, null)
                                )
                            )
                        }
                    }
                }

                !temPermissao -> {
                    Text(
                        "O app precisa da permissão de Bluetooth para falar com o bastão.",
                        fontSize = 14.sp, color = TextPrimary
                    )
                    BotaoPrincipal("Permitir Bluetooth") {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            pedirPermissao.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                    }
                }

                !ligado -> {
                    Text("O Bluetooth do celular está desligado.", fontSize = 14.sp, color = TextPrimary)
                    BotaoPrincipal("Ligar Bluetooth") {
                        runCatching {
                            ligarBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                        }
                    }
                }

                else -> {
                    if (estado.status != StatusBastao.DESCONECTADO &&
                        estado.status != StatusBastao.SEM_PERMISSAO
                    ) {
                        OutlinedButton(
                            onClick = { bastao.desconectar() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Border)
                        ) { Text("Desconectar", color = TextPrimary) }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "APARELHOS PAREADOS",
                            modifier = Modifier.weight(1f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                            color = DarkGreen
                        )
                        TextButton(onClick = { versao++ }) {
                            Icon(Icons.Outlined.Refresh, null, tint = PrimaryGreen, modifier = Modifier.size(18.dp))
                            Text(" Atualizar", color = PrimaryGreen, fontSize = 13.sp)
                        }
                    }

                    if (pareados.isEmpty()) {
                        Text("Nenhum aparelho pareado.", fontSize = 14.sp, color = TextSecondary)
                    }

                    pareados.forEach { d ->
                        val ehAtual = d.endereco == bastao.enderecoSalvo &&
                            estado.status != StatusBastao.DESCONECTADO
                        val forma = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (ehAtual) SageGreen else Surface, forma)
                                .border(1.dp, if (ehAtual) PrimaryGreen else Border, forma)
                                .clickable { bastao.conectar(d.endereco) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    d.nome, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                    color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(d.endereco, fontSize = 12.sp, color = TextSecondary)
                            }
                            when {
                                ehAtual && estado.status == StatusBastao.CONECTADO ->
                                    Text("Conectado", fontSize = 12.sp, color = SuccessText, fontWeight = FontWeight.SemiBold)
                                ehAtual -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = PrimaryGreen
                                )
                                BastaoBluetooth.pareceBastao(d.nome) ->
                                    Text("Bastão?", fontSize = 12.sp, color = PrimaryGreen)
                            }
                        }
                    }

                    Text(
                        "Não aparece? Ligue o bastão, pareie nas configurações de Bluetooth " +
                            "do celular (PIN 1234) e volte aqui.",
                        fontSize = 13.sp, color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                abrirConfiguracoes.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Border)
                    ) { Text("Abrir configurações de Bluetooth", color = PrimaryGreen) }
                }
            }
        }
    }
}

@Composable
private fun LinhaStatus(estado: EstadoBastao) {
    val (texto, cor) = when (estado.status) {
        StatusBastao.CONECTADO -> "Conectado a ${estado.nome}. Pode ler os brincos." to SuccessText
        StatusBastao.CONECTANDO -> "Conectando a ${estado.nome}…" to WarningText
        StatusBastao.RECONECTANDO -> "Tentando reconectar a ${estado.nome}…" to WarningText
        StatusBastao.BLUETOOTH_DESLIGADO -> "Bluetooth desligado." to WarningText
        StatusBastao.SEM_PERMISSAO -> "Sem permissão de Bluetooth." to MaterialTheme.colorScheme.error
        StatusBastao.DESCONECTADO -> "Desconectado. Escolha o bastão na lista." to TextSecondary
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(texto, fontSize = 14.sp, color = cor, fontWeight = FontWeight.Medium)
        estado.mensagem?.let { Text(it, fontSize = 13.sp, color = TextSecondary) }
    }
}

@Composable
private fun BotaoPrincipal(texto: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = Surface)
    ) { Text(texto, fontWeight = FontWeight.SemiBold) }
}


/** A Activity por trás do contexto do Compose (null se não houver). */
private fun Context.activityOuNull(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
