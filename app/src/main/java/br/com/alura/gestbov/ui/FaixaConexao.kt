package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText

/**
 * Faixa fixa no rodapé: avisa quando está sem internet e quantos animais
 * aguardam envio. Com internet e pendências, oferece "Enviar agora".
 * Quem chama decide quando mostrar (offline ou pendentes > 0).
 */
@Composable
fun FaixaConexao(
    online: Boolean,
    pendentesAnimais: Int,
    pendentesAplicacoes: Int,
    onEnviarAgora: () -> Unit,
    modifier: Modifier = Modifier,
    /** Por que algo não subiu (mostrado abaixo do contador). */
    erro: String? = null,
    enviando: Boolean = false,
    /** Fecha o aviso (volta sozinho se a situação mudar). null = sem botão de fechar. */
    onFechar: (() -> Unit)? = null,
    /** Quantos animais a base recusou (presos no celular com erro). */
    animaisComErro: Int = 0,
    /** Pede para descartar esses animais do celular. null = sem o botão. */
    onExcluirComErro: (() -> Unit)? = null,
    /** Abre a edição do animal recusado já no campo do problema. null = sem o botão. */
    onCorrigir: (() -> Unit)? = null,
    /** Pesagens feitas no curral esperando envio. */
    pendentesPesagens: Int = 0,
    /** Trocas de lote/pasto (mover animais) feitas sem internet, esperando envio. */
    pendentesTransferencias: Int = 0,
    /** Edições pela ficha feitas sem internet, esperando envio. */
    pendentesEdicoes: Int = 0,
    /** Fotos da pesagem esperando envio. Sobem sozinhas: não contam para o "Enviar agora". */
    pendentesFotos: Int = 0,
    /** true = as fotos só sobem no Wi-Fi (a faixa avisa). */
    fotosSoNoWifi: Boolean = false
) {
    val pendentes = pendentesAnimais + pendentesAplicacoes + pendentesPesagens + pendentesTransferencias + pendentesEdicoes
    val partes = listOfNotNull(
        pendentesAnimais.takeIf { it > 0 }?.let { "$it ${if (it == 1) "animal" else "animais"}" },
        pendentesAplicacoes.takeIf { it > 0 }?.let { "$it ${if (it == 1) "aplicação" else "aplicações"}" },
        pendentesPesagens.takeIf { it > 0 }?.let { "$it ${if (it == 1) "pesagem" else "pesagens"}" },
        pendentesTransferencias.takeIf { it > 0 }
            ?.let { "$it ${if (it == 1) "troca de lote/pasto" else "trocas de lote/pasto"}" },
        pendentesEdicoes.takeIf { it > 0 }?.let { "$it ${if (it == 1) "edição" else "edições"}" },
        pendentesFotos.takeIf { it > 0 }
            ?.let { "$it ${if (it == 1) "foto" else "fotos"}" + if (fotosSoNoWifi) " (só no Wi-Fi)" else "" }
    )
    val textoPendentes = (if (partes.size > 1) partes.dropLast(1).joinToString(", ") + " e " + partes.last()
    else partes.joinToString("")) + " aguardando envio"
    val texto = when {
        !online && partes.isNotEmpty() -> "Sem internet · $textoPendentes"
        !online -> "Sem internet · o que você cadastrar fica salvo no celular"
        else -> textoPendentes
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(WarningBg)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (online) Icons.Outlined.CloudUpload else Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = WarningText,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = texto,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = WarningText
            )
            if (online && pendentes > 0) {
                TextButton(onClick = onEnviarAgora, enabled = !enviando) {
                    Text(
                        if (enviando) "Enviando…" else "Enviar agora",
                        color = WarningText,
                    )
                }
            }
            if (onFechar != null) {
                IconButton(onClick = onFechar) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Fechar aviso",
                        tint = WarningText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        val temBotoes = animaisComErro > 0 && (onExcluirComErro != null || onCorrigir != null)
        if (erro != null && pendentes > 0) {
            Text(
                text = if (onCorrigir != null) erro else erro + " Toque no animal na lista para corrigir ou excluir.",
                modifier = Modifier.padding(start = 46.dp, end = 16.dp, bottom = if (temBotoes) 0.dp else 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = WarningText
            )
        }
        if (temBotoes) {
            LinhaQuebravel(
                modifier = Modifier.padding(start = 38.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onCorrigir != null) {
                    TextButton(onClick = onCorrigir) {
                        Text(
                            "Corrigir",
                            color = WarningText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (onExcluirComErro != null) {
                    TextButton(onClick = onExcluirComErro) {
                        Text(
                            if (animaisComErro == 1) "Excluir do celular"
                            else "Excluir os $animaisComErro",
                            color = WarningText,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}