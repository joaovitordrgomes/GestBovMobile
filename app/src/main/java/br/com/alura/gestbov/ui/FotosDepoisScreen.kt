package br.com.alura.gestbov.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import br.com.alura.gestbov.balanca.textoKg
import br.com.alura.gestbov.data.ArquivosFoto
import br.com.alura.gestbov.data.PesadoDoDia
import br.com.alura.gestbov.data.PosicaoFoto
import br.com.alura.gestbov.data.chaveFotos
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.campo
import br.com.alura.gestbov.ui.theme.spLimitado
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Foto depois da pesagem: no curral não dá para fotografar, então o peão pesa, solta o gado e,
 * no mesmo dia, escolhe aqui o brinco e tira a foto. Ela sobe ligada à pesagem, com o peso da
 * balança, pela mesma fila das fotos tiradas na pesagem.
 *
 * Fluxo: lista dos pesados hoje (quem ainda não tem foto vem primeiro) -> toca no animal ->
 * câmera -> confere a foto ("Usar foto" ou "Tirar de novo").
 */
@Composable
fun FotosDepoisScreen(
    pesados: List<PesadoDoDia>,
    /** [chaveFotos] -> quantas fotos este animal já ganhou depois desta pesagem. */
    fotografados: Map<String, Int>,
    arquivos: ArquivosFoto,
    /** Grava a foto conferida. O retorno é null (deu certo) ou o motivo de não ter gravado. */
    onUsarFoto: (PesadoDoDia, FotoTirada, (String?) -> Unit) -> Unit,
    /** Apaga o arquivo de uma foto que não vai ser usada. */
    onDescartarArquivo: (String) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contexto = LocalContext.current
    val temCamera = remember { contexto.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var busca by rememberSaveable { mutableStateOf("") }
    var aviso by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // texto, é erro?
    var pedindoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var fotografandoId by rememberSaveable { mutableStateOf<Long?>(null) }
    // sobrevive ao giro: fechar a câmera com o celular deitado gira a tela e recria a activity
    var revisando by rememberSaveable(stateSaver = FotoEmRevisaoSaver) {
        mutableStateOf<Pair<Long, FotoTirada>?>(null)
    }

    fun pesado(id: Long?) = pesados.firstOrNull { it.id == id }

    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            fotografandoId = pedindoId
        } else {
            val activity = contexto.activityDaCamera()
            val perguntaDeNovo = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            aviso = (if (perguntaDeNovo) "Sem a permissão da câmera não dá para tirar foto."
            else "A câmera está bloqueada para o GestBov. Libere em Configurações do Android > Apps > GestBov > Permissões.") to true
            if (!perguntaDeNovo) {
                runCatching {
                    contexto.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        pedindoId = null
    }

    fun abrirCamera(p: PesadoDoDia) {
        aviso = null
        if (!temCamera) {
            aviso = "Este celular não tem câmera." to true
            return
        }
        val permitida = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        if (permitida) fotografandoId = p.id
        else {
            pedindoId = p.id
            permissao.launch(Manifest.permission.CAMERA)
        }
    }

    val digitos = busca.filter { it.isDigit() }
    // quem ainda não tem foto vem primeiro; dentro de cada grupo, o pesado mais recente
    val lista = pesados
        .filter { digitos.isEmpty() || brincoTerminaCom(it.brinco, digitos) }
        .sortedWith(compareBy<PesadoDoDia> { (fotografados[it.chaveFotos()] ?: 0) > 0 }.thenByDescending { it.pesadoEm })
    val comFoto = pesados.count { (fotografados[it.chaveFotos()] ?: 0) > 0 }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            CabecalhoManejo(
                titulo = "Fotos da pesagem",
                subtitulo = "Animais pesados hoje",
                aplicados = comFoto,
                onVoltar = onVoltar,
                rotuloContador = "com foto"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Toque no animal e fotografe de lado, com ele inteiro na foto, a uns 5 metros. " +
                            "A foto vai com o peso da balança.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            aviso?.let { (texto, erro) ->
                item {
                    Text(
                        texto,
                        modifier = Modifier.fillMaxWidth()
                            .background(SageSurface, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (erro) DangerText else SuccessText
                    )
                }
            }
            if (pesados.size > 6) {
                item {
                    OutlinedTextField(
                        value = busca,
                        onValueChange = { busca = it.filter { c -> c.isDigit() }.take(8) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        textStyle = MaterialTheme.typography.campo,
                        placeholder = { Text("Últimos números do brinco", style = MaterialTheme.typography.bodyLarge) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = gestbovFieldColors()
                    )
                }
            }
            if (pesados.isEmpty()) {
                item {
                    Text(
                        "Nenhum animal pesado hoje. Pese e toque em \"Finalizar e salvar\" na Pesagem; " +
                                "depois os animais aparecem aqui para a foto.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
            } else if (lista.isEmpty()) {
                item {
                    Text(
                        "Nenhum brinco pesado hoje termina com $digitos.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
            }
            items(lista, key = { it.id }) { p ->
                LinhaPesado(p, fotografados[p.chaveFotos()] ?: 0) { abrirCamera(p) }
            }
        }
    }

    pesado(fotografandoId)?.let { p ->
        CameraFotoDialog(
            titulo = "Brinco ${p.brinco} · ${textoKg(p.peso)} kg",
            jaTiradas = emptySet(),
            arquivos = arquivos,
            onTirada = { foto ->
                fotografandoId = null
                revisando = p.id to foto
            },
            onFechar = { fotografandoId = null }
        )
    }

    revisando?.let { (id, foto) ->
        val p = pesado(id)
        val nome = "${foto.chave}.jpg"
        if (p == null) {
            // o animal saiu da lista enquanto a câmera estava aberta (pesagem recusada, outro dia)
            LaunchedEffect(nome) {
                delay(3_000) // app reaberto: a lista ainda pode estar carregando do banco
                onDescartarArquivo(nome)
                revisando = null
                aviso = "Esse animal não está mais na lista: a foto foi descartada." to true
            }
            return@let
        }
        AlertDialogPadrao(
            onDismissRequest = {
                onDescartarArquivo(nome)
                revisando = null
            },
            title = { Text("Brinco ${p.brinco} · ${textoKg(p.peso)} kg") },
            text = {
                // celular deitado: sobra pouca altura, e a foto tem que aparecer inteira
                val alturaFoto = if (LocalConfiguration.current.screenHeightDp < 480) 150.dp else 260.dp
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ImagemArquivo(
                        nome, arquivos, 1080, null,
                        Modifier.fillMaxWidth().height(alturaFoto), ContentScale.Fit
                    )
                    Text(
                        "Ficou bom? O animal aparece inteiro e de lado? Confira se é o brinco certo.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        revisando = null
                        onUsarFoto(p, foto) { erro ->
                            aviso = if (erro == null) "Foto do brinco ${p.brinco} guardada. Ela sobe sozinha." to false
                            else erro to true
                        }
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                ) { Text("Usar foto", style = MaterialTheme.typography.titleSmall) }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        onDescartarArquivo(nome)
                        revisando = null
                        fotografandoId = p.id
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Tirar de novo", style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
            }
        )
    }
}

/** A foto em conferência: id em pesados_do_dia, chave, hora, posição e inclinação. */
private val FotoEmRevisaoSaver = listSaver<Pair<Long, FotoTirada>?, Any?>(
    save = { revisao ->
        if (revisao == null) emptyList()
        else listOf(
            revisao.first, revisao.second.chave, revisao.second.tiradaEm, revisao.second.posicao.codigo,
            revisao.second.inclinacao?.inclinacao, revisao.second.inclinacao?.rotacao
        )
    },
    restore = { v ->
        val posicao = PosicaoFoto.deCodigo(v[3] as String) ?: PosicaoFoto.LATERAL_ESQUERDA
        val inclinacao = (v[4] as Double?)?.let { InclinacaoFoto(it, v[5] as Double?) }
        (v[0] as Long) to FotoTirada(v[1] as String, v[2] as Long, posicao, inclinacao)
    }
)

/** Uma linha grande (de luva): brinco bem visível, peso, hora e se já tem foto. */
@Composable
private fun LinhaPesado(p: PesadoDoDia, fotos: Int, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Brinco ${p.brinco}",
                fontSize = spLimitado(22f),
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${textoKg(p.peso)} kg · pesado às ${HORA.format(Date(p.pesadoEm))}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        if (fotos > 0) {
            Text(
                if (fotos == 1) "✓ 1 foto" else "✓ $fotos fotos",
                style = MaterialTheme.typography.titleSmall,
                color = SuccessText,
                textAlign = TextAlign.End
            )
        }
        Icon(Icons.Outlined.PhotoCamera, contentDescription = "Tirar foto", tint = AccentText, modifier = Modifier.size(32.dp))
    }
}

private val HORA = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR"))
