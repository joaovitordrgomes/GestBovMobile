package br.com.alura.gestbov.ui

import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.api.FotoParaClassificarDto
import br.com.alura.gestbov.api.FotosSemPosicaoResponse
import br.com.alura.gestbov.balanca.textoKg
import br.com.alura.gestbov.data.PosicaoFoto
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Só para o cargo dev: as fotos que subiram sem posição (o peão não escolhe o lado no curral),
 * uma por vez, com um botão para cada lado. Marcar grava na base (PATCH) e passa para a próxima;
 * "Pular" deixa para depois. Só funciona com internet: nada fica na fila do celular.
 */
@Composable
fun ClassificarFotosScreen(
    onCarregar: ((FotosSemPosicaoResponse?, String?) -> Unit) -> Unit,
    onMarcar: (FotoParaClassificarDto, PosicaoFoto, (String?) -> Unit) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var fotos by remember { mutableStateOf<List<FotoParaClassificarDto>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var indice by remember { mutableIntStateOf(0) }
    var marcadas by remember { mutableIntStateOf(0) }
    var carregando by remember { mutableStateOf(true) }
    var enviando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var ultima by remember { mutableStateOf<String?>(null) }
    var pedido by remember { mutableIntStateOf(0) }

    LaunchedEffect(pedido) {
        carregando = true
        erro = null
        onCarregar { resposta, motivo ->
            carregando = false
            if (resposta != null) {
                fotos = resposta.itens
                total = resposta.total
                indice = 0
            } else {
                erro = motivo
            }
        }
    }

    val atual = fotos.getOrNull(indice)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            CabecalhoManejo(
                titulo = "Classificar fotos",
                subtitulo = "Só dev · de que lado é a foto",
                aplicados = marcadas,
                onVoltar = onVoltar,
                rotuloContador = "marcadas"
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ultima?.let { Aviso(it, erro = false) }
            erro?.let { Aviso(it, erro = true) }

            when {
                carregando -> Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryGreen)
                }

                atual == null -> {
                    Text(
                        if (fotos.isEmpty() && erro == null) "Nenhuma foto sem lado. Tudo classificado."
                        else if (erro == null) "Acabou esta leva. Toque em \"Buscar mais\" para ver se tem outras."
                        else "",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = { ultima = null; pedido++ },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (erro != null) "Tentar de novo" else "Buscar mais", color = TextPrimary) }
                }

                else -> {
                    val restantes = (total - marcadas).coerceAtLeast(fotos.size - indice)
                    Text(
                        "Brinco ${atual.brinco ?: "?"}" + (atual.pesoKg?.let { " · ${textoKg(it)} kg" } ?: ""),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        listOfNotNull(
                            atual.tiradaEm?.let { horaDaFoto(it) },
                            atual.inclinacao?.let { "inclinação ${"%.0f".format(it)}°" },
                            "faltam $restantes"
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    FotoDaBase(atual.miniaturaUrl)

                    PosicaoFoto.values().toList().chunked(2).forEach { par ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            par.forEach { p ->
                                Button(
                                    onClick = {
                                        enviando = true
                                        erro = null
                                        onMarcar(atual, p) { motivo ->
                                            enviando = false
                                            if (motivo == null) {
                                                marcadas++
                                                ultima = "Brinco ${atual.brinco ?: "?"}: ${p.rotulo.lowercase()}."
                                                indice++
                                            } else {
                                                erro = motivo
                                            }
                                        }
                                    },
                                    enabled = !enviando,
                                    modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                                ) { Text(p.rotulo, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center) }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { erro = null; indice++ },
                        enabled = !enviando,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Pular (não dá para saber)", color = TextSecondary) }
                }
            }
        }
    }
}

@Composable
private fun Aviso(texto: String, erro: Boolean) {
    Text(
        texto,
        modifier = Modifier.fillMaxWidth()
            .background(SageSurface, RoundedCornerShape(12.dp))
            .padding(12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = if (erro) DangerText else SuccessText
    )
}

/** A miniatura assinada da base (até 400 px), baixada sem biblioteca de imagens. */
@Composable
private fun FotoDaBase(url: String?) {
    val imagem by produceState<ImageBitmap?>(null, url) {
        value = null
        value = url?.let { baixarImagem(it) }
    }
    Box(
        Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(12.dp)).background(SageSurface),
        contentAlignment = Alignment.Center
    ) {
        val img = imagem
        if (img != null) {
            Image(img, contentDescription = "Foto do animal", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            CircularProgressIndicator(color = PrimaryGreen)
        }
    }
}

private val clienteImagens by lazy {
    OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
}

private suspend fun baixarImagem(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        clienteImagens.newCall(Request.Builder().url(url).build()).execute().use { resposta ->
            if (!resposta.isSuccessful) return@use null
            val bytes = resposta.body?.bytes() ?: return@use null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    } catch (e: Exception) {
        Log.w("ClassificarFotos", "Miniatura não veio: $e")
        null
    }
}

private val HORA_FOTO = DateTimeFormatter.ofPattern("dd/MM HH:mm")

private fun horaDaFoto(iso: String): String? = try {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(HORA_FOTO)
} catch (e: Exception) {
    null
}
