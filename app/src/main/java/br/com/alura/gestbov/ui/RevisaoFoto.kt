package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.data.ArquivosFoto
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.TextPrimary

/**
 * "Ficou bom?": a foto que a câmera acabou de gravar, antes de valer. Igual na Pesagem e em
 * "Fotos da pesagem". Fechar sem escolher (voltar, tocar fora) descarta, como "Tirar de novo"
 * sem reabrir a câmera.
 */
@Composable
fun RevisaoFotoDialog(
    titulo: String,
    /** Nome do arquivo em [ArquivosFoto] ("<chave>.jpg"). */
    nomeArquivo: String,
    arquivos: ArquivosFoto,
    onUsar: () -> Unit,
    onTirarDeNovo: () -> Unit,
    onDescartar: () -> Unit
) {
    AlertDialogPadrao(
        onDismissRequest = onDescartar,
        title = { Text(titulo) },
        text = {
            // celular deitado: sobra pouca altura, e a foto tem que aparecer inteira
            val alturaFoto = if (LocalConfiguration.current.screenHeightDp < 480) 150.dp else 260.dp
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ImagemArquivo(
                    nomeArquivo, arquivos, 1080, null,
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
                onClick = onUsar,
                modifier = Modifier.heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
            ) { Text("Usar foto", style = MaterialTheme.typography.titleSmall) }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onTirarDeNovo,
                modifier = Modifier.heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Tirar de novo", style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
        }
    )
}

/** A [FotoTirada] em conferência, para sobreviver ao giro (a câmera deitada recria a activity). */
internal val FotoTiradaSaver = listSaver<FotoTirada?, Any?>(
    save = { f ->
        if (f == null) emptyList()
        else listOf(f.chave, f.tiradaEm, f.inclinacao?.inclinacao, f.inclinacao?.rotacao)
    },
    restore = { v ->
        if (v.size < 4) null
        else FotoTirada(
            v[0] as String,
            v[1] as Long,
            (v[2] as Double?)?.let { InclinacaoFoto(it, v[3] as Double?) }
        )
    }
)
