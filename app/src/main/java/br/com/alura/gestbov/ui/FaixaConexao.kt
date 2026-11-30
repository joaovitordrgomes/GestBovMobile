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
    onExcluirComErro: (() -> Unit)? = null
) {
    val pendentes = pendentesAnimais + pendentesAplicacoes
    val partes = listOfNotNull(
        pendentesAnimais.takeIf { it > 0 }?.let { "$it ${if (it == 1) "animal" else "animais"}" },
        pendentesAplicacoes.takeIf { it > 0 }?.let { "$it ${if (it == 1) "aplicação" else "aplicações"}" }
    )
    val textoPendentes = partes.joinToString(" e ") + " aguardando envio"
    val texto = when {
        !online && pendentes > 0 -> "Sem internet · $textoPendentes"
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
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = WarningText
            )
            if (online && pendentes > 0) {
                TextButton(onClick = onEnviarAgora, enabled = !enviando) {
                    Text(
                        if (enviando) "Enviando…" else "Enviar agora",
                        color = WarningText,
                        fontWeight = FontWeight.Bold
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
        if (erro != null && pendentes > 0) {
            Text(
                text = erro + " Toque no animal na lista para corrigir ou excluir.",
                modifier = Modifier.padding(start = 46.dp, end = 16.dp, bottom = if (animaisComErro > 0 && onExcluirComErro != null) 0.dp else 8.dp),
                fontSize = 12.sp,
                color = WarningText
            )
        }
        if (animaisComErro > 0 && onExcluirComErro != null) {
            TextButton(
                onClick = onExcluirComErro,
                modifier = Modifier.padding(start = 38.dp, bottom = 2.dp)
            ) {
                Text(
                    if (animaisComErro == 1) "Excluir este animal do celular"
                    else "Excluir os $animaisComErro animais com erro",
                    color = WarningText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}