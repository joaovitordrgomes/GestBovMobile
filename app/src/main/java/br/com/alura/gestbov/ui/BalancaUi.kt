package br.com.alura.gestbov.ui

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela

/*
 * Botão e folha de conexão da BALANÇA (KM3-Plus, Bluetooth Clássico SPP).
 * Mesmo visual e mesmo fluxo do bastão (BastaoUi.kt): permissão, Bluetooth desligado,
 * lista de pareados, conectar/desconectar. Os estados reaproveitam EstadoBastao/StatusBastao.
 */

/** Pílula de status da balança; tocar abre a folha de conexão. */
@Composable
fun BotaoBalanca(
    balanca: BalancaBluetooth?,
    modifier: Modifier = Modifier,
    /** Só ícone e bolinha (sem texto): para quando o estado já está escrito ao lado. */
    compacto: Boolean = false
) {
    if (balanca == null || !balanca.disponivel) return
    val estado by balanca.estado.collectAsStateWithLifecycle()
    var aberto by rememberSaveable { mutableStateOf(false) }

    IndicadorBalanca(
        estado = estado,
        onClick = { aberto = true },
        // com letra "Muito grande" o texto da pílula espreme o resto da linha: vira só ícone
        compacto = compacto || Aparencia.escalaFonte >= Aparencia.FONTE_MUITO_GRANDE,
        modifier = modifier
    )

    if (aberto) {
        ConexaoBalancaSheet(balanca = balanca, estado = estado, onDismiss = { aberto = false })
    }
}

/**
 * Bloco OPCIONAL para formulários (ex.: cadastro de animal): mostra o peso ao vivo da balança e
 * deixa tocar em "Usar" para copiá-lo para o campo de peso. Quem não usa balança ignora o bloco
 * e digita o peso normalmente. Por padrão, só permite usar leituras estáveis; a exceção é o
 * modo de teste, que só fica disponível para usuários com cargo de desenvolvimento.
 */
@Composable
fun PesoDaBalancaCampo(
    balanca: BalancaBluetooth?,
    onUsar: (Double) -> Unit,
    modifier: Modifier = Modifier,
    modoTeste: Boolean = false
) {
    if (balanca == null || !balanca.disponivel) return
    val estado by balanca.estado.collectAsStateWithLifecycle()
    val vivo by balanca.aoVivo.collectAsStateWithLifecycle()
    var agora by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1_000)
            agora = System.currentTimeMillis()
        }
    }
    val conectada = estado.status == StatusBastao.CONECTADO
    // leitura recente (balança calada = número velho na tela)
    val recente = vivo?.takeIf { conectada && agora - it.em <= 3_000L }
    // acima do limite do app: não pode ser usada, e o usuário precisa saber por quê
    val acimaDoLimite = recente?.takeIf { it.kg > PESO_MAXIMO_KG }
    // só vale leitura de animal (não vazia) e dentro do limite
    val leitura = recente?.takeIf {
        it.kg >= br.com.alura.gestbov.balanca.PESO_MINIMO_ANIMAL_KG && it.kg <= PESO_MAXIMO_KG
    }
    val forma = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(br.com.alura.gestbov.ui.theme.SageSurface, forma)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Balança (opcional)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(
                text = when {
                    !conectada -> "Desconectada. Conecte ou digite o peso."
                    acimaDoLimite != null ->
                        "${br.com.alura.gestbov.balanca.textoKg(acimaDoLimite.kg)} kg: acima do limite de " +
                                "${PESO_MAXIMO_KG.toInt()} kg, não dá para usar. Confira a balança."
                    leitura == null -> "Conectada · vazia ou sem sinal."
                    else -> "${br.com.alura.gestbov.balanca.textoKg(leitura.kg)} kg · " +
                            if (leitura.estavel) "estável" else "oscilando"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (acimaDoLimite != null) MaterialTheme.colorScheme.error else TextSecondary
            )
        }
        BotaoBalanca(balanca, compacto = true)
        Button(
            onClick = { leitura?.takeIf { modoTeste || it.estavel }?.let { onUsar(it.kg) } },
            enabled = leitura != null && (modoTeste || leitura.estavel),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = br.com.alura.gestbov.ui.theme.PrimaryGreen,
                contentColor = br.com.alura.gestbov.ui.theme.OnBrand,
                disabledContainerColor = br.com.alura.gestbov.ui.theme.PrimaryGreen.copy(alpha = 0.4f),
                disabledContentColor = br.com.alura.gestbov.ui.theme.OnBrand
            )
        ) { Text(if (modoTeste) "Usar leitura" else "Usar peso estável") }
    }
}

private data class VisualBalanca(val texto: String, val fundo: Color, val cor: Color)

private fun EstadoBastao.visualBalanca(): VisualBalanca = when (status) {
    StatusBastao.CONECTADO -> VisualBalanca("Balança", SuccessBg, SuccessText)
    StatusBastao.CONECTANDO, StatusBastao.RECONECTANDO -> VisualBalanca("Conectando…", WarningBg, WarningText)
    StatusBastao.BLUETOOTH_DESLIGADO -> VisualBalanca("BT desligado", WarningBg, WarningText)
    StatusBastao.SEM_PERMISSAO, StatusBastao.DESCONECTADO -> VisualBalanca("Balança", Surface, TextSecondary)
}

@Composable
private fun IndicadorBalanca(
    estado: EstadoBastao,
    onClick: () -> Unit,
    compacto: Boolean,
    modifier: Modifier = Modifier
) {
    val v = estado.visualBalanca()
    val forma = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .heightIn(min = if (compacto) 48.dp else 36.dp)
            .background(v.fundo, forma)
            .border(1.dp, if (v.fundo == Surface) Border else v.fundo, forma)
            .clickable(onClick = onClick, onClickLabel = "Conexão da balança")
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
        if (!compacto) {
            Text(v.texto, style = MaterialTheme.typography.labelMedium, color = v.cor, maxLines = 1)
        }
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
private fun ConexaoBalancaSheet(
    balanca: BalancaBluetooth,
    estado: EstadoBastao,
    onDismiss: () -> Unit
) {
    // "versao" muda → a lista de pareados é lida de novo (depois de permitir, ligar BT, voltar das config.)
    var versao by remember { mutableIntStateOf(0) }
    val temPermissao = remember(versao, estado.status) { balanca.temPermissao() }
    val ligado = remember(versao, estado.status) { balanca.bluetoothLigado() }
    val pareados = remember(versao, temPermissao, ligado) { balanca.pareados() }

    // Depois de recusar (normalmente 2x), o Android não mostra mais o pedido: o botão
    // ficava sem fazer nada. Aí o único caminho é a tela de permissões do app.
    val contexto = LocalContext.current
    var bloqueadoPeloSistema by remember { mutableStateOf(false) }

    // Android 12+: BLUETOOTH_CONNECT é permissão de execução (o usuário aceita na hora)
    val pedirPermissao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        val activity = contexto.activityOuNullBalanca()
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
        LetraDoAppEmJanela {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Balança", style = MaterialTheme.typography.headlineMedium,color = AccentText)

            LinhaStatusBalanca(estado)

            when {
                !temPermissao && bloqueadoPeloSistema -> {
                    Text(
                        "A permissão de Bluetooth foi recusada. Para usar a balança, abra as " +
                                "configurações do app, toque em Permissões > Dispositivos por perto " +
                                "e escolha Permitir.",
                        style = MaterialTheme.typography.bodyMedium, color = TextPrimary
                    )
                    BotaoPrincipalBalanca("Abrir configurações do app") {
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
                        "O app precisa da permissão de Bluetooth para falar com a balança.",
                        style = MaterialTheme.typography.bodyMedium, color = TextPrimary
                    )
                    BotaoPrincipalBalanca("Permitir Bluetooth") {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            pedirPermissao.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                    }
                }

                !ligado -> {
                    Text("O Bluetooth do celular está desligado.", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    BotaoPrincipalBalanca("Ligar Bluetooth") {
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
                            onClick = { balanca.desconectar() },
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
                            style = MaterialTheme.typography.labelLarge,
                            letterSpacing = 0.5.sp,
                            color = AccentText
                        )
                        TextButton(onClick = { versao++ }) {
                            Icon(Icons.Outlined.Refresh, null, tint = AccentIcon, modifier = Modifier.size(18.dp))
                            Text(" Atualizar", color = AccentIcon, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (pareados.isEmpty()) {
                        Text("Nenhum aparelho pareado.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }

                    pareados.forEach { d ->
                        val ehAtual = d.endereco == balanca.enderecoSalvo &&
                                estado.status != StatusBastao.DESCONECTADO
                        val forma = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (ehAtual) SageSurface else Surface, forma)
                                .border(1.dp, if (ehAtual) AccentIcon else Border, forma)
                                .clickable { balanca.conectar(d.endereco) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    d.nome, style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(d.endereco, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            when {
                                ehAtual && estado.status == StatusBastao.CONECTADO ->
                                    Text("Conectado", style = MaterialTheme.typography.labelLarge, color = SuccessText,)
                                ehAtual -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentIcon
                                )
                                BalancaBluetooth.pareceBalanca(d.nome) ->
                                    Text("Balança?", style = MaterialTheme.typography.bodySmall, color = AccentIcon)
                            }
                        }
                    }

                    Text(
                        "Não aparece? Ligue a balança, pareie nas configurações de Bluetooth " +
                                "do celular e volte aqui.",
                        style = MaterialTheme.typography.bodySmall, color = TextSecondary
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
                    ) { Text("Abrir configurações de Bluetooth", color = AccentIcon) }
                }
            }
        }
            }
    }
}

@Composable
private fun LinhaStatusBalanca(estado: EstadoBastao) {
    val (texto, cor) = when (estado.status) {
        StatusBastao.CONECTADO -> "Conectada a ${estado.nome}. Pode pesar." to SuccessText
        StatusBastao.CONECTANDO -> "Conectando a ${estado.nome}…" to WarningText
        StatusBastao.RECONECTANDO -> "Tentando reconectar a ${estado.nome}…" to WarningText
        StatusBastao.BLUETOOTH_DESLIGADO -> "Bluetooth desligado." to WarningText
        StatusBastao.SEM_PERMISSAO -> "Sem permissão de Bluetooth." to MaterialTheme.colorScheme.error
        StatusBastao.DESCONECTADO -> "Desconectada. Escolha a balança na lista." to TextSecondary
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(texto, style = MaterialTheme.typography.titleSmall, color = cor,)
        estado.mensagem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
    }
}

@Composable
private fun BotaoPrincipalBalanca(texto: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
    ) { Text(texto) }
}


/** A Activity por trás do contexto do Compose (null se não houver). */
private fun Context.activityOuNullBalanca(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}