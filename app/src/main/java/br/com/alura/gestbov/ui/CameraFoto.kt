package br.com.alura.gestbov.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Log
import android.util.Size
import android.view.OrientationEventListener
import android.view.WindowManager
import android.view.Surface as TelaAndroid
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.com.alura.gestbov.data.ArquivosFoto
import br.com.alura.gestbov.data.PosicaoFoto
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** Uma foto que a câmera acabou de gravar em [ArquivosFoto] (o arquivo leva o nome da [chave]). */
data class FotoTirada(
    /** UUID gerado na hora do toque: é a Idempotency-Key do envio. */
    val chave: String,
    /** Momento do toque (millis). */
    val tiradaEm: Long,
    val posicao: PosicaoFoto,
    /** Como o celular estava no clique. null = sem sensor: a foto vale do mesmo jeito. */
    val inclinacao: InclinacaoFoto? = null
)

/**
 * A câmera da pesagem, em tela cheia por cima da tela: a pesagem, o bastão e a balança continuam
 * funcionando por trás. Um toque tira a foto e fecha, para o peão voltar logo ao curral.
 *
 * Resolução: a padrão do celular (cerca de 12 MP), nunca o modo de 50 MP. Sem zoom e sem flash:
 * o zoom invalidaria a distância focal, que a estimativa de peso usa, e o flash assusta o gado.
 */
@Composable
fun CameraFotoDialog(
    titulo: String,
    /** Códigos das posições que este animal já tem: tirar de novo substitui. */
    jaTiradas: Set<String>,
    arquivos: ArquivosFoto,
    onTirada: (FotoTirada) -> Unit,
    onFechar: () -> Unit
) {
    Dialog(
        onDismissRequest = onFechar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = Build.VERSION.SDK_INT < 35 // ver JanelaTelaInteira
        )
    ) {
        JanelaTelaInteira()
        LetraDoAppEmJanela {
            ConteudoCamera(titulo, jaTiradas, arquivos, onTirada, onFechar)
        }
    }
}

/**
 * No Android 15+ a janela do diálogo fica entre as barras do sistema, mas o conteúdo é medido com a
 * altura da tela inteira: sobrava por baixo, com "Voltar sem foto" atrás da barra de navegação. Aqui
 * a janela pega a tela toda, e o safeDrawingPadding do conteúdo desconta as barras. Nas versões
 * anteriores fica como era.
 */
@Composable
private fun JanelaTelaInteira() {
    val vista = LocalView.current
    DisposableEffect(vista) {
        if (Build.VERSION.SDK_INT >= 35) {
            (vista.parent as? DialogWindowProvider)?.window?.let { janela ->
                janela.attributes = janela.attributes.apply {
                    width = WindowManager.LayoutParams.MATCH_PARENT
                    height = WindowManager.LayoutParams.MATCH_PARENT
                    fitInsetsTypes = 0
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            }
        }
        onDispose { }
    }
}

@Composable
private fun ConteudoCamera(
    titulo: String,
    jaTiradas: Set<String>,
    arquivos: ArquivosFoto,
    onTirada: (FotoTirada) -> Unit,
    onFechar: () -> Unit
) {
    val contexto = LocalContext.current
    val dono = LocalLifecycleOwner.current
    val escopo = rememberCoroutineScope()
    val aoTirar by rememberUpdatedState(onTirada)

    // começa na lateral esquerda; se ela já foi tirada, na próxima que falta
    var codigoPosicao by rememberSaveable {
        mutableStateOf(
            (PosicaoFoto.values().firstOrNull { it.codigo !in jaTiradas } ?: PosicaoFoto.LATERAL_ESQUERDA).codigo
        )
    }
    val posicao = PosicaoFoto.deCodigo(codigoPosicao) ?: PosicaoFoto.LATERAL_ESQUERDA
    var pronta by remember { mutableStateOf(false) }
    var tirando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    val visor = remember {
        PreviewView(contexto).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            // a foto inteira aparece: o que está no visor é o que sai
            scaleType = PreviewView.ScaleType.FIT_CENTER
            keepScreenOn = true
        }
    }
    val captura = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY) // animal não fica parado
            .setFlashMode(ImageCapture.FLASH_MODE_OFF)
            .setJpegQuality(90)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            // teto de 13 MP: pega os 12 MP de cada marca (4000x3000, 4080x3060...)
                            Size(4160, 3120),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        )
                    )
                    .build()
            )
            .build()
    }

    // Girar o celular recriaria a tela e fecharia a câmera: a tela fica travada enquanto ela está
    // aberta, e a foto deitada sai certa pelo sensor (abaixo).
    DisposableEffect(Unit) {
        val activity = contexto.activityDaCamera()
        val anterior = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (anterior != null) activity?.requestedOrientation = anterior }
    }

    DisposableEffect(captura) {
        val sensor = object : OrientationEventListener(contexto) {
            override fun onOrientationChanged(graus: Int) {
                if (graus == ORIENTATION_UNKNOWN) return
                captura.targetRotation = when (graus) {
                    in 45 until 135 -> TelaAndroid.ROTATION_270
                    in 135 until 225 -> TelaAndroid.ROTATION_180
                    in 225 until 315 -> TelaAndroid.ROTATION_90
                    else -> TelaAndroid.ROTATION_0
                }
            }
        }
        sensor.enable()
        onDispose { sensor.disable() }
    }

    val medidor = remember { MedidorInclinacao(contexto) }
    DisposableEffect(medidor) {
        medidor.ligar()
        onDispose { medidor.desligar() }
    }

    DisposableEffect(dono) {
        var aberta = true
        var provedor: ProcessCameraProvider? = null
        val previa = Preview.Builder().build()
        val futuro = ProcessCameraProvider.getInstance(contexto)
        futuro.addListener({
            if (aberta) {
                try {
                    val p = futuro.get()
                    provedor = p
                    p.unbindAll()
                    previa.setSurfaceProvider(visor.surfaceProvider)
                    val camera = p.bindToLifecycle(dono, CameraSelector.DEFAULT_BACK_CAMERA, previa, captura)
                    camera.cameraControl.setZoomRatio(1f)
                    pronta = true
                } catch (e: Exception) {
                    Log.w(TAG, "Câmera não abriu: $e")
                    erro = "Não consegui abrir a câmera. Feche e tente de novo; a pesagem segue normal."
                }
            }
        }, ContextCompat.getMainExecutor(contexto))
        onDispose {
            aberta = false
            provedor?.unbindAll()
        }
    }

    fun tirar() {
        if (tirando || !pronta) return
        tirando = true
        erro = null
        val foto = FotoTirada(UUID.randomUUID().toString(), System.currentTimeMillis(), posicao)
        escopo.launch {
            val destino = withContext(Dispatchers.IO) {
                if (arquivos.temEspaco()) arquivos.novo(foto.chave) else null
            }
            if (destino == null) {
                erro = "O celular está quase sem espaço: não dá para guardar a foto."
                tirando = false
                return@launch
            }
            // reserva, caso o celular não avise o instante exato da captura (onCaptureStarted)
            var inclinacao = medidor.medir(captura.targetRotation)
            captura.takePicture(
                ImageCapture.OutputFileOptions.Builder(destino).build(),
                ContextCompat.getMainExecutor(contexto),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onCaptureStarted() {
                        medidor.medir(captura.targetRotation)?.let { inclinacao = it }
                    }

                    override fun onImageSaved(resultado: ImageCapture.OutputFileResults) {
                        tirando = false
                        Log.i(TAG, "Foto tirada: $inclinacao")
                        aoTirar(foto.copy(inclinacao = inclinacao))
                    }

                    override fun onError(e: ImageCaptureException) {
                        Log.w(TAG, "Foto falhou: $e")
                        tirando = false
                        erro = "A foto não saiu. Tente de novo."
                    }
                }
            )
        }
    }

    val controles: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier = modifier
                .background(Surface)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            erro?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = DangerText) }
            PosicaoFoto.values().toList().chunked(2).forEach { par ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    par.forEach { p ->
                        BotaoPosicao(
                            posicao = p,
                            escolhida = p == posicao,
                            jaTirada = p.codigo in jaTiradas,
                            onClick = { codigoPosicao = p.codigo },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Button(
                onClick = { tirar() },
                enabled = pronta && !tirando,
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = OnBrand,
                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                    disabledContentColor = OnBrand
                )
            ) {
                Text(
                    when {
                        tirando -> "Salvando…"
                        !pronta -> "Abrindo a câmera…"
                        posicao.codigo in jaTiradas -> "Tirar de novo (substitui)"
                        else -> "Tirar foto"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
            OutlinedButton(
                onClick = onFechar,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Voltar sem foto", style = MaterialTheme.typography.titleSmall, color = TextSecondary) }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                AndroidView(factory = { visor }, modifier = Modifier.weight(1f).fillMaxHeight())
                controles(Modifier.width(320.dp).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                AndroidView(factory = { visor }, modifier = Modifier.weight(1f).fillMaxWidth())
                controles(Modifier.fillMaxWidth())
            }
        }
    }
}

/** Botão grande (de luva) de uma posição. A escolhida fica cheia; "✓" = já tem foto. */
@Composable
private fun BotaoPosicao(
    posicao: PosicaoFoto,
    escolhida: Boolean,
    jaTirada: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val texto = (if (jaTirada) "✓ " else "") + posicao.rotulo
    val forma = RoundedCornerShape(14.dp)
    if (escolhida) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = 60.dp),
            shape = forma,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
        ) { Text(texto, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center) }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 60.dp),
            shape = forma
        ) { Text(texto, style = MaterialTheme.typography.titleSmall, color = TextPrimary, textAlign = TextAlign.Center) }
    }
}

internal fun Context.activityDaCamera(): Activity? {
    var atual: Context = this
    while (atual is ContextWrapper) {
        if (atual is Activity) return atual
        atual = atual.baseContext
    }
    return null
}

private const val TAG = "CameraFoto"
