package br.com.alura.gestbov.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.collectAsState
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
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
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

private val VIAS = listOf("Subcutânea", "Intramuscular", "Oral", "Tópica")

/** Um código lido (RFID do bastão ou brinco digitado). O animal é procurado na hora de exibir. */
private data class LeituraManejo(val codigo: String, val hora: String)

private data class AvisoManejo(val texto: String, val erro: Boolean)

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
    modifier: Modifier = Modifier
) {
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
    var itemId by rememberSaveable { mutableStateOf<String?>(null) }
    var filtro by rememberSaveable { mutableStateOf<String?>(null) } // categoria; null = todas
    var dose by rememberSaveable { mutableStateOf("") }
    var via by rememberSaveable { mutableStateOf(VIAS.first()) }
    var loteProduto by rememberSaveable { mutableStateOf("") }
    var configAberta by rememberSaveable { mutableStateOf(true) }

    val produto = itens?.firstOrNull { it.id == itemId }
    val unidade = produto?.unidadeAplicacao.orEmpty()
    val doseValor = dose.toPesoOrNull()
    val configCompleta = produto != null && doseValor != null

    // ---- leituras
    val leituras = rememberSaveable(saver = leiturasSaver) { mutableStateListOf<LeituraManejo>() }
    var brincoManual by rememberSaveable { mutableStateOf("") }
    var aviso by remember { mutableStateOf<AvisoManejo?>(null) }
    var confirmando by remember { mutableStateOf(false) }
    val focoManual = remember { FocusRequester() }

    // O bastão lê o RFID; digitando, vale o brinco. RFID primeiro, como nas outras telas.
    val porRfid = remember(animais) {
        animais.filter { !it.rfid.isNullOrBlank() }.associateBy { it.rfid!!.trim() }
    }
    val porBrinco = remember(animais) { animais.associateBy { it.brinco.trim().uppercase() } }
    fun acharAnimal(codigo: String): Animal? =
        porRfid[codigo.trim()] ?: porBrinco[codigo.trim().uppercase()]

    // durante o envio (e no resultado) a lista fica congelada
    val bloqueado = lote.aplicando || lote.concluido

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
            return
        }
        leituras.add(0, LeituraManejo(codigo, horaAgora()))
        aviso = if (animal != null) {
            AvisoManejo("Brinco ${animal.brinco} adicionado.", erro = false)
        } else {
            AvisoManejo("$codigo não está cadastrado.", erro = true)
        }
    }

    // Cada leitura do bastão entra na lista (enquanto esta tela está aberta)
    OuvirBastao(bastao) { registrarLeitura(it) }

    val lidos = leituras.map { it to acharAnimal(it.codigo) }
    val encontrados = lidos.mapNotNull { it.second }.distinctBy { it.id }
    val naoCadastrados = lidos.count { it.second == null }
    val naoSincronizados = encontrados.count { it.remotoId == null }

    // saldo: a dose vale para cada animal, então o total é dose × animais
    val saldo = produto?.saldoAplicacao
    val necessario = doseValor?.times(encontrados.size)
    val semSaldo = saldo != null && necessario != null && encontrados.isNotEmpty() &&
        necessario > saldo + 1e-9

    val podeFinalizar = configCompleta && encontrados.isNotEmpty() && !semSaldo && !bloqueado

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            CabecalhoManejo(
                titulo = "Manejo sanitário",
                subtitulo = "Aplicação no curral",
                aplicados = encontrados.size,
                onVoltar = { if (!lote.aplicando) onVoltar() }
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
                if (!configCompleta) {
                    Text(
                        text = "Escolha o produto e informe a dose para poder finalizar.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                } else if (semSaldo) {
                    Text(
                        text = "Saldo insuficiente: ${encontrados.size} animais × ${doseValor!!.fmtManejo()} " +
                            "= ${necessario!!.fmtManejo()} $unidade, e o estoque tem ${saldo!!.fmtManejo()} $unidade.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = { confirmando = true },
                    enabled = podeFinalizar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryGreen,
                        contentColor = Surface,
                        disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                        disabledContentColor = Surface
                    )
                ) {
                    Text(
                        text = when (encontrados.size) {
                            0 -> "Leia os animais para finalizar"
                            1 -> "Finalizar · 1 animal"
                            else -> "Finalizar · ${encontrados.size} animais"
                        },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ------------------------------------------------ 1. produto
            item {
                CartaoManejo(
                    numero = 1,
                    titulo = "Produto aplicado",
                    subtitulo = "Do estoque · vale para todos os animais desta aplicação",
                    acao = {
                        if (configCompleta && !configAberta) {
                            TextButton(onClick = { configAberta = true }) {
                                Text("Editar", color = DarkGreen, fontWeight = FontWeight.SemiBold)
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
                                    Text("Tipo", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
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

                            // Produto: vem do estoque cadastrado
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Produto", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                                val visiveis = itens.orEmpty().filter { filtro == null || it.categoria == filtro }
                                when {
                                    itens == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = PrimaryGreen)
                                        Text("  Carregando estoque…", fontSize = 13.sp, color = TextSecondary)
                                    }
                                    erroItens != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            erroItens!!,
                                            Modifier.weight(1f),
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        TextButton(onClick = { tentativa++ }) { Text("Tentar de novo") }
                                    }
                                    visiveis.isEmpty() -> Text(
                                        "Nenhum medicamento, vacina ou vermífugo no estoque.",
                                        fontSize = 13.sp, color = TextSecondary
                                    )
                                    else -> SeletorItem(visiveis, produto) { itemId = it.id }
                                }
                                produto?.let { i ->
                                    val partes = buildList {
                                        i.saldoAplicacao?.let { add("Saldo: ${it.fmtManejo()} ${i.unidadeAplicacao}") }
                                        val dias = i.carenciaDias ?: 0
                                        add(if (dias > 0) "Carência: $dias dias" else "Sem carência")
                                    }
                                    Text(partes.joinToString(" · "), fontSize = 12.5.sp, color = TextSecondary)
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CampoManejo(
                                    valor = dose,
                                    onChange = { dose = it },
                                    rotulo = if (unidade.isBlank()) "Dose por animal" else "Dose por animal ($unidade)",
                                    placeholder = "Ex.: 2",
                                    teclado = KeyboardType.Decimal,
                                    isError = dose.isNotBlank() && doseValor == null,
                                    modifier = Modifier.weight(1f)
                                )
                                CampoManejo(
                                    valor = loteProduto,
                                    onChange = { loteProduto = it },
                                    rotulo = "Lote do produto",
                                    placeholder = "Opcional",
                                    capitalizacao = KeyboardCapitalization.Characters,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Via de aplicação", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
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
                                    .height(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryGreen,
                                    contentColor = Surface,
                                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                                    disabledContentColor = Surface
                                )
                            ) { Text("Pronto, começar a ler", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }

            // ------------------------------------------------ 2. leitura
            item {
                CartaoManejo(
                    numero = 2,
                    titulo = "Leitura dos animais",
                    subtitulo = "Passe o bastão ou digite o brinco"
                ) {
                    StatusDoBastao(bastao)

                    UltimaLeitura(ultima = lidos.firstOrNull())

                    // Digitar o brinco (quando não der para usar o bastão)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = brincoManual,
                            onValueChange = { brincoManual = it.filterNot { c -> c.isWhitespace() } },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focoManual),
                            placeholder = { Text("Digitar brinco") },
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
                            modifier = Modifier.height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = Surface,
                                disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                                disabledContentColor = Surface
                            )
                        ) { Text("Adicionar") }
                    }

                    aviso?.let {
                        Text(
                            text = it.texto,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (it.erro) MaterialTheme.colorScheme.error else DarkGreen
                        )
                    }
                }
            }

            // ------------------------------------------------ lista
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Lidos (${leituras.size})",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        if (naoCadastrados > 0) {
                            Text(
                                text = "$naoCadastrados não cadastrado${if (naoCadastrados == 1) "" else "s"} — não ${if (naoCadastrados == 1) "será aplicado" else "serão aplicados"}",
                                fontSize = 12.sp,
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
                        fontSize = 14.sp,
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

    // ---------------------------------------------------- confirmação
    if (confirmando && produto != null && doseValor != null) {
        AlertDialog(
            onDismissRequest = { confirmando = false },
            title = { Text("Finalizar aplicação?") },
            text = {
                Text(
                    "${produto.nome} (${dose.trim()} $unidade, ${via.lowercase()}) em " +
                        "${encontrados.size} animal${if (encontrados.size == 1) "" else "is"}." +
                        (if (naoCadastrados > 0) {
                            "\n\n$naoCadastrados brinco${if (naoCadastrados == 1) "" else "s"} não cadastrado${if (naoCadastrados == 1) "" else "s"} será${if (naoCadastrados == 1) "" else "ão"} ignorado${if (naoCadastrados == 1) "" else "s"}."
                        } else "") +
                        (if (naoSincronizados > 0) {
                            "\n\n$naoSincronizados animal${if (naoSincronizados == 1) "" else "is"} ainda não sincronizado${if (naoSincronizados == 1) "" else "s"} com a base: ${if (naoSincronizados == 1) "não será aplicado" else "não serão aplicados"} até sincronizar."
                        } else "")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmando = false
                        onFinalizar(
                            DadosAplicacao(
                                item = produto,
                                dosePorAnimal = doseValor,
                                via = via,
                                loteProduto = loteProduto.trim().ifEmpty { null }
                            ),
                            encontrados.toList()
                        )
                    }
                ) { Text("Finalizar", color = DarkGreen, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmando = false }) { Text("Voltar") }
            }
        )
    }

    // ---------------------------------------------------- envio e resultado
    if (lote.aplicando) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Aplicando…") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = PrimaryGreen, strokeWidth = 3.dp)
                    Column {
                        Text(
                            "${lote.feitos + lote.falhas.size} de ${lote.total} animais",
                            fontWeight = FontWeight.Medium
                        )
                        Text("Não feche o app até terminar.", fontSize = 12.sp, color = TextSecondary)
                    }
                }
            },
            confirmButton = { }
        )
    } else if (lote.concluido && lote.falhas.isEmpty()) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Aplicação concluída") },
            text = {
                Text(
                    "${produto?.nome ?: "Produto"} aplicado em ${lote.feitos} animal${if (lote.feitos == 1) "" else "is"}. " +
                        "O estoque e a carência já foram atualizados."
                )
            },
            confirmButton = {
                TextButton(onClick = onConcluir) {
                    Text("Concluir", color = DarkGreen, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    } else if (lote.concluido) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Aplicado em ${lote.feitos} de ${lote.total}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Estes ${lote.falhas.size} não foram aplicados:")
                    lote.falhas.take(5).forEach {
                        Text(
                            "• Brinco ${it.brinco}: ${it.motivo}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (lote.falhas.size > 5) {
                        Text("…e mais ${lote.falhas.size - 5}.", fontSize = 13.sp, color = TextSecondary)
                    }
                    Text(
                        "Quem deu certo não será aplicado de novo.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onTentarNovamente) {
                    Text("Tentar de novo", color = DarkGreen, fontWeight = FontWeight.SemiBold)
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
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 70.dp, y = (-70).dp)
                .size(210.dp)
                .background(Color.White.copy(alpha = 0.07f), CircleShape)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 20.dp, y = (-20).dp)
                .size(110.dp)
                .background(Color.White.copy(alpha = 0.07f), CircleShape)
        )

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
                    .size(46.dp)
                    .background(Color.White.copy(alpha = 0.16f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Surface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = titulo,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Surface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(text = subtitulo, fontSize = 13.sp, color = SageGreen, maxLines = 1)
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
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Surface
                )
                Text(text = rotuloContador, fontSize = 11.sp, color = SageGreen)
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
    acao: @Composable (() -> Unit)? = null,
    conteudo: @Composable () -> Unit
) {
    val forma = RoundedCornerShape(28.dp)

    Column(
        modifier = Modifier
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
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Surface
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = titulo, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text(text = subtitulo, fontSize = 13.sp, color = TextSecondary)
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
            .background(SageGreen, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = DarkGreen,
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
            fontSize = 13.sp,
            color = TextSecondary
        )
        return
    }
    val estado by bastao.estado.collectAsState()
    val (texto, cor) = when (estado.status) {
        StatusBastao.CONECTADO -> "Conectado a ${estado.nome ?: "bastão"}. Pode ler." to PrimaryGreen
        StatusBastao.CONECTANDO -> "Conectando ao bastão…" to TextSecondary
        StatusBastao.RECONECTANDO -> "Reconectando ao bastão…" to TextSecondary
        StatusBastao.BLUETOOTH_DESLIGADO -> "Bluetooth desligado." to TextSecondary
        StatusBastao.SEM_PERMISSAO -> "Sem permissão de Bluetooth." to MaterialTheme.colorScheme.error
        StatusBastao.DESCONECTADO -> "Bastão desconectado." to TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageGreen, RoundedCornerShape(16.dp))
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
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
        BotaoBastao(bastao)
    }
}

/** Destaque grande do último brinco lido: fácil de conferir de longe, no curral. */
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
        Text(text = "Última leitura", fontSize = 12.sp, color = TextSecondary)
        if (ultima == null) {
            Text(
                text = "Aguardando o bastão…",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary
            )
        } else {
            val (leitura, animal) = ultima
            Text(
                text = animal?.brinco ?: leitura.codigo,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                color = if (animal == null) erro else DarkGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = animal?.let { "${it.raca} • ${it.categoria} • ${it.lote}" }
                    ?: "Não cadastrado — não será aplicado",
                fontSize = 14.sp,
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
                .background(if (achou) SageGreen else erro.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (achou) Icons.Outlined.Check else Icons.Outlined.Info,
                contentDescription = null,
                tint = if (achou) DarkGreen else erro,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = animal?.let { "Brinco ${it.brinco}" } ?: "Código ${leitura.codigo}",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (achou) TextPrimary else erro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = animal?.let { "${it.raca} • ${it.categoria} • ${it.lote}" } ?: "Não cadastrado",
                fontSize = 12.sp,
                color = if (achou) TextSecondary else erro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (leitura.hora.isNotEmpty()) {
            Text(text = leitura.hora, fontSize = 12.sp, color = TextSecondary)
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
            .border(1.dp, if (selecionado) PrimaryGreen else Border, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = if (selecionado) Surface else TextPrimary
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
        Text(rotulo, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
        OutlinedTextField(
            value = valor,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder) },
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
