package br.com.alura.gestbov.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import br.com.alura.gestbov.balanca.textoKg
import br.com.alura.gestbov.data.ArquivosFoto
import br.com.alura.gestbov.data.FotoPesagem
import br.com.alura.gestbov.data.PosicaoFoto
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** O que a tela de pesagem precisa para as fotos. A lógica fica no GestBovViewModel. */
class FotosDaPesagem(
    /** Fotos dos animais da lista, ainda não gravadas. */
    val rascunhos: List<FotoPesagem>,
    val recusadas: List<FotoPesagem>,
    val arquivos: ArquivosFoto,
    /** A foto foi conferida ("Usar foto"): vira rascunho do animal. */
    val onTirada: (animalId: Long, brinco: String, foto: FotoTirada) -> Unit,
    val onDescartar: (FotoPesagem) -> Unit,
    /** Apaga o arquivo de uma foto que não vai ser usada ("Tirar de novo", fechar a revisão). */
    val onDescartarArquivo: (nome: String) -> Unit,
    /** Apaga os rascunhos de quem saiu da lista (X, desfazer...). Recebe quem continua. */
    val onManterSo: (animais: Set<Long>) -> Unit
) {
    fun doAnimal(animalId: Long): List<FotoPesagem> = rascunhos.filter { it.animalId == animalId }
}

/** O animal (já pesado) de quem é a próxima foto. */
data class AlvoFoto(val animalId: Long, val brinco: String, val peso: Double) {
    val texto: String get() = "Brinco $brinco · ${textoKg(peso)} kg"
}

private val alvoSaver = listSaver<AlvoFoto?, String>(
    save = { a -> if (a == null) emptyList() else listOf(a.animalId.toString(), a.brinco, a.peso.toString()) },
    restore = { s -> if (s.size < 3) null else AlvoFoto(s[0].toLong(), s[1], s[2].toDouble()) }
)

/**
 * O botão "Tirar foto (opcional)", a permissão e a câmera. Chamar sempre, mesmo com [alvo] null
 * (aí não mostra nada): a câmera aberta continua presa ao animal de quando foi aberta, mesmo que
 * outro brinco seja lido no meio.
 */
@Composable
fun AcaoFotoPesagem(
    alvo: AlvoFoto?,
    fotos: FotosDaPesagem,
    onAviso: (texto: String, acao: AcaoAviso?) -> Unit
) {
    val contexto = LocalContext.current
    val temCamera = remember { contexto.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var pedindo by rememberSaveable(stateSaver = alvoSaver) { mutableStateOf<AlvoFoto?>(null) }
    var fotografando by rememberSaveable(stateSaver = alvoSaver) { mutableStateOf<AlvoFoto?>(null) }
    // a foto em conferência e de quem ela é; sobrevivem ao giro, como a câmera
    var revisandoAlvo by rememberSaveable(stateSaver = alvoSaver) { mutableStateOf<AlvoFoto?>(null) }
    var revisandoFoto by rememberSaveable(stateSaver = FotoTiradaSaver) { mutableStateOf<FotoTirada?>(null) }

    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            fotografando = pedindo
        } else {
            val activity = contexto.activityDaCamera()
            val perguntaDeNovo = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            onAviso(
                "Sem a permissão da câmera não dá para tirar foto. A pesagem segue normal.",
                // negada de vez: o Android não pergunta mais, só as configurações resolvem
                if (perguntaDeNovo) null else AcaoAviso("Permitir") { contexto.abrirConfiguracoesDoApp() }
            )
        }
        pedindo = null
    }

    if (alvo != null && temCamera) {
        val tiradas = fotos.doAnimal(alvo.animalId).size
        OutlinedButton(
            onClick = {
                val permitida = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                if (permitida) {
                    fotografando = alvo
                } else {
                    pedindo = alvo
                    permissao.launch(Manifest.permission.CAMERA)
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = AccentText, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (tiradas == 0) "Tirar foto (opcional)" else "Tirar outra foto (opcional)",
                    style = MaterialTheme.typography.titleMedium,
                    color = AccentText,
                    textAlign = TextAlign.Center
                )
                Text(
                    alvo.texto + when (tiradas) {
                        0 -> ""
                        1 -> " · 1 foto"
                        else -> " · $tiradas fotos"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    fotografando?.let { a ->
        CameraFotoDialog(
            titulo = a.texto,
            arquivos = fotos.arquivos,
            onTirada = { foto ->
                fotografando = null
                revisandoAlvo = a
                revisandoFoto = foto
            },
            onFechar = { fotografando = null }
        )
    }

    val a = revisandoAlvo
    val foto = revisandoFoto
    if (a != null && foto != null) {
        val nome = "${foto.chave}.jpg"
        fun fechar() {
            revisandoAlvo = null
            revisandoFoto = null
        }
        RevisaoFotoDialog(
            titulo = a.texto,
            nomeArquivo = nome,
            arquivos = fotos.arquivos,
            onUsar = {
                fechar()
                fotos.onTirada(a.animalId, a.brinco, foto)
            },
            onTirarDeNovo = {
                fechar()
                fotos.onDescartarArquivo(nome)
                fotografando = a
            },
            onDescartar = {
                fechar()
                fotos.onDescartarArquivo(nome)
            }
        )
    }
}

/** As miniaturas de um animal da lista. Tocar abre a foto grande, com "Descartar". */
@Composable
fun MiniaturasFotos(fotos: FotosDaPesagem?, animalId: Long, habilitado: Boolean) {
    val lista = fotos?.doAnimal(animalId).orEmpty()
    if (fotos == null || lista.isEmpty()) return
    var abertaId by remember { mutableStateOf<Long?>(null) }
    LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lista.forEach { f ->
            Column(
                modifier = Modifier.width(88.dp).clickable(enabled = habilitado) { abertaId = f.id },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ImagemFoto(f, fotos.arquivos, LADO_MINIATURA, Modifier.size(80.dp))
                Text(
                    PosicaoFoto.rotuloDe(f.posicao) ?: "Foto",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
    lista.firstOrNull { it.id == abertaId }?.let { f ->
        AlertDialogPadrao(
            onDismissRequest = { abertaId = null },
            title = { Text(tituloFoto(f)) },
            text = {
                ImagemFoto(
                    f, fotos.arquivos, LADO_GRANDE,
                    Modifier.fillMaxWidth().height(280.dp), ContentScale.Fit
                )
            },
            confirmButton = {
                TextButton(onClick = { abertaId = null }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text("Ficar com a foto", color = AccentText)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { abertaId = null; fotos.onDescartar(f) },
                    modifier = Modifier.heightIn(min = 56.dp)
                ) { Text("Descartar foto", color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}

/** "2 fotos recusadas": ficam no celular até o usuário descartar. Sem recusada, não mostra nada. */
@Composable
fun FotosRecusadas(fotos: FotosDaPesagem) {
    val lista = fotos.recusadas
    var aberto by rememberSaveable { mutableStateOf(false) }
    if (lista.isNotEmpty()) {
        OutlinedButton(
            onClick = { aberto = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                if (lista.size == 1) "1 foto não foi aceita · ver motivo" else "${lista.size} fotos não foram aceitas · ver motivos",
                style = MaterialTheme.typography.titleSmall,
                color = WarningText,
                textAlign = TextAlign.Center
            )
        }
    }
    LaunchedEffect(lista.isEmpty()) { if (lista.isEmpty()) aberto = false }
    if (aberto && lista.isNotEmpty()) {
        AlertDialogPadrao(
            onDismissRequest = { aberto = false },
            title = { Text("Fotos não aceitas") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(lista, key = { it.id }) { f ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ImagemFoto(f, fotos.arquivos, LADO_MINIATURA, Modifier.size(80.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tituloFoto(f),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(f.erroEnvio.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                TextButton(onClick = { fotos.onDescartar(f) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { aberto = false }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text("Fechar", color = AccentText)
                }
            }
        )
    }
}

@Composable
private fun ImagemFoto(
    foto: FotoPesagem,
    arquivos: ArquivosFoto,
    lado: Int,
    modifier: Modifier = Modifier,
    escala: ContentScale = ContentScale.Crop
) = ImagemArquivo(foto.arquivo, arquivos, lado, tituloFoto(foto), modifier, escala)

/** "Brinco 24 · Traseira", ou só "Brinco 24" na foto sem posição. */
private fun tituloFoto(f: FotoPesagem): String =
    "Brinco ${f.brinco}" + (PosicaoFoto.rotuloDe(f.posicao)?.let { " · $it" } ?: "")

/** Mostra o arquivo de uma foto (pequeno e já na orientação certa). */
@Composable
internal fun ImagemArquivo(
    nome: String,
    arquivos: ArquivosFoto,
    lado: Int,
    descricao: String?,
    modifier: Modifier = Modifier,
    escala: ContentScale = ContentScale.Crop
) {
    val imagem by produceState<ImageBitmap?>(null, nome, lado) {
        value = null // trocou de foto: não mostra a anterior
        // logo depois de tirada, o arquivo ainda pode estar sendo fechado: tenta mais de uma vez
        var tentativas = 0
        while (value == null && tentativas < 4) {
            if (tentativas > 0) delay(400)
            value = withContext(Dispatchers.IO) { arquivos.miniatura(nome, lado) }?.asImageBitmap()
            tentativas++
        }
    }
    val forma = RoundedCornerShape(10.dp)
    Box(modifier.clip(forma).background(SageSurface), contentAlignment = Alignment.Center) {
        val pronta = imagem
        if (pronta != null) {
            Image(pronta, contentDescription = descricao, contentScale = escala, modifier = Modifier.matchParentSize())
        } else {
            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(28.dp))
        }
    }
}

private fun Context.abrirConfiguracoesDoApp() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intent) }
}

private const val LADO_MINIATURA = 240
private const val LADO_GRANDE = 1080
