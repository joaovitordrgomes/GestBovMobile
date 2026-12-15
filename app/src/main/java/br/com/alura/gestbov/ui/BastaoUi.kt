package br.com.alura.gestbov.ui

import android.Manifest
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.SageSurface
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
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela

/**
 * Recebe cada brinco lido enquanto esta tela estiver na composição.
 * Saiu da tela → o LaunchedEffect é cancelado → a tela para de ouvir.
 * rememberUpdatedState: o callback mais novo é usado sem reiniciar a coleta
 * (senão cada recomposição recriaria o collect e poderia perder leitura).
 */
/**
 * false na tela que está SAINDO durante a animação de troca: por ~150 ms as duas telas
 * existem juntas, e sem isso uma leitura nesse instante era tratada pelas duas
 * (ex.: abria a ficha e o diálogo de cadastro ao mesmo tempo). O MainActivity fornece.
 */
val LocalTelaAtiva = androidx.compose.runtime.compositionLocalOf { true }

@Composable
fun OuvirBastao(
    bastao: BastaoBluetooth?,
    /**
     * Diz se o código lido já é de um animal (true) ou é novo (false). Com ele, cada caso
     * tem som e vibração próprios: o peão sabe o resultado sem olhar a tela.
     * null = só a vibração curta de sempre (telas que têm feedback próprio, como o manejo).
     */
    jaCadastrado: ((String) -> Boolean)? = null,
    aoLer: (String) -> Unit
) {
    if (bastao == null) return
    val callback by rememberUpdatedState(aoLer)
    val classificar by rememberUpdatedState(jaCadastrado)
    val ativa by rememberUpdatedState(LocalTelaAtiva.current)
    val haptico = LocalHapticFeedback.current
    val feedback = rememberFeedbackLeitura()
    LaunchedEffect(bastao) {
        bastao.leituras.collect { codigo ->
            if (!ativa) return@collect // tela saindo: a leitura é da tela que está entrando
            when (classificar?.invoke(codigo)) {
                true -> feedback.cadastrado()
                false -> feedback.novo()
                null -> haptico.performHapticFeedback(HapticFeedbackType.LongPress) // peão sente que leu
            }
            callback(codigo)
        }
    }
}

/**
 * Som + vibração da leitura do bastão:
 *  - já cadastrado: 1 bipe agudo curto + 1 vibração;
 *  - brinco novo:   2 bipes + 2 vibrações (chama atenção: é animal sem cadastro).
 * Vibra pela View (performHapticFeedback): não precisa da permissão VIBRATE.
 */
class FeedbackLeitura internal constructor(
    private val tom: ToneGenerator?,
    private val vibrar: () -> Unit,
    private val repetir: (suspend () -> Unit) -> Unit
) {
    fun cadastrado() {
        runCatching { tom?.startTone(ToneGenerator.TONE_PROP_ACK, 150) }
        vibrar()
    }

    fun novo() {
        runCatching { tom?.startTone(ToneGenerator.TONE_PROP_BEEP2, 350) }
        vibrar()
        repetir {
            delay(180)
            vibrar()
        }
    }
}

@Composable
fun rememberFeedbackLeitura(): FeedbackLeitura {
    val view = LocalView.current
    val escopo = rememberCoroutineScope()
    val tom = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()
    }
    DisposableEffect(tom) { onDispose { tom?.release() } }
    return remember(view, tom) {
        FeedbackLeitura(
            tom = tom,
            vibrar = {
                // FLAG_IGNORE_VIEW_SETTING: vibra mesmo se a View desligou o háptico
                @Suppress("DEPRECATION")
                view.performHapticFeedback(
                    HapticFeedbackConstants.LONG_PRESS,
                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                )
            },
            repetir = { bloco -> escopo.launch { bloco() } }
        )
    }
}

/**
 * Bastão em qualquer tela que não usa a leitura para outra coisa: leu um animal, abre a
 * ficha; leu um chip sem dono, oferece cadastrar. (Telas de cadastro e manejo têm a sua.)
 */
@Composable
fun LeituraAbreFicha(
    bastao: BastaoBluetooth?,
    animais: List<br.com.alura.gestbov.data.Animal>,
    onAbrirFicha: (br.com.alura.gestbov.data.Animal) -> Unit,
    onCadastrarComRfid: (String) -> Unit
) {
    var naoEncontrado by remember { mutableStateOf<String?>(null) }
    OuvirBastao(bastao, jaCadastrado = { animais.porCodigo(it) != null }) { codigo ->
        val achado = animais.porCodigo(codigo)
        if (achado != null) onAbrirFicha(achado) else naoEncontrado = codigo
    }
    naoEncontrado?.let { codigo ->
        AlertDialogPadrao(
            onDismissRequest = { naoEncontrado = null },
            title = { Text("Brinco não cadastrado") },
            text = { Text("Nenhum animal tem o RFID $codigo.") },
            confirmButton = {
                TextButton(
                    onClick = { naoEncontrado = null; onCadastrarComRfid(codigo) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cadastrar animal") }
            },
            dismissButton = {
                TextButton(
                    onClick = { naoEncontrado = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Fechar") }
            }
        )
    }
}

/** Pílula de status no cabeçalho; tocar abre a folha de conexão. */
@Composable
fun BotaoBastao(
    bastao: BastaoBluetooth?,
    modifier: Modifier = Modifier,
    /** Só ícone e bolinha (sem texto): para quando o estado já está escrito ao lado. */
    compacto: Boolean = false
) {
    if (bastao == null || !bastao.disponivel) return
    val estado by bastao.estado.collectAsStateWithLifecycle()
    var aberto by rememberSaveable { mutableStateOf(false) }

    IndicadorBastao(
        estado = estado,
        onClick = { aberto = true },
        // com letra "Muito grande" o texto da pílula espreme o resto da linha: vira só ícone
        compacto = compacto || Aparencia.escalaFonte >= Aparencia.FONTE_MUITO_GRANDE,
        modifier = modifier
    )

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
private fun IndicadorBastao(
    estado: EstadoBastao,
    onClick: () -> Unit,
    compacto: Boolean,
    modifier: Modifier = Modifier
) {
    val v = estado.visual()
    val forma = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .heightIn(min = if (compacto) 48.dp else 36.dp)
            .background(v.fundo, forma)
            .border(1.dp, if (v.fundo == Surface) Border else v.fundo, forma)
            .clickable(onClick = onClick, onClickLabel = "Conexão do bastão")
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
            Text("Bastão leitor", style = MaterialTheme.typography.headlineMedium,color = AccentText)

            LinhaStatus(estado)

            when {
                !temPermissao && bloqueadoPeloSistema -> {
                    Text(
                        "A permissão de Bluetooth foi recusada. Para usar o bastão, abra as " +
                                "configurações do app, toque em Permissões > Dispositivos por perto " +
                                "e escolha Permitir.",
                        style = MaterialTheme.typography.bodyMedium, color = TextPrimary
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
                        style = MaterialTheme.typography.bodyMedium, color = TextPrimary
                    )
                    BotaoPrincipal("Permitir Bluetooth") {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            pedirPermissao.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                    }
                }

                !ligado -> {
                    Text("O Bluetooth do celular está desligado.", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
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
                        val ehAtual = d.endereco == bastao.enderecoSalvo &&
                            estado.status != StatusBastao.DESCONECTADO
                        val forma = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (ehAtual) SageSurface else Surface, forma)
                                .border(1.dp, if (ehAtual) AccentIcon else Border, forma)
                                .clickable { bastao.conectar(d.endereco) }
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
                                BastaoBluetooth.pareceBastao(d.nome) ->
                                    Text("Bastão?", style = MaterialTheme.typography.bodySmall, color = AccentIcon)
                            }
                        }
                    }

                    Text(
                        "Não aparece? Ligue o bastão, pareie nas configurações de Bluetooth " +
                            "do celular (PIN 1234) e volte aqui.",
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
        Text(texto, style = MaterialTheme.typography.titleSmall, color = cor,)
        estado.mensagem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
    }
}

@Composable
private fun BotaoPrincipal(texto: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
    ) { Text(texto) }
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
