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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AssistChip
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.balanca.PESO_MINIMO_ANIMAL_KG
import br.com.alura.gestbov.balanca.textoKg
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import br.com.alura.gestbov.data.Fornecedor
import br.com.alura.gestbov.data.Sexo
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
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
private data class Aviso(val texto: String, val erro: Boolean, val acao: AcaoAviso? = null)

/** Estado fixo "desconectado", para quando a tela abre sem bastão. */
private val SEM_BASTAO: StateFlow<EstadoBastao> =
    MutableStateFlow(EstadoBastao(StatusBastao.DESCONECTADO))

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
    /**
     * false = o cargo não exclui animais na base (só admin e gerente, dez/2026): o "Desfazer"
     * só aparece enquanto o cadastro ainda está só no celular.
     */
    podeDesfazerEnviado: Boolean = true,
    /**
     * Compras do site (cadastro em duas etapas): o escritório lança a compra e aqui os animais
     * entram ligados a ela, com o "faltam X" e o custo calculado pela base.
     * [onAtualizarCompras] null = o cargo não vê compras (operador).
     */
    compras: List<CompraResumo> = emptyList(),
    /** Animais de cada compra que ainda estão só neste celular (id da compra -> quantidade). */
    comprasNoCelular: Map<String, Int> = emptyMap(),
    /**
     * Todos os animais de cada compra que estão no aparelho, já enviados ou não. Logo depois de um
     * cadastro a contagem da base ainda não voltou: isto evita deixar passar do previsto sem aviso.
     */
    comprasNoAparelho: Map<String, Int> = emptyMap(),
    /** Brinco (minúsculo, sem espaços nas pontas) -> id da compra do animal. */
    compraDoBrinco: Map<String, String> = emptyMap(),
    /** Pesos de chegada dos animais de cada compra que estão no aparelho (quebra de transporte). */
    pesosChegadaPorCompra: Map<String, List<Double>> = emptyMap(),
    /** Faixa de peso dos estágios (do site): o estágio é sugerido pelo peso de entrada. */
    faixasEstagio: List<FaixaEstagio> = emptyList(),
    /** false = a lista é a guardada no celular (sem internet): a contagem pode estar velha. */
    comprasAtualizadas: Boolean = true,
    onAtualizarCompras: (() -> Unit)? = null,
    /** "Abrir ficha" do aviso de RFID que já é de outro animal. null = sem o botão. */
    onAbrirFichaDoBrinco: ((String) -> Unit)? = null,
    onSalvar: (DadosComuns, List<ItemBrinco>, (ResultadoCadastro) -> Unit) -> Unit,
    onDesfazerCadastro: (String, (String?) -> Unit) -> Unit = { _, resultado -> resultado("Desfazer cadastro indisponível.") },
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
    val tecladoVisivel = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focoBrinco = remember { FocusRequester() }
    val focoRfid = remember { FocusRequester() }
    val focoCategoria = remember { FocusRequester() }
    val focoRaca = remember { FocusRequester() }
    val focoNascimentoIdade = remember { FocusRequester() }
    val focoNascimentoData = remember { FocusRequester() }
    val focoLote = remember { FocusRequester() }
    val focoOrigem = remember { FocusRequester() }
    val focoProtocolo = remember { FocusRequester() }

    // Avança para o próximo campo obrigatório, rolando a lista quando necessário.
    val avancarPara: (Int, FocusRequester) -> Unit = { indice, foco ->
        escopo.launch {
            listState.animateScrollToItem(indice)
            delay(120)
            runCatching { foco.requestFocus() }
        }
    }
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
    var raca by rememberSaveable { mutableStateOf(prefsCadastro.getString("ultima_raca", "Nelore") ?: "Nelore") }
    var sexo by rememberSaveable { mutableStateOf(prefsCadastro.getString("ultimo_sexo", Sexo.FEMEA) ?: Sexo.FEMEA) }
    var categoria by rememberSaveable { mutableStateOf(prefsCadastro.getString("ultima_categoria", "Novilha") ?: "Novilha") }
    // true = o peão escolheu a categoria na mão; false = ela segue a idade (regra da base)
    var categoriaManual by rememberSaveable { mutableStateOf(false) }
    // compra escolhida (id na base). Começa com a última usada, se ela ainda recebe animais.
    var compraId by rememberSaveable {
        mutableStateOf(prefsCadastro.getString("ultima_compra", null))
    }
    var escolhendoCompra by remember { mutableStateOf(false) }
    // Quantos da compra contam como "no celular" para o cartão e a lista de compras. A base pode
    // demorar (ou falhar, no curral) para devolver a contagem nova; os animais que estão no
    // aparelho seguram a conta para o "faltam" não pular ao sair e voltar do cadastro.
    val noCelularPorCompra: Map<String, Int> = remember(compras, comprasNoCelular, comprasNoAparelho) {
        compras.associate { c ->
            c.id to (maxOf(c.cadastrados + (comprasNoCelular[c.id] ?: 0), comprasNoAparelho[c.id] ?: 0) - c.cadastrados)
        }
    }

    // compra em que o peão já confirmou que vai passar do previsto (não pergunta a cada animal)
    var compraAcimaConfirmada by rememberSaveable { mutableStateOf<String?>(null) }
    // cadastro parado esperando a confirmação: (cadastrarOutro, rfidLido, proximoRfid)
    var pedidoAcimaDoPrevisto by remember { mutableStateOf<Triple<Boolean, String?, String?>?>(null) }
    val hojeApi = remember { System.currentTimeMillis().let { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(it)) } }
    val usaCompras = onAtualizarCompras != null
    val compra = if (usaCompras) compras.firstOrNull { it.id == compraId } else null

    /**
     * Quebra de transporte: compara o peso médio comprado (peso total / quantidade) com o peso
     * médio de chegada dos animais já pesados. null = a compra não tem peso total ou ninguém pesado.
     */
    fun textoQuebra(c: CompraResumo, chegada: List<Double>): String? {
        val total = c.pesoTotal ?: return null
        val qtd = c.prevista?.takeIf { it > 0 } ?: return null
        if (chegada.isEmpty()) return null
        val ptBr = java.util.Locale.forLanguageTag("pt-BR")
        val mediaCompra = total / qtd
        val mediaChegada = chegada.average()
        val quebra = (1 - mediaChegada / mediaCompra) * 100
        val base = String.format(ptBr, "média %.0f kg na chegada × %.0f kg na compra, %d pesados", mediaChegada, mediaCompra, chegada.size)
        return if (quebra >= 0) String.format(ptBr, "Quebra de transporte: %.1f%% (%s)", quebra, base)
        else String.format(ptBr, "Sem quebra: chegaram %.1f%% mais pesados (%s)", -quebra, base)
    }

    /** " nesta compra (CP-0012)", " na compra CP-0003" ou "" (animal sem compra). */
    fun ondeFoiCadastrado(brincoDono: String): String {
        val idCompra = compraDoBrinco[brincoDono.trim().lowercase()] ?: return ""
        if (idCompra == compra?.id) return " nesta compra (${compra?.rotulo})"
        return compras.firstOrNull { it.id == idCompra }?.let { " na compra ${it.rotulo}" } ?: " em outra compra"
    }

    // abriu o cadastro: busca a contagem nova (o que o site e os outros celulares cadastraram)
    LaunchedEffect(Unit) { onAtualizarCompras?.invoke() }
    // a lista chegou e a compra lembrada não está mais nela (excluída): solta
    LaunchedEffect(compras, compraId) {
        if (compraId != null && compras.isNotEmpty() && compras.none { it.id == compraId }) compraId = null
    }
    var lote by rememberSaveable { mutableStateOf(prefsCadastro.getString("ultimo_lote", "") ?: "") }
    // true = o peão trocou o estágio na mão neste animal: o peso não troca mais por ele
    var loteNaMao by rememberSaveable { mutableStateOf(false) }
    var pasto by rememberSaveable { mutableStateOf(prefsCadastro.getString("ultimo_pasto", "") ?: "") }
    // "nascimento" | "compra" | "transferencia" (os valores que a base aceita) ou vazio
    var origem by rememberSaveable { mutableStateOf(prefsCadastro.getString("ultima_origem", "compra") ?: "compra") }
    // com compra, origem e fornecedor vêm dela
    LaunchedEffect(compra?.id) { if (compra != null) origem = "compra" }
    var fornecedorNome by rememberSaveable { mutableStateOf("") }
    var dialogoFornecedor by rememberSaveable { mutableStateOf(false) }
    var novoFornecedor by rememberSaveable { mutableStateOf("") }
    var erroNovoFornecedor by remember { mutableStateOf<String?>(null) }
    var salvandoFornecedor by remember { mutableStateOf(false) }
    var protocolo by rememberSaveable { mutableStateOf(prefsCadastro.getString("ultimo_protocolo", "") ?: "") }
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
    var ultimoCadastroDesfazivel by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmarDesfazer by rememberSaveable { mutableStateOf(false) }
    var desfazendoCadastro by remember { mutableStateOf(false) }
    var confirmarRevisao by rememberSaveable { mutableStateOf(false) }
    var acaoAposRevisao by remember { mutableStateOf<Boolean?>(null) }
    var statusUltimoCadastro by rememberSaveable { mutableStateOf<String?>(null) }
    var pendentesUltimoCadastro by rememberSaveable { mutableStateOf(0) }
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
    // sem bastão, observa um estado "desconectado" fixo: assim a chamada composable é sempre feita,
    // e não só quando o bastão existe (chamada condicional quebra as regras do Compose)
    val estadoBastao by (bastao?.estado ?: SEM_BASTAO).collectAsStateWithLifecycle()
    val bastaoConectado = estadoBastao.status == StatusBastao.CONECTADO
    val deslocamentoItens = (if (bastaoConectado) 1 else 0) +
            (if (cadastradosNaSessao > 0) 1 else 0) +
            (if (usaCompras) 1 else 0)
    val indiceIdentificacao = deslocamentoItens
    val indiceCaracteristicas = deslocamentoItens + 1
    val indiceManejo = deslocamentoItens + 2
    val indiceSanidade = deslocamentoItens + 3

    // Cada pendência funciona como atalho para o campo correspondente.
    val navegarParaPendencia: (String) -> Unit = { pendencia ->
        when {
            pendencia == "Brinco" -> avancarPara(indiceIdentificacao, focoBrinco)
            pendencia == "RFID" -> avancarPara(indiceIdentificacao, focoRfid)
            pendencia == "Categoria" -> avancarPara(indiceCaracteristicas, focoCategoria)
            pendencia == "Raça" -> avancarPara(indiceCaracteristicas, focoRaca)
            pendencia == "Idade" -> avancarPara(indiceCaracteristicas, focoNascimentoIdade)
            pendencia == "Data de nascimento" -> avancarPara(indiceCaracteristicas, focoNascimentoData)
            pendencia == "Estágio" -> avancarPara(indiceManejo, focoLote)
            pendencia == "Origem" -> avancarPara(indiceManejo, focoOrigem)
            pendencia == "Peso de entrada" -> avancarPara(indiceManejo, focoOrigem)
            pendencia.startsWith("Protocolo") -> avancarPara(indiceSanidade, focoProtocolo)
        }
    }

    val fornecedorSelecionado = fornecedores.firstOrNull {
        it.nome.equals(fornecedorNome.trim(), ignoreCase = true)
    }
    val fornecedorInvalido = compra == null && origem == "compra" &&
            fornecedorNome.isNotBlank() && fornecedorSelecionado == null
    // compra por kg ou por @: o custo do animal sai do peso de entrada (sem ele, fica sem preço)
    val faltaPesoDaCompra = compra?.exigePeso == true && peso.isBlank()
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
    // mais de 25 anos a base recusa (data_incoerente): avisa aqui antes de enviar
    val dataNascAntiga = !modoIdade &&
            (mesesDeIdade(dataNascimentoTexto.toDataOrNull())?.let { it > IDADE_MAXIMA_MESES } == true)
    val dataNascInvalida = !modoIdade && dataNascimentoTexto.isNotBlank() &&
            (dataNascimentoTexto.toDataOrNull() == null || dataNascFutura || dataNascAntiga)
    val idadeInvalida = modoIdade &&
            idadeMesesTexto.isNotBlank() &&
            (idadeMesesTexto.toIntOrNull() == null || idadeMesesTexto.toInt() !in 0..IDADE_MAXIMA_MESES)

    // Categoria automática pela idade (mesma regra da base). Segue a idade e o sexo até o
    // peão escolher outra na mão; Touro e casos especiais continuam manuais.
    val idadeAtualMeses: Int? = when {
        modoIdade -> idadeMesesTexto.trim().toIntOrNull()?.takeIf { !idadeInvalida }
        else -> dataNascimentoTexto.toDataOrNull()?.takeIf { !dataNascInvalida }?.let { mesesDeIdade(it) }
    }
    val categoriaPelaIdadeAtual = categoriaPelaIdade(sexo, idadeAtualMeses)
    LaunchedEffect(categoriaPelaIdadeAtual, categoriaManual) {
        if (!categoriaManual && categoriaPelaIdadeAtual != null) categoria = categoriaPelaIdadeAtual
    }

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
            !faltaPesoDaCompra &&
            protocolo.isNotBlank() && !protocoloInvalido
    // o que ainda falta, para o aviso ao lado do botão (o botão desligado sozinho não explica nada)
    val faltando = buildList {
        if (brinco.isBlank()) add("Brinco")
        if (rfid.isBlank()) add("RFID")
        if (categoria.isBlank()) add("Categoria")
        if (raca.isBlank()) add("Raça")
        if (!nascimentoPreenchido) add(if (modoIdade) "Idade" else "Data de nascimento")
        if (lote.isBlank()) add("Estágio")
        if (origem.isBlank()) add("Origem")
        if (faltaPesoDaCompra) add("Peso de entrada")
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

    // Estágio pelo peso de entrada: a faixa de peso de cada estágio vem do site. Um estágio só
    // cobre o peso = escolhe sozinho (o peão pode trocar). Dois (faixas que se encostam) = só avisa.
    val pesoParaEstagio = peso.toPesoOrNull()
    val estagiosDoPeso = remember(pesoParaEstagio, faixasEstagio) {
        pesoParaEstagio?.let { estagiosPeloPeso(faixasEstagio, it) }.orEmpty()
    }
    LaunchedEffect(estagiosDoPeso) {
        val unico = estagiosDoPeso.singleOrNull() ?: return@LaunchedEffect
        if (!loteNaMao && !br.com.alura.gestbov.data.mesmoLote(lote, unico.nome)) lote = unico.nome
    }
    val ajudaEstagioPeso: String? = when {
        pesoParaEstagio == null || faixasEstagio.isEmpty() -> null
        estagiosDoPeso.isEmpty() -> "Nenhum estágio cobre ${formatarPeso(pesoParaEstagio)}: escolha na mão."
        estagiosDoPeso.size > 1 ->
            "Pelo peso, pode ser " + estagiosDoPeso.joinToString(" ou ") { br.com.alura.gestbov.data.rotuloEstagio(it.nome) } + ": escolha."
        br.com.alura.gestbov.data.mesmoLote(lote, estagiosDoPeso.first().nome) -> "Escolhido pelo peso (${formatarPeso(pesoParaEstagio)})."
        else -> "Pelo peso (${formatarPeso(pesoParaEstagio)}), seria o ${br.com.alura.gestbov.data.rotuloEstagio(estagiosDoPeso.first().nome)}."
    }
    val pastos = pastosExistentes.limparLotes()


    /**
     * [rfidLido] vem do bastão no "salvar ao ler": ainda não está no campo, mas já vale.
     * [proximoRfid] é o chip de OUTRO animal, lido com este já pronto: este é salvo com o
     * RFID que tem e o chip lido já abre preenchido no próximo cadastro.
     */
    /** Quantos animais a compra já tem: o maior entre a contagem da base (+ os do celular) e o aparelho. */
    fun totalDaCompra(c: CompraResumo): Int =
        maxOf(c.cadastrados + (comprasNoCelular[c.id] ?: 0), comprasNoAparelho[c.id] ?: 0)

    fun salvar(cadastrarOutro: Boolean, rfidLido: String? = null, proximoRfid: String? = null) {
        if (rfidLido == null) {
            if (!podeSalvar) return
        } else if (!podeSalvarSemRfid) return

        // Vai passar da quantidade lançada na compra: pergunta antes (a compra pode ter sido
        // lançada errada no site, então não bloqueia). Uma vez por compra.
        val c = compra
        val prevista = c?.prevista
        if (c != null && prevista != null && compraAcimaConfirmada != c.id && totalDaCompra(c) + 1 > prevista) {
            pedidoAcimaDoPrevisto = Triple(cadastrarOutro, rfidLido, proximoRfid)
            return
        }

        salvando = true

        val dados = DadosComuns(
            raca = raca.trim(),
            sexo = sexo,
            categoria = categoria.trim(),
            lote = lote.trim(),
            origem = origem.trim().ifEmpty { null },
            pasto = pasto.trim(),
            protocoloEntrada = protocoloSelecionado ?: protocolo.trim(),
            fornecedorId = if (origem == "compra" && compra == null) fornecedorSelecionado?.id else null,
            compraId = compra?.id,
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
                    "O brinco ${resultado.duplicados.first()} já está cadastrado" +
                            ondeFoiCadastrado(resultado.duplicados.first()).ifEmpty { "" } + ".",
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
                val brincoSalvoParaDesfazer = brinco.trim()
                ultimoCadastroDesfazivel = brincoSalvoParaDesfazer
                    .takeIf { podeDesfazerEnviado || resultado.pendentes > 0 }
                pendentesUltimoCadastro = resultado.pendentes
                statusUltimoCadastro = if (resultado.pendentes > 0) {
                    "Salvo no aparelho · aguardando sincronização"
                } else {
                    "Sincronizado com o servidor"
                }
                prefsCadastro.edit()
                    .putString("ultima_raca", raca)
                    .putString("ultimo_sexo", sexo)
                    .putString("ultima_categoria", categoria)
                    .putString("ultimo_lote", lote)
                    .putString("ultimo_pasto", pasto)
                    .putString("ultima_origem", origem)
                    .putString("ultimo_protocolo", protocolo)
                    .putString("ultima_compra", compra?.id)
                    .apply()
                // contagem nova da compra (o que acabou de subir passa a contar na base)
                if (compra != null) onAtualizarCompras?.invoke()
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
                    loteNaMao = false // o próximo animal volta a seguir o peso
                    matriz = ""
                    pai = ""
                    observacoes = ""
                    dataNascimentoTexto = ""
                    idadeMesesTexto = ""
                    modoIdade = true
                    categoriaManual = false // o próximo animal volta a seguir a idade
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
                aviso = Aviso(
                    "O RFID $codigo já é do brinco $dono" +
                            ondeFoiCadastrado(dono).let { if (it.isEmpty()) "." else ", já cadastrado$it." },
                    erro = true,
                    acao = onAbrirFichaDoBrinco?.let { abrir -> AcaoAviso("Abrir ficha") { abrir(dono) } }
                )
            }

            // o mesmo chip do formulário lido de novo: nada a fazer
            codigo == rfid.trim() -> {
                aviso = Aviso("RFID $codigo já está neste cadastro.", erro = false)
            }

            // chip que acabou de ser gravado no animal anterior
            codigo in rfidsCadastradosSessao -> {
                aviso = Aviso(
                    "O RFID $codigo acabou de ser cadastrado" +
                            (compra?.let { " nesta compra (${it.rotulo})" } ?: "") + ".",
                    erro = true
                )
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

    pedidoAcimaDoPrevisto?.let { (outro, rfidLido, proximo) ->
        val c = compra
        val total = c?.let { totalDaCompra(it) } ?: 0
        AlertDialogPadrao(
            onDismissRequest = { pedidoAcimaDoPrevisto = null },
            title = { Text("Passou da quantidade da compra") },
            text = {
                Text(
                    "A compra ${c?.rotulo ?: ""} foi lançada com ${c?.prevista ?: 0} " +
                            "${if (c?.prevista == 1) "animal" else "animais"} e já tem $total. " +
                            "Este será o ${total + 1}º.\n\nÉ isso mesmo? Se a quantidade da compra " +
                            "estiver errada, peça para corrigir no site. Depois de confirmar, não " +
                            "pergunto de novo para esta compra."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pedidoAcimaDoPrevisto = null
                    compraAcimaConfirmada = c?.id
                    salvar(cadastrarOutro = outro, rfidLido = rfidLido, proximoRfid = proximo)
                }) { Text("Cadastrar mesmo assim", color = AccentText) }
            },
            dismissButton = {
                TextButton(onClick = { pedidoAcimaDoPrevisto = null }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }

    if (confirmarRevisao) {
        AlertDialogPadrao(
            onDismissRequest = { confirmarRevisao = false; acaoAposRevisao = null },
            title = { Text("Confira os dados do animal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Brinco: ${brinco.trim()}")
                    Text("RFID: ${rfid.trim()}")
                    Text("Sexo: ${if (sexo == Sexo.MACHO) "Macho" else "Fêmea"}")
                    Text("Categoria: $categoria · Raça: $raca")
                    Text("Estágio: $lote${if (pasto.isNotBlank()) " · Pasto: $pasto" else ""}")
                    Text("Nascimento: ${if (modoIdade) "$idadeMesesTexto meses" else dataNascimentoTexto}")
                    Text("Origem: $origem · Protocolo: $protocolo")
                    if (peso.isNotBlank()) Text("Peso: $peso kg")
                    if (nome.isNotBlank()) Text("Nome: $nome")
                    if (faltando.isNotEmpty()) {
                        Text("Pendências: ${faltando.joinToString(", ")}", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = podeSalvar,
                    onClick = {
                        val continuar = acaoAposRevisao ?: false
                        confirmarRevisao = false
                        acaoAposRevisao = null
                        salvar(cadastrarOutro = continuar)
                    }
                ) { Text("Confirmar cadastro", color = AccentText) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarRevisao = false; acaoAposRevisao = null }) {
                    Text("Voltar e editar", color = TextSecondary)
                }
            }
        )
    }

    if (confirmarDesfazer) {
        AlertDialogPadrao(
            onDismissRequest = { if (!desfazendoCadastro) confirmarDesfazer = false },
            title = { Text("Desfazer último cadastro?") },
            text = { Text("O animal ${ultimoCadastroDesfazivel.orEmpty()} será removido do rebanho. Os dados que você já preencheu no formulário atual serão mantidos.") },
            confirmButton = {
                TextButton(
                    enabled = !desfazendoCadastro,
                    onClick = {
                        val brincoAlvo = ultimoCadastroDesfazivel ?: return@TextButton
                        desfazendoCadastro = true
                        onDesfazerCadastro(brincoAlvo) { erro ->
                            desfazendoCadastro = false
                            confirmarDesfazer = false
                            if (erro == null) {
                                ultimoCadastroDesfazivel = null
                                statusUltimoCadastro = null
                                cadastradosNaSessao = (cadastradosNaSessao - 1).coerceAtLeast(0)
                                aviso = Aviso("Cadastro do brinco $brincoAlvo desfeito.", erro = false)
                            } else {
                                aviso = Aviso("Não foi possível desfazer: $erro", erro = true)
                            }
                        }
                    }
                ) { Text(if (desfazendoCadastro) "Desfazendo…" else "Desfazer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarDesfazer = false }, enabled = !desfazendoCadastro) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }

    if (escolhendoCompra) {
        EscolherCompraDialog(
            compras = compras,
            noCelular = noCelularPorCompra,
            hoje = hojeApi,
            atual = compra?.id,
            onEscolher = { compraId = it?.id; escolhendoCompra = false },
            onFechar = { escolhendoCompra = false }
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
            // Libera a área ocupada pela barra de ações enquanto o teclado está aberto.
            if (!tecladoVisivel) {
                BarraAcoesCadastro(
                    faltando = faltando,
                    podeSalvar = podeSalvar,
                    salvando = salvando,
                    onSalvarEContinuar = { acaoAposRevisao = true; confirmarRevisao = true },
                    onCadastrar = { acaoAposRevisao = false; confirmarRevisao = true },
                    onCancelar = { pedirSaida() }
                )
            }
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

                Column(
                    modifier = Modifier.fillMaxWidth().padding(
                        horizontal = 20.dp,
                        vertical = if (tecladoVisivel) 4.dp else 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (tecladoVisivel) 4.dp else 8.dp)
                ) {
                    val totalObrigatorios = 8
                    val preenchidos = (totalObrigatorios - faltando.size).coerceIn(0, totalObrigatorios)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (tecladoVisivel) "Obrigatórios preenchidos" else "Preenchimento obrigatório",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text("$preenchidos/$totalObrigatorios", style = MaterialTheme.typography.labelLarge, color = AccentText, fontWeight = FontWeight.SemiBold)
                    }
                    if (!tecladoVisivel) {
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50.dp)).background(Border)) {
                            Box(
                                Modifier.fillMaxWidth(preenchidos.toFloat() / totalObrigatorios)
                                    .height(8.dp).clip(RoundedCornerShape(50.dp)).background(PrimaryGreen)
                            )
                        }
                    }
                    if (faltando.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(faltando, key = { it }) { pendencia ->
                                val rotuloPendencia = if (pendencia.startsWith("Protocolo")) "Protocolo" else pendencia
                                AssistChip(
                                    onClick = { navegarParaPendencia(pendencia) },
                                    label = { Text(rotuloPendencia, maxLines = 1) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                    if (!tecladoVisivel && statusUltimoCadastro != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SageSurface).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = AccentText)
                            Column(Modifier.weight(1f)) {
                                Text(statusUltimoCadastro.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                if (pendentesUltimoCadastro > 0) Text("${pendentesUltimoCadastro} ${if (pendentesUltimoCadastro == 1) "animal aguardando envio" else "animais aguardando envio"}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            if (ultimoCadastroDesfazivel != null) {
                                TextButton(onClick = { confirmarDesfazer = true }) {
                                    Icon(Icons.Outlined.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Desfazer")
                                }
                            }
                        }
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
                    contentPadding = PaddingValues(
                        horizontal = 20.dp,
                        vertical = if (tecladoVisivel) 8.dp else 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (tecladoVisivel) 16.dp else 30.dp)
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

                    // COMPRA (primeira etapa feita no site)
                    if (usaCompras) {
                        item(key = "compra") {
                            CartaoCompra(
                                compra = compra,
                                noCelular = compra?.let { noCelularPorCompra[it.id] } ?: 0,
                                quebra = compra?.let { textoQuebra(it, pesosChegadaPorCompra[it.id].orEmpty()) },
                                atualizada = comprasAtualizadas,
                                temCompras = compras.isNotEmpty(),
                                onEscolher = { escolhendoCompra = true },
                                onTirar = { compraId = null }
                            )
                        }
                    }

                    // IDENTIFICAÇÃO
                    item(key = "identificacao") {
                        SecaoFormulario("Identificação", comDivisor = false, modifier = Modifier.alvoTour("cadastro.identificacao")) {
                            Box {
                                CampoRotulado(
                                    valor = brinco,
                                    onChange = { brinco = it.filter { c -> c.isDigit() }.take(BRINCO_MAX_DIGITOS) },
                                    rotulo = "Brinco *",
                                    placeholder = "Número de identificação",
                                    teclado = KeyboardType.Number,
                                    isError = brincoDuplicado,
                                    ajuda = if (brincoDuplicado) {
                                        "Este brinco já está cadastrado" + ondeFoiCadastrado(brinco).ifEmpty {
                                            if (compra != null && brincosCadastradosSessao.any { it.equals(brinco.trim(), ignoreCase = true) })
                                                " nesta compra (${compra.rotulo})" else ""
                                        } + "."
                                    } else null,
                                    imeAction = ImeAction.Next,
                                    focusRequester = focoBrinco,
                                    aoAvancar = { avancarPara(indiceIdentificacao, focoRfid) }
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
                                    focusRequester = focoRfid,
                                    aoAvancar = { avancarPara(indiceCaracteristicas, focoCategoria) },
                                    isError = rfidDonoExistente != null,
                                    ajuda = when {
                                        rfidDonoExistente != null ->
                                            "Já é do brinco $rfidDonoExistente" + ondeFoiCadastrado(rfidDonoExistente) + "."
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

                                LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    onChange = { categoria = it; categoriaManual = true },
                                    rotulo = "Categoria *",
                                    opcoes = categoriasPara(sexo),
                                    placeholder = "Selecione",
                                    imeAction = ImeAction.Next,
                                    focusRequester = focoCategoria,
                                    aoAvancar = { runCatching { focoRaca.requestFocus() } },
                                    ajuda = when {
                                        categoria.isBlank() -> "Obrigatório."
                                        !categoriaManual && categoriaPelaIdadeAtual != null -> "Automática pela idade."
                                        else -> null
                                    },
                                )

                                SelecaoDropdown(
                                    valor = raca,
                                    onChange = { raca = it },
                                    rotulo = "Raça *",
                                    opcoes = RACAS,
                                    placeholder = "Selecione",
                                    imeAction = ImeAction.Next,
                                    focusRequester = focoRaca,
                                    aoAvancar = {
                                        if (modoIdade) avancarPara(indiceCaracteristicas, focoNascimentoIdade)
                                        else avancarPara(indiceCaracteristicas, focoNascimentoData)
                                    },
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

                                LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                            idadeInvalida -> "Informe um número de 0 a $IDADE_MAXIMA_MESES (25 anos)."
                                            idadeMesesTexto.isBlank() -> "Obrigatório."
                                            else -> "A data de nascimento é calculada a partir da idade."
                                        },
                                        imeAction = ImeAction.Next,
                                        focusRequester = focoNascimentoIdade,
                                        aoAvancar = { avancarPara(indiceManejo, focoLote) }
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
                                            else if (dataNascAntiga) "Mais de 25 anos: confira a data."
                                            else "Use o formato dd/mm/aaaa."
                                        } else {
                                            "Obrigatório."
                                        },
                                        imeAction = ImeAction.Next,
                                        focusRequester = focoNascimentoData,
                                        aoAvancar = { avancarPara(indiceManejo, focoLote) }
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
                                    onChange = { lote = it; loteNaMao = true },
                                    rotulo = "Estágio *",
                                    opcoes = lotes,
                                    placeholder = "Selecione ou digite",
                                    imeAction = ImeAction.Next,
                                    focusRequester = focoLote,
                                    aoAvancar = { avancarPara(indiceSanidade, focoProtocolo) },
                                    ajuda = if (lote.isBlank()) "Obrigatório." else ajudaEstagioPeso,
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
                                if (compra != null) Text(
                                    text = "Compra ${compra.rotulo}" + (compra.fornecedor?.let { " · $it" } ?: "") +
                                            ". A origem e o fornecedor vêm da compra.",
                                    modifier = Modifier.focusRequester(focoOrigem).focusable(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                // letra grande: uma opção por linha (lado a lado o texto era cortado)
                                if (compra == null) LinhaOuColuna(
                                    modifier = Modifier.focusRequester(focoOrigem).focusable(),
                                    espaco = 8.dp
                                ) {
                                    ORIGENS.forEach { (valor, rotuloOrigem) ->
                                        ChipOpcao(
                                            texto = rotuloOrigem,
                                            selecionado = origem == valor,
                                            onClick = { origem = valor },
                                            modifier = Modifier.parte()
                                        )
                                    }
                                }
                            }

                            // Compra: de quem veio o animal
                            AnimatedVisibility(visible = origem == "compra" && compra == null) {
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
                                isError = pesoInvalido || faltaPesoDaCompra,
                                ajuda = when {
                                    pesoInvalido -> "Peso inválido: use só números (ex.: 250 ou 250,5), até 2.000 kg."
                                    faltaPesoDaCompra -> "Obrigatório: a compra é por kg/@ e o preço do animal sai deste peso."
                                    else -> "Vira o peso atual até a 1ª pesagem."
                                },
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
                                    focusRequester = focoProtocolo,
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
    modifier: Modifier = Modifier,
    conteudo: @Composable () -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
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
                    .heightIn(min = 56.dp)
                    .alvoTour("cadastro.salvar"),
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

            // letra grande: os dois botões um embaixo do outro, cada um com a largura toda
            LinhaOuColuna(espaco = 10.dp) {
                OutlinedButton(
                    onClick = onCancelar,
                    enabled = !salvando,
                    modifier = Modifier
                        .parte()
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
                        .parte()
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
        aviso.acao?.let { acao ->
            TextButton(onClick = { acao.executar(); onFechar() }) { Text(acao.rotulo, color = AccentText) }
        }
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
            text = "Raça, sexo, categoria, estágio, pasto, origem e protocolo ficam mantidos para o próximo animal.",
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