package br.com.alura.gestbov.campo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import br.com.alura.gestbov.MainActivity

/**
 * Serviço em primeiro plano só para o Android não derrubar o app (e com ele as conexões
 * Bluetooth do bastão e da balança) quando a tela bloqueia ou o app vai para segundo plano.
 * As conexões continuam no ViewModel; o serviço apenas mantém o processo vivo e mostra um aviso.
 *
 * Quem liga e desliga é o ViewModel, conforme o estado do bastão e da balança.
 */
class ServicoCampo : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val texto = intent?.getStringExtra(EXTRA_TEXTO) ?: "Bastão e balança em uso"
        try {
            criarCanal()
            val notificacao = montarAviso(texto)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(ID_AVISO, notificacao, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(ID_AVISO, notificacao)
            }
        } catch (e: Exception) {
            // sem permissão de Bluetooth, app em segundo plano, etc.: o app segue sem o serviço
            Log.w(TAG, "Não consegui subir o serviço de campo: $e")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopSelf()
    }

    private fun criarCanal() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gerente = getSystemService(NotificationManager::class.java) ?: return
        if (gerente.getNotificationChannel(CANAL) != null) return
        gerente.createNotificationChannel(
            NotificationChannel(CANAL, "Bastão e balança", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Aviso fixo enquanto o bastão ou a balança estão conectados."
                setShowBadge(false)
            }
        )
    }

    private fun montarAviso(texto: String): Notification {
        val abrir = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("GestBov no curral")
            .setContentText(texto)
            .setContentIntent(abrir)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val TAG = "ServicoCampo"
        private const val CANAL = "gestbov_campo"
        private const val ID_AVISO = 4217
        private const val EXTRA_TEXTO = "texto"

        /** Liga o serviço ou só troca o texto do aviso (se já estiver ligado). Nunca derruba o app. */
        fun iniciarOuAtualizar(contexto: Context, texto: String) {
            runCatching {
                ContextCompat.startForegroundService(
                    contexto,
                    Intent(contexto, ServicoCampo::class.java).putExtra(EXTRA_TEXTO, texto)
                )
            }.onFailure { Log.w(TAG, "Não consegui iniciar o serviço de campo: $it") }
        }

        fun parar(contexto: Context) {
            runCatching { contexto.stopService(Intent(contexto, ServicoCampo::class.java)) }
        }
    }
}
