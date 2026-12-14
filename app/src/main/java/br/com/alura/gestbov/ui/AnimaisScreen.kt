package br.com.alura.gestbov.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.letraGrande
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.InfoBg
import br.com.alura.gestbov.ui.theme.InfoText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import java.util.Locale

private enum class FiltroSexo { TODOS, MACHOS, FEMEAS }

/** Chave interna do filtro de lote usada para animais sem lote. */
private const val SEM_LOTE = "\u0000sem_lote"

/** Janela do filtro "sem pesagem recente". */
private const val DIAS_SEM_PESAGEM = 30

/**
 * Lista de animais no estilo da tabela do site: cabeçalho de colunas fixo,
 * linhas com situação/peso e rodapé "Exibindo 1 a X de Y registros".
 * No mobile os filtros viram chips e dropdowns compactos.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnimaisScreen(
    animais: List<Animal>,
    onVoltar: () -> Unit,
    onCadastrar: () -> Unit,
    onAbrirFicha: (Animal) -> Unit,
    modifier: Modifier = Modifier,
    nomeFazenda: String? = null,
    bastao: BastaoBluetooth? = null,
    onCadastrarComRfid: (String) -> Unit = {},
    /** Animais em carência (id na base -> data final). Vazio = não mostra o selo. */
    carencias: Map<String, String> = emptyMap(),
    /** Última pesagem de cada animal (brinco em minúsculas -> data em millis). */
    ultimaPesagem: Map<String, Long> = emptyMap(),
    /** Motivo da recusa por animal ainda não enviado (id local -> motivo). */
    errosEnvio: Map<Long, String> = emptyMap(),
    /** true enquanto baixa o rebanho: com a lista vazia mostra o esqueleto, não "nenhum animal". */
    carregando: Boolean = false,
    /** Deslizar a linha para a esquerda: aplicar medicamento nesse animal. null = sem o gesto. */
    onAplicar: ((Animal) -> Unit)? = null,
) {
    var agruparPorLote by rememberSaveable { mutableStateOf(false) }
    var lotesRecolhidos by remember { mutableStateOf(emptySet<String>()) }
    var busca by rememberSaveable { mutableStateOf("") }
    // teclado numérico grande (busca pelo final do brinco)
    var tecladoAberto by rememberSaveable { mutableStateOf(false) }
    var filtro by rememberSaveable { mutableStateOf(FiltroSexo.TODOS) }
    var filtroCategoria by rememberSaveable { mutableStateOf("") }
    var filtroPasto by rememberSaveable { mutableStateOf("") }
    var loteSelecionado by rememberSaveable { mutableStateOf("") }
    var soEmCarencia by rememberSaveable { mutableStateOf(false) }
    var soSemPesagem by rememberSaveable { mutableStateOf(false) }
    var soNaoEnviados by rememberSaveable { mutableStateOf(false) }
    var rfidNaoEncontrado by remember { mutableStateOf<String?>(null) }
    // filtros recolhidos por padrão: sobra espaço para a lista
    var filtrosAbertos by rememberSaveable { mutableStateOf(false) }
    val focoGeral = androidx.compose.ui.platform.LocalFocusManager.current

    // Leu um brinco: abre a ficha. Se ninguém tem esse RFID, oferece cadastrar.
    // (Vincular RFID a um animal sem chip é feito na ficha dele.)
    // narrador: só fala se ligado em Aparência (a própria voz confere a opção)
    val fala = rememberFalaPesagem()
    OuvirBastao(bastao, jaCadastrado = { animais.porCodigo(it) != null }) { codigo ->
        val achado = animais.porCodigo(codigo)
        if (achado != null) {
            fala.falar(
                fraseAnimalAberto(
                    brinco = achado.brinco,
                    categoria = achado.categoria,
                    lote = achado.lote,
                    pesoKg = achado.pesoAtual,
                    emCarencia = achado.remotoId?.let { it in carencias } == true
                )
            )
            onAbrirFicha(achado)
        } else {
            fala.falar(fraseNaoCadastrado())
            rfidNaoEncontrado = codigo
        }
    }

    val subtitulo = nomeFazenda?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { "Controle do Rebanho da Fazenda $it" }
        ?: "Controle do rebanho"

    val lotesComContagem = remember(animais) {
        animais.groupingBy { it.lote.trim() }.eachCount()
            .toList()
            .sortedWith(
                compareByDescending<Pair<String, Int>> { it.first.isEmpty() }
                    .thenBy { it.first.lowercase() }
            )
    }

    val categoriasDisponiveis = remember(animais) {
        animais.map { it.categoria.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { it.lowercase() }
    }

    val pastosDisponiveis = remember(animais) {
        animais.map { it.pasto.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { it.lowercase() }
    }

    val pastosExistentes = pastosDisponiveis

    // "sem pesagem recente": nenhuma pesagem nos últimos DIAS_SEM_PESAGEM dias (ou nunca pesado)
    val limitePesagem = remember(animais) {
        System.currentTimeMillis() - DIAS_SEM_PESAGEM * 24L * 60 * 60 * 1000
    }
    fun emCarencia(a: Animal) = a.remotoId?.let { it in carencias } == true
    fun semPesagemRecente(a: Animal) =
        (ultimaPesagem[a.brinco.trim().lowercase()] ?: Long.MIN_VALUE) < limitePesagem
    val qtdNaoEnviados = remember(animais) { animais.count { it.remotoId == null } }
    val qtdEmCarencia = remember(animais, carencias) { animais.count { emCarencia(it) } }
    val qtdSemPesagem = remember(animais, ultimaPesagem, limitePesagem) { animais.count { semPesagemRecente(it) } }

    val filtrados = remember(
        animais, busca, filtro, filtroCategoria, filtroPasto, loteSelecionado,
        soEmCarencia, soSemPesagem, soNaoEnviados, carencias, ultimaPesagem, limitePesagem
    ) {
        val termo = busca.trim()
        // só números (ex.: "123"): também casa com o FINAL do brinco ignorando letras e traços,
        // então "BR-01-123" aparece digitando os últimos dígitos
        val termoDigitos = termo.takeIf { t -> t.isNotEmpty() && t.all { it.isDigit() } }
        fun digitos(t: String) = t.filter { it.isDigit() }
        fun terminaCom(a: Animal) =
            a.brinco.trim().endsWith(termo, ignoreCase = true) ||
                    (termoDigitos != null && digitos(a.brinco).endsWith(termoDigitos))
        animais.filter { a ->
            val passaSexo = when (filtro) {
                FiltroSexo.TODOS -> true
                FiltroSexo.MACHOS -> a.sexo == Sexo.MACHO
                FiltroSexo.FEMEAS -> a.sexo == Sexo.FEMEA
            }
            val passaCategoria = filtroCategoria.isEmpty() ||
                    a.categoria.trim().equals(filtroCategoria, ignoreCase = true)
            val passaPasto = filtroPasto.isEmpty() ||
                    a.pasto.trim().equals(filtroPasto, ignoreCase = true)
            val passaLote = when {
                loteSelecionado.isEmpty() -> true
                loteSelecionado == SEM_LOTE -> a.lote.isBlank()
                else -> a.lote.trim().equals(loteSelecionado, ignoreCase = true)
            }
            val passaBusca = termo.isEmpty() ||
                    terminaCom(a) ||
                    a.brinco.contains(termo, ignoreCase = true) ||
                    a.nome.contains(termo, ignoreCase = true) ||
                    a.rfid?.contains(termo, ignoreCase = true) == true ||
                    a.sisbov?.contains(termo, ignoreCase = true) == true ||
                    a.raca.contains(termo, ignoreCase = true) ||
                    a.categoria.contains(termo, ignoreCase = true) ||
                    a.lote.contains(termo, ignoreCase = true) ||
                    a.pasto.contains(termo, ignoreCase = true) ||
                    a.origem?.contains(termo, ignoreCase = true) == true

            val passaCarencia = !soEmCarencia || emCarencia(a)
            val passaPesagem = !soSemPesagem || semPesagemRecente(a)
            val passaEnvio = !soNaoEnviados || a.remotoId == null

            passaSexo && passaCategoria && passaPasto && passaLote && passaBusca &&
                    passaCarencia && passaPesagem && passaEnvio
        }.let { lista ->
            if (termo.isEmpty()) lista
            // brinco que termina com o digitado primeiro, depois brinco que contém, depois o resto
            // (sortedBy é estável: dentro de cada grupo a ordem do brinco continua)
            else lista.sortedBy { a ->
                when {
                    terminaCom(a) -> 0
                    a.brinco.contains(termo, ignoreCase = true) -> 1
                    else -> 2
                }
            }
        }
    }

    // lista agrupada: um bloco por lote (sem lote primeiro), cada um recolhível
    val gruposPorLote = remember(filtrados) {
        filtrados.groupBy { it.lote.trim() }
            .toList()
            .sortedWith(
                compareByDescending<Pair<String, List<Animal>>> { it.first.isEmpty() }
                    .thenBy { it.first.lowercase() }
            )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        floatingActionButton = {
            // botão largo, no canto onde o polegar alcança, legível de longe
            FloatingActionButton(
                onClick = onCadastrar,
                containerColor = PrimaryGreen,
                contentColor = OnBrand,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.size(64.dp).alvoTour("animais.cadastrar")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Cadastrar animal",
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .pointerInput(Unit) { detectTapGestures { focoGeral.clearFocus() } }
        ) {
            // ------------------------------------------------------------ cabeçalho
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BotaoCircular(
                    icone = Icons.AutoMirrored.Outlined.ArrowBack,
                    descricao = "Voltar",
                    onClick = onVoltar
                )

                Text(
                    text = "Animais",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary,
                    maxLines = 1
                )

                BotaoBastao(bastao)
            }

            Text(
                text = subtitulo,
                modifier = Modifier.padding(start = 70.dp, end = 16.dp, bottom = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )


            if (animais.isNotEmpty()) {
                ResumoRebanho(animais)

                // ------------------------------------------------------- filtros
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        .alvoTour("animais.busca"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    border = BorderStroke(1.dp, Border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = busca,
                            onValueChange = { busca = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                            // com letra grande o texto quebra em duas linhas em vez de ser cortado
                            placeholder = { Text("Brinco (ou só o final), nome, RFID ou lote", style = MaterialTheme.typography.bodyMedium, maxLines = 2) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = AccentIcon
                                )
                            },
                            trailingIcon = {
                                if (busca.isNotEmpty()) {
                                    IconButton(onClick = { busca = "" }) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Limpar busca",
                                            tint = TextSecondary
                                        )
                                    }
                                }
                            },
                            singleLine = false,
                            maxLines = 2,
                            shape = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            // "buscar" no teclado com um resultado só: já abre a ficha
                            keyboardActions = KeyboardActions(onSearch = {
                                filtrados.singleOrNull()?.let(onAbrirFicha)
                            }),
                            colors = gestbovFieldColors()
                        )

                        // de luva no curral: teclado numérico grande só com os últimos dígitos
                        OutlinedButton(
                            onClick = {
                                focoGeral.clearFocus()
                                if (busca.any { !it.isDigit() }) busca = ""
                                tecladoAberto = true
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Dialpad, contentDescription = null, tint = AccentIcon, modifier = Modifier.size(24.dp))
                            Text(
                                "  Buscar pelo final do brinco",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                        }

                        val qtdFiltrosAtivos = listOf(
                            filtro != FiltroSexo.TODOS, filtroCategoria.isNotEmpty(),
                            filtroPasto.isNotEmpty(), loteSelecionado.isNotEmpty(),
                            soEmCarencia, soSemPesagem, soNaoEnviados
                        ).count { it }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { filtrosAbertos = !filtrosAbertos },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (qtdFiltrosAtivos > 0) "Filtros ($qtdFiltrosAtivos ativos)" else "Filtros",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (qtdFiltrosAtivos > 0) AccentText else TextPrimary
                            )
                            Icon(
                                imageVector = if (filtrosAbertos) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (filtrosAbertos) "Recolher filtros" else "Mostrar filtros",
                                tint = AccentIcon
                            )
                        }

                        AnimatedVisibility(visible = filtrosAbertos) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // letra grande: um filtro por linha
                        LinhaOuColuna(espaco = 8.dp) {
                            FiltroDropdown(
                                texto = when (filtro) {
                                    FiltroSexo.TODOS -> "Todos os sexos"
                                    FiltroSexo.MACHOS -> "Machos"
                                    FiltroSexo.FEMEAS -> "Fêmeas"
                                },
                                selecionado = when (filtro) {
                                    FiltroSexo.TODOS -> ""
                                    FiltroSexo.MACHOS -> Sexo.MACHO
                                    FiltroSexo.FEMEAS -> Sexo.FEMEA
                                },
                                opcoes = listOf(
                                    "" to "Todos os sexos",
                                    Sexo.MACHO to "Machos",
                                    Sexo.FEMEA to "Fêmeas"
                                ),
                                onSelecionar = {
                                    filtro = when (it) {
                                        Sexo.MACHO -> FiltroSexo.MACHOS
                                        Sexo.FEMEA -> FiltroSexo.FEMEAS
                                        else -> FiltroSexo.TODOS
                                    }
                                },
                                modifier = Modifier.parte()
                            )

                            FiltroDropdown(
                                texto = filtroCategoria.ifEmpty { "Todas as categorias" },
                                selecionado = filtroCategoria,
                                opcoes = (listOf("" to "Todas as categorias") +
                                        categoriasDisponiveis.map { it to it }),
                                onSelecionar = { filtroCategoria = it },
                                modifier = Modifier.parte()
                            )
                        }

                        if (pastosDisponiveis.isNotEmpty()) {
                            FiltroDropdown(
                                texto = filtroPasto.ifEmpty { "Todos os pastos" },
                                selecionado = filtroPasto,
                                opcoes = (listOf("" to "Todos os pastos") +
                                        pastosDisponiveis.map { it to it }),
                                onSelecionar = { filtroPasto = it }
                            )
                        }

                        // Atalhos de manejo: o que precisa de atenção hoje
                        // os chips descem para a linha de baixo quando não cabem (letra grande)
                        LinhaQuebravel(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChipLote(
                                nome = "Em carência",
                                contagem = qtdEmCarencia,
                                selecionado = soEmCarencia,
                                onClick = { soEmCarencia = !soEmCarencia }
                            )
                            ChipLote(
                                nome = "Sem pesagem há $DIAS_SEM_PESAGEM+ dias",
                                contagem = qtdSemPesagem,
                                selecionado = soSemPesagem,
                                onClick = { soSemPesagem = !soSemPesagem }
                            )
                        }

                        // os chips descem para a linha de baixo quando não cabem (letra grande)
                        LinhaQuebravel(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChipLote(
                                nome = "Agrupar por lote",
                                selecionado = agruparPorLote,
                                onClick = { agruparPorLote = !agruparPorLote }
                            )
                            // só aparece quando há animal preso no aparelho (ou o filtro está ligado)
                            if (qtdNaoEnviados > 0 || soNaoEnviados) {
                                ChipLote(
                                    nome = "Não enviados",
                                    contagem = qtdNaoEnviados,
                                    selecionado = soNaoEnviados,
                                    onClick = { soNaoEnviados = !soNaoEnviados }
                                )
                            }
                        }

                        val filtrando = busca.isNotEmpty() || filtro != FiltroSexo.TODOS ||
                                filtroCategoria.isNotEmpty() || filtroPasto.isNotEmpty() ||
                                loteSelecionado.isNotEmpty() || soEmCarencia || soSemPesagem || soNaoEnviados
                        if (filtrando) {
                            TextButton(
                                onClick = {
                                    busca = ""
                                    filtro = FiltroSexo.TODOS
                                    filtroCategoria = ""
                                    filtroPasto = ""
                                    loteSelecionado = ""
                                    soEmCarencia = false
                                    soSemPesagem = false
                                    soNaoEnviados = false
                                }
                            ) {
                                Text("Limpar filtros", color = AccentText)
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "__todos__") {
                                ChipLote(
                                    nome = "Todos",
                                    contagem = animais.size,
                                    selecionado = loteSelecionado.isEmpty(),
                                    onClick = { loteSelecionado = "" }
                                )
                            }
                            items(lotesComContagem, key = { it.first }) { (nome, contagem) ->
                                ChipLote(
                                    nome = nome.ifEmpty { "(sem lote)" },
                                    contagem = contagem,
                                    selecionado = if (nome.isEmpty()) {
                                        loteSelecionado == SEM_LOTE
                                    } else {
                                        loteSelecionado == nome
                                    },
                                    onClick = {
                                        loteSelecionado = if (nome.isEmpty()) SEM_LOTE else nome
                                    }
                                )
                            }
                        }
                        } // Column dos filtros
                        } // AnimatedVisibility
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxSize().wrapContentHeight(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    border = BorderStroke(1.dp, Border)
                ) {
                    // folga embaixo: o botão "Cadastrar animal" flutua e não pode cobrir a última linha
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        stickyHeader(key = "cabecalho") { CabecalhoTabela() }

                        if (filtrados.isEmpty()) {
                            item(key = "vazio") {
                                when {
                                    animais.isEmpty() && carregando -> EsqueletoLista()
                                    animais.isEmpty() -> EstadoVazio(onCadastrar)
                                    else -> NenhumEncontrado()
                                }
                            }
                        } else if (agruparPorLote) {
                            var contados = 0
                            gruposPorLote.forEach { (nomeLote, lista) ->
                                val recolhido = nomeLote in lotesRecolhidos
                                val primeiroNumero = contados
                                contados += lista.size
                                item(key = "lote-$nomeLote") {
                                    CabecalhoLote(
                                        nome = nomeLote.ifEmpty { "(sem lote)" },
                                        quantidade = lista.size,
                                        recolhido = recolhido,
                                        onClick = {
                                            lotesRecolhidos = if (recolhido) lotesRecolhidos - nomeLote
                                            else lotesRecolhidos + nomeLote
                                        }
                                    )
                                }
                                if (!recolhido) {
                                    itemsIndexed(lista, key = { _, a -> a.id }) { indice, animal ->
                                        if (indice > 0) {
                                            HorizontalDivider(color = Border, thickness = 1.dp)
                                        }
                                        val linha: @Composable () -> Unit = {
                                            LinhaTabela(
                                                animal = animal,
                                                numero = primeiroNumero + indice + 1,
                                                emCarencia = animal.remotoId?.let { it in carencias } == true,
                                                naoEnviado = animal.remotoId == null,
                                                erroEnvio = errosEnvio[animal.id],
                                                onClick = { onAbrirFicha(animal) }
                                            )
                                        }
                                        LinhaDeslizavel(
                                            onAbrir = { onAbrirFicha(animal) },
                                            onAplicar = onAplicar?.let { aplicar -> { aplicar(animal) } },
                                            conteudo = linha
                                        )
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(filtrados, key = { _, a -> a.id }) { indice, animal ->
                                if (indice > 0) {
                                    HorizontalDivider(color = Border, thickness = 1.dp)
                                }
                                val linha: @Composable () -> Unit = {
                                    LinhaTabela(
                                        animal = animal,
                                        numero = indice + 1,
                                        emCarencia = animal.remotoId?.let { it in carencias } == true,
                                        naoEnviado = animal.remotoId == null,
                                        erroEnvio = errosEnvio[animal.id],
                                        onClick = { onAbrirFicha(animal) }
                                    )
                                }
                                LinhaDeslizavel(
                                    onAbrir = { onAbrirFicha(animal) },
                                    onAplicar = onAplicar?.let { aplicar -> { aplicar(animal) } },
                                    conteudo = linha
                                )
                            }
                        }

                        item(key = "rodape") {
                            RodapeTabela(exibindo = filtrados.size, total = animais.size)
                        }
                    }
                }
            }
        }
    }

    if (tecladoAberto) {
        val digitosBusca = busca.trim().takeIf { t -> t.all { it.isDigit() } }.orEmpty()
        val resultadosTeclado = remember(filtrados, digitosBusca) {
            filtrados.filter { brincoTerminaCom(it.brinco, digitosBusca) }
        }
        TecladoFinalBrinco(
            digitos = digitosBusca,
            onDigitos = { busca = it },
            resultados = resultadosTeclado,
            onAbrirFicha = onAbrirFicha,
            onFechar = { tecladoAberto = false }
        )
    }

    rfidNaoEncontrado?.let { codigo ->
        AlertDialogPadrao(
            onDismissRequest = { rfidNaoEncontrado = null },
            title = { Text("Brinco não cadastrado") },
            text = { Text("Nenhum animal tem o RFID $codigo.") },
            confirmButton = {
                TextButton(onClick = {
                    rfidNaoEncontrado = null
                    onCadastrarComRfid(codigo)
                }) { Text("Cadastrar animal") }
            },
            dismissButton = {
                TextButton(onClick = { rfidNaoEncontrado = null }) { Text("Fechar") }
            }
        )
    }
}

/** RFID primeiro (é o que o bastão lê); depois brinco visual igual. */
fun List<Animal>.porCodigo(codigo: String): Animal? =
    firstOrNull { it.rfid?.trim() == codigo } ?: firstOrNull { it.brinco.trim() == codigo }

// ------------------------------------------------------------------ resumo

/** Card verde compacto com o resumo do rebanho (uma linha, estilo app). */
@Composable
private fun ResumoRebanho(animais: List<Animal>) {
    val total = animais.size
    val machos = animais.count { it.sexo == Sexo.MACHO }
    val femeas = animais.count { it.sexo == Sexo.FEMEA }
    val pesos = animais.mapNotNull { it.pesoAtual }
    val pesoMedio = if (pesos.isEmpty()) null else pesos.average()

    val forma = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            // altura mínima (não fixa): com letra grande o conteúdo cresce em vez de ser cortado
            .heightIn(min = 100.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .shadow(
                elevation = 10.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.26f),
                spotColor = PrimaryGreen.copy(alpha = 0.26f)
            )
            .background(PrimaryGreen, forma)
            // círculo decorativo desenhado (e não um Box de 150 dp): com altura mínima no lugar
            // da fixa, um filho de 150 dp esticaria o cartão
            .drawBehind {
                val raio = 75.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = raio,
                    center = Offset(size.width - raio + 56.dp.toPx(), raio - 56.dp.toPx())
                )
            }
    ) {

        val pesoTexto = pesoMedio?.let {
            String.format(Locale.forLanguageTag("pt-BR"), "%.0f kg", it)
        } ?: "—"
        val totalBloco: @Composable (Modifier) -> Unit = { mod ->
            Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Rebanho",
                    style = MaterialTheme.typography.labelSmall,
                    color = SageGreen,
                    maxLines = 1
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        lineHeight = 28.sp,
                        color = OnBrand
                    )
                    Text(
                        text = if (total == 1) "animal" else "animais",
                        style = MaterialTheme.typography.bodySmall,
                        color = SageGreen,
                        modifier = Modifier.padding(start = 5.dp, bottom = 3.dp),
                        maxLines = 1
                    )
                }
            }
        }
        if (letraGrande()) {
            // letra grande: total em cima, os três indicadores embaixo (lado a lado não cabia)
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                totalBloco(Modifier)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Indicador("Machos", machos.toString(), Modifier.weight(1f))
                    Indicador("Fêmeas", femeas.toString(), Modifier.weight(1f))
                    Indicador("Peso médio", pesoTexto, Modifier.weight(1.2f))
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                totalBloco(Modifier.weight(1f))
                Indicador("Machos", machos.toString(), Modifier.weight(1f))
                Indicador("Fêmeas", femeas.toString(), Modifier.weight(1f))
                Indicador("Peso médio", pesoTexto, Modifier.weight(1.2f))
            }
        }
    }
}

@Composable
private fun Indicador(titulo: String, valor: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = titulo,
            style = MaterialTheme.typography.labelSmall,
            color = SageGreen,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            style = MaterialTheme.typography.titleSmall,
            color = OnBrand,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ----------------------------------------------------------------- filtros

/** Dropdown compacto no estilo dos filtros do site ("Todos os sexos" etc.). */
@Composable
private fun FiltroDropdown(
    texto: String,
    selecionado: String,
    opcoes: List<Pair<String, String>>,
    onSelecionar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandido by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expandido = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Border),
            colors = ButtonDefaults.buttonColors(
                containerColor = Surface,
                contentColor = TextPrimary
            ),
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) {
            Text(
                text = texto,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start
            )
            Icon(
                imageVector = Icons.Outlined.ArrowDropDown,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        DropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false }
        ) {
            opcoes.forEach { (chave, rotulo) ->
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rotulo,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (chave == selecionado) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = AccentIcon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        onSelecionar(chave)
                        expandido = false
                    }
                )
            }
        }
    }
}

/** Chip de lote com contagem, no estilo das linhas da barra lateral do site. */
@Composable
private fun ChipLote(
    nome: String,
    selecionado: Boolean,
    onClick: () -> Unit,
    contagem: Int? = null
) {
    val forma = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .clip(forma)
            .background(if (selecionado) DarkGreen else Surface, forma)
            .border(1.dp, if (selecionado) DarkGreen else Border, forma)
            .clickable(onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = nome,
            style = MaterialTheme.typography.labelMedium,
            color = if (selecionado) OnBrand else TextPrimary,
            // letra grande: até 2 linhas e mais largo (antes "Sem pesagem há…" ficava cortado)
            maxLines = if (letraGrande()) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = if (letraGrande()) 220.dp else 150.dp)
        )
        if (contagem != null) {
            Text(
                text = contagem.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (selecionado) SageGreen else TextSecondary,
                maxLines = 1
            )
        }
    }
}

// ------------------------------------------------------------------ tabela

@Composable
private fun CabecalhoTabela() {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#",
                modifier = Modifier.width(24.dp),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 0.6.sp,
                color = TextSecondary
            )
            Text(
                text = "BRINCO",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 0.6.sp,
                color = TextSecondary
            )
            Box(
                modifier = Modifier.width(76.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SITUAÇÃO",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 0.6.sp,
                    color = TextSecondary,
                    maxLines = 1
                )
            }
            Text(
                text = "PESO",
                modifier = Modifier.width(64.dp),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 0.6.sp,
                color = TextSecondary,
                textAlign = TextAlign.End
            )
            Spacer(Modifier.width(44.dp))
        }
        HorizontalDivider(color = Border, thickness = 1.dp)
    }
}

@Composable
private fun LinhaTabela(
    animal: Animal,
    numero: Int,
    emCarencia: Boolean,
    naoEnviado: Boolean,
    erroEnvio: String?,
    onClick: () -> Unit
) {
    val sexo = if (animal.sexo == Sexo.MACHO) "M" else "F"
    val linhaInfo = listOf(
        animal.nome.trim(),
        animal.raca.trim(),
        animal.categoria.trim(),
        sexo
    ).filter { it.isNotEmpty() }.joinToString(" · ")

    val linhaGestao = listOf(
        animal.lote.trim(),
        animal.pasto.trim(),
        animal.origem.rotuloOrigem()
    ).filter { it.isNotEmpty() }.joinToString(" · ")

    val idadeTexto = formatarIdade(idadeEmMeses(animal.dataNascimento))
    // o que o campeiro procura de relance, colado no brinco: idade (ou, sem ela, a categoria)
    val destaque = idadeTexto ?: animal.categoria.trim().takeIf { it.isNotEmpty() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = numero.toString(),
            modifier = Modifier.width(24.dp),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = animal.brinco,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium,
                    color = AccentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (destaque != null) {
                    Text(
                        text = destaque,
                        modifier = Modifier
                            .background(SageSurface, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentText,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = linhaInfo.ifEmpty { "—" },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (linhaGestao.isNotEmpty()) {
                Text(
                    text = linhaGestao,
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (naoEnviado && erroEnvio != null) {
                Text(
                    text = "Não enviado: $erroEnvio Toque para corrigir.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier.width(76.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (naoEnviado) {
                    if (erroEnvio != null) {
                        Badge(
                            texto = "Recusado",
                            fundo = MaterialTheme.colorScheme.errorContainer,
                            cor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else {
                        Badge(texto = "Pendente", fundo = WarningBg, cor = WarningText)
                    }
                } else {
                    Badge(texto = "Ativo", fundo = SuccessBg, cor = SuccessText)
                }
                if (emCarencia) {
                    Badge(texto = "Carência", fundo = WarningBg, cor = WarningText)
                }
            }
        }

        Column(
            modifier = Modifier.width(64.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = formatarPeso(animal.pesoAtual),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = "Editar brinco ${animal.brinco}",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Idade em meses -> "8 meses", "1 ano", "2 anos 3m". Null continua null. */
private fun formatarIdade(meses: Int?): String? = when {
    meses == null -> null
    meses < 1 -> "< 1 mês"
    meses < 12 -> "$meses ${if (meses == 1) "mês" else "meses"}"
    else -> {
        val anos = meses / 12
        val resto = meses % 12
        val texto = "$anos ${if (anos == 1) "ano" else "anos"}"
        if (resto == 0) texto else "$texto ${resto}m"
    }
}

@Composable
private fun RodapeTabela(exibindo: Int, total: Int) {
    Column {
        HorizontalDivider(color = Border, thickness = 1.dp)
        Text(
            text = if (total == 0) {
                "Exibindo 0 de 0 registros"
            } else {
                "Exibindo 1 a $exibindo de $total ${if (total == 1) "registro" else "registros"}"
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

// ------------------------------------------------------------ agrupar e deslizar

/** Cabeçalho de um lote na lista agrupada; tocar recolhe ou abre os animais do lote. */
@Composable
private fun CabecalhoLote(
    nome: String,
    quantidade: Int,
    recolhido: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageSurface)
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (nome == "(sem lote)") nome else "Lote $nome",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = AccentText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$quantidade ${if (quantidade == 1) "animal" else "animais"}",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1
        )
        Icon(
            imageVector = if (recolhido) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
            contentDescription = if (recolhido) "Abrir lote" else "Recolher lote",
            tint = AccentText,
            modifier = Modifier.size(24.dp)
        )
    }
    HorizontalDivider(color = Border, thickness = 1.dp)
}

/**
 * Linha que dá para arrastar para o lado:
 *  - para a direita: abre a ficha;
 *  - para a esquerda: aplicar medicamento (só se [onAplicar] não for null).
 * Soltou depois de passar do limite, executa e a linha volta para o lugar.
 */
@Composable
private fun LinhaDeslizavel(
    onAbrir: () -> Unit,
    onAplicar: (() -> Unit)?,
    conteudo: @Composable () -> Unit
) {
    val escopo = rememberCoroutineScope()
    val haptico = LocalHapticFeedback.current
    val deslocamento = remember { Animatable(0f) }
    val limite = with(LocalDensity.current) { 88.dp.toPx() }
    val minimo = if (onAplicar != null) -limite * 1.4f else 0f

    Box {
        // fundo que aparece conforme a linha desliza
        val direita = deslocamento.value > 0f
        val esquerda = deslocamento.value < 0f
        if (direita || esquerda) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(if (direita) SuccessBg else InfoBg)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (direita) Arrangement.Start else Arrangement.End
            ) {
                Icon(
                    imageVector = if (direita) Icons.Outlined.Edit else Icons.Outlined.HealthAndSafety,
                    contentDescription = null,
                    tint = if (direita) SuccessText else InfoText,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (direita) "Abrir ficha" else "Aplicar",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (direita) SuccessText else InfoText
                )
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(deslocamento.value.roundToInt(), 0) }
                .background(Surface)
                .pointerInput(onAplicar != null) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val final = deslocamento.value
                            escopo.launch {
                                when {
                                    final >= limite -> {
                                        haptico.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onAbrir()
                                    }
                                    final <= -limite && onAplicar != null -> {
                                        haptico.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onAplicar()
                                    }
                                }
                                deslocamento.animateTo(0f, tween(180))
                            }
                        },
                        onDragCancel = { escopo.launch { deslocamento.animateTo(0f, tween(180)) } }
                    ) { change, quanto ->
                        change.consume()
                        escopo.launch {
                            deslocamento.snapTo(
                                (deslocamento.value + quanto).coerceIn(minimo, limite * 1.4f)
                            )
                        }
                    }
                }
        ) { conteudo() }
    }
}

// ----------------------------------------------------------------- esqueleto

/** Linhas cinzas pulsando enquanto o rebanho é baixado (no lugar da tela vazia). */
@Composable
private fun EsqueletoLista() {
    val transicao = rememberInfiniteTransition(label = "esqueleto")
    val brilho by transicao.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "brilho"
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        repeat(6) { i ->
            if (i > 0) HorizontalDivider(color = Border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .alpha(brilho),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.width(110.dp).height(16.dp).background(Border, RoundedCornerShape(6.dp)))
                    Box(Modifier.fillMaxWidth(0.7f).height(12.dp).background(Border, RoundedCornerShape(6.dp)))
                }
                Box(Modifier.width(60.dp).height(24.dp).background(Border, RoundedCornerShape(8.dp)))
            }
        }
        Text(
            text = "Carregando o rebanho…",
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

// ----------------------------------------------------------- estados vazios

@Composable
private fun IconeEmDestaque(tamanho: Dp = 64.dp, conteudo: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(tamanho)
            .background(SageSurface, RoundedCornerShape(22.dp)),
        contentAlignment = Alignment.Center
    ) { conteudo() }
}

@Composable
private fun EstadoVazio(onCadastrar: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconeEmDestaque {
            Icon(
                imageVector = Icons.Outlined.Sell,
                contentDescription = null,
                tint = AccentText,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Nenhum animal cadastrado",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Text(
            text = "Toque em Cadastrar animais para registrar o primeiro. Dá para cadastrar vários em sequência.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onCadastrar,
            modifier = Modifier.heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryGreen,
                contentColor = OnBrand
            )
        ) { Text("Cadastrar animais") }
    }
}

@Composable
private fun NenhumEncontrado() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconeEmDestaque(tamanho = 56.dp) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = AccentText,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Nenhum animal encontrado",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Text(
            text = "Tente outro termo ou mude o filtro.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}