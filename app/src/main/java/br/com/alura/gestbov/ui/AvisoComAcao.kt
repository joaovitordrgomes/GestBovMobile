package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentText

/**
 * O botão que resolve o erro ("Cadastrar", "Tentar de novo", "Abrir ficha"...).
 * Regra do app: toda mensagem de erro que tem conserto vem com o conserto ao lado.
 */
class AcaoAviso(val rotulo: String, val executar: () -> Unit)

/** Texto do aviso + o botão que resolve (quando houver), lado a lado; quebra com letra grande. */
@Composable
fun AvisoComAcao(
    texto: String,
    erro: Boolean,
    acao: AcaoAviso?,
    modifier: Modifier = Modifier
) {
    LinhaQuebravel(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = texto,
            modifier = Modifier.padding(vertical = 10.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (erro) MaterialTheme.colorScheme.error else AccentText
        )
        if (acao != null) {
            OutlinedButton(
                onClick = acao.executar,
                modifier = Modifier.heightIn(min = 44.dp)
            ) { Text(acao.rotulo, color = AccentText) }
        }
    }
}
