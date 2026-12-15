package br.com.alura.gestbov.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.TextPrimary

/**
 * Notificações do GestBov: o aviso fixo "bastão/balança conectados" (que segura a conexão com a
 * tela bloqueada) e os avisos de envio. No Samsung elas estavam bloqueadas e o Android descartava
 * tudo em silêncio ("Suppressing notification ... by user request").
 */
object PermissaoNotificacoes {
    private const val ARQUIVO = "gestbov_avisos"
    private const val K_DISPENSADO = "notificacoes_dispensado"

    fun ativas(contexto: Context): Boolean {
        val permissao = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        return permissao && NotificationManagerCompat.from(contexto).areNotificationsEnabled()
    }

    fun dispensado(contexto: Context): Boolean =
        contexto.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).getBoolean(K_DISPENSADO, false)

    fun dispensar(contexto: Context) {
        contexto.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).edit().putBoolean(K_DISPENSADO, true).apply()
    }

    /** Abre a tela de notificações do GestBov nas configurações do Android. */
    fun abrirConfiguracoes(contexto: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { contexto.startActivity(intent) }
    }
}

private fun Context.acharActivityNotif(): Activity? {
    var atual: Context = this
    while (atual is ContextWrapper) {
        if (atual is Activity) return atual
        atual = atual.baseContext
    }
    return null
}

/**
 * Pergunta UMA vez (na tela inicial) se pode ativar os avisos, explicando para que servem.
 * "Agora não" não pergunta de novo; dá para ativar depois em Configurações.
 * Se o Android não mostrar mais o pedido (negado antes), abre as configurações do app.
 */
@Composable
fun PedirNotificacoes() {
    val contexto = LocalContext.current
    var ativas by remember { mutableStateOf(PermissaoNotificacoes.ativas(contexto)) }
    var dispensado by remember { mutableStateOf(PermissaoNotificacoes.dispensado(contexto)) }
    // voltou das configurações do Android: confere de novo
    LifecycleResumeEffect(Unit) {
        ativas = PermissaoNotificacoes.ativas(contexto)
        onPauseOrDispose { }
    }
    val pedido = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        ativas = PermissaoNotificacoes.ativas(contexto)
        if (!ok) {
            val activity = contexto.acharActivityNotif()
            val podePerguntar = Build.VERSION.SDK_INT >= 33 && activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
            // negado de vez: o Android não mostra mais o pedido, só as configurações resolvem
            if (!podePerguntar) PermissaoNotificacoes.abrirConfiguracoes(contexto)
            else {
                PermissaoNotificacoes.dispensar(contexto)
                dispensado = true
            }
        }
    }

    if (ativas || dispensado) return

    AlertDialogPadrao(
        onDismissRequest = { },
        title = { Text("Ativar os avisos do GestBov?") },
        text = {
            Text(
                "O app avisa quando o bastão e a balança estão conectados e mantém a conexão com a " +
                        "tela bloqueada. Hoje o Android está escondendo esses avisos.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val precisaPermissao = Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                        if (precisaPermissao) pedido.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else PermissaoNotificacoes.abrirConfiguracoes(contexto) // permitido, mas desligado no Android
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                ) { Text("Ativar avisos", style = MaterialTheme.typography.titleSmall) }
                OutlinedButton(
                    onClick = {
                        PermissaoNotificacoes.dispensar(contexto)
                        dispensado = true
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Agora não", style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
            }
        }
    )
}
