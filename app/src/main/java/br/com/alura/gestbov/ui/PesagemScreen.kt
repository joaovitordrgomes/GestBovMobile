@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import br.com.alura.gestbov.ui.theme.letraGrande
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.balanca.PESO_MINIMO_ANIMAL_KG
import br.com.alura.gestbov.balanca.PesoAoVivo
import br.com.alura.gestbov.balanca.capturaAindaVale
import br.com.alura.gestbov.balanca.textoKg
import br.com.alura.gestbov.balanca.textoVariacao
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.SessaoPesagemEntity
import br.com.alura.gestbov.data.ConferenciaLote
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.LoteResumo
import br.com.alura.gestbov.data.UltimaPesagemLote
import br.com.alura.gestbov.data.conferirLote
import br.com.alura.gestbov.data.ultimaPesagemDoLote
import br.com.alura.gestbov.data.lotesParaPesagem
import br.com.alura.gestbov.data.mesmoLote
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.spLimitado
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import br.com.alura.gestbov.ui.theme.campo
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

// ================================================================== estado da tela

/** Uma pesagem registrada nesta sessão, ainda não enviada ao histórico. */
private data class PesagemFeita(
    val brinco: String,
    val animalId: Long,
    val peso: Double,
    /** Peso antes desta pesagem (null = primeira). */
    val anterior: Double?,
    val hora: String
)

private val pesagensSaver = listSaver<SnapshotStateList<PesagemFeita>, String>(
    save = { lista ->
        lista.map { "${it.brinco}\t${it.animalId}\t${it.peso}\t${it.anterior ?: ""}\t${it.hora}" }
    },
    restore = { salvos ->
        salvos.mapNotNull {
            val p = it.split('\t')
            val id = p.getOrNull(1)?.toLongOrNull()
            val peso = p.getOrNull(2)?.toDoubleOrNull()
            if (id == null || peso == null) null
            else PesagemFeita(p[0], id, peso, p.getOrNull(3)?.toDoubleOrNull(), p.getOrElse(4) { "" })
        }.toMutableStateList()
    }
)

private data class AvisoPesagem(val texto: String, val erro: Boolean, val acao: AcaoAviso? = null)

/** O que o visor da balança está dizendo agora. */
private enum class SituacaoVisor {
    SEM_BLUETOOTH, DESCONECTADA, AGUARDANDO, SEM_SINAL, VAZIA, PESANDO, ESTAVEL, ACIMA_DO_LIMITE
}

/** Quantos lotes aparecem direto no cartão do lote (o resto fica em "Ver todos"). */
private const val LOTES_NA_TELA = 4

/** A balança manda ~4 leituras por segundo: tanto tempo calada = sem sinal. */
private const val MILIS_SEM_SINAL = 3_000L

private val SEM_LEITURA: StateFlow<PesoAoVivo?> = MutableStateFlow(null)
private val SEM_ESTADO: StateFlow<EstadoBastao> =
    MutableStateFlow(EstadoBastao(StatusBastao.DESCONECTADO))

private val LIMITE_TEXTO: String =
    String.format(Locale.forLanguageTag("pt-BR"), "%,.0f", PESO_MAXIMO_KG)

// ===================================================================== a tela

/**
 * Pesagem no curral, em sequência:
 * 1) a balança manda o peso ao vivo; quando o animal para, o peso é travado (o filtro
 *    de estabilidade está no [BalancaBluetooth]);
 * 2) o bastão lê o brinco (ou digita-se o brinco);
 * 3) com os dois em mãos, o animal entra na lista "Pesados nesta sessão". Quando o peso é
 *    digitado, o animal entra na lista ao ler o brinco seguinte. Nada é gravado ainda:
 *    um toque no X da linha tira da lista um animal lido errado.
 * 4) o botão de baixo, "Finalizar e salvar", grava todas as pesagens da lista de uma vez
 *    (a que estiver na tela, com brinco e peso prontos, entra junto).
 * A ordem não importa: pode ler o brinco antes ou depois do peso assentar.
 * Sem balança, o peso pode ser digitado.
 * O lote é o primeiro passo: escolhê-lo mostra "pesou 45 de 48; faltam 1033, 1041...".
 * Ao sair com pesagens sem salvar (ou com animal do lote faltando), a tela pergunta antes.
 * Ao escolher o lote, o cartão mostra como terminou a última pesagem salva ([eventos]): se foi
 * completa, a data e o peso médio; se ficou pela metade, um aviso de quem faltou, e a conferência
 * continua de onde parou (mesmo se o app fechou no meio do lote).
 *
 * @param onRegistrar grava a pesagem e devolve null (deu certo) ou a mensagem de erro.
 *   É chamado uma vez por animal da lista, do mais antigo para o mais novo, ao finalizar.
 */
@Composable
fun PesagemScreen(
    animais: List<Animal>,
    bastao: BastaoBluetooth?,
    balanca: BalancaBluetooth?,
    onRegistrar: (Animal, Double, (String?) -> Unit) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Histórico da fazenda: dele sai quem já foi pesado hoje (conferência do lote). */
    eventos: List<Evento> = emptyList(),
    /** false = sem internet: a pesagem fica guardada no celular e sobe quando a rede voltar. */
    online: Boolean = true,
    /** Só usuários com cargo dev/desenvolvedor podem habilitar a leitura instável. */
    modoDesenvolvedor: Boolean = false,
    /** Código lido que não é de nenhum animal: o aviso oferece "Cadastrar". null = sem o botão. */
    onCadastrarComRfid: ((String) -> Unit)? = null,
    /** Brinco lido na tela inicial: entra sozinho ao abrir (uma vez). */
    codigoInicial: String? = null,
    onCodigoInicialUsado: () -> Unit = {},
    onSessaoAtualizada: (Int, String) -> Unit = { _, _ -> },
    /** Fotos (opcionais) dos animais pesados. null = sem foto nesta tela. */
    fotos: FotosDaPesagem? = null
) {
    // curral: a tela não apaga sozinha
    ManterTelaLigada()
    val animaisAtual by rememberUpdatedState(animais)

    // ---- o que está sendo pesado agora
    var animalId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pesoCapturado by rememberSaveable { mutableStateOf<Double?>(null) }
    var pesoManual by rememberSaveable { mutableStateOf("") }
    var brincoManual by rememberSaveable { mutableStateOf("") }
    val pesagens = rememberSaveable(saver = pesagensSaver) { mutableStateListOf<PesagemFeita>() }
    var aviso by remember { mutableStateOf<AvisoPesagem?>(null) }
    // TESTE (sem célula de carga): ao ler o brinco, pega o último peso ao vivo mesmo oscilando
    var modoTeste by rememberSaveable { mutableStateOf(false) }
    var confirmarVariacao by remember { mutableStateOf<Pair<Animal, Double>?>(null) }
    // lote em conferência (opcional; sem lote a pesagem é avulsa, como sempre foi)
    var lote by rememberSaveable { mutableStateOf<String?>(null) }
    var escolhendoLote by remember { mutableStateOf(false) }
    // true = o peão já decidiu pesar sem lote: o cartão do lote deixa de chamar a atenção
    var pesagemAvulsa by rememberSaveable { mutableStateOf(false) }
    var confirmarSaida by remember { mutableStateOf(false) }
    // voz (só fala se ligada em Aparência)
    val fala = rememberFalaPesagem()

    LaunchedEffect(modoDesenvolvedor) {
        if (!modoDesenvolvedor) modoTeste = false
    }

    // Finalizar: grava a lista inteira. Enquanto grava, a tela não aceita leitura nova.
    var finalizando by remember { mutableStateOf(false) }
    // quantas pesagens foram salvas ao finalizar (não nulo = mostra o aviso de conclusão)
    var salvasAoFinalizar by remember { mutableStateOf<Int?>(null) }
    // resumo do lote (peso médio, mais leve, mais pesado, ganho por dia...) do que foi salvo
    var resumoFinal by remember { mutableStateOf<ResumoPesagemLote?>(null) }
    val ocupado = finalizando

    // Mantém o resumo da operação disponível na tela inicial, sem exibir painel vazio.
// O animal que já foi identificado também conta como operação em andamento.
    LaunchedEffect(pesagens.size, animalId, lote) {
        val animalEmAndamento = animalId != null &&
                pesagens.none { it.animalId == animalId }

        val quantidade = pesagens.size +
                if (animalEmAndamento) 1 else 0

        val detalhe = buildString {
            append(lote?.let { br.com.alura.gestbov.data.rotuloEstagio(it) } ?: "Pesagem avulsa")

            if (pesagens.isNotEmpty()) {
                append(" · ${pesagens.size} na lista")
            }

            if (animalEmAndamento) {
                if (pesagens.isNotEmpty()) append(" · ")
                append("1 animal em andamento")
            }
        }

        onSessaoAtualizada(quantidade, detalhe)
    }

    val feedback = rememberFeedbackLeitura()

    // A sessão ativa fica no Room, não apenas na memória da tela.
    // Assim, ela sobrevive ao fechamento forçado do aplicativo e à reinicialização do aparelho.
    val contexto = LocalContext.current.applicationContext
    val banco = remember(contexto) { AppDatabase.get(contexto) }
    val gsonSessao = remember { Gson() }
    var sessaoRestaurada by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val salva = withContext(Dispatchers.IO) {
            banco.sessaoPesagemDao().carregar()
        }
        if (salva != null) {
            val tipoLista = object : TypeToken<List<PesagemFeita>>() {}.type
            val recuperadas = runCatching {
                gsonSessao.fromJson<List<PesagemFeita>>(salva.pesagensJson, tipoLista)
            }.getOrNull().orEmpty()
            pesagens.clear()
            pesagens.addAll(recuperadas)
            lote = salva.lote
            if (recuperadas.isNotEmpty()) {
                aviso = AvisoPesagem(
                    "Sessão recuperada: ${recuperadas.size} pesagem(ns) ainda não finalizada(s).",
                    erro = false
                )
            }
        }
        sessaoRestaurada = true
    }

    // Grava cada alteração da lista/lote, inclusive durante a finalização.
    // Assim, cada item removido após ser salvo deixa de constar no rascunho persistido.
    LaunchedEffect(sessaoRestaurada, lote, pesagens.toList()) {
        if (sessaoRestaurada) {
            val listaAtual = pesagens.toList()
            withContext(Dispatchers.IO) {
                if (listaAtual.isEmpty()) {
                    banco.sessaoPesagemDao().limpar()
                } else {
                    banco.sessaoPesagemDao().salvar(
                        SessaoPesagemEntity(
                            id = 1,
                            pesagensJson = gsonSessao.toJson(listaAtual),
                            lote = lote,
                            atualizadoEm = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    // ---- animal
    val animal = animalId?.let { id -> animais.firstOrNull { it.id == id } }

    fun acharAnimal(codigo: String): Animal? {
        val c = codigo.trim()
        return animaisAtual.porCodigo(c)
            ?: animaisAtual.firstOrNull { it.brinco.trim().equals(c, ignoreCase = true) }
    }

    /**
     * Põe o animal na lista da sessão (ainda não grava na base: isso é o "Finalizar e salvar").
     * Animal que já estava na lista tem a pesagem anterior substituída (uma por animal).
     */
    fun adicionarNaLista(a: Animal, peso: Double, avisar: Boolean = true) {
        val existente = pesagens.indexOfFirst { it.animalId == a.id }
        if (existente >= 0) pesagens.removeAt(existente)
        pesagens.add(
            0,
            PesagemFeita(
                brinco = a.brinco,
                animalId = a.id,
                peso = peso,
                anterior = a.pesoAtual,
                hora = horaAgoraPesagem()
            )
        )
        animalId = null
        pesoCapturado = null
        pesoManual = ""
        if (avisar) {
            aviso = AvisoPesagem(
                "Brinco ${a.brinco}: ${textoKg(peso)} kg na lista. Passe o próximo animal.",
                erro = false
            )
            fala.falar(frasePesagem(a.brinco, peso)) // dá para conferir de ouvido
        }
    }

    fun selecionar(codigo: String) {
        val c = codigo.trim()
        if (c.isEmpty()) return
        val achado = acharAnimal(c)
        if (achado == null) {
            aviso = AvisoPesagem(
                "$c não está cadastrado.", erro = true,
                acao = onCadastrarComRfid?.let { cadastrar -> AcaoAviso("Cadastrar") { cadastrar(c) } }
            )
            return
        }
        if (confirmarVariacao != null) {
            aviso = AvisoPesagem("Confirme ou corrija o peso atual antes de ler outro animal.", erro = true)
            return
        }
        if (achado.id == animalId) return // leu o mesmo brinco de novo

        // pesagem em sequência: o animal anterior, se já tem peso, vai para a lista
        val atual = animalId?.let { id -> animaisAtual.firstOrNull { it.id == id } }
        val pesoDaTela = pesoCapturado ?: pesoManual.toPesoOrNull()
        val entrouNaLista = atual != null && pesoDaTela != null
        if (atual != null && pesoDaTela != null) adicionarNaLista(atual, pesoDaTela)

        animalId = achado.id
        val loteAlvo = lote
        if (loteAlvo != null && !mesmoLote(achado.lote, loteAlvo)) {
            aviso = AvisoPesagem(
                if (achado.lote.isBlank()) "Brinco ${achado.brinco} está sem estágio (você está conferindo o estágio $loteAlvo)."
                else "Brinco ${achado.brinco} é do estágio ${achado.lote.trim()}, não do estágio $loteAlvo.",
                erro = false
            )
        } else if (!entrouNaLista) {
            aviso = null
        }
    }

    // ---- balança
    val vivo = (balanca?.aoVivo ?: SEM_LEITURA).collectAsStateWithLifecycle().value
    val estadoBalanca = (balanca?.estado ?: SEM_ESTADO).collectAsStateWithLifecycle().value
    val conectada = estadoBalanca.status == StatusBastao.CONECTADO

    // relógio para notar a balança calada (número parado na tela é perigoso)
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            agora = System.currentTimeMillis()
        }
    }
    val semSinal = conectada && vivo != null && agora - vivo.em > MILIS_SEM_SINAL

    // ---- peso que vai ser gravado: o da balança (travado) ou o digitado
    val pesoParaSalvar = pesoCapturado ?: pesoManual.toPesoOrNull()
    val jaPesado = animal != null && pesagens.any { it.animalId == animal.id }

    // ---- conferência do lote: quem já foi pesado nesta sessão e quem falta
    // o lote usado por último (pesagem, conferência, mover) vem primeiro, marcado
    val lotes = remember(animais, UltimosUsados.lote) {
        lotesParaPesagem(animais).comUltimoNoTopo(UltimosUsados.lote) { it.nome }
    }
    LaunchedEffect(lote) { UltimosUsados.usouLote(lote) }
    // Como terminou a última pesagem salva do lote (sobrevive ao app fechar).
    val ultima = remember(animais, lote, eventos) {
        lote?.let { ultimaPesagemDoLote(animais, it, eventos) }
    }
    // Pesagem anterior incompleta: quem já foi pesado nela conta, para continuar de onde parou.
    // Pesagem anterior completa (ou nenhuma): a conferência recomeça do zero, sem mostrar
    // a contagem da vez passada.
    val jaPesadosAntes: Set<String> = remember(ultima) {
        if (ultima != null && !ultima.completa) ultima.brincosPesados else emptySet()
    }
    val conferencia = remember(animais, lote, pesagens.size, jaPesadosAntes) {
        lote?.let { conferirLote(animais, it, pesagens.map { p -> p.animalId }.toSet(), jaPesadosAntes) }
    }
    // só incomoda quem já começou a pesar o lote
    val faltaPesar = conferencia != null && conferencia.pesados > 0 && conferencia.faltam.isNotEmpty()
    // pesagem na tela com brinco e peso prontos, mas que ainda não entrou na lista
    val atualPronto = animal != null && pesoParaSalvar != null
    // o que será gravado ao finalizar (animal já na lista é substituído, não somado)
    val totalParaSalvar = pesagens.size + if (atualPronto && !jaPesado) 1 else 0
    val temNaoSalvas = totalParaSalvar > 0
    val tentarSair: () -> Unit = {
        if (temNaoSalvas || faltaPesar) confirmarSaida = true else onVoltar()
    }

    fun finalizar() {
        if (finalizando || confirmarVariacao != null) return
        val a = animal
        val p = pesoParaSalvar
        if (a != null && p != null) adicionarNaLista(a, p, avisar = false)
        if (pesagens.isNotEmpty()) finalizando = true
    }

    LaunchedEffect(conferencia?.completo, lote) {
        val c = conferencia
        if (c != null && c.completo) {
            aviso = AvisoPesagem("Estágio ${c.lote} completo: ${c.pesados} de ${c.total} pesados.", erro = false)
            fala.falar("Estágio ${c.lote} completo")
        }
    }
    LaunchedEffect(confirmarVariacao) {
        confirmarVariacao?.let { (a, p) ->
            val motivo = if (variacaoDestoante(a.pesoAtual, p)) "peso fora do padrão" else "brinco já pesado"
            fala.falar("Atenção, $motivo. " + frasePesagem(a.brinco, p))
        }
    }

    // O peso assentou na balança (chega uma vez por animal)
    val ativa by rememberUpdatedState(LocalTelaAtiva.current)
    val aoEstabilizar by rememberUpdatedState<(Double) -> Unit>({ kg ->
        if (ativa && !ocupado) {
            if (kg > PESO_MAXIMO_KG) {
                aviso = AvisoPesagem(
                    "A balança marcou ${textoKg(kg)} kg, acima do limite de $LIMITE_TEXTO kg. Confira a balança.",
                    erro = true
                )
            } else {
                pesoCapturado = kg
                pesoManual = ""
                aviso = null
                feedback.cadastrado() // bipe: o peão sabe que o peso foi pego sem olhar a tela
            }
        }
    })
    LaunchedEffect(balanca) {
        balanca?.pesosEstaveis?.collect { aoEstabilizar(it) }
    }

    // O animal saiu da balança (ou entrou outro): o peso guardado não vale mais
    LaunchedEffect(vivo) {
        val leitura = vivo
        val capturado = pesoCapturado
        if (!modoTeste && leitura != null && capturado != null && !ocupado &&
            !capturaAindaVale(capturado, leitura.kg)
        ) {
            pesoCapturado = null
        }
    }

    // MODO TESTE: leu o brinco e ainda não há peso travado → usa o último peso ao vivo
    val vivoAtual by rememberUpdatedState(vivo)
    LaunchedEffect(animal?.id, modoTeste) {
        val leitura = vivoAtual
        if (modoTeste && animal != null && pesoCapturado == null && !ocupado &&
            conectada && leitura != null &&
            System.currentTimeMillis() - leitura.em <= MILIS_SEM_SINAL &&
            leitura.kg in PESO_MINIMO_ANIMAL_KG..PESO_MAXIMO_KG
        ) {
            pesoCapturado = leitura.kg
            pesoManual = ""
            aviso = AvisoPesagem("Modo teste: peso ao vivo (${textoKg(leitura.kg)} kg) pego ao ler o brinco.", erro = false)
        }
    }

    // Animal + peso (da balança) prontos: entra na lista da sessão (ordem não importa).
    // Peso fora do padrão, ou animal que já está na lista, pede confirmação antes.
    // (Peso digitado não entra sozinho: o peão ainda pode estar digitando; ele entra ao ler
    // o próximo brinco ou ao finalizar.)
    LaunchedEffect(animal?.id, pesoCapturado) {
        val a = animal
        val p = pesoCapturado
        if (a != null && p != null && !ocupado && confirmarVariacao == null) {
            val jaNaLista = pesagens.any { it.animalId == a.id }
            if (variacaoDestoante(a.pesoAtual, p) || jaNaLista) confirmarVariacao = a to p
            else adicionarNaLista(a, p)
        }
    }

    // Finalizar: grava a lista, do mais antigo para o mais novo (o peso atual do animal
    // termina no mais recente). O que der erro continua na lista para tentar de novo.
    LaunchedEffect(finalizando) {
        if (!finalizando) return@LaunchedEffect
        val fila = pesagens.toList().asReversed()
        var salvas = 0
        var primeiroErro: String? = null
        // quando cada animal foi pesado pela última vez ANTES desta pesagem (para o ganho por dia)
        val pesadoAntesEm: Map<String, Long> = eventos.asSequence()
            .filter { it.tipo == br.com.alura.gestbov.data.TipoEvento.PESAGEM }
            .groupBy { it.brinco.trim().lowercase() }
            .mapValues { (_, l) -> l.maxOf { it.dataHora } }
        val salvasParaResumo = mutableListOf<ItemResumoPesagem>()
        for (p in fila) {
            val a = animaisAtual.firstOrNull { it.id == p.animalId }
            val erro: String? = if (a == null) {
                "animal não encontrado neste aparelho. Atualize a lista e tente de novo."
            } else {
                suspendCoroutine<String?> { cont -> onRegistrar(a, p.peso) { cont.resume(it) } }
            }
            if (erro == null) {
                pesagens.remove(p)
                salvas++
                salvasParaResumo += ItemResumoPesagem(
                    brinco = p.brinco,
                    peso = p.peso,
                    anterior = p.anterior,
                    anteriorEm = pesadoAntesEm[p.brinco.trim().lowercase()]
                )
            } else if (primeiroErro == null) {
                primeiroErro = "brinco ${p.brinco}: $erro"
            }
        }
        finalizando = false
        if (primeiroErro == null) {
            resumoFinal = resumirPesagem(salvasParaResumo, lote)
            salvasAoFinalizar = salvas
        } else {
            aviso = AvisoPesagem(
                "${if (salvas > 0) "$salvas salvas. " else ""}Não consegui salvar ${pesagens.size}: $primeiroErro",
                erro = true,
                acao = AcaoAviso("Tentar de novo") { finalizar() }
            ) // as que falharam continuam na lista
            feedback.novo()
            fala.falar("Pesagem não registrada")
        }
    }

    // salvando: não deixa sair no meio
    BackHandler(enabled = finalizando) { }
    // voltar com pesagem sem salvar (ou animal do lote sem pesar) = pergunta antes de sair
    BackHandler(enabled = (temNaoSalvas || faltaPesar) && !finalizando) { confirmarSaida = true }

    // O bastão lê o brinco
    OuvirBastao(bastao, jaCadastrado = { acharAnimal(it) != null }) { codigo ->
        if (!sessaoRestaurada) {
            aviso = AvisoPesagem("Recuperando a sessão de pesagem. Aguarde um instante.", erro = false)
        } else if (ocupado) {
            aviso = AvisoPesagem(
                "Aguarde terminar de salvar as pesagens.",
                erro = true
            )
        } else {
            selecionar(codigo)
        }
    }
    // veio da tela inicial com um animal lido: ele já entra (depois de recuperar a sessão)
    LaunchedEffect(sessaoRestaurada, codigoInicial) {
        val c = codigoInicial
        if (sessaoRestaurada && c != null) {
            onCodigoInicialUsado()
            selecionar(c)
        }
    }

    // ---- foto (opcional): do animal que está na tela já com peso, ou do último que entrou na lista
    val ultimoPesado = pesagens.firstOrNull()
    // outro animal na balança, ainda sem brinco lido: a foto sairia com o brinco errado
    val outroNaBalanca = pesoCapturado != null ||
            (conectada && !semSinal && vivo != null && vivo.kg >= PESO_MINIMO_ANIMAL_KG &&
                    ultimoPesado != null && !capturaAindaVale(ultimoPesado.peso, vivo.kg))
    val alvoFoto: AlvoFoto? = when {
        modoTeste || ocupado || !sessaoRestaurada || confirmarVariacao != null -> null
        animal != null -> pesoParaSalvar?.let { AlvoFoto(animal.id, animal.brinco, it) }
        ultimoPesado != null && !outroNaBalanca ->
            AlvoFoto(ultimoPesado.animalId, ultimoPesado.brinco, ultimoPesado.peso)
        else -> null
    }
    // animal que saiu da lista sem ser gravado (X, desfazer, trocar de animal): as fotos saem junto
    val animaisComFoto = pesagens.map { it.animalId }.toSet() + setOfNotNull(animalId)
    LaunchedEffect(sessaoRestaurada, animaisComFoto, fotos?.rascunhos?.size) {
        if (sessaoRestaurada) fotos?.onManterSo?.invoke(animaisComFoto)
    }

    // ---- o que o visor mostra
    val situacao = when {
        balanca == null || !balanca.disponivel -> SituacaoVisor.SEM_BLUETOOTH
        !conectada -> SituacaoVisor.DESCONECTADA
        pesoCapturado != null -> SituacaoVisor.ESTAVEL
        vivo == null -> SituacaoVisor.AGUARDANDO
        semSinal -> SituacaoVisor.SEM_SINAL
        vivo.kg > PESO_MAXIMO_KG -> SituacaoVisor.ACIMA_DO_LIMITE
        vivo.kg < PESO_MINIMO_ANIMAL_KG -> SituacaoVisor.VAZIA
        else -> SituacaoVisor.PESANDO
    }
    val kgVisor: Double? = pesoCapturado ?: if (conectada && !semSinal) vivo?.kg else null

    // durante o tour, a lista rola até o cartão destacado
    val listaTour = rememberLazyListState()
    val animalForaDoLote = animal != null && lote != null && !mesmoLote(animal.lote, lote!!)
    LaunchedEffect(animal?.id, lote) {
        if (animalForaDoLote) {
            // O cartão do animal é o terceiro item da lista. Traz o aviso para a área visível
            // sem fechar o teclado, inclusive quando a leitura veio do bastão.
            listaTour.animateScrollToItem(2)
        }
    }
    RolarParaAlvoTour(listaTour) {
        mapOf("pesagem.balanca" to 1, "pesagem.animal" to 2)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            CabecalhoManejo(
                titulo = "Pesagem",
                subtitulo = "Balança no curral",
                aplicados = pesagens.size,
                onVoltar = tentarSair,
                rotuloContador = "pesados"
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp)
                    .background(Surface)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                aviso?.let { AvisoComAcao(it.texto, it.erro, it.acao) }

                if (fotos != null) {
                    AcaoFotoPesagem(
                        alvo = alvoFoto,
                        fotos = fotos,
                        onAviso = { texto, acao -> aviso = AvisoPesagem(texto, erro = false, acao = acao) }
                    )
                }

                if (pesagens.isNotEmpty() && !ocupado) {
                    TextButton(
                        onClick = {
                            val ultima = pesagens.firstOrNull()
                            if (ultima != null) {
                                pesagens.remove(ultima)
                                aviso = AvisoPesagem("Última pesagem do brinco ${ultima.brinco} desfeita.", erro = false)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    ) {
                        Text("Desfazer última pesagem", color = AccentText)
                    }
                }

                if (!online) {
                    Text(
                        text = "Sem internet: pode continuar pesando. As pesagens ficam guardadas " +
                                "no celular e sobem quando a rede voltar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningText
                    )
                }

                Button(
                    onClick = { finalizar() },
                    enabled = temNaoSalvas && !ocupado && confirmarVariacao == null && sessaoRestaurada,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .alvoTour("pesagem.registrar"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryGreen,
                        contentColor = OnBrand,
                        disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                        disabledContentColor = OnBrand
                    )
                ) {
                    Text(
                        text = when {
                            finalizando -> "Salvando…"
                            !temNaoSalvas -> "Pese um animal para começar"
                            else -> "Finalizar e salvar · $totalParaSalvar " +
                                    if (totalParaSalvar == 1) "pesagem" else "pesagens"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        // letra grande: quebra em 2 linhas em vez de cortar ("Pese um animal para começ…")
                        maxLines = if (letraGrande()) 2 else 1,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listaTour,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // teclado aberto: a lista encolhe (sem contar a barra de baixo) e o campo sobe
                .consumeWindowInsets(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ------------------------------------------------ 1. lote
            item {
                val escolhendoAgora = conferencia == null && !pesagemAvulsa
                CartaoPesagem(
                    numero = 1,
                    titulo = "Estágio",
                    subtitulo = if (escolhendoAgora) "Comece aqui: escolha o estágio para saber quem falta pesar"
                    else "Escolha o estágio para saber quem falta pesar",
                    acao = {
                        if (!escolhendoAgora) {
                            TextButton(onClick = { escolhendoLote = true }) {
                                Text(if (lote == null) "Escolher" else "Trocar", color = AccentText)
                            }
                        }
                    }
                ) {
                    if (conferencia != null) {
                        UltimaPesagemDoLote(ultima)
                        ConferenciaDoLote(conferencia)
                        TextButton(onClick = { lote = null; pesagemAvulsa = true }) {
                            Text("Pesar sem estágio", color = TextSecondary)
                        }
                    } else if (pesagemAvulsa) {
                        Text(
                            text = "Pesagem avulsa (sem estágio).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else if (lotes.isEmpty()) {
                        Text(
                            text = "Nenhum animal com estágio cadastrado: a pesagem será avulsa.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        // os lotes já na tela: um toque escolhe (botão grande, para usar de luva)
                        lotes.take(LOTES_NA_TELA).forEach { l ->
                            OutlinedButton(
                                onClick = { lote = l.nome; pesagemAvulsa = false },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = l.nome,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val ultimo = ehUltimoUsado(l.nome, UltimosUsados.lote)
                                Text(
                                    text = (if (ultimo) "último usado · " else "") +
                                            if (l.quantidade == 1) "1 animal" else "${l.quantidade} animais",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ultimo) AccentText else TextSecondary
                                )
                            }
                        }
                        if (lotes.size > LOTES_NA_TELA) {
                            TextButton(onClick = { escolhendoLote = true }) {
                                Text("Ver todos os ${lotes.size} estágios", color = AccentText)
                            }
                        }
                        TextButton(onClick = { pesagemAvulsa = true }) {
                            Text("Pesar sem estágio", color = TextSecondary)
                        }
                    }
                }
            }

            // ------------------------------------------------ 2. balança
            item {
                CartaoPesagem(
                    numero = 2,
                    titulo = "Balança",
                    subtitulo = "Peso ao vivo · trava quando o animal para",
                    modifier = Modifier.alvoTour("pesagem.balanca"),
                    acao = { BotaoBalanca(balanca, compacto = true) }
                ) {
                    VisorBalanca(kg = kgVisor, situacao = situacao)

                    if (modoDesenvolvedor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Modo teste", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = "Pega o último peso ao vivo quando você ler o brinco, mesmo sem a balança estabilizar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = modoTeste,
                                onCheckedChange = { modoTeste = it },
                                enabled = !ocupado,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = PrimaryGreen,
                                    checkedThumbColor = OnBrand
                                )
                            )
                        }
                    }

                    if (pesoCapturado != null) {
                        TextButton(
                            onClick = { pesoCapturado = null },
                            enabled = !ocupado
                        ) { Text("Descartar este peso", color = MaterialTheme.colorScheme.error) }
                    } else {
                        // Sem balança (ou balança fora do ar): digita o peso
                        OutlinedTextField(
                            value = pesoManual,
                            onValueChange = { novo ->
                                pesoManual = novo.filter { it.isDigit() || it == ',' || it == '.' }
                            },
                            modifier = Modifier.visivelComTeclado()
                                .fillMaxWidth()
                                .heightIn(min = 68.dp),
                            textStyle = MaterialTheme.typography.campo,
                            placeholder = {
                                Text("Ou digite o peso (kg)", style = MaterialTheme.typography.bodyLarge)
                            },
                            singleLine = true,
                            enabled = !ocupado,
                            isError = pesoManual.isNotBlank() && pesoManual.toPesoOrNull() == null,
                            supportingText = {
                                if (pesoManual.isNotBlank() && pesoManual.toPesoOrNull() == null) {
                                    Text("Informe um peso entre 0 e $LIMITE_TEXTO kg.")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            colors = gestbovFieldColors()
                        )
                    }
                }
            }

            // ------------------------------------------------ 3. animal
            item {
                CartaoPesagem(
                    numero = 3,
                    titulo = "Animal",
                    subtitulo = "Passe o bastão ou digite o brinco",
                    modifier = Modifier.alvoTour("pesagem.animal"),
                    acao = { BotaoBastao(bastao, compacto = true) }
                ) {
                    if (animal != null) {
                        AnimalSelecionado(
                            animal = animal,
                            jaPesado = jaPesado,
                            variacao = pesoParaSalvar?.let { textoVariacao(animal.pesoAtual, it) },
                            onLimpar = if (ocupado) null else ({ animalId = null; aviso = null })
                        )
                        MiniaturasFotos(fotos, animal.id, habilitado = !ocupado)
                        if (animalForaDoLote) {
                            val textoLote = if (animal.lote.isBlank()) {
                                "Este animal está sem estágio cadastrado."
                            } else {
                                "Este animal pertence ao estágio ${animal.lote.trim()}."
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(WarningBg, RoundedCornerShape(12.dp))
                                    .border(1.dp, WarningText.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "ATENÇÃO — ANIMAL DE OUTRO ESTÁGIO",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = WarningText
                                )
                                Text(
                                    "$textoLote Estágio selecionado: $lote. Confira antes de continuar.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarningText
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Nenhum animal lido ainda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = brincoManual,
                            onValueChange = { brincoManual = it.filterNot { c -> c.isWhitespace() } },
                            modifier = Modifier.visivelComTeclado()
                                .weight(1f)
                                .heightIn(min = 68.dp),
                            textStyle = MaterialTheme.typography.campo,
                            placeholder = { Text("Digitar brinco", style = MaterialTheme.typography.bodyLarge) },
                            singleLine = true,
                            enabled = !ocupado,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    selecionar(brincoManual)
                                    brincoManual = ""
                                }
                            ),
                            colors = gestbovFieldColors()
                        )
                        Button(
                            onClick = {
                                selecionar(brincoManual)
                                brincoManual = ""
                            },
                            enabled = brincoManual.isNotBlank() && !ocupado && sessaoRestaurada,
                            modifier = Modifier.heightIn(min = 68.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = OnBrand,
                                disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                                disabledContentColor = OnBrand
                            )
                        ) { Text("Buscar") }
                    }
                    Text(
                        "Modo contínuo: ao ler o próximo brinco, a pesagem anterior com peso preenchido entra automaticamente na lista.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (fotos != null && fotos.recusadas.isNotEmpty()) {
                item { FotosRecusadas(fotos) }
            }

            // ------------------------------------------------ 3. pesados
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Pesados nesta sessão (${pesagens.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (pesagens.isNotEmpty()) {
                        Text(
                            text = "Ainda não salvos. Toque em Finalizar e salvar quando terminar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningText
                        )
                    }
                }
            }
            if (pesagens.isNotEmpty()) {
                item {
                    val mediaPeso = pesagens.map { it.peso }.average()
                    val variacoes = pesagens.mapNotNull { p -> p.anterior?.let { p.peso - it } }
                    val ganhoMedio = variacoes.takeIf { it.isNotEmpty() }?.average()
                    CartaoPesagem(numero = 4, titulo = "Resumo da sessão", subtitulo = "Resultado das pesagens realizadas") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ResumoMetricaPesagem("Pesados", pesagens.size.toString(), Modifier.weight(1f))
                            ResumoMetricaPesagem("Peso médio", "${textoKg(mediaPeso)} kg", Modifier.weight(1f))
                        }
                        ResumoMetricaPesagem(
                            "Variação média (${variacoes.size} com pesagem anterior)",
                            ganhoMedio?.let { "${if (it > 0) "+" else ""}${textoKg(it)} kg" } ?: "Sem pesagem anterior",
                            Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (pesagens.isEmpty()) {
                item {
                    Text(
                        text = "Nenhum animal pesado ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            items(pesagens, key = { it.animalId }) { p ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinhaPesagem(
                        p = p,
                        onRemover = if (ocupado) null else ({ pesagens.remove(p); aviso = null })
                    )
                    MiniaturasFotos(fotos, p.animalId, habilitado = !ocupado)
                }
            }
        }
    }

    if (escolhendoLote) {
        EscolherLoteDialog(
            lotes = lotes,
            atual = lote,
            onEscolher = { lote = it; pesagemAvulsa = it == null; escolhendoLote = false },
            onFechar = { escolhendoLote = false }
        )
    }

    if (confirmarSaida && (temNaoSalvas || conferencia != null)) {
        AlertDialogPadrao(
            onDismissRequest = { confirmarSaida = false },
            title = { Text(if (temNaoSalvas) "Há pesagens sem salvar" else "Ainda faltam animais") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (temNaoSalvas) {
                        Text(
                            "${if (totalParaSalvar == 1) "1 pesagem ainda não foi salva" else "$totalParaSalvar pesagens ainda não foram salvas"}. " +
                                    "${if (totalParaSalvar == 1) "Ela fica guardada e volta" else "Elas ficam guardadas e voltam"} quando você abrir a Pesagem de novo, " +
                                    "mas só ${if (totalParaSalvar == 1) "vai" else "vão"} para a base depois de \"Finalizar e salvar\"."
                        )
                    }
                    if (conferencia != null && faltaPesar) {
                        Text("Estágio ${conferencia.lote}: ${conferencia.resumo()}.")
                    }
                    TextButton(onClick = { confirmarSaida = false; onVoltar() }) {
                        Text(
                            if (temNaoSalvas) "Sair e terminar depois" else "Sair assim mesmo",
                            color = if (temNaoSalvas) TextSecondary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                if (temNaoSalvas) {
                    TextButton(onClick = { confirmarSaida = false; finalizar() }) {
                        Text("Finalizar e salvar")
                    }
                } else {
                    TextButton(onClick = { confirmarSaida = false }) { Text("Continuar pesando") }
                }
            },
            dismissButton = {
                if (temNaoSalvas) {
                    TextButton(onClick = { confirmarSaida = false }) { Text("Continuar pesando") }
                }
            }
        )
    }

    salvasAoFinalizar?.let { qtd ->
        val resumo = resumoFinal
        val contextoTela = LocalContext.current
        AlertDialogPadrao(
            onDismissRequest = { salvasAoFinalizar = null; resumoFinal = null; onVoltar() },
            title = { Text("Pesagem finalizada") },
            text = {
                Column(
                    Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        (if (qtd == 1) "1 pesagem salva." else "$qtd pesagens salvas.") +
                                if (!online) " Guardadas no celular; sobem quando houver internet." else ""
                    )
                    resumo?.linhas()?.forEach { linha -> Text("• $linha") }
                }
            },
            confirmButton = {
                TextButton(onClick = { salvasAoFinalizar = null; resumoFinal = null; onVoltar() }) { Text("OK") }
            },
            dismissButton = {
                if (resumo != null) {
                    TextButton(onClick = {
                        val hoje = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.forLanguageTag("pt-BR"))
                            .format(java.util.Date(resumo.em))
                        val envio = android.content.Intent(android.content.Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_TEXT, resumo.textoParaCompartilhar(hoje))
                        runCatching {
                            contextoTela.startActivity(android.content.Intent.createChooser(envio, "Enviar resumo da pesagem"))
                        }
                    }) { Text("Compartilhar", color = AccentText) }
                }
            }
        )
    }

    confirmarVariacao?.let { (animalAlvo, pesoAlvo) ->
        val anterior = animalAlvo.pesoAtual ?: 0.0
        val percentual = if (anterior > 0.0) ((pesoAlvo - anterior) / anterior) * 100.0 else 0.0
        val sinal = if (percentual > 0) "+" else ""
        val destoante = variacaoDestoante(animalAlvo.pesoAtual, pesoAlvo)
        val naLista = pesagens.firstOrNull { it.animalId == animalAlvo.id }
        AlertDialogPadrao(
            onDismissRequest = {
                confirmarVariacao = null
                pesoCapturado = null
                pesoManual = ""
            },
            title = { Text(if (destoante) "Confirmar peso fora do padrão?" else "Brinco já pesado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (naLista != null) {
                        Text(
                            "O brinco ${animalAlvo.brinco} já está na lista com ${textoKg(naLista.peso)} kg. " +
                                    "O novo peso (${textoKg(pesoAlvo)} kg) vai substituir o anterior."
                        )
                    }
                    if (destoante) {
                        Text(
                            "O brinco ${animalAlvo.brinco} tinha ${textoKg(anterior)} kg e agora marcou ${textoKg(pesoAlvo)} kg " +
                                    "($sinal${String.format(Locale.forLanguageTag("pt-BR"), "%.1f", percentual)}%). " +
                                    "Confira se o brinco e a leitura da balança estão corretos."
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarVariacao = null
                    adicionarNaLista(animalAlvo, pesoAlvo)
                }) { Text("Confirmar pesagem") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmarVariacao = null
                    pesoCapturado = null
                    pesoManual = ""
                }) { Text("Corrigir") }
            }
        )
    }
}

/** Peso que cai 30% ou sobe 40% em relação ao último: pede confirmação. */
private fun variacaoDestoante(anterior: Double?, peso: Double): Boolean {
    val variacao = anterior?.takeIf { it > 0.0 }?.let { (peso - it) / it } ?: return false
    return variacao <= -0.30 || variacao >= 0.40
}

private fun dataBr(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).format(Date(millis))

/** "hoje", "ontem" ou "há 12 dias". */
private fun haQuantoTempo(diaMillis: Long, agora: Long = System.currentTimeMillis()): String {
    val dias = Math.round((agora - diaMillis) / 86_400_000.0 - 0.5).toInt().coerceAtLeast(0)
    return when (dias) {
        0 -> "hoje"
        1 -> "ontem"
        else -> "há $dias dias"
    }
}

/**
 * O que aconteceu na última pesagem salva do lote: se terminou, a data e o peso médio;
 * se ficou pela metade, um aviso de quantos animais faltou pesar.
 */
@Composable
private fun UltimaPesagemDoLote(u: UltimaPesagemLote?) {
    if (u == null) return
    val data = dataBr(u.diaMillis)
    val quando = haQuantoTempo(u.diaMillis)
    if (u.completa) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SuccessBg, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("Última pesagem: $data ($quando)", style = MaterialTheme.typography.titleSmall, color = SuccessText)
            Text(
                text = (u.pesoMedio?.let { "Peso médio: ${textoKg(it)} kg · " } ?: "") +
                        if (u.pesados == 1) "1 animal pesado" else "${u.pesados} animais pesados",
                style = MaterialTheme.typography.bodyMedium,
                color = SuccessText
            )
        }
    } else if (u.pesados > 0) {
        val n = u.faltam.size
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(WarningBg, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("Pesagem incompleta ($data, $quando)", style = MaterialTheme.typography.titleSmall, color = WarningText)
            Text(
                text = "Ficou faltando pesar " + (if (n == 1) "1 animal" else "$n animais") +
                        " do estágio ${u.lote}: ${u.listaDeFaltantes()}.",
                style = MaterialTheme.typography.bodyMedium,
                color = WarningText
            )
        }
    }
}

/** "pesou 45 de 48" + barra + quem falta. */
@Composable
private fun ConferenciaDoLote(c: ConferenciaLote) {
    val fracao = if (c.total == 0) 0f else (c.pesados.toFloat() / c.total).coerceIn(0f, 1f)
    val cor = if (c.completo) SuccessText else PrimaryGreen
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = br.com.alura.gestbov.data.rotuloEstagio(c.lote),
            style = MaterialTheme.typography.titleSmall,
            color = TextSecondary
        )
        Text(
            text = "pesou ${c.pesados} de ${c.total}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (c.completo) SuccessText else TextPrimary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(SageSurface, RoundedCornerShape(5.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fracao)
                    .height(10.dp)
                    .background(cor, RoundedCornerShape(5.dp))
            )
        }
        Text(
            text = when {
                c.total == 0 -> "Este estágio não tem animais."
                c.completo -> "Estágio completo."
                c.faltam.size == 1 -> "Falta: ${c.faltam.first()}"
                else -> "Faltam: ${c.listaDeFaltantes()}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (c.completo) SuccessText else WarningText
        )
    }
}

/** Lista de lotes com animal (toque para escolher). "Pesar sem lote" volta ao modo avulso. */
@Composable
private fun EscolherLoteDialog(
    lotes: List<LoteResumo>,
    atual: String?,
    onEscolher: (String?) -> Unit,
    onFechar: () -> Unit
) {
    AlertDialogPadrao(
        onDismissRequest = onFechar,
        title = { Text("Escolher estágio") },
        text = {
            if (lotes.isEmpty()) {
                Text("Nenhum animal com estágio cadastrado.")
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(lotes) { l ->
                        val escolhido = atual != null && mesmoLote(l.nome, atual)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable { onEscolher(l.nome) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = l.nome,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (escolhido) FontWeight.Bold else FontWeight.Normal,
                                color = if (escolhido) AccentText else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (l.quantidade == 1) "1 animal" else "${l.quantidade} animais",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
        dismissButton = { TextButton(onClick = { onEscolher(null) }) { Text("Pesar sem estágio") } }
    )
}

@Composable
private fun ResumoMetricaPesagem(rotulo: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(valor, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
    }
}

// ============================================================== componentes

/** Cartão numerado (mesmo desenho do manejo). */
@Composable
private fun CartaoPesagem(
    numero: Int,
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier,
    acao: @Composable (() -> Unit)? = null,
    conteudo: @Composable () -> Unit
) {
    val forma = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.10f),
                spotColor = PrimaryGreen.copy(alpha = 0.10f)
            )
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(PrimaryGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = numero.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = OnBrand
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = titulo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = subtitulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            acao?.invoke()
        }
        conteudo()
    }
}

/** O número grande da balança + uma frase dizendo o que está acontecendo. */
@Composable
private fun VisorBalanca(kg: Double?, situacao: SituacaoVisor) {
    val (texto, fundo, cor) = when (situacao) {
        SituacaoVisor.ESTAVEL -> Triple("Peso estável: pego.", SuccessBg, SuccessText)
        SituacaoVisor.PESANDO -> Triple("Pesando… espere o animal parar.", WarningBg, WarningText)
        SituacaoVisor.VAZIA -> Triple("Balança vazia. Aguardando o animal.", SageSurface, AccentText)
        SituacaoVisor.ACIMA_DO_LIMITE ->
            Triple("Acima de $LIMITE_TEXTO kg. Confira a balança.", DangerBg, DangerText)
        SituacaoVisor.SEM_SINAL -> Triple("Sem sinal da balança. Confira se está ligada.", DangerBg, DangerText)
        SituacaoVisor.AGUARDANDO -> Triple("Conectada. Aguardando a primeira leitura…", SageSurface, AccentText)
        SituacaoVisor.DESCONECTADA ->
            Triple("Balança desconectada. Toque em Balança para conectar, ou digite o peso.", SageSurface, TextSecondary)
        SituacaoVisor.SEM_BLUETOOTH ->
            Triple("Este aparelho não tem Bluetooth. Digite o peso.", SageSurface, TextSecondary)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = kg?.let { textoKg(it) } ?: "—",
                // visor da balança já é gigante: com letra grande cresce pouco, para caber na linha
                fontSize = spLimitado(56f),
                lineHeight = spLimitado(60f),
                fontWeight = FontWeight.Bold,
                color = if (situacao == SituacaoVisor.ESTAVEL) SuccessText else TextPrimary,
                maxLines = 1
            )
            Text(
                text = "kg",
                style = MaterialTheme.typography.titleLarge,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Text(
            text = texto,
            modifier = Modifier
                .fillMaxWidth()
                .background(fundo, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = cor
        )
    }
}

@Composable
private fun AnimalSelecionado(
    animal: Animal,
    jaPesado: Boolean,
    variacao: String?,
    onLimpar: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageSurface, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Brinco ${animal.brinco}",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detalhe = listOf(animal.categoria, animal.lote.takeIf { it.isNotBlank() }?.let { br.com.alura.gestbov.data.rotuloEstagio(it, minuscula = true) })
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (detalhe.isNotEmpty()) {
                Text(detalhe, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(
                text = "Última pesagem: ${formatarPeso(animal.pesoAtual)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            variacao?.let {
                Text(
                    text = "Variação: $it",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentText
                )
            }
            if (jaPesado) {
                Text(
                    text = "Já pesado nesta sessão. O novo peso substitui o anterior.",
                    style = MaterialTheme.typography.labelMedium,
                    color = WarningText
                )
            }
        }
        if (onLimpar != null) {
            IconButton(onClick = onLimpar, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Trocar de animal",
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun LinhaPesagem(p: PesagemFeita, onRemover: (() -> Unit)? = null) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Brinco ${p.brinco}",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = textoVariacao(p.anterior, p.peso) ?: "primeira pesagem",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${textoKg(p.peso)} kg",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AccentText
            )
            Text(text = p.hora, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        if (onRemover != null) {
            IconButton(onClick = onRemover, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Tirar da lista",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun horaAgoraPesagem(): String =
    SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")).format(Date())