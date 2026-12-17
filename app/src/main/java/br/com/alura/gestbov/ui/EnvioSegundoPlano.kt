package br.com.alura.gestbov.ui

import android.content.Context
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
import br.com.alura.gestbov.api.renovarLogin
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.SessionStore
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.ui.theme.Aparencia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/**
 * Envio em segundo plano: o peão fecha o app no curral (sem sinal) e, quando o celular pega
 * internet, o que ficou na fila sobe sozinho, sem precisar abrir o app.
 *
 * Como funciona:
 *  - ao sair do app (onStop) com algo pendente e a opção ligada, [agendar] pede ao Android um
 *    trabalho que só roda COM internet (WorkManager). Sobrevive a fechar o app e a reiniciar;
 *  - o trabalho ([EnvioPendentesWorker]) sobe os cadastros feitos offline e depois as filas
 *    (aplicações, pesagens, trocas de lote/pasto, anotações), com as mesmas regras do app;
 *  - sobrou algo (base fora do ar, sinal caiu)? tenta de novo mais tarde, com espera crescente;
 *  - com o app aberto ele não faz nada: o próprio app já sincroniza quando a internet volta.
 *
 * Limites: precisa da sessão salva ("Manter conectado"). O login vale 30 dias e cada envio o
 * renova; se passar disso, o envio espera o peão entrar de novo. Nada se perde na fila.
 */
object EnvioSegundoPlano {
    private const val NOME = "gestbov_envio_pendentes"

    fun agendar(contexto: Context) {
        val pedido = OneTimeWorkRequestBuilder<EnvioPendentesWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        // KEEP: já agendado (esperando internet) continua o mesmo, sem duplicar
        WorkManager.getInstance(contexto.applicationContext)
            .enqueueUniqueWork(NOME, ExistingWorkPolicy.KEEP, pedido)
    }

    fun cancelar(contexto: Context) {
        WorkManager.getInstance(contexto.applicationContext).cancelUniqueWork(NOME)
    }
}

/** O app está na tela? (a MainActivity marca no onStart/onStop) */
object EstadoApp {
    @Volatile
    var emPrimeiroPlano: Boolean = false
}

/**
 * Uma sincronização por vez no aparelho: a do app (GestBovViewModel.sincronizar) e a de
 * segundo plano usam esta trava, para não enviarem a mesma fila ao mesmo tempo.
 */
object TravaSincronizacao {
    val mutex = Mutex()
}

class EnvioPendentesWorker(
    contexto: Context,
    parametros: WorkerParameters
) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        Aparencia.iniciar(ctx)
        if (!Aparencia.envioSegundoPlano) return Result.success()
        // app aberto: ele mesmo sincroniza (e agenda de novo ao sair, se sobrar algo)
        if (EstadoApp.emPrimeiroPlano) return Result.success()
        // sem "Manter conectado", ou login vencido: espera o peão abrir o app
        val store = SessionStore(ctx)
        val sessao = store.carregar() ?: return Result.success()
        val fazendaId = sessao.fazendaId

        val db = AppDatabase.get(ctx)
        var token = sessao.token
        val api = ApiClient.criar(tokenProvider = { token }, aoNaoAutorizado = {})
        // enviar conta como "usar o app": renova o login por mais 30 dias
        api.renovarLogin()?.let { r ->
            r.token?.let { token = it }
            store.salvar(sessao.copy(token = token, expiraEm = r.expiraEm ?: sessao.expiraEm))
        }
        val resolvedor = ResolvedorBase(api)

        try {
            TravaSincronizacao.mutex.withLock {
                // 1) cadastros feitos offline: pesagem/aplicação de animal novo espera o id da base
                try {
                    val r = sincronizador(db, api, resolvedor, fazendaId).sincronizar(fazendaId)
                    val itens = r.errosPorAnimal.mapNotNull { (id, motivo) ->
                        val brinco = db.animalDao().porId(id)?.brinco ?: return@mapNotNull null
                        "$id:$motivo" to "Cadastro do brinco $brinco"
                    }.toMap()
                    AvisosApp.recusasNovas(ctx, "cadastros_$fazendaId", itens)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Segundo plano: rebanho não sincronizou: $e")
                }
                // 2) as filas
                EnvioPendentes(db, api, resolvedor) { AvisosApp.registroRecusado(ctx, it) }.enviarTudo(fazendaId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Segundo plano: envio falhou: $e")
        }

        val restam = pendentes(db, fazendaId)
        Log.i(TAG, "Segundo plano: $restam ainda na fila (tentativa ${runAttemptCount + 1})")
        return when {
            restam == 0 -> Result.success()
            runAttemptCount < MAX_TENTATIVAS -> Result.retry()
            else -> Result.success() // desiste por ora; o app tenta quando for aberto
        }
    }

    private fun sincronizador(
        db: AppDatabase,
        api: br.com.alura.gestbov.api.GestBovApi,
        resolvedor: ResolvedorBase,
        fazendaId: String
    ): SincronizadorRebanho {
        fun ev(tipo: String, brinco: String, titulo: String, detalhe: String?) = Evento(
            fazendaId = fazendaId,
            tipo = tipo,
            brinco = brinco,
            titulo = titulo,
            detalhe = detalhe?.takeIf { it.isNotBlank() },
            dataHora = System.currentTimeMillis(),
            comHora = true
        )
        return SincronizadorRebanho(
            db = db,
            api = api,
            resolvedor = resolvedor,
            aoAtualizarListas = {},
            evento = { tipo, brinco, titulo, detalhe -> ev(tipo, brinco, titulo, detalhe) },
            registrarEventos = { lista ->
                try {
                    if (lista.isNotEmpty()) db.eventoDao().inserir(lista)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Segundo plano: histórico não gravou: $e")
                }
            },
            // carência é só da tela (memória do app): aqui não há tela
            registrarCarencia = { _, _, _ -> },
            manterCarencias = {},
            eventosDeProtocolo = { animais: List<Animal> ->
                animais.map { a ->
                    ev(
                        TipoEvento.APLICACAO, a.brinco,
                        "Protocolo de entrada: ${a.protocoloEntrada}",
                        "Produtos aplicados e baixados do estoque pela base"
                    )
                }
            }
        )
    }

    /** O que ainda está só no celular (o mesmo que a faixa de pendentes conta). */
    private suspend fun pendentes(db: AppDatabase, fazendaId: String): Int =
        db.animalDao().listar(fazendaId).count { it.remotoId == null } +
                db.aplicacaoPendenteDao().contar(fazendaId).first() +
                db.pesagemPendenteDao().contar(fazendaId).first() +
                db.transferenciaPendenteDao().contar(fazendaId).first() +
                db.edicaoPendenteDao().contar(fazendaId).first() +
                db.anotacaoCampoDao().contarPendentes(fazendaId).first()

    private companion object {
        const val TAG = "EnvioSegundoPlano"
        const val MAX_TENTATIVAS = 8
    }
}
