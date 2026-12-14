package br.com.alura.gestbov.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** O que foi feito hoje neste celular/fazenda, para o administrador saber sem abrir o site. */
data class ResumoDia(
    val cadastrados: Int = 0,
    val aplicacoes: Int = 0,
    val pesagens: Int = 0,
    val pendentes: Int = 0,
    val comErro: Int = 0
) {
    val vazio: Boolean get() = cadastrados + aplicacoes + pesagens + pendentes + comErro == 0
}

/**
 * Conta pelo histórico do dia (local + o que veio da base). Cadastro conta por brinco:
 * o "Animal cadastrado" do celular e a "Entrada no rebanho" da base são o mesmo animal.
 */
fun calcularResumoDia(
    eventos: List<Evento>,
    pendentes: Int,
    comErro: Int,
    agora: Long = System.currentTimeMillis()
): ResumoDia {
    val hoje = eventos.filter { DateUtils.isToday(it.dataHora) && it.dataHora <= agora + 60_000 }
    return ResumoDia(
        cadastrados = hoje.filter { it.tipo == TipoEvento.ENTRADA }
            .map { it.brinco.trim().lowercase() }.distinct().size,
        aplicacoes = hoje.count {
            it.tipo == TipoEvento.APLICACAO && !it.titulo.startsWith("Aplicação NÃO")
        },
        pesagens = hoje.count { it.tipo == TipoEvento.PESAGEM },
        pendentes = pendentes,
        comErro = comErro
    )
}

private fun plural(n: Int, um: String, varios: String) = "$n ${if (n == 1) um else varios}"

/** Linha curta para o card: "23 cadastrados · 2 pendentes · 1 com erro". */
fun ResumoDia.linha(): String = listOfNotNull(
    plural(cadastrados, "cadastrado", "cadastrados"),
    aplicacoes.takeIf { it > 0 }?.let { plural(it, "aplicação", "aplicações") },
    pesagens.takeIf { it > 0 }?.let { plural(it, "pesagem", "pesagens") },
    plural(pendentes, "pendente", "pendentes"),
    comErro.takeIf { it > 0 }?.let { "$it com erro" }
).joinToString(" · ")

/** Mensagem para o WhatsApp (o *negrito* é do próprio WhatsApp). */
fun ResumoDia.textoWhatsApp(fazenda: String?, usuario: String?): String {
    val data = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).format(Date())
    return buildString {
        append("*GestBov · resumo de $data*")
        fazenda?.takeIf { it.isNotBlank() }?.let { append("\nFazenda $it") }
        append("\n\n✅ ").append(plural(cadastrados, "animal cadastrado", "animais cadastrados"))
        if (aplicacoes > 0) append("\n💉 ").append(plural(aplicacoes, "aplicação", "aplicações"))
        if (pesagens > 0) append("\n⚖️ ").append(plural(pesagens, "pesagem", "pesagens"))
        append("\n⏳ ").append(plural(pendentes, "registro pendente", "registros pendentes"))
        if (pendentes > 0) append(" (só no celular, sobem com internet)")
        if (comErro > 0) append("\n⚠️ ").append(plural(comErro, "animal com erro", "animais com erro"))
            .append(" (a base recusou; corrigir no app)")
        usuario?.takeIf { it.isNotBlank() }?.let { append("\n\nEnviado por $it") }
    }
}

/**
 * Abre o WhatsApp já com o texto (o usuário escolhe o contato e envia: nada sai sozinho).
 * Sem WhatsApp: tenta o Business; sem nenhum, abre o "Compartilhar" do Android.
 */
fun compartilharNoWhatsApp(contexto: Context, texto: String, tituloSeletor: String = "Enviar resumo do dia") {
    fun intent(pacote: String?) = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, texto)
        if (pacote != null) setPackage(pacote)
        if (contexto !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    for (pacote in listOf("com.whatsapp", "com.whatsapp.w4b")) {
        try {
            contexto.startActivity(intent(pacote))
            return
        } catch (_: ActivityNotFoundException) {
            // não instalado: tenta o próximo
        }
    }
    contexto.startActivity(
        Intent.createChooser(intent(null), tituloSeletor).apply {
            if (contexto !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    )
}

@Composable
fun CardResumoDia(
    resumo: ResumoDia,
    onCompartilhar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Today,
                contentDescription = null,
                tint = AccentText,
                modifier = Modifier.size(24.dp)
            )
            Column(Modifier.weight(1f)) {
                Text("Hoje", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(resumo.linha(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        Button(
            onClick = onCompartilhar,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
        ) {
            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Enviar resumo por WhatsApp", style = MaterialTheme.typography.labelLarge)
        }
    }
}
