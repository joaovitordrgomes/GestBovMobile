package br.com.alura.gestbov.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
    errosEnvio: Map<Long, String> = emptyMap()
) {
    var busca by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf(FiltroSexo.TODOS) }
    var filtroCategoria by rememberSaveable { mutableStateOf("") }
    var filtroPasto by rememberSaveable { mutableStateOf("") }
    var loteSelecionado by rememberSaveable { mutableStateOf("") }
    var soEmCarencia by rememberSaveable { mutableStateOf(false) }
    var soSemPesagem by rememberSaveable { mutableStateOf(false) }
    var soNaoEnviados by rememberSaveable { mutableStateOf(false) }
    var rfidNaoEncontrado by remember { mutableStateOf<String?>(null) }

    // Leu um brinco: abre a ficha. Se ninguém tem esse RFID, oferece cadastrar.
    // (Vincular RFID a um animal sem chip é feito na ficha dele.)
    OuvirBastao(bastao) { codigo ->
        val achado = animais.porCodigo(codigo)
        if (achado != null) onAbrirFicha(achado) else rfidNaoEncontrado = codigo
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
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCadastrar,
                containerColor = PrimaryGreen,
                contentColor = Surface,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Cadastrar animal",
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1
                )

                BotaoBastao(bastao)
            }

            Text(
                text = subtitulo,
                modifier = Modifier.padding(start = 70.dp, end = 16.dp, bottom = 6.dp),
                fontSize = 12.5.sp,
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
                        .padding(start = 16.dp, end = 16.dp, top = 5.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    border = BorderStroke(1.dp, Border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = busca,
                            onValueChange = { busca = it },
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                            placeholder = { Text("Brinco, nome, RFID, SISBOV ou lote", fontSize = 14.sp) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = PrimaryGreen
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
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            colors = gestbovFieldColors()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                modifier = Modifier.weight(1f)
                            )

                            FiltroDropdown(
                                texto = filtroCategoria.ifEmpty { "Todas as categorias" },
                                selecionado = filtroCategoria,
                                opcoes = (listOf("" to "Todas as categorias") +
                                        categoriasDisponiveis.map { it to it }),
                                onSelecionar = { filtroCategoria = it },
                                modifier = Modifier.weight(1f)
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                        // só aparece quando há animal preso no aparelho (ou o filtro está ligado)
                        if (qtdNaoEnviados > 0 || soNaoEnviados) {
                            ChipLote(
                                nome = "Não enviados",
                                contagem = qtdNaoEnviados,
                                selecionado = soNaoEnviados,
                                onClick = { soNaoEnviados = !soNaoEnviados }
                            )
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
                                Text("Limpar filtros", color = DarkGreen, fontWeight = FontWeight.SemiBold)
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
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxSize().wrapContentHeight(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    border = BorderStroke(1.dp, Border)
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        stickyHeader(key = "cabecalho") { CabecalhoTabela() }

                        if (filtrados.isEmpty()) {
                            item(key = "vazio") {
                                if (animais.isEmpty()) EstadoVazio(onCadastrar)
                                else NenhumEncontrado()
                            }
                        } else {
                            itemsIndexed(filtrados, key = { _, a -> a.id }) { indice, animal ->
                                if (indice > 0) {
                                    HorizontalDivider(color = Border, thickness = 1.dp)
                                }
                                LinhaTabela(
                                    animal = animal,
                                    numero = indice + 1,
                                    emCarencia = animal.remotoId?.let { it in carencias } == true,
                                    naoEnviado = animal.remotoId == null,
                                    erroEnvio = errosEnvio[animal.id],
                                    onClick = { onAbrirFicha(animal) }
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
            .height(100.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .shadow(
                elevation = 10.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.26f),
                spotColor = PrimaryGreen.copy(alpha = 0.26f)
            )
            .background(PrimaryGreen, forma)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 56.dp, y = (-56).dp)
                .size(150.dp)
                .background(Color.White.copy(alpha = 0.07f), CircleShape)
        )

        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Rebanho",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = SageGreen,
                    maxLines = 1
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = total.toString(),
                        fontSize = 26.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Surface
                    )
                    Text(
                        text = if (total == 1) "animal" else "animais",
                        fontSize = 12.5.sp,
                        color = SageGreen,
                        modifier = Modifier.padding(start = 5.dp, bottom = 3.dp),
                        maxLines = 1
                    )
                }
            }

            Indicador("Machos", machos.toString(), Modifier.weight(1f))
            Indicador("Fêmeas", femeas.toString(), Modifier.weight(1f))
            Indicador(
                "Peso médio",
                pesoMedio?.let {
                    String.format(Locale.forLanguageTag("pt-BR"), "%.0f kg", it)
                } ?: "—",
                Modifier.weight(1.2f)
            )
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
            fontSize = 10.sp,
            color = SageGreen,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = Surface,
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
                .height(52.dp),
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
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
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
                                    tint = PrimaryGreen,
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
    contagem: Int,
    selecionado: Boolean,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .clip(forma)
            .background(if (selecionado) DarkGreen else Surface, forma)
            .border(1.dp, if (selecionado) DarkGreen else Border, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = nome,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (selecionado) Surface else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp)
        )
        Text(
            text = contagem.toString(),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selecionado) SageGreen else TextSecondary,
            maxLines = 1
        )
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
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = TextSecondary
            )
            Text(
                text = "BRINCO",
                modifier = Modifier.weight(1f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = TextSecondary
            )
            Box(
                modifier = Modifier.width(76.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SITUAÇÃO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    color = TextSecondary,
                    maxLines = 1
                )
            }
            Text(
                text = "PESO",
                modifier = Modifier.width(64.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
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
            fontSize = 13.sp,
            color = TextSecondary
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = animal.brinco,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = linhaInfo.ifEmpty { "—" },
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (linhaGestao.isNotEmpty()) {
                Text(
                    text = linhaGestao,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (naoEnviado && erroEnvio != null) {
                Text(
                    text = "Não enviado: $erroEnvio",
                    fontSize = 11.5.sp,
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
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (idadeTexto != null) {
                Text(
                    text = idadeTexto,
                    fontSize = 10.5.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onClick,
            modifier = Modifier.size(44.dp)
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
            fontSize = 12.5.sp,
            color = TextSecondary
        )
    }
}

// ----------------------------------------------------------- estados vazios

@Composable
private fun IconeEmDestaque(tamanho: Dp = 64.dp, conteudo: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(tamanho)
            .background(SageGreen, RoundedCornerShape(22.dp)),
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
                tint = DarkGreen,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Nenhum animal cadastrado",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
        Text(
            text = "Cadastre um ou vários animais de uma só vez.",
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onCadastrar,
            modifier = Modifier.height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryGreen,
                contentColor = Surface
            )
        ) { Text("Cadastrar animais", fontWeight = FontWeight.SemiBold) }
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
                tint = DarkGreen,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Nenhum animal encontrado",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
        Text(
            text = "Tente outro termo ou mude o filtro.",
            fontSize = 14.sp,
            color = TextSecondary
        )
    }
}