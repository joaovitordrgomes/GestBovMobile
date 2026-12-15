package br.com.alura.gestbov.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela

/**
 * AlertDialog centralizado para manter a identidade visual do GestBov.
 * O conteúdo e as ações continuam definidos em cada tela.
 */
@Composable
fun AlertDialogPadrao(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable () -> Unit = {},
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        containerColor = Surface,
        tonalElevation = 0.dp,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        iconContentColor = MaterialTheme.colorScheme.primary,
        // a janela do diálogo volta para a letra do sistema: cada parte recebe a letra do app
        confirmButton = { LetraDoAppEmJanela(confirmButton) },
        dismissButton = { LetraDoAppEmJanela(dismissButton) },
        title = title?.let { t -> { LetraDoAppEmJanela(t) } },
        text = text?.let { t -> { LetraDoAppEmJanela(t) } }
    )
}
