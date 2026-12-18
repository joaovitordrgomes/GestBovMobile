package br.com.alura.gestbov.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.com.alura.gestbov.api.ApiClient
import br.com.alura.gestbov.avisos.AvisosApp
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.ArquivosFoto
import br.com.alura.gestbov.data.SessionStore
import br.com.alura.gestbov.ui.theme.Aparencia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * A internet de agora serve para mandar foto? Foto pesa vários MB: sem a opção "Enviar fotos pelos
 * dados móveis", só no Wi-Fi. Wi-Fi roteado de outro celular (o Android marca como limitado) gasta
 * os dados móveis dele, então também não conta.
 */
fun redeServeParaFotos(contexto: Context): Boolean {
    try {
        val cm = contexto.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val rede = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        if (!rede.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        if (Aparencia.fotosDadosMoveis) return true
        return rede.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
                !rede.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    } catch (e: Exception) {
        Log.w("EnvioFotos", "Não consegui ver a conexão: $e")
        return false
    }
}

/**
 * Envio das fotos da pesagem com o app fechado. Separado de [EnvioSegundoPlano] porque a exigência
 * de rede é outra (Wi-Fi) e porque foto demora: as pesagens não esperam por ela.
 */
object EnvioFotosSegundoPlano {
    private const val NOME = "gestbov_envio_fotos"

    /** Ao sair do app. REPLACE: a opção dos dados móveis pode ter mudado desde o último agendamento. */
    fun agendar(contexto: Context) = enfileirar(contexto, ExistingWorkPolicy.REPLACE)

    /** Chamado pelo próprio trabalho, com fotos ainda na fila: roda de novo logo depois de terminar. */
    internal fun continuar(contexto: Context) = enfileirar(contexto, ExistingWorkPolicy.APPEND_OR_REPLACE)

    private fun enfileirar(contexto: Context, seJaExiste: ExistingWorkPolicy) {
        val rede = if (Aparencia.fotosDadosMoveis) NetworkType.CONNECTED else NetworkType.UNMETERED
        val pedido = OneTimeWorkRequestBuilder<EnvioFotosWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(rede).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(contexto.applicationContext).enqueueUniqueWork(NOME, seJaExiste, pedido)
    }

    fun cancelar(contexto: Context) {
        WorkManager.getInstance(contexto.applicationContext).cancelUniqueWork(NOME)
    }
}

class EnvioFotosWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        Aparencia.iniciar(ctx)
        if (!Aparencia.envioSegundoPlano) return Result.success()
        // app aberto: ele mesmo envia (e agenda de novo ao sair, se sobrar foto)
        if (EstadoApp.emPrimeiroPlano) return Result.success()
        // sem "Manter conectado", ou login vencido: as fotos esperam o peão abrir o app
        val sessao = SessionStore(ctx).carregar() ?: return Result.success()
        val fazendaId = sessao.fazendaId

        val db = AppDatabase.get(ctx)
        val api = ApiClient.criarParaFotos(tokenProvider = { sessao.token }, aoNaoAutorizado = {})
        val envio = EnvioFotos(db, api, ArquivosFoto(ctx)) { AvisosApp.registroRecusado(ctx, it) }

        val inicio = SystemClock.elapsedRealtime()
        val resultado = try {
            envio.enviar(fazendaId) {
                !EstadoApp.emPrimeiroPlano && redeServeParaFotos(ctx) &&
                        SystemClock.elapsedRealtime() - inicio < TEMPO_MAXIMO_MS
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fotos em segundo plano: envio falhou: $e")
            null
        }

        val restam = db.fotoPesagemDao().contarPendentes(fazendaId).first()
        Log.i(TAG, "Fotos em segundo plano: ${resultado?.enviadas ?: 0} enviadas, $restam na fila")
        return when {
            restam == 0 || EstadoApp.emPrimeiroPlano -> Result.success()
            // acabou só o tempo desta rodada: continua, sem contar como falha
            resultado != null && !resultado.falhou && resultado.enviadas > 0 -> {
                EnvioFotosSegundoPlano.continuar(ctx)
                Result.success()
            }
            // base fora do ar, ou as pesagens ainda não subiram: espera crescente
            runAttemptCount < MAX_TENTATIVAS -> Result.retry()
            else -> Result.success() // desiste por ora; o app tenta quando for aberto
        }
    }

    private companion object {
        const val TAG = "EnvioFotos"
        const val MAX_TENTATIVAS = 10

        /** O Android interrompe o trabalho em 10 min: depois de 4 não começa outra foto. */
        const val TEMPO_MAXIMO_MS = 4 * 60_000L
    }
}

/**
 * Aviso antes de sair da conta. [registros] = pesagens, cadastros etc. que não subiram; [fotos] =
 * todas as fotos que só existem neste celular, inclusive as recusadas.
 */
fun textoSairDaConta(registros: Int, fotos: Int): String {
    val partes = mutableListOf<String>()
    if (registros > 0) {
        partes += (if (registros == 1) "Há 1 registro que ainda não subiu para a base. "
        else "Há $registros registros que ainda não subiram para a base. ") +
                "Ao sair, os dados da fazenda são apagados deste celular e esses registros serão PERDIDOS."
    }
    if (fotos > 0) {
        partes += (if (fotos == 1) "Há 1 foto da pesagem que não foi enviada. Ao sair, ela será PERDIDA: "
        else "Há $fotos fotos da pesagem que não foram enviadas. Ao sair, elas serão PERDIDAS: ") +
                "fotos não entram no backup e não há como recuperar."
    }
    partes += if (fotos > 0 && !Aparencia.fotosDadosMoveis) {
        "Conecte-se ao Wi-Fi e espere o envio terminar antes de sair."
    } else {
        "Conecte-se à internet e espere o envio terminar antes de sair."
    }
    return partes.joinToString("\n\n")
}
