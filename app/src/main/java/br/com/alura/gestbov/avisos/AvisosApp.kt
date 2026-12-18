package br.com.alura.gestbov.avisos

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.com.alura.gestbov.MainActivity
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.ui.PermissaoNotificacoes
import br.com.alura.gestbov.ui.theme.Aparencia
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Notificações de coisas importantes, geradas no próprio celular (não precisam do backend):
 *  - dados parados: registros só no celular há mais de 1 dia (no curral não tem internet);
 *  - a base recusou um registro (pesagem, aplicação, cadastro, anotação...): precisa de correção;
 *  - fim da carência: animais que saíram da carência (liberados para venda/abate).
 *
 * Cada tipo liga/desliga nas configurações do app ([Aparencia]). A conferência de dados parados e
 * de carência roda a cada 6 h ([AvisosWorker]), mesmo com o app fechado.
 */
object AvisosApp {
    private const val TAG = "AvisosApp"
    private const val CANAL = "gestbov_avisos_rebanho"
    private const val ARQUIVO = "gestbov_avisos_estado"
    private const val TRABALHO = "gestbov_avisos_periodicos"

    private const val ID_PARADOS = 5101
    private const val ID_RECUSAS = 5102
    private const val ID_CARENCIA = 5103

    private const val UM_DIA_MS = 24 * 60 * 60 * 1000L

    /** Carência que acabou há mais que isso não é avisada (é notícia velha). */
    private const val DIAS_AVISAR_CARENCIA = 7

    private val gson = Gson()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- agenda

    /** Agenda a conferência periódica (KEEP: chamar várias vezes não duplica). */
    fun agendar(ctx: Context) {
        runCatching {
            val pedido = PeriodicWorkRequestBuilder<AvisosWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(ctx.applicationContext)
                .enqueueUniquePeriodicWork(TRABALHO, ExistingPeriodicWorkPolicy.KEEP, pedido)
        }.onFailure { Log.w(TAG, "Não consegui agendar os avisos: $it") }
    }

    /** Fazenda da sessão aberta (null = saiu da conta: nada é avisado). */
    fun definirFazenda(ctx: Context, fazendaId: String?) {
        val p = prefs(ctx)
        if (fazendaId == null) {
            p.edit().remove("fazenda").remove("pendentes_desde").apply()
            cancelar(ctx, ID_PARADOS)
            cancelar(ctx, ID_CARENCIA)
        } else {
            p.edit().putString("fazenda", fazendaId).apply()
        }
    }

    // ---------------------------------------------------------- dados parados

    /** O app avisa quantos registros estão só no celular: guarda desde quando há pendências. */
    fun pendentesMudaram(ctx: Context, quantidade: Int) {
        val p = prefs(ctx)
        if (quantidade <= 0) {
            p.edit().remove("pendentes_desde").apply()
            cancelar(ctx, ID_PARADOS)
        } else if (!p.contains("pendentes_desde")) {
            p.edit().putLong("pendentes_desde", System.currentTimeMillis()).apply()
        }
    }

    suspend fun verificarParados(ctx: Context, db: AppDatabase, fazendaId: String) {
        val p = prefs(ctx)
        val n = contarPendentes(db, fazendaId)
        if (n == 0) {
            pendentesMudaram(ctx, 0)
            return
        }
        val agora = System.currentTimeMillis()
        val desde = p.getLong("pendentes_desde", 0L).takeIf { it > 0L } ?: run {
            p.edit().putLong("pendentes_desde", agora).apply()
            return
        }
        if (agora - desde < UM_DIA_MS) return
        // no máximo um aviso por dia
        if (agora - p.getLong("ultimo_aviso_parados", 0L) < UM_DIA_MS) return
        Aparencia.iniciar(ctx)
        if (!Aparencia.avisoParados) return
        val fotos = db.fotoPesagemDao().contarPendentes(fazendaId).first()
        val dias = ((agora - desde) / UM_DIA_MS).toInt().coerceAtLeast(1)
        mostrar(
            ctx, ID_PARADOS, android.R.drawable.stat_notify_sync,
            "Dados ainda não enviados",
            "${if (n == 1) "1 registro está" else "$n registros estão"} só no celular há " +
                    "${if (dias == 1) "mais de 1 dia" else "$dias dias"}. Abra o GestBov onde tiver " +
                    "internet (perto da sede) para enviar para a base." +
                    if (fotos > 0 && !Aparencia.fotosDadosMoveis) " As fotos da pesagem só sobem no Wi-Fi." else ""
        )
        p.edit().putLong("ultimo_aviso_parados", agora).apply()
    }

    private suspend fun contarPendentes(db: AppDatabase, fazendaId: String): Int =
        db.animalDao().listar(fazendaId).count { it.remotoId == null } +
                db.aplicacaoPendenteDao().contar(fazendaId).first() +
                db.pesagemPendenteDao().contar(fazendaId).first() +
                db.transferenciaPendenteDao().contar(fazendaId).first() +
                db.edicaoPendenteDao().contar(fazendaId).first() +
                db.anotacaoCampoDao().contarPendentes(fazendaId).first() +
                db.fotoPesagemDao().contarPendentes(fazendaId).first()

    // ---------------------------------------------------------- recusas da base

    /** A base recusou um registro da fila (o detalhe já está no histórico). */
    fun registroRecusado(ctx: Context, descricao: String) {
        Aparencia.iniciar(ctx)
        if (!Aparencia.avisoRecusas) return
        val p = prefs(ctx)
        val n = p.getInt("recusas_nao_vistas", 0) + 1
        p.edit().putInt("recusas_nao_vistas", n).apply()
        mostrar(
            ctx, ID_RECUSAS, android.R.drawable.stat_notify_error,
            if (n == 1) "A base recusou um registro" else "A base recusou $n registros",
            (if (n == 1) descricao else "Último: $descricao") + ". Veja o motivo no histórico e corrija."
        )
    }

    /**
     * Recusas que se repetem a cada sincronização (ex.: cadastro de animal com erro): só avisa as
     * novas. [itens]: chave única -> descrição. [grupo] separa os tipos de recusa.
     */
    fun recusasNovas(ctx: Context, grupo: String, itens: Map<String, String>) {
        val p = prefs(ctx)
        val chave = "avisadas_$grupo"
        val ja = p.getStringSet(chave, emptySet()).orEmpty()
        itens.filterKeys { it !in ja }.values.forEach { registroRecusado(ctx, it) }
        // só guarda as que continuam recusadas: se voltar a falhar depois de corrigida, avisa de novo
        p.edit().putStringSet(chave, itens.keys).apply()
    }

    /** Abriu o app: as recusas avisadas já podem ser vistas no histórico. */
    fun limparRecusas(ctx: Context) {
        prefs(ctx).edit().putInt("recusas_nao_vistas", 0).apply()
        cancelar(ctx, ID_RECUSAS)
    }

    // ---------------------------------------------------------------- carência

    /**
     * Guarda o fim da carência de cada animal (id na base -> yyyy-MM-dd). Junta com o que já
     * estava: quando a carência acaba, a base tira o animal da lista, e é justamente aí que o
     * aviso tem de sair. Fins com mais de 30 dias saem.
     */
    fun guardarCarencias(ctx: Context, fazendaId: String, carencias: Map<String, String>) {
        val p = prefs(ctx)
        val chave = "carencias_$fazendaId"
        val antigas = lerMapa(p.getString(chave, null))
        val corte = diaApi(System.currentTimeMillis() - 30 * UM_DIA_MS)
        val juntas = (antigas + carencias.filterValues { it.isNotBlank() }).filterValues { it >= corte }
        if (juntas != antigas) p.edit().putString(chave, gson.toJson(juntas)).apply()
    }

    suspend fun verificarCarencias(ctx: Context, db: AppDatabase, fazendaId: String) {
        Aparencia.iniciar(ctx)
        if (!Aparencia.avisoCarencia) return
        val p = prefs(ctx)
        val fins = lerMapa(p.getString("carencias_$fazendaId", null))
        if (fins.isEmpty()) return
        val hoje = diaApi(System.currentTimeMillis())
        val limite = diaApi(System.currentTimeMillis() - DIAS_AVISAR_CARENCIA * UM_DIA_MS)
        val chaveAvisadas = "carencia_avisada_$fazendaId"
        val avisadas = p.getStringSet(chaveAvisadas, emptySet()).orEmpty()
        // "carência até X" = X é o último dia; no dia seguinte o animal está liberado
        val liberados = fins.filter { (rid, fim) -> fim < hoje && fim >= limite && "$rid:$fim" !in avisadas }
        if (liberados.isEmpty()) return
        val brincos = db.animalDao().listar(fazendaId)
            .filter { it.remotoId in liberados.keys }
            .map { it.brinco }
            .sorted()
        if (brincos.isNotEmpty()) {
            val lista = brincos.take(5).joinToString(", ") + if (brincos.size > 5) " e mais ${brincos.size - 5}" else ""
            mostrar(
                ctx, ID_CARENCIA, android.R.drawable.ic_dialog_info,
                if (brincos.size == 1) "1 animal saiu da carência" else "${brincos.size} animais saíram da carência",
                "Liberados para venda/abate: ${if (brincos.size == 1) "brinco" else "brincos"} $lista."
            )
        }
        val chavesAtuais = fins.map { (rid, fim) -> "$rid:$fim" }.toSet()
        p.edit().putStringSet(
            chaveAvisadas,
            (avisadas.filter { it in chavesAtuais } + liberados.map { (rid, fim) -> "$rid:$fim" }).toSet()
        ).apply()
    }

    private fun lerMapa(json: String?): Map<String, String> = runCatching {
        gson.fromJson<Map<String, String>>(json, object : TypeToken<Map<String, String>>() {}.type)
    }.getOrNull().orEmpty()

    private fun diaApi(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().apply { timeInMillis = millis }.time)

    // ---------------------------------------------------------------- Android

    private fun criarCanal(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gerente = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (gerente.getNotificationChannel(CANAL) != null) return
        gerente.createNotificationChannel(
            NotificationChannel(CANAL, "Avisos do rebanho", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Dados não enviados, registros recusados pela base e fim da carência."
            }
        )
    }

    @SuppressLint("MissingPermission") // conferido em PermissaoNotificacoes.ativas
    private fun mostrar(ctx: Context, id: Int, icone: Int, titulo: String, texto: String) {
        val app = ctx.applicationContext
        if (!PermissaoNotificacoes.ativas(app)) return
        runCatching {
            criarCanal(app)
            val abrir = PendingIntent.getActivity(
                app, id,
                Intent(app, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val aviso = NotificationCompat.Builder(app, CANAL)
                .setSmallIcon(icone)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .build()
            NotificationManagerCompat.from(app).notify(id, aviso)
        }.onFailure { Log.w(TAG, "Não consegui mostrar o aviso: $it") }
    }

    private fun cancelar(ctx: Context, id: Int) {
        runCatching { NotificationManagerCompat.from(ctx.applicationContext).cancel(id) }
    }

    internal fun fazendaAtual(ctx: Context): String? = prefs(ctx).getString("fazenda", null)
}

/** Confere dados parados e fim de carência a cada 6 h, com o app aberto ou fechado. */
class AvisosWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val fazendaId = AvisosApp.fazendaAtual(ctx) ?: return Result.success()
        val db = AppDatabase.get(ctx)
        try {
            AvisosApp.verificarParados(ctx, db, fazendaId)
            AvisosApp.verificarCarencias(ctx, db, fazendaId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AvisosWorker", "Conferência dos avisos falhou: $e")
        }
        return Result.success()
    }
}
