package br.com.alura.gestbov.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.balanca.PESO_MINIMO_ANIMAL_KG
import br.com.alura.gestbov.balanca.textoKg
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Fornecedor
import br.com.alura.gestbov.data.Sexo
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextDecoration
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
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
    /** Opcional: com a balança conectada, o peso de entrada pode vir dela (ou ser digitado). */
    balanca: BalancaBluetooth? = null,
    // vindo da lista: o brinco lido não existia, então o cadastro já abre com ele
    rfidInicial: String? = null,
    // Fornecedores da fazenda (origem = compra) e o cadastro de um novo, só com o nome
    fornecedores: List<Fornecedor> = emptyList(),
    onCadastrarFornecedor: (String, (Fornecedor?, String?) -> Unit) -> Unit = { _, r ->
        r(null, "Cadastro de fornecedor indisponível.")
    },
    // Protocolos de entrada já cadastrados na base e o cadastro de um novo (nome + produtos e doses)
    protocolosExistentes: List<String> = emptyList(),
    avisoProtocolos: String? = null,
    onCarregarItensSanitarios: ((Result<List<ItemSanitario>>) -> Unit) -> Unit = { it(Result.success(emptyList())) },
    onCadastrarProtocolo: (String, List<Pair<String, Double>>, (String?, String?) -> Unit) -> Unit = { _, _, r ->
        r(null, "Cadastro de protocolo indisponível.")
    },
    modoDesenvolvedor: Boolean = false
) {
    val escopo = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focoBrinco = remember { FocusRequester() }
    // guarda o último fornecedor usado, para já vir escolhido na próxima vez
    val prefsCadastro = LocalContext.current
        .getSharedPreferences("gestbov_cadastro", Context.MODE_PRIVATE)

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
    // Já vêm preenchidos com o mais comum (fêmea, novilha, nelore, compra); dá para trocar
    var raca by rememberSaveable { mutableStateOf("Nelore") }
    var sexo by rememberSaveable { mutableStateOf(Sexo.FEMEA) }
    var categoria by rememberSaveable { mutableStateOf("Novilha") }
    var lote by rememberSaveable { mutableStateOf("") }
    var pasto by rememberSaveable { mutableStateOf("") }
    // "nascimento" | "compra" | "transferencia" (os valores que a base aceita) ou vazio
    var origem by rememberSaveable { mutableStateOf("compra") }
    var fornecedorNome by rememberSaveable { mutableStateOf("") }
    var dialogoFornecedor by rememberSaveable { mutableStateOf(false) }
    var novoFornecedor by rememberSaveable { mutableStateOf("") }
    var erroNovoFornecedor by remember { mutableStateOf<String?>(null) }
    var salvandoFornecedor by remember { mutableStateOf(false) }
    var protocolo by rememberSaveable { mutableStateOf("") }
    var dialogoProtocolo by rememberSaveable { mutableStateOf(false) }
    var novoProtocolo by rememberSaveable { mutableStateOf("") }

    // Individuais (limpam a cada animal)
    var peso by rememberSaveable { mutableStateOf("") }
    var modoTesteBalanca by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(modoDesenvolvedor) {
        if (!modoDesenvolvedor) modoTesteBalanca = false
    }
    var matriz by rememberSaveable { mutableStateOf("") }
    var pai by rememberSaveable { mutableStateOf("") }
    var observacoes by rememberSaveable { mutableStateOf("") }

    // Data de nascimento: entra como data ou como idade (meses), como no site
    var dataNascimentoTexto by rememberSaveable { mutableStateOf("") }
    var idadeMesesTexto by rememberSaveable { mutableStateOf("") }
    // padrão: idade em meses (o jeito mais comum no curral); a data exata é a outra opção
    var modoIdade by rememberSaveable { mutableStateOf(true) }

    var salvando by remember { mutableStateOf(false) }
    var cadastradosNaSessao by rememberSaveable { mutableStateOf(0) }
    /** Brincos cadastrados nesta sessão para evitar duplicados locais imediatos. */
    var brincosCadastradosSessao by remember { mutableStateOf(emptySet<String>()) }
    var aviso by remember { mutableStateOf<Aviso?>(null) }
    /** RFIDs já usados nesta sessão (a lista da base pode demorar a trazê-los de volta). */
    var rfidsCadastradosSessao by remember { mutableStateOf(emptySet<String>()) }
    /** Chip lido enquanto o animal anterior ainda estava sendo gravado: vira o RFID do próximo. */
    var rfidNaFila by remember { mutableStateOf<String?>(null) }

    // Confirmação de que gravou: vibração curta + check grande (o campeiro nem precisa olhar a tela)
    val haptico = LocalHapticFeedback.current
    // tocar fora de um campo fecha o teclado (sem precisar da setinha de baixo)
    val focoGeral = androidx.compose.ui.platform.LocalFocusManager.current
    val tecladoGeral = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var checkContagem by remember { mutableStateOf(0) }
    var checkVisivel by remember { mutableStateOf(false) }
    LaunchedEffect(checkContagem) {
        if (checkContagem > 0) {
            checkVisivel = true
            delay(900)
            checkVisivel = false
        }
    }

    // Compra: o fornecedor já vem escolhido: o último usado ou, na 1ª vez, o primeiro da lista.
    // Os fornecedores chegam do aparelho um instante depois de abrir a tela.
    LaunchedEffect(fornecedores, origem) {
        if (origem == "compra" && fornecedorNome.isBlank() && fornecedores.isNotEmpty()) {
            val ultimo = prefsCadastro.getString("ultimo_fornecedor", null)
            fornecedorNome = fornecedores.firstOrNull { it.nome.equals(ultimo, ignoreCase = true) }?.nome
                ?: fornecedores.first().nome
        }
    }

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

    val fornecedorSelecionado = fornecedores.firstOrNull {
        it.nome.equals(fornecedorNome.trim(), ignoreCase = true)
    }
    val fornecedorInvalido = origem == "compra" &&
            fornecedorNome.isNotBlank() && fornecedorSelecionado == null
    val protocoloSelecionado = protocolosExistentes.firstOrNull {
        it.equals(protocolo.trim(), ignoreCase = true)
    }
    // o protocolo precisa ser um dos cadastrados (ou um novo cadastrado pelo link)
    val protocoloInvalido = protocolo.isNotBlank() && protocoloSelecionado == null
    val pesoInvalido = peso.isNotBlank() && peso.toPesoOrNull() == null

    // Balança (opcional): quando o peso assenta e o campo está vazio, ele já é preenchido.
    // Nunca sobrescreve o que foi digitado.
    val pesoDoCampo by androidx.compose.runtime.rememberUpdatedState(peso)
    val telaAtivaCadastro by androidx.compose.runtime.rememberUpdatedState(LocalTelaAtiva.current)
    LaunchedEffect(balanca) {
        balanca?.pesosEstaveis?.collect { kg ->
            if (telaAtivaCadastro && pesoDoCampo.isBlank() && kg in PESO_MINIMO_ANIMAL_KG..PESO_MAXIMO_KG) {
                peso = textoKg(kg)
            }
        }
    }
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

    // Campos obrigatórios: categoria, raça, nascimento (idade ou data), lote, origem e protocolo
    val nascimentoPreenchido = if (modoIdade) {
        idadeMesesTexto.isNotBlank() && !idadeInvalida
    } else {
        dataNascimentoTexto.isNotBlank() && !dataNascInvalida
    }
    val obrigatoriosOk = categoria.isNotBlank() &&
            raca.isNotBlank() &&
            nascimentoPreenchido &&
            lote.isNotBlank() &&
            origem.isNotBlank() &&
            protocolo.isNotBlank() && !protocoloInvalido
    // o que ainda falta, para o aviso ao lado do botão (o botão desligado sozinho não explica nada)
    val faltando = buildList {
        if (brinco.isBlank()) add("Brinco")
        if (rfid.isBlank()) add("RFID")
        if (categoria.isBlank()) add("Categoria")
        if (raca.isBlank()) add("Raça")
        if (!nascimentoPreenchido) add(if (modoIdade) "Idade" else "Data de nascimento")
        if (lote.isBlank()) add("Lote")
        if (origem.isBlank()) add("Origem")
        if (protocolo.isBlank()) add("Protocolo de entrada")
        else if (protocoloInvalido) add("Protocolo (escolha um da lista)")
    }

    // tudo certo, menos o RFID (que o bastão pode estar prestes a trazer)
    val podeSalvarSemRfid = brinco.isNotBlank() &&
            obrigatoriosOk &&
            !brincoDuplicado &&
            !dataEntradaInvalida &&
            !pesoInvalido &&
            !matrizInvalida &&
            !paiInvalido &&
            !dataNascInvalida &&
            !idadeInvalida &&
            !fornecedorInvalido &&
            !salvando
    val podeSalvar = podeSalvarSemRfid &&
            rfid.isNotBlank() &&
            rfidDonoExistente == null

    val lotes = lotesExistentes.limparLotes()
    val pastos = pastosExistentes.limparLotes()


    /**
     * [rfidLido] vem do bastão no "salvar ao ler": ainda não está no campo, mas já vale.
     * [proximoRfid] é o chip de OUTRO animal, lido com este já pronto: este é salvo com o
     * RFID que tem e o chip lido já abre preenchido no próximo cadastro.
     */
    fun salvar(cadastrarOutro: Boolean, rfidLido: String? = null, proximoRfid: String? = null) {
        if (rfidLido == null) {
            if (!podeSalvar) return
        } else if (!podeSalvarSemRfid) return

        salvando = true

        val dados = DadosComuns(
            raca = raca.trim(),
            sexo = sexo,
            categoria = categoria.trim(),
            lote = lote.trim(),
            origem = origem.trim().ifEmpty { null },
            pasto = pasto.trim(),
            protocoloEntrada = protocoloSelecionado ?: protocolo.trim(),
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
            rfid = (rfidLido ?: rfid).trim().ifEmpty { null },
            sisbov = sisbov.trim().ifEmpty { null },
            pai = pai.trim().ifEmpty { null },
            matriz = matriz.trim().ifEmpty { null },
            nome = nome.trim().ifEmpty { null },
            dataNascimento = dataNascimento,
            observacoes = observacoes.trim().ifEmpty { null }
        )

        // lembra o fornecedor para o próximo cadastro
        if (origem == "compra" && fornecedorSelecionado != null) {
            prefsCadastro.edit().putString("ultimo_fornecedor", fornecedorSelecionado.nome).apply()
        }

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
                    item.rfid?.let { rfidsCadastradosSessao = rfidsCadastradosSessao + it }
                    aviso = if (erroBase != null) {
                        Aviso(
                            "Brinco $brincoSalvo ficou salvo só no celular: a base recusou " +
                                    "($erroBase). Corrija os dados na ficha do animal.",
                            erro = true
                        )
                    } else {
                        // gravou de verdade: vibra e mostra o check
                        haptico.performHapticFeedback(HapticFeedbackType.LongPress)
                        checkContagem++
                        Aviso(
                            if (proximoRfid != null || rfidNaFila != null) {
                                "Brinco $brincoSalvo cadastrado! RFID do próximo já preenchido: digite o brinco."
                            } else {
                                "Brinco $brincoSalvo cadastrado! Preencha o próximo animal."
                            },
                            erro = false
                        )
                    }
                    // Limpa o que é individual; o que é comum entre animais fica mantido
                    brinco = ""
                    // chip do próximo animal (lido enquanto este era salvo) já entra no formulário novo
                    rfid = (proximoRfid ?: rfidNaFila).orEmpty()
                    rfidNaFila = null
                    sisbov = ""
                    nome = ""
                    peso = ""
                    matriz = ""
                    pai = ""
                    observacoes = ""
                    dataNascimentoTexto = ""
                    idadeMesesTexto = ""
                    modoIdade = true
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

    // Cada leitura do bastão traz o RFID (o chip). O brinco visual continua manual: são
    // números diferentes. Com "Salvar ao ler o bastão" ligado e o brinco já digitado,
    // ler o chip salva o animal e abre o próximo sozinho, sem tocar na tela.
    // no cadastro, chip já cadastrado é o caso "errado": som e vibração de já existente
    OuvirBastao(bastao, jaCadastrado = { it in rfidsExistentes }) { codigo ->
        val dono = rfidsExistentes[codigo]
        when {
            // chip que já é de um animal da base
            dono != null -> {
                aviso = Aviso("O RFID $codigo já é do brinco $dono.", erro = true)
            }

            // o mesmo chip do formulário lido de novo: nada a fazer
            codigo == rfid.trim() -> {
                aviso = Aviso("RFID $codigo já está neste cadastro.", erro = false)
            }

            // chip que acabou de ser gravado no animal anterior
            codigo in rfidsCadastradosSessao -> {
                aviso = Aviso("O RFID $codigo acabou de ser cadastrado.", erro = true)
            }

            // o animal anterior ainda está sendo gravado: guarda este chip para o próximo
            salvando -> {
                rfidNaFila = codigo
            }

            // Cadastro do animal atual está pronto (brinco + o RFID dele): o chip lido é de OUTRO
            // animal. Salva o atual com o RFID que ele tem e abre o próximo com este chip.
            podeSalvar -> salvar(cadastrarOutro = true, proximoRfid = codigo)

            // Tem brinco digitado e já tem RFID, mas algum dado está inválido: não troca o RFID
            // do animal atual (seria gravar o animal com o chip errado).
            brinco.isNotBlank() && rfid.isNotBlank() -> {
                aviso = Aviso(
                    "Corrija os dados deste animal antes de ler o próximo brinco.",
                    erro = true
                )
            }

            // "Salvar ao ler o bastão": brinco digitado, sem RFID ainda: este chip é dele
            Aparencia.salvarAoLerBastao && podeSalvarSemRfid -> {
                rfid = codigo
                salvar(cadastrarOutro = true, rfidLido = codigo)
            }

            // primeira leitura deste animal: o chip entra no campo RFID
            else -> {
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
    BackHandler(enabled = !dialogoFornecedor && !dialogoProtocolo) { pedirSaida() }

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
                    Text("Continuar editando", color = AccentText)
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
                        color = AccentText,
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

    if (dialogoProtocolo) {
        NovoProtocoloDialog(
            nomeInicial = novoProtocolo,
            onCarregarItens = onCarregarItensSanitarios,
            onCadastrar = onCadastrarProtocolo,
            onCadastrado = { nomeSalvo ->
                protocolo = nomeSalvo
                novoProtocolo = ""
                dialogoProtocolo = false
            },
            onFechar = { dialogoProtocolo = false }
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
                faltando = faltando,
                podeSalvar = podeSalvar,
                salvando = salvando,
                onSalvarEContinuar = { salvar(cadastrarOutro = true) },
                onCadastrar = { salvar(cadastrarOutro = false) },
                onCancelar = { pedirSaida() }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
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
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures {
                            focoGeral.clearFocus()
                            tecladoGeral?.hide()
                        }
                    },
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(30.dp)
            ) {
                if (bastaoConectado) {
                    item(key = "salvar-ao-ler") {
                        LinhaSwitch(
                            titulo = "Salvar ao ler o bastão",
                            descricao = "Com o brinco e os campos obrigatórios preenchidos, passe o bastão: o animal é salvo e o próximo abre sozinho.",
                            marcado = Aparencia.salvarAoLerBastao,
                            onMudar = Aparencia::definirSalvarAoLerBastao
                        )
                    }
                }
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
                                style = MaterialTheme.typography.titleSmall,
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
                                rotulo = "Categoria *",
                                opcoes = categoriasPara(sexo),
                                placeholder = "Selecione",
                                imeAction = ImeAction.Next,
                                ajuda = if (categoria.isBlank()) "Obrigatório." else null,
                            )

                            SelecaoDropdown(
                                valor = raca,
                                onChange = { raca = it },
                                rotulo = "Raça *",
                                opcoes = RACAS,
                                placeholder = "Selecione",
                                imeAction = ImeAction.Next,
                                ajuda = if (raca.isBlank()) "Obrigatório." else null,
                            )
                        }

                        // Data de nascimento: entra como data ou como idade, como no site
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Data de nascimento *",
                                style = MaterialTheme.typography.labelMedium,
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
                                    ajuda = when {
                                        idadeInvalida -> "Informe um número de 0 a 999."
                                        idadeMesesTexto.isBlank() -> "Obrigatório."
                                        else -> "A data de nascimento é calculada a partir da idade."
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
                                        "Obrigatório."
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
                                rotulo = "Lote *",
                                opcoes = lotes,
                                placeholder = "Selecione ou digite",
                                imeAction = ImeAction.Next,
                                ajuda = if (lote.isBlank()) "Obrigatório." else null,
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
                                text = "Origem *",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ORIGENS.forEach { (valor, rotuloOrigem) ->
                                    ChipOpcao(
                                        texto = rotuloOrigem,
                                        selecionado = origem == valor,
                                        onClick = { origem = valor },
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
                                        style = MaterialTheme.typography.bodySmall,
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
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AccentText,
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
                        if (modoDesenvolvedor) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Modo teste da balança", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(
                                        "Permite usar uma leitura ainda oscilando. Exclusivo para desenvolvimento.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Switch(
                                    checked = modoTesteBalanca,
                                    onCheckedChange = { modoTesteBalanca = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = PrimaryGreen)
                                )
                            }
                        }
                        PesoDaBalancaCampo(
                            balanca = balanca,
                            onUsar = { peso = textoKg(it) },
                            modoTeste = modoDesenvolvedor && modoTesteBalanca
                        )
                    }
                }

                // SANIDADE
                item(key = "sanidade") {
                    SecaoFormulario("Sanidade") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelecaoDropdown(
                                valor = protocolo,
                                onChange = { protocolo = it },
                                rotulo = "Protocolo de entrada *",
                                opcoes = protocolosExistentes,
                                placeholder = if (protocolosExistentes.isEmpty()) {
                                    "Nenhum protocolo cadastrado"
                                } else {
                                    "Selecione um protocolo"
                                },
                                capitalizacao = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next,
                                ajuda = if (protocolo.isBlank()) "Obrigatório." else null,
                            )
                            if (protocolosExistentes.isEmpty() && avisoProtocolos != null) {
                                Text(
                                    text = "Não consegui trazer os protocolos da base ($avisoProtocolos).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            if (protocoloInvalido) {
                                Text(
                                    text = "Protocolo não encontrado. Escolha um da lista ou cadastre abaixo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = "Protocolo novo? Cadastrar",
                                modifier = Modifier
                                    .clickable {
                                        novoProtocolo = if (protocoloInvalido) protocolo.trim() else ""
                                        dialogoProtocolo = true
                                    }
                                    .padding(vertical = 6.dp),
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentText,
                                textDecoration = TextDecoration.Underline
                            )
                        }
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
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            ConfirmacaoSalvo(visivel = checkVisivel)
        }
        }
    }
}

/** Check verde grande que "pula" na tela quando o animal é gravado. */
@Composable
private fun ConfirmacaoSalvo(visivel: Boolean) {
    AnimatedVisibility(
        visible = visivel,
        enter = fadeIn(tween(120)) + scaleIn(
            initialScale = 0.5f,
            animationSpec = spring(dampingRatio = 0.5f)
        ),
        exit = fadeOut(tween(250))
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(PrimaryGreen, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Animal salvo",
                tint = OnBrand,
                modifier = Modifier.size(68.dp)
            )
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
            style = MaterialTheme.typography.titleSmall,
            letterSpacing = 0.5.sp,
            color = AccentText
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
                style = MaterialTheme.typography.headlineMedium,
                color = AccentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = subtitulo,
                style = MaterialTheme.typography.bodySmall,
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
    faltando: List<String>,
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
            if (faltando.isNotEmpty() && !salvando) {
                Text(
                    text = "Falta preencher: " + faltando.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            OutlinedButton(
                onClick = onSalvarEContinuar,
                enabled = podeSalvar,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (podeSalvar) AccentText else Border)
            ) {
                if (salvando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = AccentText
                    )
                } else {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = null,
                        tint = if (podeSalvar) AccentText else TextSecondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Salvar e cadastrar outro",
                        color = if (podeSalvar) AccentText else TextSecondary,
                        style = MaterialTheme.typography.titleMedium,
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
                        .heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Border)
                ) {
                    Text("Cancelar", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
                }

                Button(
                    onClick = onCadastrar,
                    enabled = podeSalvar,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkGreen)
                ) {
                    Text("Cadastrar",color = OnBrand, style = MaterialTheme.typography.titleMedium)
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
            style = MaterialTheme.typography.titleSmall,
            color = cor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(
            onClick = onFechar,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Fechar aviso",
                tint = cor,
                modifier = Modifier.size(20.dp)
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
            .background(SageSurface, forma)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = AccentText,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Raça, sexo, categoria, lote, pasto, origem e protocolo ficam mantidos para o próximo animal.",
            style = MaterialTheme.typography.bodyMedium,
            color = AccentText,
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