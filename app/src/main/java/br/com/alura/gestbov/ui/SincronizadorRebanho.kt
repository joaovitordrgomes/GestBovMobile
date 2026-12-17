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
 * A busca por código procura por RFID, brinco OU SISBOV e pode trazer outro animal (ou um vendido
 * com o mesmo brinco). Fica só com o que tem exatamente este [brinco], o ativo primeiro.
 * [soAtivo] = true (logo depois de criar): um vendido/morto nunca é o animal recém-cadastrado.
 */
internal fun List<AnimalDto>.doBrinco(brinco: String, soAtivo: Boolean = false): AnimalDto? {
    val alvo = brinco.trim()
    val mesmos = filter { it.brinco?.trim()?.equals(alvo, ignoreCase = true) == true }
    val ativo = mesmos.firstOrNull { (it.status ?: "ativo").equals("ativo", ignoreCase = true) }
    return if (soAtivo) ativo else ativo ?: mesmos.firstOrNull()
}

/** O que a sincronização do rebanho devolve para o ViewModel publicar nas telas. */
data class ResultadoSyncRebanho(
    val remotos: List<AnimalDto>,
    val erroEnvio: String?,
    val errosPorAnimal: Map<Long, String>
)

/**
 * Sincronização do rebanho com a base (antes era o miolo do sincronizar() do ViewModel):
 *  1) baixa o rebanho ativo, os lotes, os pastos e os fornecedores;
 *  2) mescla no aparelho sem perder o que ainda está na fila (peso, lote/pasto);
 *  3) tira do aparelho o que saiu da base (com as proteções contra lista cortada);
 *  4) sobe os cadastros feitos offline.
 * O ViewModel continua cuidando do estado das telas, das filas e do histórico; o que ele
 * precisa saber volta em [ResultadoSyncRebanho].
 */
class SincronizadorRebanho(
    private val db: AppDatabase,
    private val api: GestBovApi,
    private val resolvedor: ResolvedorBase,
    /** Atualiza as listas de lotes/pastos/protocolos das telas (o ViewModel cuida delas). */
    private val aoAtualizarListas: () -> Unit,
    private val evento: (tipo: String, brinco: String, titulo: String, detalhe: String?) -> Evento?,
    private val registrarEventos: suspend (List<Evento>) -> Unit,
    private val registrarCarencia: (remotoId: String, emCarencia: Boolean?, ate: String?) -> Unit,
    /** Só os ids que continuam na base ficam na lista de carência. */
    private val manterCarencias: (idsRemotos: Set<String>) -> Unit,
    private val eventosDeProtocolo: (List<Animal>) -> List<Evento>
) {
    /** true se a última busca do rebanho parou pelo limite de páginas (lista incompleta). */
    @Volatile
    var listagemAnimaisTruncada = false

    /** O "total" que a base informou na última busca do rebanho (null = ela não informou). */
    @Volatile
    var totalInformado: Int? = null

    suspend fun buscarTodosAnimais(status: String = "ativo"): List<AnimalDto> {
        val todos = mutableListOf<AnimalDto>()
        listagemAnimaisTruncada = false
        totalInformado = null
        var pagina = 1
        var totalConhecido: Int? = null
        while (true) {
            val resposta = api.listarAnimais(status = status, page = pagina, pageSize = 200)
            val itens = resposta.items
            todos += itens
            // Se a base informou o total, usamos para parar quando alcançarmos.
            // Se não informou, paramos quando uma página vier vazia.
            totalConhecido = resposta.total ?: totalConhecido
            totalInformado = totalConhecido
            if (itens.isEmpty()) break
            if (totalConhecido != null && todos.size >= totalConhecido) break
            // trava de segurança: se a API ignorar `page` e não mandar `total`,
            // a mesma página viria para sempre (loop infinito e memória crescendo)
            if (pagina >= MAX_PAGINAS_ANIMAIS) {
                Log.w(TAG, "Paginação de animais parou em $pagina páginas (${todos.size} itens)")
                listagemAnimaisTruncada = true
                break
            }
            pagina++
        }
        // páginas repetidas não duplicam o rebanho (sem id: compara o registro inteiro)
        return todos.distinctBy { it.id ?: it }
    }

    /** Passos 1 a 4. Lança exceção se não deu nem para baixar o rebanho (o ViewModel avisa). */
    suspend fun sincronizar(fazendaId: String): ResultadoSyncRebanho {
        val dao = db.animalDao()

        // 1) rebanho da fazenda lá na base (só os ativos)
        val remotos = buscarTodosAnimais()

        // lotes e pastos da base, para resolver nome -> id nos cadastros
        resolvedor.lotes = runCatching { api.listarLotes() }.getOrNull()
        resolvedor.pastos = runCatching { api.listarPastos() }.getOrNull()
        sincronizarFornecedores(fazendaId)
        aoAtualizarListas()

        // 2) grava no aparelho (mesclando com o que já existe)
        // Desempenho: antes cada animal era gravado sozinho, e cada gravação fazia a
        // lista da tela ser relida e redesenhada (500 animais = 500 redesenhos, travando
        // a troca de tela). Agora: mapas para achar o par em O(1), só grava o que mudou
        // e tudo numa transação (a tela é avisada uma vez só, no fim).
        // Lido DENTRO da transação: uma pesagem, troca ou edição feita enquanto o rebanho baixava
        // (pode levar minutos) entra na conta e não é sobrescrita pelo dado antigo da base.
        var locais: List<Animal> = emptyList()
        db.withTransaction {
            locais = dao.listar(fazendaId)
            val porRemoto = locais.filter { it.remotoId != null }.associateBy { it.remotoId }
            val porBrinco = locais.associateBy { it.brinco.trim().lowercase() }
            // pesagem offline ainda não enviada: a base não sabe desse peso, então puxar o rebanho
            // não pode devolver o peso antigo (a mais recente da fila vence)
            val pesoNaFila = db.pesagemPendenteDao().listar(fazendaId).associate { it.animalId to it.peso }
            // lote/pasto trocados sem internet (mover vários): o mesmo vale, o destino da fila vence
            val transferenciaNaFila = db.transferenciaPendenteDao().listar(fazendaId).associateBy { it.animalId }
            // editado na ficha sem internet: o celular tem a versão nova, a base ainda não
            val edicaoNaFila = db.edicaoPendenteDao().listar(fazendaId).map { it.animalId }.toSet()
            val novos = mutableListOf<Animal>()
            for (dto in remotos) {
                val base = dto.id?.let { porRemoto[it] }
                    ?: dto.brinco?.trim()?.lowercase()?.let { porBrinco[it] }
                // Cadastro offline (sem remotoId) com o mesmo brinco de OUTRO animal que subiu
                // pelo site: não sobrescreve. Os dados do celular ficam intactos e o conflito
                // é avisado no passo 4 (antes, os dados do site apagavam os do celular).
                if (base != null && base.remotoId == null && !mesmoCadastro(base, dto)) continue
                if (base != null && base.id in edicaoNaFila) continue
                val local = dto.paraAnimalLocal(fazendaId, base).let { l ->
                    val naFila = base?.let { pesoNaFila[it.id] }
                    if (naFila != null) l.copy(pesoAtual = naFila) else l
                }.let { l ->
                    val t = base?.let { transferenciaNaFila[it.id] }
                    if (t == null) l
                    else l.copy(lote = t.lote ?: l.lote, pasto = t.pasto ?: l.pasto)
                }
                if (base == null) novos += local
                else if (local != base) dao.atualizar(local)
            }
            if (novos.isNotEmpty()) dao.inserirIgnorandoDuplicados(novos)
        }

        // 3) o que sumiu da base (vendido/excluído lá) sai do aparelho
        val idsRemotos = remotos.mapNotNull { it.id }.toSet()
        manterCarencias(idsRemotos)
        for (dto in remotos) {
            val id = dto.id ?: continue
            // só mexe quando a base informou (lista sem esses campos não apaga o que já se sabe)
            if (dto.emCarencia != null || dto.carenciaAte != null) {
                registrarCarencia(id, dto.emCarencia, dto.carenciaAte)
            }
        }
        val saidas = mutableListOf<Evento>()
        // Proteção: lista vazia ou cortada (página vazia, limite de páginas) NÃO prova que o
        // rebanho saiu da base. Nesses casos não apaga nada; e nunca apaga animal que ainda
        // tem aplicação ou pesagem esperando envio.
        // Lista vazia com animais da base no celular: pode ser lista cortada (falha) OU o rebanho
        // todo excluído no site. Só apaga se a base confirmar: total = 0, ou os animais do
        // celular não existem mais lá (404 / excluído / baixado).
        val vaziaComAnimais = remotos.isEmpty() && locais.any { it.remotoId != null }
        val vaziaConfirmada = vaziaComAnimais && (totalInformado == 0 || rebanhoSumiuDaBase(locais))
        val listaSuspeita = listagemAnimaisTruncada || (vaziaComAnimais && !vaziaConfirmada)
        val comPendencia: Set<Long> =
            db.aplicacaoPendenteDao().listar(fazendaId).map { it.animalId }.toSet() +
                    db.pesagemPendenteDao().listar(fazendaId).map { it.animalId }.toSet() +
                    db.transferenciaPendenteDao().listar(fazendaId).map { it.animalId }.toSet() +
                    db.edicaoPendenteDao().listar(fazendaId).map { it.animalId }.toSet()
        val sairam = if (listaSuspeita) emptyList() else locais.filter {
            it.remotoId != null && it.remotoId !in idsRemotos && it.id !in comPendencia
        }
        if (sairam.isNotEmpty()) {
            db.withTransaction { sairam.forEach { dao.excluir(it) } }
            sairam.forEach { l ->
                evento(
                    TipoEvento.SAIDA, l.brinco, "Saída do rebanho",
                    "Vendido, morto ou excluído na base"
                )?.let { saidas += it }
            }
        }
        registrarEventos(saidas)

        // 4) cadastros feitos offline: sobem agora
        var erroEnvio: String? = null
        val errosPorAnimal = mutableMapOf<Long, String>()
        for (pendente in dao.listar(fazendaId).filter { it.remotoId == null }) {
            try {
                val criado = criarNoBanco(pendente)
                if (criado?.id != null) {
                    // relê do banco: o usuário pode ter editado o animal durante o envio
                    val atual = dao.porId(pendente.id) ?: pendente
                    dao.atualizar(atual.copy(remotoId = criado.id))
                    if (pendente.protocoloEntrada.isNotBlank()) {
                        registrarEventos(eventosDeProtocolo(listOf(pendente)))
                    }
                } else {
                    val motivo = "a base criou o animal mas não devolveu o cadastro."
                    errosPorAnimal[pendente.id] = motivo
                    erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RecusaLocal) {
                val motivo = e.message ?: "protocolo de entrada inválido."
                errosPorAnimal[pendente.id] = motivo
                erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
            } catch (e: HttpException) {
                val msgBase = e.mensagemDaApi()
                if (pendente.protocoloEntrada.isNotBlank() && msgBase?.ehRecusaDeEstoque() == true) {
                    val motivo = motivoSemEstoque(pendente.protocoloEntrada, msgBase)
                    errosPorAnimal[pendente.id] = motivo
                    erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                    continue
                }
                // 409 = o brinco já existe na base: só vincula o id em vez de ficar preso na fila
                val existente = if (e.code() == 409) {
                    runCatching { api.buscarPorCodigo(pendente.brinco).doBrinco(pendente.brinco) }.getOrNull()
                } else null
                // 409 sem animal com esse brinco: o conflito pode ser o RFID
                val donoRfid = if (e.code() == 409 && existente == null) {
                    pendente.rfid?.trim()?.takeIf { it.isNotEmpty() }?.let { r ->
                        runCatching { api.buscarPorCodigo(r).firstOrNull { it.rfid?.trim() == r } }.getOrNull()
                    }
                } else null
                if (existente?.id != null && mesmoCadastro(pendente, existente)) {
                    // reenvio de algo que já tinha subido: só vincula
                    dao.atualizar(pendente.copy(remotoId = existente.id))
                } else if (existente?.id != null) {
                    val motivo = "já existe outro animal com esse brinco na base (cadastrado no site). " +
                            "Os dados do celular foram mantidos: edite o brinco para enviar."
                    errosPorAnimal[pendente.id] = motivo
                    erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                } else if (donoRfid != null) {
                    val motivo = "o RFID ${pendente.rfid} já é do brinco ${donoRfid.brinco} na base. " +
                            "Os dados do celular foram mantidos: corrija o RFID para enviar."
                    errosPorAnimal[pendente.id] = motivo
                    erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                } else {
                    Log.w(TAG, "Envio de ${pendente.brinco} recusado (HTTP ${e.code()}): ${e.mensagemDaApi()}")
                    val motivo = if (e.code() == 409) {
                        "já existe na base (talvez vendido ou inativo) e não deu para vincular."
                    } else {
                        e.mensagemDaApi() ?: "a base recusou o cadastro (erro ${e.code()})."
                    }
                    errosPorAnimal[pendente.id] = motivo
                    erroEnvio = erroEnvio ?: "Brinco ${pendente.brinco}: $motivo"
                }
            } catch (_: IOException) {
                // Sem rede (ou servidor sem resposta): os próximos também falhariam, cada um
                // esperando até o timeout. Para o laço e tenta de novo na próxima sincronização.
                break
            } catch (_: Exception) {
                // erro só deste animal: continua local e segue para o próximo
            }
        }
        return ResultadoSyncRebanho(remotos, erroEnvio, errosPorAnimal)
    }

    /** Confere alguns animais do celular direto na base: todos sumiram = a lista vazia é verdadeira. */
    private suspend fun rebanhoSumiuDaBase(locais: List<Animal>): Boolean {
        val amostra = locais.mapNotNull { it.remotoId }.take(3)
        return amostra.isNotEmpty() && amostra.all { animalSumiuDaBase(it) == true }
    }

    /** true = não existe mais (404, excluído ou não ativo); false = existe; null = não deu para conferir. */
    suspend fun animalSumiuDaBase(remotoId: String): Boolean? = try {
        val o = api.detalheAnimal(remotoId).takeIf { it.isJsonObject }?.asJsonObject
        val dados = o?.get("animal")?.takeIf { it.isJsonObject }?.asJsonObject ?: o
        val excluido = dados?.get("deleted_at")?.takeIf { !it.isJsonNull } != null
        val status = dados?.get("status")?.takeIf { it.isJsonPrimitive }?.asString
        excluido || (status != null && !status.equals("ativo", ignoreCase = true))
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        if (e.code() == 404 || e.code() == 410) true else null
    } catch (_: Exception) {
        null
    }

    /**
     * true se o animal do aparelho e o da base são o mesmo cadastro (caso de um envio que
     * subiu mas a resposta se perdeu). Brinco igual com dados diferentes é outro animal.
     */
    fun mesmoCadastro(local: Animal, dto: AnimalDto): Boolean {
        fun n(t: String?) = t?.trim()?.lowercase().orEmpty()
        return sexoLocalDe(dto.sexo).let { it == null || it == local.sexo } &&
                n(dto.raca) == n(local.raca) &&
                n(dto.rfid) == n(local.rfid) &&
                n(dto.sisbov) == n(local.sisbov) &&
                n(dto.nome) == n(local.nome) &&
                // reenvio de animal de compra (o POST não tem Idempotency-Key): mesma compra
                (local.compraId == null || dto.compraId == null || dto.compraId == local.compraId)
    }

    /**
     * POST /animais + confirmação buscando pelo brinco (a resposta do POST pode
     * vir em formato inesperado; a busca devolve o animal com o id).
     */
    suspend fun criarNoBanco(animal: Animal): AnimalDto? {
        // primeiro o protocolo: se ele não existe mais, nada é criado na base (nem lote/pasto)
        val protocoloId = resolvedor.protocolo(animal.protocoloEntrada)
        val loteId = resolvedor.lote(animal.lote)
        val pastoId = resolvedor.pasto(animal.pasto)
        val paiId = animal.pai?.takeIf { it.isNotBlank() }?.let { resolvedor.idPorCodigo(it) }
        val maeId = animal.matriz?.takeIf { it.isNotBlank() }?.let { resolvedor.idPorCodigo(it) }
        // O animal não tem coluna de fornecedor na base (fica no registro de compra);
        // por isso o vínculo animal-fornecedor ainda não é enviado.
        // sem garantirSucesso um 409/422 passava como sucesso: o duplicado era vinculado
        // em silêncio e o erro de validação nunca chegava ao usuário
        api.criarAnimal(animal.paraCriarRequest(loteId, pastoId, paiId, maeId, protocoloId)).garantirSucesso()
        return api.buscarPorCodigo(animal.brinco).doBrinco(animal.brinco, soAtivo = true)
    }

    /** Traz os fornecedores do site e sobe os que só existem no aparelho. */
    private suspend fun sincronizarFornecedores(fazendaId: String) {
        try {
            val remotos = api.listarParceiros().paraParceiros().also { resolvedor.parceiros = it }
            val dao = db.fornecedorDao()
            for (r in remotos) {
                if (dao.buscarPorNome(fazendaId, r.nome) == null) {
                    dao.inserir(Fornecedor(fazendaId = fazendaId, nome = r.nome))
                }
            }
            for (local in dao.listar(fazendaId)) {
                if (remotos.none { it.nome.equals(local.nome, ignoreCase = true) }) {
                    resolvedor.parceiro(local.nome)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fornecedores: não consegui sincronizar: $e")
        }
    }

    private companion object {
        const val TAG = "SincronizadorRebanho"
        const val MAX_PAGINAS_ANIMAIS = 500
    }
}
