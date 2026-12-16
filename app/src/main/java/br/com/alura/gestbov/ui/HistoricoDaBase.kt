package br.com.alura.gestbov.ui

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.ConnectivityManager
import br.com.alura.gestbov.data.AplicacaoPendente
import br.com.alura.gestbov.data.ConferidorPesagem
import br.com.alura.gestbov.data.FilaAplicacoes
import br.com.alura.gestbov.data.FilaPesagens
import br.com.alura.gestbov.data.AnotacaoCampo
import br.com.alura.gestbov.data.chaveNoHistorico
import br.com.alura.gestbov.data.comoEvento
import br.com.alura.gestbov.data.EnviadorAnotacao
import br.com.alura.gestbov.data.EscopoAnotacao
import br.com.alura.gestbov.data.FilaAnotacoes
import br.com.alura.gestbov.data.RegrasAnotacao
import br.com.alura.gestbov.data.ResultadoEnvioAnotacoes
import br.com.alura.gestbov.data.TipoAnotacao
import br.com.alura.gestbov.api.CriarAnotacaoCampoRequest
import br.com.alura.gestbov.api.paraInstanteApi
import br.com.alura.gestbov.data.PesagemPendente
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.combine
import android.net.Network
import android.net.NetworkCapabilities
import android.content.SharedPreferences
import android.util.Log
import br.com.alura.gestbov.api.GestBovApi
import java.util.UUID
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.alura.gestbov.api.AnimalDto
import br.com.alura.gestbov.api.AplicacaoSanitaria
import br.com.alura.gestbov.api.CriarAplicacaoRequest
import br.com.alura.gestbov.api.DetalheAnimal
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.api.paraAplicacoes
import br.com.alura.gestbov.api.paraDetalheAnimal
import br.com.alura.gestbov.api.paraItensSanitarios
import br.com.alura.gestbov.api.ApiClient
import br.com.alura.gestbov.api.CriarPesagemRequest
import br.com.alura.gestbov.api.LoteCriarRequest
import br.com.alura.gestbov.api.LoteDto
import br.com.alura.gestbov.api.LoginRequest
import br.com.alura.gestbov.api.PastoCriarRequest
import br.com.alura.gestbov.api.ParceiroCriarRequest
import br.com.alura.gestbov.api.ParceiroRemoto
import br.com.alura.gestbov.api.paraParceiros
import br.com.alura.gestbov.api.paraNomes
import br.com.alura.gestbov.api.ProtocoloRemoto
import br.com.alura.gestbov.api.RecusaLocal
import br.com.alura.gestbov.api.ehRecusaDeEstoque
import br.com.alura.gestbov.api.motivoSemEstoque
import br.com.alura.gestbov.api.paraProtocolos
import br.com.alura.gestbov.api.ProtocoloCriarRequest
import br.com.alura.gestbov.api.ProtocoloItemRequest
import br.com.alura.gestbov.api.origemParaApi
import br.com.alura.gestbov.api.PastoDto
import br.com.alura.gestbov.api.UsuarioDto
import br.com.alura.gestbov.api.garantirSucesso
import br.com.alura.gestbov.api.mensagemDaApi
import br.com.alura.gestbov.api.mensagemDeLogin
import br.com.alura.gestbov.api.paraAnimalLocal
import br.com.alura.gestbov.api.paraAtualizarRequest
import br.com.alura.gestbov.api.paraCriarRequest
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.api.sexoLocalDe
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.campo.ServicoCampo
import br.com.alura.gestbov.campo.textoServicoCampo
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.DestinoMover
import br.com.alura.gestbov.data.FalhaMover
import br.com.alura.gestbov.data.ResultadoMoverVarios
import br.com.alura.gestbov.data.comDestino
import br.com.alura.gestbov.data.jaEstaNoDestino
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.Fornecedor
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.BackupPendentes
import android.net.Uri
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import br.com.alura.gestbov.data.Sessao
import br.com.alura.gestbov.data.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import androidx.room.withTransaction
import br.com.alura.gestbov.api.MovimentacaoDto
import br.com.alura.gestbov.api.deDataParaMillis
import br.com.alura.gestbov.balanca.BalancaBluetooth
import java.time.OffsetDateTime
import kotlinx.coroutines.flow.first


/**
 * Histórico da fazenda vindo da base (GET /movimentacoes) gravado no Room. Na 1ª vez volta no
 * tempo em janelas de 365 dias; depois renova só os últimos 60 dias. Saiu do GestBovViewModel,
 * que continua cuidando de quando rodar e do "carregando" da tela.
 */
class HistoricoDaBase(
    private val db: AppDatabase,
    private val api: GestBovApi,
    private val prefs: SharedPreferences,
    /** Rebanho por status ("vendido", "morto"), para o "Animal cadastrado" de quem já saiu. */
    private val buscarTodosAnimais: suspend (status: String) -> List<AnimalDto>
) {
    /** Lança exceção se faltou rede no meio: não marca como completo e tenta de novo depois. */
    suspend fun sincronizar(fazendaId: String, animaisAtivos: List<AnimalDto>?) {
        val chave = "historico_completo_$fazendaId"
        val completo = prefs.getBoolean(chave, false)
        val diasPorJanela = if (completo) 60 else 364
        val maxJanelas = if (completo) 1 else 15

        var ate = Calendar.getInstance()
        var vazias = 0
        for (i in 0 until maxJanelas) {
            val de = (ate.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -diasPorJanela) }
            val deTxt = de.timeInMillis.paraDataApi()
            val ateTxt = ate.timeInMillis.paraDataApi()

            val itens = buscarMovimentacoes(deTxt, ateTxt)
            gravarJanelaHistorico(fazendaId, deTxt, ateTxt, itens)

            vazias = if (itens.isEmpty()) vazias + 1 else 0
            if (vazias >= 2) break
            ate = (de.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        }
        if (animaisAtivos != null) gravarCadastrosNoHistorico(fazendaId, animaisAtivos)
        if (!completo) prefs.edit().putBoolean(chave, true).apply()
    }

    private suspend fun gravarCadastrosNoHistorico(fazendaId: String, ativos: List<AnimalDto>) {
        val outros = listOf("vendido", "morto").flatMap { status ->
            runCatching { buscarTodosAnimais(status) }.getOrDefault(emptyList())
        }
        val dao = db.eventoDao()
        val comEntrada = dao.brincosComEntradaRemota(fazendaId).map { it.lowercase() }.toSet()

        val eventos = (ativos + outros).mapNotNull { a ->
            val id = a.id ?: return@mapNotNull null
            val brinco = a.brinco?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (brinco.lowercase() in comEntrada) return@mapNotNull null

            val hora = a.criadoEm?.let {
                runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull()
            }
            val (quando, comHora) = when {
                hora != null -> hora to true
                else -> (a.criadoEm ?: a.dataEntrada)?.take(10)?.deDataParaMillis()
                    ?.let { it to false } ?: return@mapNotNull null
            }
            Evento(
                fazendaId = fazendaId,
                tipo = TipoEvento.ENTRADA,
                brinco = brinco,
                titulo = "Animal cadastrado",
                detalhe = listOfNotNull(
                    a.raca?.takeIf { it.isNotBlank() },
                    a.categoria?.takeIf { it.isNotBlank() },
                    a.loteNome?.takeIf { it.isNotBlank() }?.let { br.com.alura.gestbov.data.rotuloEstagio(it) },
                    a.pesoEntrada?.let { "${it.pesoTexto()} kg" }
                ).joinToString(" · ").takeIf { it.isNotBlank() },
                dataHora = quando,
                comHora = comHora,
                remotoId = "cadastro:$id"
            )
        }

        val brincos = eventos.map { it.brinco.lowercase() }.toSet()
        db.withTransaction {
            // o "Animal cadastrado" local sai quando a base já tem o animal
            val locais = dao.cadastrosLocais(fazendaId)
                .filter { it.brinco.lowercase() in brincos }
                .map { it.id }
            if (locais.isNotEmpty()) dao.excluirPorIds(locais)
            dao.inserirOuSubstituir(eventos)
        }
    }

    private suspend fun buscarMovimentacoes(de: String, ate: String): List<MovimentacaoDto> {
        val todas = mutableListOf<MovimentacaoDto>()
        var cursor: String? = null
        do {
            val pagina = api.listarMovimentacoes(de = de, ate = ate, cursor = cursor)
            todas += pagina.items
            cursor = pagina.proximoCursor
        } while (cursor != null && todas.size < 20_000)
        return todas
    }

    private fun chaveDoEvento(e: Evento) =
        "${e.tipo}|${e.brinco.lowercase()}|${e.dataHora.paraDataApi()}"

    private suspend fun gravarJanelaHistorico(
        fazendaId: String, de: String, ate: String, itens: List<MovimentacaoDto>
    ) {
        val ini = de.deDataParaMillis() ?: return
        val fim = (ate.deDataParaMillis() ?: return) + 86_400_000L - 1
        val remotos = itens.mapNotNull { it.paraEvento(fazendaId) }
        val cobertos = remotos.map { chaveDoEvento(it) }.toSet()
        db.withTransaction {
            val dao = db.eventoDao()
            dao.apagarRemotosDoPeriodo(fazendaId, ini, fim)   // o que foi excluído na base some
            val locaisRepetidos = dao.locaisDoPeriodo(fazendaId, ini, fim)
                .filter { chaveDoEvento(it) in cobertos }
                .map { it.id }
            if (locaisRepetidos.isNotEmpty()) dao.excluirPorIds(locaisRepetidos)
            // Também substitui eventos locais que tenham o mesmo remotoId (mesmo com datas divergentes)
            val remotosIds = remotos.mapNotNull { it.remotoId }.toSet()
            if (remotosIds.isNotEmpty()) {
                val locaisMesmoRemoto = dao.locaisDoPeriodo(fazendaId, ini, fim)
                    .filter { it.remotoId != null && it.remotoId in remotosIds }
                    .map { it.id }
                if (locaisMesmoRemoto.isNotEmpty()) dao.excluirPorIds(locaisMesmoRemoto)
            }
            dao.inserirOuSubstituir(remotos)
        }
    }

    private fun MovimentacaoDto.paraEvento(fazendaId: String): Evento? {
        val tipo = tipo ?: return null
        val id = id ?: return null
        val diaTxt = data ?: return null
        val brinco = animal?.brinco?.takeIf { it.isNotBlank() } ?: return null
        val r = resumo

        // aconteceu hoje/no dia do registro: usa a hora; data diferente: só o dia
        val criado = criadoEm?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
        val (quando, comHora) = when {
            criado != null && criado.paraDataApi() == diaTxt -> criado to true
            else -> (diaTxt.deDataParaMillis() ?: return null) to false
        }

        val (titulo, base) = when (tipo) {
            TipoEvento.PESAGEM ->
                "Pesagem registrada" to listOfNotNull(r?.peso?.let { "${it.pesoTexto()} kg" })
            TipoEvento.APLICACAO ->
                "Aplicação de ${r?.itemNome ?: "medicamento"}" to listOfNotNull(
                    r?.dose?.let { "${it.pesoTexto()} ${r?.unidade.orEmpty()}".trim() }
                )
            TipoEvento.ENTRADA ->
                "Entrada no rebanho" to listOfNotNull(
                    r?.loteDestino?.nome?.let { br.com.alura.gestbov.data.rotuloEstagio(it) },
                    r?.parceiro?.nome,
                    r?.valor?.let { "R$ ${it.pesoTexto()}" }
                )
            TipoEvento.SAIDA ->
                "Saída do rebanho" to listOfNotNull(
                    r?.parceiro?.nome,
                    r?.valor?.let { "R$ ${it.pesoTexto()}" }
                )
            TipoEvento.TRANSFERENCIA ->
                "Transferência de estágio" to listOf(
                    "${r?.loteOrigem?.nome ?: "sem lote"} → ${r?.loteDestino?.nome ?: "sem lote"}"
                )
            else -> return null
        }
        val detalhe = (base + listOfNotNull(registradoPorNome?.let { "por $it" }))
            .joinToString(" · ").takeIf { it.isNotBlank() }

        return Evento(
            fazendaId = fazendaId, tipo = tipo, brinco = brinco, titulo = titulo,
            detalhe = detalhe, dataHora = quando, comHora = comHora,
            remotoId = "$tipo:$id"
        )
    }

    private fun Double.pesoTexto(): String =
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", this).trimEnd('0').trimEnd(',')
}
