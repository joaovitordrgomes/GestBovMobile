@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.ConferenciaLote
import br.com.alura.gestbov.data.LoteResumo
import br.com.alura.gestbov.data.conferirLote
import br.com.alura.gestbov.data.lotesParaPesagem
import br.com.alura.gestbov.data.mesmoLote
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.ui.theme.campo
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.letraGrande
import br.com.alura.gestbov.ui.theme.spLimitado
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** O que foi aplicado: vale para todos os animais lidos nesta aplicação. */
data class DadosAplicacao(
    /** Produto escolhido no estoque (a base dá baixa nele). */
    val item: ItemSanitario,
    /** Na unidade de aplicação do item (ex.: ml). */
    val dosePorAnimal: Double,
    val via: String,
    val loteProduto: String?
)

// Tempo para o peão desfazer antes de a aplicação ser enviada: vem de Configurações (Aparencia).

private val VIAS = listOf("Subcutânea", "Intramuscular", "Oral", "Tópica")

/** Um código lido (RFID do bastão ou brinco digitado). O animal é procurado na hora de exibir. */
private data class LeituraManejo(val codigo: String, val hora: String)

private data class AvisoManejo(val texto: String, val erro: Boolean, val acao: AcaoAviso? = null)

/** Resultado da última leitura: decide a cor, o ícone e o som do painel grande. */
private enum class TipoLeitura { OK, NAO_CADASTRADO, REPETIDO, CARENCIA, FORA_DO_LOTE }

/** [seq] muda a cada leitura (mesmo animal lido de novo reanima o painel). */
private data class EventoLeitura(
    val seq: Int,
    val tipo: TipoLeitura,
    val codigo: String,
    val animal: Animal?
)

private val leiturasSaver = listSaver<SnapshotStateList<LeituraManejo>, String>(
    save = { lista -> lista.map { "${it.codigo}\t${it.hora}" } },
    restore = { salvos ->
        salvos.map {
            val p = it.split('\t')
            LeituraManejo(p[0], p.getOrElse(1) { "" })
        }.toMutableStateList()
    }
)

/**
 * Aplicação de manejo sanitário no curral:
 * 1) escolhe o produto no estoque (vale para todos os animais lidos);
 * 2) lê os brincos com o bastão (ou digita);
 * 3) finaliza: a aplicação é enviada animal por animal ([onFinalizar]) e o
 *    andamento chega em [lote].
 *
 * @param bastao o mesmo bastão do app (vive no ViewModel); null = sem Bluetooth.
 * @param onCarregarItens busca os produtos do estoque (medicamento, vacina, vermífugo).
 */
@Composable
fun AplicacaoManejoScreen(
    animais: List<Animal>,
    bastao: BastaoBluetooth?,
    onCarregarItens: ((Result<List<ItemSanitario>>) -> Unit) -> Unit,
    lote: EstadoLoteAplicacao,
    onFinalizar: (DadosAplicacao, List<Animal>) -> Unit,
    onTentarNovamente: () -> Unit,
    onFecharLote: () -> Unit,
    onConcluir: () -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    /** false = sem internet: a aplicação fica na fila do aparelho e sobe depois. */
    online: Boolean = true,
    /** true = os produtos vieram do aparelho (saldo pode estar defasado). */
    itensDesatualizados: Boolean = false,
    /** Código lido que não é de nenhum animal: o aviso oferece "Cadastrar". null = sem o botão. */
    onCadastrarComRfid: ((String) -> Unit)? = null,
    carencias: Map<String, String> = emptyMap(),
    onSessaoAtualizada: (Int, String) -> Unit = { _, _ -> }
) {
    // curral: a tela não apaga sozinha
    ManterTelaLigada()

    // narrador: só fala se ligado em Aparência (a própria voz confere a opção)
    val fala = rememberFalaPesagem()

    // ---- estoque (produtos que já estão cadastrados)
    var itens by remember { mutableStateOf<List<ItemSanitario>?>(null) } // null = carregando
    var erroItens by remember { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableIntStateOf(0) }

    LaunchedEffect(tentativa) {
        itens = null
        erroItens = null
        onCarregarItens { r ->
            r.onSuccess { itens = it }
                .onFailure {
                    itens = emptyList()
                    erroItens = "Não foi possível carregar o estoque. Verifique a internet."
                }
        }
    }

    // ---- produto escolhido
    // Começa com os dados da última aplicação (produto, dose, via...): no curral quase
    // sempre é o mesmo produto vários dias seguidos. O peão só confere e segue.
    val contexto = LocalContext.current
    val prefs = remember { contexto.getSharedPreferences("gestbov_manejo", Context.MODE_PRIVATE) }
    val temSessaoManejoSalva = remember {
        prefs.getString("sessaoLeituras", "").orEmpty().isNotBlank()
    }
    val restaurado = !temSessaoManejoSalva && prefs.contains("itemId")
    // Se existe uma operação em andamento, prioriza a configuração daquela operação.
    // As preferências da última aplicação continuam servindo apenas como padrão para novas sessões.
    var itemId by rememberSaveable {
        mutableStateOf(
            if (temSessaoManejoSalva) prefs.getString("sessaoItemId", null)
            else prefs.getString("itemId", null) ?: UltimosUsados.produtoId
        )
    }
    var filtro by rememberSaveable {
        mutableStateOf(
            if (temSessaoManejoSalva) prefs.getString("sessaoFiltro", null)
            else prefs.getString("filtro", null)
        )
    }
    var dose by rememberSaveable {
        mutableStateOf(
            if (temSessaoManejoSalva) prefs.getString("sessaoDose", "").orEmpty()
            else prefs.getString("dose", null) ?: UltimosUsados.doseDoProduto(UltimosUsados.produtoId).orEmpty()
        )
    }
    var via by rememberSaveable {
        mutableStateOf(
            if (temSessaoManejoSalva) prefs.getString("sessaoVia", null) ?: VIAS.first()
            else prefs.getString("via", null) ?: VIAS.first()
        )
    }
    var loteProduto by rememberSaveable {
        mutableStateOf(
            if (temSessaoManejoSalva) prefs.getString("sessaoLoteProduto", "").orEmpty()
            else prefs.getString("loteProduto", "").orEmpty()
        )
    }

    fun guardarUltimaAplicacao() {
        UltimosUsados.usouProduto(itemId, dose, via)
        prefs.edit()
            .putString("itemId", itemId)
            .putString("filtro", filtro)
            .putString("dose", dose)
            .putString("via", via)
            .putString("loteProduto", loteProduto)
            .apply()
    }

    // produto lembrado que não existe mais no estoque: descarta
    LaunchedEffect(itens) {
        val lista = itens
        if (lista != null && lista.isNotEmpty() && itemId != null && lista.none { it.id == itemId }) {
            itemId = null
        }
    }
    var configAberta by rememberSaveable { mutableStateOf(true) }
    var loteSelecionado by rememberSaveable { mutableStateOf<String?>(null) }
    var escolhendoLote by remember { mutableStateOf(false) }

    val produto = itens?.firstOrNull { it.id == itemId }
    val unidade = produto?.unidadeAplicacao.orEmpty()
    val doseValor = dose.toDoseOrNull()
    val configCompleta = produto != null && doseValor != null

    // ---- leituras
    val leituras = rememberSaveable(saver = leiturasSaver) { mutableStateListOf<LeituraManejo>() }
    var sessaoManejoRestaurada by remember { mutableStateOf(false) }

    // A lista de animais e o lote ficam no aparelho para permitir sair da tela e retomar depois.
    LaunchedEffect(Unit) {
        val salvas = prefs.getString("sessaoLeituras", "").orEmpty()
        val recuperadas = salvas.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { linha ->
                val partes = linha.split('\t', limit = 2)
                partes.firstOrNull()?.takeIf { it.isNotBlank() }?.let {
                    LeituraManejo(it, partes.getOrElse(1) { "" })
                }
            }
            .toList()
        leituras.clear()
        leituras.addAll(recuperadas)
        loteSelecionado = prefs.getString("sessaoLote", null)
        sessaoManejoRestaurada = true
    }

    LaunchedEffect(sessaoManejoRestaurada, leituras.toList(), loteSelecionado, lote.concluido, lote.falhas) {
        if (!sessaoManejoRestaurada) return@LaunchedEffect
        if (lote.concluido && lote.falhas.isEmpty()) {
            leituras.clear()
            prefs.edit()
                .remove("sessaoLeituras")
                .remove("sessaoLote")
                .remove("sessaoItemId")
                .remove("sessaoFiltro")
                .remove("sessaoDose")
                .remove("sessaoVia")
                .remove("sessaoLoteProduto")
                .apply()
        } else {
            val serializadas = leituras.joinToString("\n") { "${it.codigo}\t${it.hora}" }
            prefs.edit()
                .putString("sessaoLeituras", serializadas)
                .putString("sessaoLote", loteSelecionado)
                .apply()
        }
    }

    // Salva imediatamente a configuração vinculada à sessão atual.
    // Não depende de tocar em Finalizar nem de a tela continuar aberta.
    LaunchedEffect(sessaoManejoRestaurada, itemId, filtro, dose, via, loteProduto) {
        if (sessaoManejoRestaurada) {
            prefs.edit()
                .putString("sessaoItemId", itemId)
                .putString("sessaoFiltro", filtro)
                .putString("sessaoDose", dose)
                .putString("sessaoVia", via)
                .putString("sessaoLoteProduto", loteProduto)
                .apply()
        }
    }

    var brincoManual by rememberSaveable { mutableStateOf("") }
    var aviso by remember { mutableStateOf<AvisoManejo?>(null) }
    // "Desfazer": ao tocar em Finalizar, a aplicação só é enviada depois de alguns
    // segundos. Dá tempo de cancelar um erro sem precisar de um "tem certeza?".
    var envioPendente by remember { mutableStateOf<Pair<DadosAplicacao, List<Animal>>?>(null) }
    var segundosRestantes by remember { mutableIntStateOf(0) }
    LaunchedEffect(envioPendente) {
        val pendente = envioPendente ?: return@LaunchedEffect
        fala.falar(fraseAplicando(produto?.nome, pendente.second.size)) // dá tempo de ouvir e desfazer
        for (s in Aparencia.segundosDesfazer downTo 1) {
            segundosRestantes = s
            delay(1_000)
        }
        envioPendente = null
        guardarUltimaAplicacao()
        onFinalizar(pendente.first, pendente.second)
    }
    // voltar durante a contagem = desfazer (não sai da tela nem envia)
    BackHandler(enabled = envioPendente != null) { envioPendente = null }
    val focoManual = remember { FocusRequester() }

    // Feedback grande da última leitura (cor + som), para o peão ver/ouvir sem olhar a lista
    var eventoLeitura by remember { mutableStateOf<EventoLeitura?>(null) }
    var seqLeitura by remember { mutableIntStateOf(0) }
    val tom = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()
    }
    DisposableEffect(Unit) { onDispose { tom?.release() } }

    fun anunciar(tipo: TipoLeitura, codigo: String, animal: Animal?) {
        seqLeitura += 1
        eventoLeitura = EventoLeitura(seqLeitura, tipo, codigo, animal)
        runCatching {
            tom?.startTone(
                when (tipo) {
                    TipoLeitura.OK -> ToneGenerator.TONE_PROP_ACK
                    TipoLeitura.NAO_CADASTRADO -> ToneGenerator.TONE_PROP_NACK
                    TipoLeitura.REPETIDO -> ToneGenerator.TONE_PROP_BEEP2
                    TipoLeitura.CARENCIA, TipoLeitura.FORA_DO_LOTE -> ToneGenerator.TONE_PROP_NACK
                },
                if (tipo == TipoLeitura.OK) 150 else 500
            )
        }
    }

    // O bastão lê o RFID; digitando, vale o brinco. RFID primeiro, como nas outras telas.
    val porRfid = remember(animais) {
        animais.mapNotNull { a ->
            a.rfid?.trim()?.takeIf { it.isNotEmpty() }?.let { it to a }
        }.toMap()
    }
    val porBrinco = remember(animais) { animais.associateBy { it.brinco.trim().uppercase() } }
    fun acharAnimal(codigo: String): Animal? =
        porRfid[codigo.trim()] ?: porBrinco[codigo.trim().uppercase()]

    // durante o envio (e no resultado) a lista fica congelada
    val bloqueado = lote.aplicando || lote.concluido || envioPendente != null

    fun registrarLeitura(bruto: String) {
        if (bloqueado) return
        val codigo = bruto.trim()
        if (codigo.isEmpty()) return
        val animal = acharAnimal(codigo)
        // mesmo animal lido por RFID e depois digitado pelo brinco também conta como repetido
        val repetido = leituras.any { l ->
            l.codigo.equals(codigo, ignoreCase = true) ||
                    (animal != null && acharAnimal(l.codigo)?.id == animal.id)
        }
        if (repetido) {
            aviso = AvisoManejo("${animal?.let { "Brinco ${it.brinco}" } ?: codigo} já foi lido nesta aplicação.", erro = true)
            anunciar(TipoLeitura.REPETIDO, codigo, animal)
            fala.falar(fraseJaLido(animal?.brinco))
            return
        }
        // Quando há um lote selecionado, somente animais vinculados a ele podem entrar.
        // A validação acontece antes de adicionar à lista e antes de contabilizar a conferência.
        val loteAlvo = loteSelecionado
        if (animal != null && loteAlvo != null && !mesmoLote(animal.lote, loteAlvo)) {
            val mensagem = if (animal.lote.isBlank()) {
                "Brinco ${animal.brinco} está sem estágio. O estágio selecionado é $loteAlvo."
            } else {
                "Brinco ${animal.brinco} pertence ao estágio ${animal.lote.trim()}, não ao estágio $loteAlvo."
            }
            aviso = AvisoManejo(mensagem, erro = true)
            anunciar(TipoLeitura.FORA_DO_LOTE, codigo, animal)
            fala.falar(
                if (animal.lote.isBlank()) {
                    "Atenção. Animal ${animal.brinco} sem estágio. Leitura bloqueada."
                } else {
                    "Atenção. Animal ${animal.brinco} pertence a outro estágio. Leitura bloqueada."
                }
            )
            return
        }

        val fimCarencia = animal?.remotoId?.let { carencias[it] }
        if (fimCarencia != null) {
            val ate = fimCarencia.takeIf { it.isNotBlank() }?.let { " até ${it.dataCarenciaExibicao()}" }
                .orEmpty()
            aviso = AvisoManejo(
                "ATENÇÃO: ${animal.brinco} está em período de carência$ate. Não aplicar este produto.",
                erro = true
            )
            anunciar(TipoLeitura.CARENCIA, codigo, animal)
            fala.falar("Atenção. Animal ${animal.brinco} em período de carência. Não aplicar.")
            return
        }
        leituras.add(0, LeituraManejo(codigo, horaAgora()))
        anunciar(if (animal != null) TipoLeitura.OK else TipoLeitura.NAO_CADASTRADO, codigo, animal)
        aviso = if (animal != null) {
            AvisoManejo("Brinco ${animal.brinco} adicionado.", erro = false)
        } else {
            AvisoManejo(
                "$codigo não está cadastrado.", erro = true,
                acao = onCadastrarComRfid?.let { cadastrar -> AcaoAviso("Cadastrar") { cadastrar(codigo) } }
            )
        }
        if (animal != null) {
            val total = leituras.mapNotNull { acharAnimal(it.codigo) }.distinctBy { it.id }.size
            fala.falar(fraseAnimalLido(animal.brinco, total))
        } else {
            fala.falar(fraseNaoCadastrado())
        }
    }

    // Cada leitura do bastão entra na lista (enquanto esta tela está aberta)
    OuvirBastao(bastao) { registrarLeitura(it) }

    val lidos = leituras.map { it to acharAnimal(it.codigo) }
    val encontrados = lidos.mapNotNull { it.second }.distinctBy { it.id }
    LaunchedEffect(encontrados.size, produto?.nome, loteSelecionado, lote.concluido) {
        val detalhe = buildString {
            append(produto?.nome ?: "Produto não selecionado")
            loteSelecionado?.let { append(" · " + br.com.alura.gestbov.data.rotuloEstagio(it)) }
        }
        onSessaoAtualizada(if (lote.concluido) 0 else encontrados.size, detalhe)
    }
    val naoCadastrados = lidos.count { it.second == null }
    val naoSincronizados = encontrados.count { it.remotoId == null }
    val lotes = remember(animais) { lotesParaPesagem(animais) }
    val conferencia = remember(animais, loteSelecionado, leituras.size) {
        loteSelecionado?.let {
            conferirLote(animais, it, encontrados.map { animal -> animal.id }.toSet())
        }
    }

    // saldo: a dose vale para cada animal, então o total é dose × animais
    val saldo = produto?.saldoAplicacao
    val necessario = doseValor?.times(encontrados.size)
    val semSaldo = saldo != null && necessario != null && encontrados.isNotEmpty() &&
            necessario > saldo + 1e-9

    // estoque negativo é permitido: sem saldo só avisa, não bloqueia
    val podeFinalizar = configCompleta && encontrados.isNotEmpty() && !bloqueado

    // avisos falados: saldo que acabou e resultado do envio
    LaunchedEffect(semSaldo) { if (semSaldo) fala.falar(fraseSemSaldo()) }
    LaunchedEffect(lote.concluido) {
        if (lote.concluido) fala.falar(fraseResultadoAplicacao(lote.feitos + lote.salvos, lote.falhas.size))
    }

    // durante o tour, a lista rola até o cartão destacado
    val listaTour = rememberLazyListState()
    RolarParaAlvoTour(listaTour) {
        mapOf("manejo.lote" to 0, "manejo.produto" to 1, "manejo.leitura" to 2)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            CabecalhoManejo(
                titulo = "Manejo sanitário",
                subtitulo = "Aplicação no curral",
                aplicados = encontrados.size,
                onVoltar = {
                    if (envioPendente != null) envioPendente = null
                    else if (!lote.aplicando) onVoltar()
                }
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
                envioPendente?.let { (dados, alvos) ->
                    val n = alvos.size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SageSurface, RoundedCornerShape(14.dp))
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${dados.item.nome} em $n animal${if (n == 1) "" else "is"} · enviando em ${segundosRestantes}s",
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentText
                            )
                            val avisos = listOfNotNull(
                                naoCadastrados.takeIf { it > 0 }?.let { "$it não cadastrado${if (it == 1) "" else "s"} ignorado${if (it == 1) "" else "s"}" },
                                naoSincronizados.takeIf { it > 0 }?.let { "$it na fila até sincronizar" },
                                "sem internet: fica salvo no celular".takeIf { !online }
                            )
                            if (avisos.isNotEmpty()) {
                                Text(avisos.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        TextButton(onClick = { envioPendente = null }) {
                            Text("Desfazer", color = AccentText)
                        }
                    }
                }
                if (!configCompleta) {
                    Text(
                        text = "Escolha o produto e informe a dose para poder finalizar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else if (!online && podeFinalizar) {
                    Text(
                        text = "Sem internet: a aplicação fica salva no celular e sobe quando voltar a conexão.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningText
                    )
                }
                if (semSaldo && doseValor != null && necessario != null && saldo != null) {
                    Text(
                        text = "Estoque vai ficar negativo: ${encontrados.size} animais × ${doseValor.fmtManejo()} " +
                                "= ${necessario.fmtManejo()} $unidade, e o estoque tem ${saldo.fmtManejo()} $unidade. " +
                                "Você pode finalizar mesmo assim.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningText
                    )
                }
                Button(
                    onClick = {
                        if (produto != null && doseValor != null) {
                            envioPendente = DadosAplicacao(
                                item = produto,
                                dosePorAnimal = doseValor,
                                via = via,
                                loteProduto = loteProduto.trim().ifEmpty { null }
                            ) to encontrados.toList()
                        }
                    },
                    enabled = podeFinalizar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .alvoTour("manejo.finalizar"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryGreen,
                        contentColor = OnBrand,
                        disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                        disabledContentColor = OnBrand
                    )
                ) {
                    Text(
                        text = when (encontrados.size) {
                            0 -> "Leia os animais para finalizar"
                            1 -> "Finalizar · 1 animal"
                            else -> "Finalizar · ${encontrados.size} animais"
                        },
                        style = MaterialTheme.typography.titleMedium,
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
            // ------------------------------------------------ 1. conferência do lote
            item {
                CartaoManejo(
                    numero = 1,
                    titulo = "Conferência do estágio",
                    subtitulo = "Acompanhe quantos animais já foram aplicados",
                    modifier = Modifier.alvoTour("manejo.lote"),
                    acao = {
                        TextButton(onClick = { escolhendoLote = true }) {
                            Text(if (loteSelecionado == null) "Escolher estágio" else "Trocar", color = AccentText)
                        }
                    }
                ) {
                    if (conferencia == null) {
                        Text("Nenhum estágio escolhido: manejo avulso.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    } else {
                        ConferenciaManejo(conferencia)
                        TextButton(onClick = { loteSelecionado = null }) {
                            Text("Manejo sem estágio", color = TextSecondary)
                        }
                    }
                }
            }

            // ------------------------------------------------ 2. produto
            item {
                CartaoManejo(
                    numero = 2,
                    titulo = "Produto aplicado",
                    subtitulo = "Do estoque · vale para todos os animais desta aplicação",
                    modifier = Modifier.alvoTour("manejo.produto"),
                    acao = {
                        if (configCompleta && !configAberta) {
                            TextButton(onClick = { configAberta = true }) {
                                Text("Editar", color = AccentText)
                            }
                        }
                    }
                ) {
                    // Resumo (quando fechado): sobra espaço para a lista no curral
                    AnimatedVisibility(visible = !configAberta && produto != null) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            produto?.categoria?.let { Etiqueta(categoriaTexto(it)) }
                            Etiqueta(produto?.nome.orEmpty())
                            Etiqueta("${dose.trim()} $unidade".trim())
                            Etiqueta(via)
                        }
                    }

                    AnimatedVisibility(visible = configAberta) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            val categorias = itens.orEmpty().mapNotNull { it.categoria }.distinct().sorted()

                            // Filtro por tipo (só aparece quando o estoque tem mais de um)
                            if (categorias.size > 1) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Tipo", style = MaterialTheme.typography.labelMedium,color = TextPrimary)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ChipManejo("Todos", filtro == null, { filtro = null })
                                        categorias.forEach { c ->
                                            ChipManejo(categoriaTexto(c), filtro == c, {
                                                filtro = c
                                                // produto de outro tipo deixa de valer
                                                if (produto != null && produto.categoria != c) itemId = null
                                            })
                                        }
                                    }
                                }
                            }

                            if (restaurado) {
                                Text(
                                    "Mantido da última aplicação. Confira o produto e a dose.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            // Produto: vem do estoque cadastrado
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Produto", style = MaterialTheme.typography.labelMedium,color = TextPrimary)
                                val visiveis = itens.orEmpty().filter { filtro == null || it.categoria == filtro }
                                val mensagemErroItens = erroItens // cópia local: a delegada não permite smart cast
                                when {
                                    itens == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentIcon)
                                        Text("  Carregando estoque…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    mensagemErroItens != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            mensagemErroItens,
                                            Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        TextButton(onClick = { tentativa++ }) { Text("Tentar de novo") }
                                    }
                                    visiveis.isEmpty() -> Text(
                                        "Nenhum medicamento, vacina ou vermífugo no estoque.",
                                        style = MaterialTheme.typography.bodySmall, color = TextSecondary
                                    )
                                    else -> SeletorItem(visiveis, produto) { escolhido ->
                                        // trocou de produto: já vem a dose e a via que usou com ele da última vez
                                        if (escolhido.id != itemId) {
                                            UltimosUsados.doseDoProduto(escolhido.id)?.let { dose = it }
                                            UltimosUsados.viaDoProduto(escolhido.id)?.let { via = it }
                                        }
                                        itemId = escolhido.id
                                    }
                                }
                                if (itensDesatualizados && itens != null && erroItens == null) {
                                    Text(
                                        "Sem internet: usando o estoque salvo no celular. O saldo pode estar desatualizado.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarningText
                                    )
                                }
                                produto?.let { i ->
                                    val partes = buildList {
                                        i.saldoAplicacao?.let { add("Saldo: ${it.fmtManejo()} ${i.unidadeAplicacao}") }
                                        val dias = i.carenciaDias ?: 0
                                        add(if (dias > 0) "Carência: $dias dias" else "Sem carência")
                                    }
                                    Text(partes.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                CampoManejo(
                                    valor = dose,
                                    onChange = { dose = it },
                                    rotulo = if (unidade.isBlank()) "Dose por animal" else "Dose por animal ($unidade)",
                                    placeholder = "Ex.: 2",
                                    teclado = KeyboardType.Decimal,
                                    isError = dose.isNotBlank() && doseValor == null
                                )
                                CampoManejo(
                                    valor = loteProduto,
                                    onChange = { loteProduto = it },
                                    rotulo = "Lote do produto",
                                    placeholder = "Opcional",
                                    capitalizacao = KeyboardCapitalization.Characters
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Via de aplicação", style = MaterialTheme.typography.labelMedium,color = TextPrimary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VIAS.forEach { v -> ChipManejo(v, via == v, { via = v }) }
                                }
                            }

                            Button(
                                onClick = { configAberta = false },
                                enabled = configCompleta,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryGreen,
                                    contentColor = OnBrand,
                                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                                    disabledContentColor = OnBrand
                                )
                            ) { Text("Pronto, começar a ler", style = MaterialTheme.typography.titleMedium,) }
                        }
                    }
                }
            }

            // ------------------------------------------------ 3. leitura
            item {
                CartaoManejo(
                    numero = 3,
                    titulo = "Leitura dos animais",
                    subtitulo = "Passe o bastão ou digite o brinco"
                ) {
                    StatusDoBastao(bastao)

                    PainelLeitura(evento = eventoLeitura, total = encontrados.size)

                    // Digitar o brinco (quando não der para usar o bastão)
                    Row(
                        modifier = Modifier.alvoTour("manejo.leitura"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = brincoManual,
                            onValueChange = { brincoManual = it.filterNot { c -> c.isWhitespace() } },
                            modifier = Modifier.visivelComTeclado()
                                .weight(1f)
                                .heightIn(min = 68.dp)
                                .focusRequester(focoManual),
                            textStyle = MaterialTheme.typography.campo,
                            placeholder = { Text("Digitar brinco", style = MaterialTheme.typography.bodyLarge) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    registrarLeitura(brincoManual)
                                    brincoManual = ""
                                    runCatching { focoManual.requestFocus() }
                                }
                            ),
                            colors = gestbovFieldColors()
                        )
                        Button(
                            onClick = {
                                registrarLeitura(brincoManual)
                                brincoManual = ""
                                runCatching { focoManual.requestFocus() }
                            },
                            enabled = brincoManual.isNotBlank() && !bloqueado,
                            modifier = Modifier.heightIn(min = 68.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = OnBrand,
                                disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                                disabledContentColor = OnBrand
                            )
                        ) { Text("Adicionar") }
                    }

                    aviso?.let { AvisoComAcao(it.texto, it.erro, it.acao) }
                }
            }

            // ------------------------------------------------ lista
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // weight: com letra grande o aviso quebra linha em vez de esmagar o "Limpar tudo"
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "Lidos (${leituras.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (naoCadastrados > 0) {
                            Text(
                                text = "$naoCadastrados não cadastrado${if (naoCadastrados == 1) "" else "s"} — não ${if (naoCadastrados == 1) "será aplicado" else "serão aplicados"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (leituras.isNotEmpty() && !bloqueado) {
                        TextButton(onClick = { leituras.clear(); aviso = null }) {
                            Text("Limpar tudo", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (leituras.isEmpty()) {
                item {
                    Text(
                        text = "Nenhum animal lido ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            items(lidos, key = { it.first.codigo }) { (leitura, animal) ->
                LinhaLeitura(
                    leitura = leitura,
                    animal = animal,
                    onRemover = { if (!bloqueado) leituras.removeAll { it.codigo == leitura.codigo } }
                )
            }
        }
    }

    if (escolhendoLote) {
        EscolherLoteManejoDialog(
            lotes = lotes,
            atual = loteSelecionado,
            onEscolher = { loteSelecionado = it; escolhendoLote = false; UltimosUsados.usouLote(it) },
            onFechar = { escolhendoLote = false }
        )
    }

    // ---------------------------------------------------- envio e resultado
    if (lote.aplicando) {
        AlertDialogPadrao(
            onDismissRequest = { },
            title = { Text("Aplicando…") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = AccentIcon, strokeWidth = 3.dp)
                    Column {
                        Text(
                            "${lote.feitos + lote.salvos + lote.falhas.size} de ${lote.total} animais",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text("Não feche o app até terminar.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            },
            confirmButton = { }
        )
    } else if (lote.concluido && lote.falhas.isEmpty()) {
        AlertDialogPadrao(
            onDismissRequest = { },
            title = { Text("Aplicação concluída") },
            text = {
                Text(
                    "${produto?.nome ?: "Produto"} aplicado em ${lote.feitos + lote.salvos} animal${if (lote.feitos + lote.salvos == 1) "" else "is"}. " +
                            (if (lote.salvos > 0) {
                                "${lote.salvos} ${if (lote.salvos == 1) "ficou salvo" else "ficaram salvos"} no celular e " +
                                        "${if (lote.salvos == 1) "será enviado" else "serão enviados"} quando houver internet; " +
                                        "o estoque e a carência são atualizados no envio."
                            } else "O estoque e a carência já foram atualizados.")
                )
            },
            confirmButton = {
                TextButton(onClick = onConcluir) {
                    Text("Concluir", color = AccentText)
                }
            }
        )
    } else if (lote.concluido) {
        AlertDialogPadrao(
            onDismissRequest = { },
            title = { Text("Aplicado em ${lote.feitos + lote.salvos} de ${lote.total}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Estes ${lote.falhas.size} não foram aplicados:")
                    lote.falhas.take(5).forEach {
                        Text(
                            "• Brinco ${it.brinco}: ${it.motivo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (lote.falhas.size > 5) {
                        Text("…e mais ${lote.falhas.size - 5}.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Text(
                        "Quem deu certo não será aplicado de novo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onTentarNovamente) {
                    Text("Tentar de novo", color = AccentText)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        // na lista ficam só os que falharam: já aplicados não entram de novo
                        val falhaIds = lote.falhas.map { it.animalId }.toSet()
                        leituras.removeAll { l -> acharAnimal(l.codigo)?.let { it.id !in falhaIds } == true }
                        onFecharLote()
                    }
                ) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun ConferenciaManejo(c: ConferenciaLote) {
    val fracao = if (c.total == 0) 0f else (c.pesados.toFloat() / c.total).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(br.com.alura.gestbov.data.rotuloEstagio(c.lote), style = MaterialTheme.typography.titleSmall, color = TextSecondary)
        Text(
            "incluiu ${c.pesados} de ${c.total}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (c.completo) Color(0xFF237A43) else TextPrimary
        )
        Box(Modifier.fillMaxWidth().height(10.dp).background(SageSurface, RoundedCornerShape(5.dp))) {
            Box(Modifier.fillMaxWidth(fracao).height(10.dp).background(PrimaryGreen, RoundedCornerShape(5.dp)))
        }
        Text(
            when {
                c.total == 0 -> "Este estágio não tem animais."
                c.completo -> "Todos os animais do estágio foram incluídos nesta aplicação."
                else -> "Faltam: ${c.listaDeFaltantes()}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (c.completo) Color(0xFF237A43) else WarningText
        )
    }
}

@Composable
private fun EscolherLoteManejoDialog(
    lotes: List<LoteResumo>,
    atual: String?,
    onEscolher: (String?) -> Unit,
    onFechar: () -> Unit
) {
    AlertDialogPadrao(
        onDismissRequest = onFechar,
        title = { Text("Escolher estágio") },
        text = {
            if (lotes.isEmpty()) Text("Nenhum animal com estágio cadastrado.")
            else Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                lotes.comUltimoNoTopo(UltimosUsados.lote) { it.nome }.forEach { l ->
                    val escolhido = atual != null && mesmoLote(l.nome, atual)
                    val ultimoUsado = ehUltimoUsado(l.nome, UltimosUsados.lote)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onEscolher(l.nome) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(l.nome, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (escolhido) FontWeight.Bold else FontWeight.Normal,
                            color = if (escolhido) AccentText else TextPrimary)
                        Text(
                            (if (ultimoUsado) "último usado · " else "") + "${l.quantidade} animais",
                            style = MaterialTheme.typography.bodySmall, color = TextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
        dismissButton = { TextButton(onClick = { onEscolher(null) }) { Text("Sem estágio") } }
    )
}

private fun String.dataCarenciaExibicao(): String = runCatching {
    val entrada = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(this)
    if (entrada == null) this else SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(entrada)
}.getOrDefault(this)

// ============================================================== componentes

@Composable
fun CabecalhoManejo(
    titulo: String,
    subtitulo: String,
    aplicados: Int,
    onVoltar: () -> Unit,
    rotuloContador: String = "lidos"
) {
    // Fundo verde atrás da barra de status: ícones claros enquanto a tela estiver aberta
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(Unit) {
            val janela = view.context.acharActivity()?.window
            val controle = janela?.let { WindowCompat.getInsetsController(it, view) }
            val anterior = controle?.isAppearanceLightStatusBars
            controle?.isAppearanceLightStatusBars = false
            onDispose {
                if (anterior != null) controle.isAppearanceLightStatusBars = anterior
            }
        }
    }

    val forma = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.30f),
                spotColor = PrimaryGreen.copy(alpha = 0.30f)
            )
            .background(PrimaryGreen, forma)
            // círculos decorativos desenhados, e não Boxes de 210/110 dp: um filho de 210 dp
            // deixava o cabeçalho com no mínimo 210 dp de altura (a faixa verde vazia embaixo
            // do título, vista no Samsung)
            .clip(forma)
            .drawBehind {
                val cor = Color.White.copy(alpha = 0.07f)
                val r1 = 105.dp.toPx()
                drawCircle(cor, r1, Offset(size.width - r1 + 70.dp.toPx(), r1 - 70.dp.toPx()))
                val r2 = 55.dp.toPx()
                drawCircle(cor, r2, Offset(size.width - r2 + 20.dp.toPx(), r2 - 20.dp.toPx()))
            }
    ) {

        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(start = 16.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconButton(
                onClick = onVoltar,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color.White.copy(alpha = 0.16f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Voltar",
                    tint = OnBrand,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // letra grande: título um degrau menor e em até 2 linhas (antes cortava em "Mover ani…")
                val grande = letraGrande()
                Text(
                    text = titulo,
                    style = if (grande) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                    lineHeight = if (grande) 28.sp else 32.sp,
                    color = OnBrand,
                    maxLines = if (grande) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitulo,
                    style = MaterialTheme.typography.bodySmall,
                    color = SageGreen,
                    maxLines = if (grande) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Contador de animais já aplicados
            Column(
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = aplicados.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    lineHeight = 26.sp,
                    color = OnBrand
                )
                Text(text = rotuloContador, style = MaterialTheme.typography.labelSmall, color = SageGreen)
            }
        }
    }
}

private fun Context.acharActivity(): Activity? {
    var atual: Context = this
    while (atual is ContextWrapper) {
        if (atual is Activity) return atual
        atual = atual.baseContext
    }
    return null
}

@Composable
private fun CartaoManejo(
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
                Text(text = titulo, style = MaterialTheme.typography.titleMedium,color = TextPrimary)
                Text(text = subtitulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            acao?.invoke()
        }
        conteudo()
    }
}

@Composable
private fun Etiqueta(texto: String) {
    Text(
        text = texto,
        modifier = Modifier
            .background(SageSurface, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        style = MaterialTheme.typography.labelMedium,
        color = AccentText,
        maxLines = 1
    )
}

/**
 * Linha de status do bastão (estado real, do mesmo bastão das outras telas).
 * A pílula à direita abre a folha para conectar/trocar de aparelho.
 */
@Composable
private fun StatusDoBastao(bastao: BastaoBluetooth?) {
    if (bastao == null || !bastao.disponivel) {
        Text(
            text = "Este aparelho não tem Bluetooth. Digite os brincos.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        return
    }
    val estado by bastao.estado.collectAsStateWithLifecycle()
    val (texto, cor) = when (estado.status) {
        StatusBastao.CONECTADO -> "Conectado a ${estado.nome ?: "bastão"}. Pode ler." to AccentIcon
        StatusBastao.CONECTANDO -> "Conectando ao bastão…" to TextSecondary
        StatusBastao.RECONECTANDO -> "Reconectando ao bastão…" to TextSecondary
        StatusBastao.BLUETOOTH_DESLIGADO -> "Bluetooth desligado." to TextSecondary
        StatusBastao.SEM_PERMISSAO -> "Sem permissão de Bluetooth." to MaterialTheme.colorScheme.error
        StatusBastao.DESCONECTADO -> "Bastão desconectado." to TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageSurface, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(cor, CircleShape)
        )
        Text(
            text = texto,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        BotaoBastao(bastao, compacto = true)
    }
}

/**
 * Painel grande da última leitura: verde = animal certo, vermelho = não cadastrado,
 * amarelo = já lido. Pensado para o curral (luva, sol, olhar de relance).
 */
@Composable
private fun PainelLeitura(evento: EventoLeitura?, total: Int) {
    val fundoAlvo = when (evento?.tipo) {
        TipoLeitura.OK -> PrimaryGreen
        TipoLeitura.NAO_CADASTRADO -> Color(0xFFB3261E)
        TipoLeitura.REPETIDO -> Color(0xFFF2B01E)
        TipoLeitura.CARENCIA, TipoLeitura.FORA_DO_LOTE -> Color(0xFFB3261E)
        null -> SageSurface
    }
    val textoCor = when (evento?.tipo) {
        TipoLeitura.REPETIDO -> Color(0xFF1E1E1E)
        TipoLeitura.OK, TipoLeitura.NAO_CADASTRADO, TipoLeitura.CARENCIA, TipoLeitura.FORA_DO_LOTE -> Color.White
        null -> TextSecondary
    }
    val fundo by animateColorAsState(fundoAlvo, tween(180), label = "fundoLeitura")

    // "pulinho" a cada leitura nova
    val escala = remember { Animatable(1f) }
    LaunchedEffect(evento?.seq) {
        if (evento != null) {
            escala.snapTo(0.93f)
            escala.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = escala.value; scaleY = escala.value }
            .background(fundo, RoundedCornerShape(24.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (evento == null) {
            Text(
                text = "Aguardando o bastão…",
                style = MaterialTheme.typography.headlineSmall,
                color = textoCor
            )
            Text(
                text = "Passe o bastão no brinco ou digite abaixo.",
                style = MaterialTheme.typography.bodyMedium,
                color = textoCor
            )
        } else {
            val animal = evento.animal
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(textoCor.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (evento.tipo) {
                            TipoLeitura.OK -> Icons.Outlined.Check
                            TipoLeitura.NAO_CADASTRADO -> Icons.Outlined.Close
                            TipoLeitura.REPETIDO -> Icons.Outlined.Info
                            TipoLeitura.CARENCIA, TipoLeitura.FORA_DO_LOTE -> Icons.Outlined.Close
                        },
                        contentDescription = null,
                        tint = textoCor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = when (evento.tipo) {
                        TipoLeitura.OK -> "Adicionado"
                        TipoLeitura.NAO_CADASTRADO -> "Não cadastrado"
                        TipoLeitura.REPETIDO -> "Já lido nesta aplicação"
                        TipoLeitura.CARENCIA -> "Animal em carência"
                        TipoLeitura.FORA_DO_LOTE -> "Animal fora do estágio"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = textoCor
                )
            }
            Text(
                text = animal?.brinco ?: evento.codigo,
                style = MaterialTheme.typography.displayLarge,
                // já é enorme: com letra grande cresce pouco, senão o brinco vira "BR01…"
                fontSize = spLimitado(MaterialTheme.typography.displayLarge.fontSize),
                lineHeight = spLimitado(50f),
                color = textoCor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detalhe = animal?.let {
                listOf(it.raca, it.categoria, it.lote).filter { t -> t.isNotBlank() }.joinToString(" • ")
            }
            Text(
                text = detalhe?.takeIf { it.isNotEmpty() }
                    ?: if (animal == null) "Este código não está no rebanho — não será aplicado." else "",
                style = MaterialTheme.typography.bodyLarge,
                color = textoCor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (animal != null && animal.remotoId == null) {
                Text(
                    text = "Ainda não sincronizado — a aplicação fica na fila e sobe depois.",
                    style = MaterialTheme.typography.labelMedium,
                    color = textoCor
                )
            }
            Text(
                text = "$total ${if (total == 1) "animal" else "animais"} na aplicação",
                style = MaterialTheme.typography.bodySmall,
                color = textoCor.copy(alpha = 0.85f)
            )
        }
    }
}

/** (versão antiga, sem uso) Destaque do último brinco lido. */
@Composable
private fun UltimaLeitura(ultima: Pair<LeituraManejo, Animal?>?) {
    val erro = androidx.compose.material3.MaterialTheme.colorScheme.error

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Border, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = "Última leitura", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        if (ultima == null) {
            Text(
                text = "Aguardando o bastão…",
                style = MaterialTheme.typography.headlineSmall,
                color = TextSecondary
            )
        } else {
            val (leitura, animal) = ultima
            Text(
                text = animal?.brinco ?: leitura.codigo,
                style = MaterialTheme.typography.displayMedium,
                lineHeight = 38.sp,
                color = if (animal == null) erro else AccentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = animal?.let { "${it.raca} • ${it.categoria} • ${it.lote}" }
                    ?: "Não cadastrado — não será aplicado",
                style = MaterialTheme.typography.bodyMedium,
                color = if (animal == null) erro else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LinhaLeitura(leitura: LeituraManejo, animal: Animal?, onRemover: () -> Unit) {
    val erro = androidx.compose.material3.MaterialTheme.colorScheme.error
    val forma = RoundedCornerShape(18.dp)
    val achou = animal != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (achou) Surface else erro.copy(alpha = 0.06f), forma)
            .border(1.dp, if (achou) Border else erro, forma)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(if (achou) SageSurface else erro.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (achou) Icons.Outlined.Check else Icons.Outlined.Info,
                contentDescription = null,
                tint = if (achou) AccentText else erro,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = animal?.let { "Brinco ${it.brinco}" } ?: "Código ${leitura.codigo}",
                style = MaterialTheme.typography.titleMedium,
                color = if (achou) TextPrimary else erro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = animal?.let { "${it.raca} • ${it.categoria} • ${it.lote}" } ?: "Não cadastrado",
                style = MaterialTheme.typography.bodySmall,
                color = if (achou) TextSecondary else erro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (leitura.hora.isNotEmpty()) {
            Text(text = leitura.hora, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        IconButton(onClick = onRemover) {
            Icon(Icons.Outlined.Close, contentDescription = "Remover ${animal?.brinco ?: leitura.codigo}", tint = TextSecondary)
        }
    }
}

private fun horaAgora(): String =
    SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")).format(Date())

@Composable
fun ChipManejo(texto: String, selecionado: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Text(
        text = texto,
        modifier = Modifier
            .background(if (selecionado) PrimaryGreen else Surface, forma)
            .border(1.dp, if (selecionado) AccentIcon else Border, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        style = MaterialTheme.typography.titleSmall,
        color = if (selecionado) OnBrand else TextPrimary
    )
}

@Composable
private fun CampoManejo(
    valor: String,
    onChange: (String) -> Unit,
    rotulo: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    teclado: KeyboardType = KeyboardType.Text,
    capitalizacao: KeyboardCapitalization = KeyboardCapitalization.None,
    isError: Boolean = false
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(rotulo, style = MaterialTheme.typography.titleMedium,color = TextPrimary)
        OutlinedTextField(
            value = valor,
            onValueChange = onChange,
            modifier = Modifier.visivelComTeclado().fillMaxWidth().heightIn(min = 68.dp),
            textStyle = MaterialTheme.typography.campo,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyLarge) },
            singleLine = true,
            isError = isError,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = teclado, capitalization = capitalizacao),
            colors = gestbovFieldColors()
        )
    }
}

/** 5.0 -> "5"; 2.5 -> "2,5". Sem zeros sobrando. */
private fun Double.fmtManejo(): String =
    String.format(Locale.forLanguageTag("pt-BR"), "%.2f", this).trimEnd('0').trimEnd(',')