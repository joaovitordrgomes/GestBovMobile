package br.com.alura.gestbov.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.DestinoMover
import br.com.alura.gestbov.data.LeituraMover
import br.com.alura.gestbov.data.OrigemMover
import br.com.alura.gestbov.data.ResultadoMoverVarios
import br.com.alura.gestbov.data.SelecaoMover
import br.com.alura.gestbov.data.TipoLeituraMover
import br.com.alura.gestbov.data.TipoOrigem
import br.com.alura.gestbov.data.acharAnimalPorCodigo
import br.com.alura.gestbov.data.classificarLeituraMover
import br.com.alura.gestbov.data.jaEstaNoDestino
import br.com.alura.gestbov.data.montarSelecaoMover
import br.com.alura.gestbov.data.removerDaSelecao
import br.com.alura.gestbov.ui.theme.AccentText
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
import kotlinx.coroutines.launch

private enum class EtapaMover { LEITURA, ORIGEM, DESTINO, MOVENDO, RESULTADO }

/** Quantos brincos que faltam conferir aparecem no texto (o resto vira "e mais N"). */
private const val MAXIMO_FALTANTES_NO_TEXTO = 12

/**
 * Mover vários animais de lote e/ou pasto de uma vez.
 *
 * Montar a lista, de dois jeitos:
 *  - na mão: cada animal lido pelo bastão (ou digitado) entra na lista. Se ele for de outro
 *    lote que a maioria da lista, a faixa do topo fica laranja, o bastão dá 2 bipes e a linha
 *    fica destacada (pode ser animal misturado);
 *  - lote ou pasto inteiro: a lista já vem com todos da origem. O bastão vira conferência
 *    (opcional): cada animal lido ganha o ✓ e o contador mostra quem falta. Animal de fora da
 *    origem dá aviso laranja e só entra se o peão tocar em "Incluir".
 * Depois: escolhe o lote e/ou pasto de destino e confirma UMA vez. Com conferência pela metade,
 * escolhe também se vão só os conferidos ou todos.
 * O app move um por um pelo mesmo caminho da edição do animal ([onMover] chama o moverVarios
 * do ViewModel: base + "Transferência" no histórico) e mostra o resultado, com "Tentar de novo".
 */
@Composable
fun MoverVariosScreen(
    animais: List<Animal>,
    nomesLotes: List<String>,
    nomesPastos: List<String>,
    bastao: BastaoBluetooth?,
    online: Boolean,
    onMover: (
        animais: List<Animal>,
        destino: DestinoMover,
        aoAndar: (Int, Int) -> Unit,
        aoTerminar: (ResultadoMoverVarios) -> Unit
    ) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbar = remember { SnackbarHostState() }
    val escopo = rememberCoroutineScope()
    var etapa by rememberSaveable { mutableStateOf(EtapaMover.LEITURA) }
    // só os códigos lidos ficam guardados: a lista é refeita com o cadastro atual
    var codigos by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var brincoManual by rememberSaveable { mutableStateOf("") }
    // origem (lote/pasto inteiro); null = lista montada na mão
    var origemTipo by rememberSaveable { mutableStateOf<String?>(null) }
    var origemNome by rememberSaveable { mutableStateOf<String?>(null) }
    var removidos by rememberSaveable { mutableStateOf<List<Long>>(emptyList()) }
    var incluidos by rememberSaveable { mutableStateOf<List<Long>>(emptyList()) }
    var soConferidos by rememberSaveable { mutableStateOf(true) }
    // destino
    var lote by rememberSaveable { mutableStateOf<String?>(null) }
    var pasto by rememberSaveable { mutableStateOf<String?>(null) }
    var ultima by remember { mutableStateOf<LeituraMover?>(null) }
    var progresso by remember { mutableStateOf(0 to 0) }
    var resultado by remember { mutableStateOf<ResultadoMoverVarios?>(null) }

    val origem = remember(origemTipo, origemNome) {
        val t = origemTipo
        val n = origemNome
        if (t != null && n != null) OrigemMover(TipoOrigem.valueOf(t), n) else null
    }
    val selecao = remember(animais, codigos, origem, removidos, incluidos) {
        montarSelecaoMover(animais, codigos, origem, removidos.toSet(), incluidos.toSet())
    }
    val destino = DestinoMover(lote, pasto)

    fun avisar(texto: String) {
        escopo.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(texto)
        }
    }

    fun registrarLeitura(codigo: String) {
        val limpo = codigo.trim()
        if (limpo.isEmpty()) return
        if (etapa != EtapaMover.LEITURA && etapa != EtapaMover.DESTINO) return
        // classifica contra a lista ANTES da leitura entrar
        val leitura = classificarLeituraMover(animais, selecao, limpo, removidos.toSet())
        ultima = leitura
        codigos = ArrayList(codigos + limpo)
        if (etapa == EtapaMover.DESTINO) {
            // na tela de destino a faixa não aparece: avisa por baixo
            when (leitura.tipo) {
                TipoLeituraMover.ADICIONADO -> avisar("Brinco ${leitura.rotulo} entrou na lista.")
                TipoLeituraMover.OUTRO_LOTE ->
                    avisar("Atenção: brinco ${leitura.rotulo} é do lote ${leitura.animal?.lote?.trim().orEmpty()} e entrou na lista.")
                TipoLeituraMover.CONFERIDO -> avisar("Brinco ${leitura.rotulo} conferido.")
                TipoLeituraMover.FORA_DA_ORIGEM, TipoLeituraMover.TIRADO ->
                    avisar("Brinco ${leitura.rotulo} não está na lista. Volte para incluir.")
                TipoLeituraMover.NAO_CADASTRADO -> avisar("Código $limpo não está cadastrado.")
                TipoLeituraMover.REPETIDO -> Unit
            }
        }
    }

    fun tirar(animal: Animal) {
        if (origem == null) {
            codigos = removerDaSelecao(animais, codigos, animal)
        } else {
            removidos = ArrayList((removidos + animal.id).distinct())
            incluidos = ArrayList(incluidos - animal.id)
        }
        if (ultima?.animal?.id == animal.id) ultima = null
    }

    fun incluir(animal: Animal) {
        removidos = ArrayList(removidos - animal.id)
        if (origem != null && !origem.contem(animal)) incluidos = ArrayList((incluidos + animal.id).distinct())
        // a leitura que gerou o aviso passa a contar como conferida
        ultima = ultima?.let { if (it.animal?.id == animal.id) it.copy(tipo = TipoLeituraMover.CONFERIDO) else it }
    }

    fun escolherOrigem(nova: OrigemMover?) {
        origemTipo = nova?.tipo?.name
        origemNome = nova?.nome
        codigos = emptyList(); removidos = emptyList(); incluidos = emptyList()
        soConferidos = true; ultima = null
        etapa = EtapaMover.LEITURA
    }

    fun executar(lista: List<Animal>) {
        if (lista.isEmpty() || destino.vazio) return
        etapa = EtapaMover.MOVENDO
        progresso = 0 to lista.size
        onMover(
            lista,
            destino,
            { feitos, total -> progresso = feitos to total },
            { r -> resultado = r; etapa = EtapaMover.RESULTADO }
        )
    }

    fun recomecar() {
        escolherOrigem(null)
        brincoManual = ""; lote = null; pasto = null; resultado = null
    }

    // Girou a tela no meio/fim da transferência: progresso e resultado se perdem (o ViewModel
    // termina o trabalho mesmo assim). Volta ao destino com a mesma lista: quem já foi movido
    // aparece como "já está lá".
    LaunchedEffect(Unit) {
        if ((etapa == EtapaMover.MOVENDO || etapa == EtapaMover.RESULTADO) && resultado == null) {
            etapa = EtapaMover.DESTINO
        }
    }

    // Durante a transferência não deixa sair pela seta do sistema (o peão perderia o resultado)
    BackHandler(enabled = etapa == EtapaMover.MOVENDO) { }
    BackHandler(enabled = etapa == EtapaMover.DESTINO || etapa == EtapaMover.ORIGEM) { etapa = EtapaMover.LEITURA }

    // Bastão: leitura "normal" = 1 bipe; outro lote, fora da origem ou sem cadastro = 2 bipes
    OuvirBastao(
        bastao = bastao,
        jaCadastrado = { codigo -> classificarLeituraMover(animais, selecao, codigo, removidos.toSet()).tipo.ok }
    ) { codigo -> registrarLeitura(codigo) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CabecalhoManejo(
                titulo = "Mover animais",
                subtitulo = when (etapa) {
                    EtapaMover.LEITURA -> origem?.let { "Todo o ${it.descricao}" } ?: "Passe o bastão"
                    EtapaMover.ORIGEM -> "Lote ou pasto inteiro"
                    EtapaMover.DESTINO -> "Escolha o destino"
                    EtapaMover.MOVENDO -> "Movendo…"
                    EtapaMover.RESULTADO -> "Pronto"
                },
                aplicados = selecao.animais.size,
                onVoltar = { if (etapa != EtapaMover.MOVENDO) onVoltar() },
                rotuloContador = "animais"
            )
        }
    ) { padding ->
        val mod = Modifier.padding(padding)
        when (etapa) {
            EtapaMover.LEITURA -> Lendo(
                selecao = selecao,
                ultima = ultima,
                brincoManual = brincoManual,
                onBrincoManual = { brincoManual = it.filterNot { c -> c.isWhitespace() } },
                onAdicionarManual = {
                    registrarLeitura(brincoManual)
                    brincoManual = ""
                },
                onTirar = ::tirar,
                onIncluir = ::incluir,
                onLimparNaoCadastrados = {
                    codigos = codigos.filter { acharAnimalPorCodigo(animais, it) != null }
                },
                onZerar = { codigos = emptyList(); ultima = null },
                onEscolherOrigem = { etapa = EtapaMover.ORIGEM },
                onMontarNaMao = { escolherOrigem(null) },
                onContinuar = { etapa = EtapaMover.DESTINO },
                modifier = mod
            )

            EtapaMover.ORIGEM -> EscolherOrigem(
                rebanho = animais,
                nomesLotes = nomesLotes,
                nomesPastos = nomesPastos,
                onEscolher = { escolherOrigem(it) },
                onCancelar = { etapa = EtapaMover.LEITURA },
                modifier = mod
            )

            EtapaMover.DESTINO -> EscolherDestino(
                selecao = selecao,
                rebanho = animais,
                nomesLotes = nomesLotes,
                nomesPastos = nomesPastos,
                lote = lote,
                pasto = pasto,
                soConferidos = soConferidos,
                online = online,
                onLote = { lote = it },
                onPasto = { pasto = it },
                onSoConferidos = { soConferidos = it },
                onConfirmar = { executar(selecao.paraMover(soConferidos)) },
                onVoltarLeitura = { etapa = EtapaMover.LEITURA },
                modifier = mod
            )

            EtapaMover.MOVENDO -> Movendo(progresso.first, progresso.second, destino, mod)

            EtapaMover.RESULTADO -> resultado?.let { r ->
                Resultado(
                    resultado = r,
                    destino = destino,
                    onTentarDeNovo = { executar(r.falhas.map { it.animal }) },
                    onNovaLeitura = ::recomecar,
                    onConcluir = onVoltar,
                    modifier = mod
                )
            }
        }
    }
}

// ============================================================ 1. leitura / conferência

@Composable
private fun Lendo(
    selecao: SelecaoMover,
    ultima: LeituraMover?,
    brincoManual: String,
    onBrincoManual: (String) -> Unit,
    onAdicionarManual: () -> Unit,
    onTirar: (Animal) -> Unit,
    onIncluir: (Animal) -> Unit,
    onLimparNaoCadastrados: () -> Unit,
    onZerar: () -> Unit,
    onEscolherOrigem: () -> Unit,
    onMontarNaMao: () -> Unit,
    onContinuar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val origem = selecao.origem
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // retorno da última leitura: é o que o peão olha primeiro
        if (ultima != null) {
            item(key = "ultima") { FaixaUltimaLeitura(ultima, selecao, onTirar, onIncluir) }
        }

        item(key = "contador") {
            if (origem == null) ContadorNaMao(selecao, onEscolherOrigem)
            else ContadorOrigem(selecao, origem, onMontarNaMao)
        }

        item(key = "continuar") {
            Button(
                onClick = onContinuar,
                enabled = selecao.animais.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), // grande: luva
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
            ) {
                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(22.dp))
                Text("  Escolher destino (${selecao.animais.size})", style = MaterialTheme.typography.titleSmall)
            }
        }

        item(key = "manual") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (origem == null) "Sem bastão? Digite o brinco" else "Conferir sem bastão: digite o brinco",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = brincoManual,
                        onValueChange = onBrincoManual,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Brinco") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (brincoManual.isNotBlank()) onAdicionarManual() }),
                        colors = gestbovFieldColors()
                    )
                    Button(
                        onClick = onAdicionarManual,
                        enabled = brincoManual.isNotBlank(),
                        modifier = Modifier.heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                    ) { Text(if (origem == null) "Adicionar" else "Conferir") }
                }
            }
        }

        if (selecao.naoCadastrados.isNotEmpty()) {
            item(key = "semcadastro") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DangerBg, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = DangerText, modifier = Modifier.size(22.dp))
                        Text(
                            "  Sem cadastro (${selecao.naoCadastrados.size}): não serão movidos",
                            style = MaterialTheme.typography.titleSmall,
                            color = DangerText
                        )
                    }
                    Text(selecao.naoCadastrados.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = DangerText)
                    TextButton(onClick = onLimparNaoCadastrados) { Text("Tirar do aviso", color = DangerText) }
                }
            }
        }

        items(selecao.animais, key = { it.id }) { animal ->
            LinhaAnimal(
                animal = animal,
                destaque = when {
                    !selecao.foraDoGrupo(animal) -> null
                    origem != null -> "Incluído de fora (${ondeEsta(animal)})"
                    else -> "Outro lote: ${ondeEsta(animal)} (a maioria é do lote ${selecao.loteReferencia})"
                },
                conferido = if (origem == null) null else animal.id in selecao.conferidos,
                onTirar = { onTirar(animal) },
                // conferido sobe para o topo deslizando (dá para ver o movimento)
                modifier = Modifier.animateItem()
            )
        }

        val temLeitura = if (origem == null) !selecao.vazia
        else selecao.conferidos.isNotEmpty() || selecao.naoCadastrados.isNotEmpty()
        if (temLeitura) {
            item(key = "zerar") {
                TextButton(onClick = onZerar) {
                    Text(if (origem == null) "Zerar leituras" else "Zerar conferência", color = TextSecondary)
                }
            }
        }
    }
}

/** Cores, ícone e textos da faixa da última leitura. */
private class VisualFaixa(
    val fundo: Color,
    val cor: Color,
    val icone: ImageVector,
    val titulo: String,
    val texto: String
)

/**
 * Faixa grande com o resultado da última leitura:
 * verde = tudo certo; laranja = outro lote / fora da origem (com ação); vermelha = sem cadastro;
 * cinza = já estava na lista.
 */
@Composable
private fun FaixaUltimaLeitura(
    l: LeituraMover,
    selecao: SelecaoMover,
    onTirar: (Animal) -> Unit,
    onIncluir: (Animal) -> Unit
) {
    val animal = l.animal
    val onde = animal?.let { ondeEsta(it) }.orEmpty()
    val v = when (l.tipo) {
        TipoLeituraMover.ADICIONADO ->
            VisualFaixa(SuccessBg, SuccessText, Icons.Outlined.CheckCircle, "Brinco ${l.rotulo} entrou", onde)
        TipoLeituraMover.CONFERIDO ->
            VisualFaixa(
                SuccessBg, SuccessText, Icons.Outlined.CheckCircle, "Brinco ${l.rotulo} conferido",
                "${selecao.conferidos.size} de ${selecao.animais.size} conferidos"
            )
        TipoLeituraMover.REPETIDO ->
            VisualFaixa(SageSurface, TextPrimary, Icons.Outlined.CheckCircle, "Brinco ${l.rotulo} já estava na lista", onde)
        TipoLeituraMover.OUTRO_LOTE ->
            VisualFaixa(
                WarningBg, WarningText, Icons.Outlined.WarningAmber, "ANIMAL DE OUTRO LOTE",
                "Brinco ${l.rotulo} é do lote ${animal?.lote?.trim().orEmpty().ifBlank { "—" }}; " +
                        "os outros da lista são do ${l.referencia}. Entrou na lista mesmo assim."
            )
        TipoLeituraMover.FORA_DA_ORIGEM ->
            VisualFaixa(
                WarningBg, WarningText, Icons.Outlined.WarningAmber, "NÃO É DO ${l.referencia.orEmpty().uppercase()}",
                "Brinco ${l.rotulo} está no $onde. Não entrou na lista."
            )
        TipoLeituraMover.TIRADO ->
            VisualFaixa(
                WarningBg, WarningText, Icons.Outlined.WarningAmber, "ANIMAL TIRADO DA LISTA",
                "Brinco ${l.rotulo} é do ${l.referencia}, mas você tirou ele da lista."
            )
        TipoLeituraMover.NAO_CADASTRADO ->
            VisualFaixa(
                DangerBg, DangerText, Icons.Outlined.ErrorOutline, "ANIMAL NÃO CADASTRADO",
                "Código ${l.codigo} não é de nenhum animal do rebanho."
            )
    }
    val forma = RoundedCornerShape(20.dp)
    val alerta = !l.tipo.ok
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(v.fundo, forma)
            .then(if (alerta) Modifier.border(2.dp, v.cor, forma) else Modifier)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(v.icone, contentDescription = null, tint = v.cor, modifier = Modifier.size(36.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                v.titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (alerta) FontWeight.Bold else FontWeight.SemiBold,
                color = v.cor
            )
            if (v.texto.isNotBlank()) Text(v.texto, style = MaterialTheme.typography.bodyMedium, color = v.cor)
            if (animal != null) {
                when (l.tipo) {
                    TipoLeituraMover.OUTRO_LOTE ->
                        BotaoFaixa("Tirar da lista", Icons.Outlined.Close) { onTirar(animal) }
                    TipoLeituraMover.FORA_DA_ORIGEM ->
                        BotaoFaixa("Incluir na transferência", Icons.Outlined.SwapHoriz) { onIncluir(animal) }
                    TipoLeituraMover.TIRADO ->
                        BotaoFaixa("Voltar para a lista", Icons.Outlined.SwapHoriz) { onIncluir(animal) }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun BotaoFaixa(texto: String, icone: ImageVector, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
    ) {
        Icon(icone, contentDescription = null, modifier = Modifier.size(20.dp))
        Text("  $texto", style = MaterialTheme.typography.labelLarge)
    }
}

/** Lista na mão: quantos e, se houver, quantos são de outro lote. */
@Composable
private fun ContadorNaMao(selecao: SelecaoMover, onEscolherOrigem: () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageSurface, forma)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = when (selecao.animais.size) {
                0 -> "Passe o bastão no primeiro animal"
                1 -> "1 animal na lista"
                else -> "${selecao.animais.size} animais na lista"
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        val fora = selecao.qtdForaDoGrupo
        Text(
            text = when {
                selecao.animais.isEmpty() ->
                    "Cada animal lido entra na lista. Depois você escolhe o lote e/ou o pasto de destino e confirma uma vez só."
                fora > 0 -> "⚠ $fora de outro lote (a maioria é do lote ${selecao.loteReferencia})."
                selecao.loteReferencia != null -> "Todos do lote ${selecao.loteReferencia}."
                else -> "Animais sem lote."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (fora > 0) WarningText else TextSecondary
        )
        if (selecao.animais.isEmpty()) {
            // nada lido ainda: oferece o lote/pasto inteiro
            OutlinedButton(
                onClick = onEscolherOrigem,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.Groups, contentDescription = null, tint = AccentText, modifier = Modifier.size(22.dp))
                Text("  Mover um lote ou pasto inteiro", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            }
        }
    }
}

/** Lote/pasto inteiro: total, conferência (opcional) e quem falta conferir. */
@Composable
private fun ContadorOrigem(selecao: SelecaoMover, origem: OrigemMover, onMontarNaMao: () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    val total = selecao.animais.size
    val conferidos = selecao.conferidos.size
    val faltam = selecao.faltamConferir
    val completo = total > 0 && faltam.isEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Todo o ${origem.descricao}", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
        Text(
            text = if (total == 1) "1 animal" else "$total animais",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = when {
                total == 0 -> "Nenhum animal neste ${if (origem.tipo == TipoOrigem.LOTE) "lote" else "pasto"}."
                conferidos == 0 -> "Conferência opcional: passe o bastão nos animais do curral para marcar quem está aqui."
                completo -> "✓ Todos os $total conferidos."
                else -> "Conferidos $conferidos de $total · faltam: ${textoFaltantes(faltam.map { it.brinco })}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                completo -> SuccessText
                conferidos > 0 -> WarningText
                else -> TextSecondary
            }
        )
        if (total > 0 && conferidos > 0) {
            LinearProgressIndicator(
                progress = { conferidos.toFloat() / total },
                modifier = Modifier.fillMaxWidth().heightIn(min = 8.dp),
                color = if (completo) SuccessText else PrimaryGreen
            )
        }
        TextButton(onClick = onMontarNaMao) { Text("Montar a lista na mão", color = AccentText) }
    }
}

@Composable
private fun LinhaAnimal(
    animal: Animal,
    destaque: String?,
    conferido: Boolean?,
    onTirar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (destaque != null) WarningBg else Surface, forma)
            .border(if (destaque != null) 2.dp else 1.dp, if (destaque != null) WarningText else Border, forma)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            destaque != null -> Icon(Icons.Outlined.WarningAmber, contentDescription = "Atenção", tint = WarningText, modifier = Modifier.size(24.dp))
            conferido == true -> Icon(Icons.Outlined.CheckCircle, contentDescription = "Conferido", tint = SuccessText, modifier = Modifier.size(24.dp))
            conferido == false -> Icon(Icons.Outlined.RadioButtonUnchecked, contentDescription = "Não conferido", tint = TextSecondary, modifier = Modifier.size(24.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(animal.brinco, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
            Text(
                destaque ?: ondeEsta(animal),
                style = MaterialTheme.typography.bodySmall,
                color = if (destaque != null) WarningText else TextSecondary
            )
        }
        IconButton(onClick = onTirar, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Outlined.Close, contentDescription = "Tirar brinco ${animal.brinco} da lista", tint = TextSecondary)
        }
    }
}

private fun ondeEsta(a: Animal): String =
    "lote ${a.lote.trim().ifBlank { "—" }} · pasto ${a.pasto.trim().ifBlank { "—" }}"

/** "1033, 1041 e mais 7". */
private fun textoFaltantes(faltam: List<String>): String =
    if (faltam.size <= MAXIMO_FALTANTES_NO_TEXTO) faltam.joinToString(", ")
    else faltam.take(MAXIMO_FALTANTES_NO_TEXTO).joinToString(", ") +
            " e mais ${faltam.size - MAXIMO_FALTANTES_NO_TEXTO}"

// ============================================================ 1b. escolher a origem

@Composable
private fun EscolherOrigem(
    rebanho: List<Animal>,
    nomesLotes: List<String>,
    nomesPastos: List<String>,
    onEscolher: (OrigemMover) -> Unit,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val porLote = remember(rebanho) { rebanho.groupingBy { it.lote.trim().lowercase() }.eachCount() }
    val porPasto = remember(rebanho) { rebanho.groupingBy { it.pasto.trim().lowercase() }.eachCount() }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("De onde saem os animais?", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    "Todos os animais do lote ou do pasto entram na lista. Se quiser, confira no curral com o bastão antes de mover.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        item { TituloSecao("Lotes") }
        if (nomesLotes.isEmpty()) {
            item { Text("Nenhum lote cadastrado.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
        }
        items(nomesLotes, key = { "ol_" + it.lowercase() }) { nome ->
            OpcaoDestino(nome, qtdTexto(porLote[nome.trim().lowercase()] ?: 0), false) {
                onEscolher(OrigemMover(TipoOrigem.LOTE, nome))
            }
        }
        item { TituloSecao("Pastos", Modifier.padding(top = 12.dp)) }
        if (nomesPastos.isEmpty()) {
            item { Text("Nenhum pasto cadastrado.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
        }
        items(nomesPastos, key = { "op_" + it.lowercase() }) { nome ->
            OpcaoDestino(nome, qtdTexto(porPasto[nome.trim().lowercase()] ?: 0), false) {
                onEscolher(OrigemMover(TipoOrigem.PASTO, nome))
            }
        }
        item { TextButton(onClick = onCancelar) { Text("Voltar", color = AccentText) } }
    }
}

// ============================================================ 2. destino

@Composable
private fun EscolherDestino(
    selecao: SelecaoMover,
    rebanho: List<Animal>,
    nomesLotes: List<String>,
    nomesPastos: List<String>,
    lote: String?,
    pasto: String?,
    soConferidos: Boolean,
    online: Boolean,
    onLote: (String?) -> Unit,
    onPasto: (String?) -> Unit,
    onSoConferidos: (Boolean) -> Unit,
    onConfirmar: () -> Unit,
    onVoltarLeitura: () -> Unit,
    modifier: Modifier = Modifier
) {
    val destino = DestinoMover(lote, pasto)
    val lista = selecao.paraMover(soConferidos)
    val jaEstao = lista.count { it.jaEstaNoDestino(destino) }
    val aMover = lista.size - jaEstao
    val origem = selecao.origem
    val fora = selecao.qtdForaDoGrupo
    // quantos animais cada lote/pasto tem hoje
    val porLote = remember(rebanho) { rebanho.groupingBy { it.lote.trim().lowercase() }.eachCount() }
    val porPasto = remember(rebanho) { rebanho.groupingBy { it.pasto.trim().lowercase() }.eachCount() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!online) {
            item { AvisoLaranja("Sem internet: animais que já estão na base não podem ser movidos agora.") }
        }

        // conferência pela metade: quem vai?
        if (origem != null && selecao.conferenciaParcial) {
            val faltam = selecao.faltamConferir.size
            item { TituloSecao("Quem vai?") }
            item {
                OpcaoDestino("Só os conferidos", qtdTexto(selecao.conferidos.size), soConferidos) { onSoConferidos(true) }
            }
            item {
                OpcaoDestino("Todos do ${origem.descricao}", qtdTexto(selecao.animais.size), !soConferidos) { onSoConferidos(false) }
            }
            if (!soConferidos) {
                item {
                    Text(
                        "${qtdTexto(faltam)} não ${if (faltam == 1) "passou" else "passaram"} pelo bastão e vão junto.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarningText
                    )
                }
            }
        }

        if (fora > 0) {
            item {
                AvisoLaranja(
                    if (origem == null) "⚠ ${qtdTexto(fora)} da lista ${if (fora == 1) "é" else "são"} de outro lote."
                    else "⚠ ${qtdTexto(fora)} de fora do ${origem.descricao} na lista."
                )
            }
        }

        item { TituloSecao("Lote de destino", Modifier.padding(top = 4.dp)) }
        item { OpcaoDestino("Não mudar o lote", null, lote == null) { onLote(null) } }
        items(nomesLotes, key = { "l_" + it.lowercase() }) { nome ->
            OpcaoDestino(nome, qtdTexto(porLote[nome.trim().lowercase()] ?: 0), lote.equals(nome, true)) { onLote(nome) }
        }

        item { TituloSecao("Pasto de destino", Modifier.padding(top = 12.dp)) }
        item { OpcaoDestino("Não mudar o pasto", null, pasto == null) { onPasto(null) } }
        items(nomesPastos, key = { "p_" + it.lowercase() }) { nome ->
            OpcaoDestino(nome, qtdTexto(porPasto[nome.trim().lowercase()] ?: 0), pasto.equals(nome, true)) { onPasto(nome) }
        }
        if (nomesPastos.isEmpty()) {
            item { Text("Nenhum pasto cadastrado.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
        }

        // resumo + confirmação única
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .background(SageSurface, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = when {
                        destino.vazio -> "Escolha o lote, o pasto ou os dois."
                        aMover == 0 -> "Todos já estão em ${destino.descricao()}."
                        else -> "Mover ${qtdTexto(aMover)} para ${destino.descricao()}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                if (!destino.vazio && jaEstao > 0 && aMover > 0) {
                    Text(
                        "${qtdTexto(jaEstao)} já ${if (jaEstao == 1) "está" else "estão"} lá e não muda${if (jaEstao == 1) "" else "m"}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Button(
                    onClick = onConfirmar,
                    enabled = !destino.vazio && aMover > 0,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                    Text("  Confirmar transferência", style = MaterialTheme.typography.titleSmall)
                }
                TextButton(onClick = onVoltarLeitura) {
                    Text(
                        if (origem == null) "Voltar e ler mais animais" else "Voltar para a conferência",
                        color = AccentText
                    )
                }
            }
        }
    }
}

@Composable
private fun AvisoLaranja(texto: String) {
    Text(
        texto,
        modifier = Modifier
            .fillMaxWidth()
            .background(WarningBg, RoundedCornerShape(14.dp))
            .padding(14.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = WarningText
    )
}

@Composable
private fun OpcaoDestino(texto: String, detalhe: String?, selecionado: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (selecionado) Modifier.border(2.dp, PrimaryGreen, forma) else Modifier),
        shape = forma,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selecionado) SuccessBg else Surface
        )
    ) {
        if (selecionado) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SuccessText, modifier = Modifier.size(20.dp))
            Text(" ")
        }
        Text(
            text = texto,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = if (selecionado) SuccessText else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (detalhe != null) {
            Text(detalhe, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

private fun qtdTexto(n: Int) = if (n == 1) "1 animal" else "$n animais"

// ============================================================ 3. movendo / resultado

@Composable
private fun Movendo(feitos: Int, total: Int, destino: DestinoMover, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Movendo $feitos de $total…", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else feitos.toFloat() / total },
            modifier = Modifier.fillMaxWidth().heightIn(min = 10.dp),
            color = PrimaryGreen
        )
        Text(
            "Para ${destino.descricao()}. Não feche o app até terminar.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun Resultado(
    resultado: ResultadoMoverVarios,
    destino: DestinoMover,
    onTentarDeNovo: () -> Unit,
    onNovaLeitura: () -> Unit,
    onConcluir: () -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(20.dp)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (resultado.tudoCerto) SuccessBg else WarningBg, forma)
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    if (resultado.tudoCerto) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (resultado.tudoCerto) SuccessText else WarningText,
                    modifier = Modifier.size(36.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val cor = if (resultado.tudoCerto) SuccessText else WarningText
                    Text(
                        "${qtdTexto(resultado.movidos.size)} movido${if (resultado.movidos.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cor
                    )
                    Text("Para ${destino.descricao()}.", style = MaterialTheme.typography.bodyMedium, color = cor)
                    if (resultado.jaEstavam.isNotEmpty()) {
                        Text(
                            "${qtdTexto(resultado.jaEstavam.size)} já estava${if (resultado.jaEstavam.size == 1) "" else "m"} lá.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cor
                        )
                    }
                }
            }
        }

        if (resultado.falhas.isNotEmpty()) {
            item {
                Text("Não foram movidos (${resultado.falhas.size})", style = MaterialTheme.typography.titleMedium, color = DangerText)
            }
            items(resultado.falhas, key = { "x_" + it.animal.id }) { f ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DangerBg, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(f.animal.brinco, style = MaterialTheme.typography.titleSmall, color = DangerText, fontWeight = FontWeight.Bold)
                    Text(f.motivo, style = MaterialTheme.typography.bodySmall, color = DangerText)
                }
            }
            item {
                Button(
                    onClick = onTentarDeNovo,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                ) { Text("Tentar de novo os que falharam", style = MaterialTheme.typography.titleSmall) }
            }
        }

        item {
            OutlinedButton(
                onClick = onNovaLeitura,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Mover outro grupo", style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
        }
        item { TextButton(onClick = onConcluir) { Text("Concluir", color = AccentText) } }
    }
}
