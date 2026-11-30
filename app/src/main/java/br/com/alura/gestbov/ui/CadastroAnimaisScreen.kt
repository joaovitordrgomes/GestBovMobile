package br.com.alura.gestbov.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Fornecedor
import br.com.alura.gestbov.data.Sexo
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextDecoration
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Aviso transitório no topo do formulário (sucesso ou erro). */
private data class Aviso(val texto: String, val erro: Boolean)

/**
 * Cadastro de animal no estilo do modal do site: fundo branco, seções com
 * rótulo verde, e a barra de ações com "Salvar e cadastrar outro" em destaque
 * para o cadastro em sequência (os dados em comum são mantidos).
 */
@Composable
fun CadastroAnimaisScreen(
    brincosExistentes: Set<String>,
    lotesExistentes: List<String>,
    onVoltar: () -> Unit,
    onSalvar: (DadosComuns, List<ItemBrinco>, (ResultadoCadastro) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    pastosExistentes: List<String> = emptyList(),
    // Opcionais: se vierem null, a genealogia não é validada contra o rebanho.
    femeasExistentes: Set<String>? = null,
    machosExistentes: Set<String>? = null,
    // RFID (15 dígitos) -> brinco do animal que já o usa
    rfidsExistentes: Map<String, String> = emptyMap(),
    bastao: BastaoBluetooth? = null,
    // vindo da lista: o brinco lido não existia, então o cadastro já abre com ele
    rfidInicial: String? = null,
    // Fornecedores da fazenda (origem = compra) e o cadastro de um novo, só com o nome
    fornecedores: List<Fornecedor> = emptyList(),
    onCadastrarFornecedor: (String, (Fornecedor?, String?) -> Unit) -> Unit = { _, r ->
        r(null, "Cadastro de fornecedor indisponível.")
    }
) {
    val escopo = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focoBrinco = remember { FocusRequester() }

    // Identificação (muda a cada animal)
    var brinco by rememberSaveable { mutableStateOf("") }
    // data de entrada: começa em hoje e o usuário pode trocar (ex.: animal comprado há dias)
    val hojeTexto = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).format(Date())
    }
    var dataEntradaTexto by rememberSaveable { mutableStateOf(hojeTexto) }
    val dataEntradaMillis = dataEntradaTexto.toDataOrNull()
    val dataEntradaInvalida = dataEntradaMillis == null ||
            dataEntradaMillis > System.currentTimeMillis()
    var rfid by rememberSaveable { mutableStateOf(rfidInicial.orEmpty()) }
    var sisbov by rememberSaveable { mutableStateOf("") }
    var nome by rememberSaveable { mutableStateOf("") }

    // Características e manejo (costumam se repetir entre animais seguidos)
    var raca by rememberSaveable { mutableStateOf("") }
    var sexo by rememberSaveable { mutableStateOf(Sexo.MACHO) }
    var categoria by rememberSaveable { mutableStateOf("") }
    var lote by rememberSaveable { mutableStateOf("") }
    var pasto by rememberSaveable { mutableStateOf("") }
    // "nascimento" | "compra" | "transferencia" (os valores que a base aceita) ou vazio
    var origem by rememberSaveable { mutableStateOf("") }
    var fornecedorNome by rememberSaveable { mutableStateOf("") }
    var dialogoFornecedor by rememberSaveable { mutableStateOf(false) }
    var novoFornecedor by rememberSaveable { mutableStateOf("") }
    var erroNovoFornecedor by remember { mutableStateOf<String?>(null) }
    var salvandoFornecedor by remember { mutableStateOf(false) }
    var protocolo by rememberSaveable { mutableStateOf("") }

    // Individuais (limpam a cada animal)
    var peso by rememberSaveable { mutableStateOf("") }
    var matriz by rememberSaveable { mutableStateOf("") }
    var pai by rememberSaveable { mutableStateOf("") }
    var observacoes by rememberSaveable { mutableStateOf("") }

    // Data de nascimento: entra como data ou como idade (meses), como no site
    var dataNascimentoTexto by rememberSaveable { mutableStateOf("") }
    var idadeMesesTexto by rememberSaveable { mutableStateOf("") }
    var modoIdade by rememberSaveable { mutableStateOf(false) }

    var salvando by remember { mutableStateOf(false) }
    var cadastradosNaSessao by rememberSaveable { mutableStateOf(0) }
    /** Brincos cadastrados nesta sessão para evitar duplicados locais imediatos. */
    var brincosCadastradosSessao by remember { mutableStateOf(emptySet<String>()) }
    var aviso by remember { mutableStateOf<Aviso?>(null) }

    // Abre já com o foco no brinco: digita, salva e repete.
    LaunchedEffect(Unit) {
        delay(300) // espera a primeira medição do LazyColumn
        runCatching { focoBrinco.requestFocus() }
    }

    // Some sozinho depois de alguns segundos.
    val avisoAtual = aviso
    LaunchedEffect(avisoAtual) {
        if (avisoAtual != null) {
            delay(if (avisoAtual.erro) 6_000 else 4_000)
            aviso = null
        }
    }

    val brincoDuplicado = brincosExistentes.contemBrinco(brinco) ||
            brincosCadastradosSessao.any { it.equals(brinco.trim(), ignoreCase = true) }
    val rfidDonoExistente = rfidsExistentes[rfid.trim()]
    val bastaoConectado = bastao?.estado?.collectAsState()?.value?.status == StatusBastao.CONECTADO

    // Cada leitura do bastão preenche o RFID. O brinco visual continua manual:
    // são números diferentes (o RFID é o chip, o brinco é o que está escrito).
    OuvirBastao(bastao) { codigo ->
        val dono = rfidsExistentes[codigo]
        if (dono != null) {
            aviso = Aviso("O RFID $codigo já é do brinco $dono.", erro = true)
        } else {
            rfid = codigo
            aviso = Aviso("RFID lido: $codigo", erro = false)
            if (brinco.isBlank()) {
                escopo.launch {
                    listState.scrollToItem(0)
                    runCatching { focoBrinco.requestFocus() }
                }
            }
        }
    }
    val fornecedorSelecionado = fornecedores.firstOrNull {
        it.nome.equals(fornecedorNome.trim(), ignoreCase = true)
    }
    val fornecedorInvalido = origem == "compra" &&
            fornecedorNome.isNotBlank() && fornecedorSelecionado == null
    val pesoInvalido = peso.isNotBlank() && peso.toPesoOrNull() == null
    val matrizInvalida = matriz.isNotBlank() &&
            femeasExistentes != null && !femeasExistentes.contemBrinco(matriz)
    val paiInvalido = pai.isNotBlank() &&
            machosExistentes != null && !machosExistentes.contemBrinco(pai)

    // Data de nascimento: no modo data valida o formato; no modo idade valida os meses
    val dataNascFutura = !modoIdade &&
            (dataNascimentoTexto.toDataOrNull()?.let { it > System.currentTimeMillis() } == true)
    val dataNascInvalida = !modoIdade && dataNascimentoTexto.isNotBlank() &&
            (dataNascimentoTexto.toDataOrNull() == null || dataNascFutura)
    val idadeInvalida = modoIdade &&
            idadeMesesTexto.isNotBlank() &&
            (idadeMesesTexto.toIntOrNull() == null || idadeMesesTexto.toInt() !in 0..999)

    val podeSalvar = brinco.isNotBlank() &&
            rfid.isNotBlank() &&
            !brincoDuplicado &&
            !dataEntradaInvalida &&
            rfidDonoExistente == null &&
            !pesoInvalido &&
            !matrizInvalida &&
            !paiInvalido &&
            !dataNascInvalida &&
            !idadeInvalida &&
            !fornecedorInvalido &&
            !salvando

    val lotes = lotesExistentes.limparLotes()
    val pastos = pastosExistentes.limparLotes()


    fun salvar(cadastrarOutro: Boolean) {
        if (!podeSalvar) return

        salvando = true

        val dados = DadosComuns(
            raca = raca.trim(),
            sexo = sexo,
            categoria = categoria.trim(),
            lote = lote.trim(),
            origem = origem.trim().ifEmpty { null },
            pasto = pasto.trim(),
            protocoloEntrada = protocolo.trim(),
            fornecedorId = if (origem == "compra") fornecedorSelecionado?.id else null,
            // hoje = deixa a hora real; outra data = meia-noite daquele dia
            dataEntrada = if (dataEntradaTexto == hojeTexto) null else dataEntradaMillis
        )

        val dataNascimento = when {
            modoIdade -> idadeMesesTexto.trim().toIntOrNull()?.let { mesesParaData(it) }
            else -> dataNascimentoTexto.toDataOrNull()
        }

        val item = ItemBrinco(
            brinco = brinco.trim(),
            peso = peso.toPesoOrNull(),
            rfid = rfid.trim().ifEmpty { null },
            sisbov = sisbov.trim().ifEmpty { null },
            pai = pai.trim().ifEmpty { null },
            matriz = matriz.trim().ifEmpty { null },
            nome = nome.trim().ifEmpty { null },
            dataNascimento = dataNascimento,
            observacoes = observacoes.trim().ifEmpty { null }
        )

        onSalvar(dados, listOf(item)) { resultado ->
            salvando = false

            if (resultado.duplicados.isNotEmpty()) {
                aviso = Aviso(
                    "O brinco ${resultado.duplicados.first()} já está cadastrado.",
                    erro = true
                )
                escopo.launch {
                    listState.scrollToItem(0)
                    runCatching { focoBrinco.requestFocus() }
                }
                return@onSalvar
            }

            // A base recusou o dado (validação): o animal ficou só no celular.
            // O usuário precisa saber; por isso não sai da tela nem mostra "cadastrado!".
            val erroBase = resultado.erro

            if (resultado.cadastrados == 0) {
                aviso = Aviso(erroBase ?: "Não foi possível cadastrar o animal.", erro = true)
                return@onSalvar
            }

            if (resultado.cadastrados > 0) {
                if (cadastrarOutro || erroBase != null) {
                    val brincoSalvo = brinco.trim()
                    cadastradosNaSessao += resultado.cadastrados
                    brincosCadastradosSessao = brincosCadastradosSessao + brincoSalvo
                    aviso = if (erroBase != null) {
                        Aviso(
                            "Brinco $brincoSalvo ficou salvo só no celular: a base recusou " +
                                    "($erroBase). Corrija os dados na ficha do animal.",
                            erro = true
                        )
                    } else {
                        Aviso(
                            "Brinco $brincoSalvo cadastrado! Preencha o próximo animal.",
                            erro = false
                        )
                    }
                    // Limpa o que é individual; o que é comum entre animais fica mantido
                    brinco = ""
                    rfid = ""
                    sisbov = ""
                    nome = ""
                    peso = ""
                    matriz = ""
                    pai = ""
                    observacoes = ""
                    dataNascimentoTexto = ""
                    idadeMesesTexto = ""
                    modoIdade = false
                    escopo.launch {
                        listState.scrollToItem(0)
                        runCatching { focoBrinco.requestFocus() }
                    }
                } else {
                    onVoltar()
                }
            }
        }
    }

    // Sair com dados digitados e ainda não salvos pede confirmação.
    // Só conta o que é individual de cada animal: raça, lote etc. se repetem e não pesam.
    var confirmarSaida by rememberSaveable { mutableStateOf(false) }
    val temDadosNaoSalvos = brinco.isNotBlank() || sisbov.isNotBlank() || nome.isNotBlank() ||
            peso.isNotBlank() || matriz.isNotBlank() || pai.isNotBlank() ||
            observacoes.isNotBlank() || dataNascimentoTexto.isNotBlank() ||
            idadeMesesTexto.isNotBlank() || rfid != rfidInicial.orEmpty()
    fun pedirSaida() {
        if (temDadosNaoSalvos && !salvando) confirmarSaida = true else onVoltar()
    }
    BackHandler(enabled = !dialogoFornecedor) { pedirSaida() }

    if (confirmarSaida) {
        AlertDialogPadrao(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair sem salvar?") },
            text = { Text("Os dados deste animal ainda não foram salvos e serão perdidos.") },
            confirmButton = {
                TextButton(onClick = { confirmarSaida = false; onVoltar() }) {
                    Text("Sair sem salvar", color = TextSecondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSaida = false }) {
                    Text("Continuar editando", color = DarkGreen, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (dialogoFornecedor) {
        AlertDialogPadrao(
            onDismissRequest = { if (!salvandoFornecedor) dialogoFornecedor = false },
            title = { Text("Novo fornecedor") },
            text = {
                CampoRotulado(
                    valor = novoFornecedor,
                    onChange = { novoFornecedor = it; erroNovoFornecedor = null },
                    rotulo = "Nome do fornecedor",
                    placeholder = "Ex.: Fazenda Boa Vista",
                    capitalizacao = KeyboardCapitalization.Words,
                    isError = erroNovoFornecedor != null,
                    ajuda = erroNovoFornecedor ?: "Só o nome por enquanto; o resto você completa no site.",
                    imeAction = ImeAction.Done
                )
            },
            confirmButton = {
                TextButton(
                    enabled = novoFornecedor.isNotBlank() && !salvandoFornecedor,
                    onClick = {
                        salvandoFornecedor = true
                        onCadastrarFornecedor(novoFornecedor) { fornecedor, mensagem ->
                            salvandoFornecedor = false
                            if (fornecedor == null) {
                                erroNovoFornecedor = mensagem
                            } else {
                                fornecedorNome = fornecedor.nome
                                novoFornecedor = ""
                                dialogoFornecedor = false
                                if (mensagem != null) aviso = Aviso(mensagem, erro = false)
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (salvandoFornecedor) "Salvando…" else "Salvar",
                        color = DarkGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dialogoFornecedor = false },
                    enabled = !salvandoFornecedor
                ) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = Surface,
        topBar = {
            CabecalhoTela(
                titulo = "Cadastrar animal",
                subtitulo = if (cadastradosNaSessao == 0) {
                    "Preencha os dados para adicionar ao rebanho"
                } else {
                    val n = cadastradosNaSessao
                    "$n ${if (n == 1) "animal" else "animais"} " +
                            "cadastrado${if (n == 1) "" else "s"} nesta sessão"
                },
                onFechar = { pedirSaida() },
                acao = { BotaoBastao(bastao) }
            )
        },
        bottomBar = {
            BarraAcoesCadastro(
                podeSalvar = podeSalvar,
                salvando = salvando,
                onSalvarEContinuar = { salvar(cadastrarOutro = true) },
                onCadastrar = { salvar(cadastrarOutro = false) },
                onCancelar = { pedirSaida() }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedVisibility(visible = aviso != null) {
                aviso?.let {
                    BannerAviso(
                        aviso = it,
                        onFechar = { aviso = null }
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(30.dp)
            ) {
                if (cadastradosNaSessao > 0) {
                    item(key = "dica") { DicaCamposMantidos() }
                }

                // IDENTIFICAÇÃO
                item(key = "identificacao") {
                    SecaoFormulario("Identificação", comDivisor = false) {
                        Box(modifier = Modifier.focusRequester(focoBrinco)) {
                            CampoRotulado(
                                valor = brinco,
                                onChange = { brinco = it.filter { c -> c.isDigit() }.take(BRINCO_MAX_DIGITOS) },
                                rotulo = "Brinco *",
                                placeholder = "Número de identificação",
                                teclado = KeyboardType.Number,
                                isError = brincoDuplicado,
                                ajuda = if (brincoDuplicado) "Este brinco já está cadastrado." else null,
                                imeAction = ImeAction.Next
                            )
                        }

                        CampoRotulado(
                            valor = nome,
                            onChange = { nome = it },
                            rotulo = "Nome",
                            placeholder = "Apelido do animal (opcional)",
                            imeAction = ImeAction.Next
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CampoRotulado(
                                valor = rfid,
                                onChange = { rfid = it },
                                rotulo = "RFID (obrigatório)",
                                placeholder = if (bastaoConectado) "Leia com o bastão" else "Digite o RFID",
                                teclado = KeyboardType.Number,
                                capitalizacao = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Next,
                                isError = rfidDonoExistente != null,
                                ajuda = when {
                                    rfidDonoExistente != null -> "Já é do brinco $rfidDonoExistente."
                                    rfid.isBlank() -> "Obrigatório."
                                    bastaoConectado -> "Bastão pronto."
                                    else -> null
                                },
                            )
                            CampoRotulado(
                                valor = sisbov,
                                onChange = { sisbov = it },
                                rotulo = "SISBOV",
                                placeholder = "Opcional",
                                teclado = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            )
                        }
                    }
                }

                // CARACTERÍSTICAS
                item(key = "caracteristicas") {
                    SecaoFormulario("Características") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Sexo *",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChipOpcao(
                                    "Macho",
                                    sexo == Sexo.MACHO,
                                    {
                                        if (sexo != Sexo.MACHO) {
                                            sexo = Sexo.MACHO
                                            if (categoria in categoriasPara(Sexo.FEMEA)) {
                                                categoria = ""
                                            }
                                        }
                                    }
                                )
                                ChipOpcao(
                                    "Fêmea",
                                    sexo == Sexo.FEMEA,
                                    {
                                        if (sexo != Sexo.FEMEA) {
                                            sexo = Sexo.FEMEA
                                            if (categoria in categoriasPara(Sexo.MACHO)) {
                                                categoria = ""
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SelecaoDropdown(
                                valor = categoria,
                                onChange = { categoria = it },
                                rotulo = "Categoria",
                                opcoes = categoriasPara(sexo),
                                placeholder = "Selecione",
                                limparLabel = "—",
                                imeAction = ImeAction.Next,
                            )

                            SelecaoDropdown(
                                valor = raca,
                                onChange = { raca = it },
                                rotulo = "Raça",
                                opcoes = RACAS,
                                placeholder = "Selecione",
                                limparLabel = "—",
                                imeAction = ImeAction.Next,
                            )
                        }

                        // Data de nascimento: entra como data ou como idade, como no site
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Data de nascimento",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChipOpcao(
                                    "Data",
                                    !modoIdade,
                                    { modoIdade = false }
                                )
                                ChipOpcao(
                                    "Idade (meses)",
                                    modoIdade,
                                    { modoIdade = true }
                                )
                            }

                            if (modoIdade) {
                                CampoRotulado(
                                    valor = idadeMesesTexto,
                                    onChange = { idadeMesesTexto = it },
                                    rotulo = "Idade na entrada (meses)",
                                    placeholder = "Ex.: 24",
                                    teclado = KeyboardType.Number,
                                    isError = idadeInvalida,
                                    ajuda = if (idadeInvalida) {
                                        "Informe um número de 0 a 999."
                                    } else {
                                        "A data de nascimento é calculada a partir da idade."
                                    },
                                    imeAction = ImeAction.Next
                                )
                            } else {
                                CampoData(
                                    valor = dataNascimentoTexto,
                                    onChange = { dataNascimentoTexto = it },
                                    rotulo = "Data de nascimento",
                                    mostrarRotulo = false,
                                    isError = dataNascInvalida,
                                    ajuda = if (dataNascInvalida) {
                                        if (dataNascFutura) "A data de nascimento não pode ser futura."
                                        else "Use o formato dd/mm/aaaa."
                                    } else {
                                        "Opcional."
                                    },
                                    imeAction = ImeAction.Next
                                )
                            }
                        }
                    }
                }

                // MANEJO
                item(key = "manejo") {
                    SecaoFormulario("Manejo") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SelecaoDropdown(
                                valor = lote,
                                onChange = { lote = it },
                                rotulo = "Lote",
                                opcoes = lotes,
                                placeholder = "Selecione ou digite",
                                limparLabel = "—",
                                imeAction = ImeAction.Next,
                            )

                            SelecaoDropdown(
                                valor = pasto,
                                onChange = { pasto = it },
                                rotulo = "Pasto",
                                opcoes = pastos,
                                placeholder = "Selecione ou digite",
                                limparLabel = "—",
                                imeAction = ImeAction.Next,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Origem",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ORIGENS.forEach { (valor, rotuloOrigem) ->
                                    ChipOpcao(
                                        texto = rotuloOrigem,
                                        selecionado = origem == valor,
                                        onClick = { origem = if (origem == valor) "" else valor },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Compra: de quem veio o animal
                        AnimatedVisibility(visible = origem == "compra") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SelecaoDropdown(
                                    valor = fornecedorNome,
                                    onChange = { fornecedorNome = it },
                                    rotulo = "Fornecedor",
                                    opcoes = fornecedores.map { it.nome },
                                    placeholder = "Digite o nome do fornecedor",
                                    limparLabel = "—",
                                    imeAction = ImeAction.Next
                                )
                                if (fornecedorInvalido) {
                                    Text(
                                        text = "Fornecedor não encontrado. Escolha um da lista ou cadastre abaixo.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    text = "Fornecedor novo? Cadastrar",
                                    modifier = Modifier
                                        .clickable {
                                            novoFornecedor = fornecedorNome.trim()
                                            erroNovoFornecedor = null
                                            dialogoFornecedor = true
                                        }
                                        .padding(vertical = 6.dp),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DarkGreen,
                                    textDecoration = TextDecoration.Underline
                                )
                            }
                        }

                        CampoData(
                            valor = dataEntradaTexto,
                            onChange = { dataEntradaTexto = it },
                            rotulo = "Data de entrada",
                            isError = dataEntradaInvalida,
                            ajuda = if (dataEntradaInvalida) {
                                "Use o formato dd/mm/aaaa, sem data futura."
                            } else {
                                "Por padrão é hoje. Toque no calendário para mudar."
                            },
                            imeAction = ImeAction.Next
                        )

                        CampoRotulado(
                            valor = peso,
                            onChange = { peso = it },
                            rotulo = "Peso de entrada (kg)",
                            placeholder = "Ex.: 250",
                            teclado = KeyboardType.Decimal,
                            isError = pesoInvalido,
                            ajuda = if (pesoInvalido) "Peso inválido: use só números (ex.: 250 ou 250,5), até 2.000 kg." else "Vira o peso atual até a 1ª pesagem.",
                            imeAction = ImeAction.Next
                        )
                    }
                }

                // SANIDADE
                item(key = "sanidade") {
                    SecaoFormulario("Sanidade") {
                        CampoRotulado(
                            valor = protocolo,
                            onChange = { protocolo = it },
                            rotulo = "Protocolo de entrada",
                            placeholder = "Ex.: vermifugação, vacina, quarentena",
                            capitalizacao = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        )
                    }
                }

                // GENEALOGIA
                item(key = "genealogia") {
                    SecaoFormulario("Genealogia") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CampoRotulado(
                                valor = matriz,
                                onChange = { matriz = it },
                                rotulo = "Brinco da mãe",
                                placeholder = "Opcional",
                                capitalizacao = KeyboardCapitalization.Characters,
                                isError = matrizInvalida,
                                ajuda = "Precisa ser uma fêmea cadastrada.",
                                imeAction = ImeAction.Next,
                            )

                            CampoRotulado(
                                valor = pai,
                                onChange = { pai = it },
                                rotulo = "Brinco do pai",
                                placeholder = "Opcional",
                                capitalizacao = KeyboardCapitalization.Characters,
                                isError = paiInvalido,
                                ajuda = "Precisa ser um macho cadastrado.",
                                imeAction = ImeAction.Done,
                            )
                        }
                    }
                }

                // OBSERVAÇÕES
                item(key = "observacoes") {
                    SecaoFormulario("Observações") {
                        CampoRotulado(
                            valor = observacoes,
                            onChange = { observacoes = it },
                            rotulo = "Observações",
                            placeholder = "Opcional (saúde, comportamento, tratos...)",
                            singleLine = false,
                            minLines = 3,
                            imeAction = ImeAction.Done
                        )
                    }
                }
            }
        }
    }
}

private fun Set<String>.contemBrinco(valor: String): Boolean =
    any { it.equals(valor.trim(), ignoreCase = true) }


// ============================================================== componentes


@Composable
private fun SecaoFormulario(
    titulo: String,
    comDivisor: Boolean = true,
    conteudo: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (comDivisor) {
            HorizontalDivider(color = Border, thickness = 1.dp)
        }

        Text(
            text = titulo.uppercase(),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            color = DarkGreen
        )

        conteudo()
    }
}

/** Cabeçalho no estilo do modal do site: título verde + botão de fechar (X). */
@Composable
private fun CabecalhoTela(
    titulo: String,
    subtitulo: String,
    onFechar: () -> Unit,
    acao: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = titulo,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = DarkGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = subtitulo,
                fontSize = 12.5.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        acao()

        IconButton(onClick = onFechar) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Fechar",
                tint = TextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Barra de ações no estilo da do site:
 * "Salvar e cadastrar outro" em destaque (cadastro em sequência),
 * e a linha "Cancelar | Cadastrar" embaixo.
 */
@Composable
private fun BarraAcoesCadastro(
    podeSalvar: Boolean,
    salvando: Boolean,
    onSalvarEContinuar: () -> Unit,
    onCadastrar: () -> Unit,
    onCancelar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = Border, thickness = 1.dp)

        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onSalvarEContinuar,
                enabled = podeSalvar,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (podeSalvar) DarkGreen else Border)
            ) {
                if (salvando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = DarkGreen
                    )
                } else {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = null,
                        tint = if (podeSalvar) DarkGreen else TextSecondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Salvar e cadastrar outro",
                        color = if (podeSalvar) DarkGreen else TextSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancelar,
                    enabled = !salvando,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Border)
                ) {
                    Text("Cancelar", color = TextSecondary, fontSize = 16.sp)
                }

                Button(
                    onClick = onCadastrar,
                    enabled = podeSalvar,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkGreen)
                ) {
                    Text("Cadastrar", fontWeight = FontWeight.SemiBold, color = Surface, fontSize = 16.sp)
                }
            }
        }
    }
}

/** Aviso de sucesso/erro logo abaixo do cabeçalho (substitui o toast). */
@Composable
private fun BannerAviso(aviso: Aviso, onFechar: () -> Unit) {
    val cor = if (aviso.erro) MaterialTheme.colorScheme.error else SuccessText
    val fundo = if (aviso.erro) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
    } else {
        SuccessBg
    }
    val icone = if (aviso.erro) Icons.Outlined.ErrorOutline
    else Icons.Outlined.CheckCircleOutline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(fundo)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icone,
            contentDescription = null,
            tint = cor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = aviso.texto,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = cor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(
            onClick = onFechar,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Fechar aviso",
                tint = cor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** Lembrete de que os dados em comum ficam mantidos entre animais. */
@Composable
private fun DicaCamposMantidos() {
    val forma = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageGreen, forma)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = DarkGreen,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Raça, sexo, categoria, lote, pasto, origem e protocolo ficam mantidos para o próximo animal.",
            fontSize = 14.sp,
            color = DarkGreen,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun List<String>.limparLotes(): List<String> {
    return map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .sortedBy { it.lowercase() }
}