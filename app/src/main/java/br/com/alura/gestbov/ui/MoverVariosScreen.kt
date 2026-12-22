package br.com.alura.gestbov.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.automirrored.outlined.Undo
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
import androidx.compose.runtime.rememberUpdatedState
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
import br.com.alura.gestbov.data.lotePredominante
import br.com.alura.gestbov.data.removerDaSelecao
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.InfoBg
import br.com.alura.gestbov.ui.theme.InfoText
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
import br.com.alura.gestbov.ui.theme.letraGrande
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
    modifier: Modifier = Modifier,
    /** "Desfazer" do resultado: devolve os animais para onde estavam ([ResultadoMoverVarios.anteriores]). */
    onDesfazer: (
        anteriores: List<Animal>,
        aoAndar: (Int, Int) -> Unit,
        aoTerminar: (ResultadoMoverVarios) -> Unit
    ) -> Unit = { _, _, _ -> },
    /** Brinco lido na tela inicial: entra sozinho ao abrir (uma vez). */
    codigoInicial: String? = null,
    onCodigoInicialUsado: () -> Unit = {}
) {
    val snackbar = remember { SnackbarHostState() }
    // o resultado na tela é de um "Desfazer" (muda os textos e esconde o Desfazer/Tentar de novo)
    var desfeito by remember { mutableStateOf(false) }
    var desfazendo by remember { mutableStateOf(false) }
    var confirmarDesfazer by remember { mutableStateOf(false) }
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
    // As funções abaixo chegam às linhas da lista por referência (::alternarConferido...). O
    // Compose pode reaproveitar a referência antiga, que enxergaria a seleção antiga: tocar de
    // novo num conferido conferia outra vez em vez de desmarcar (visto no Samsung). Por isso
    // elas leem sempre a seleção atual.
    val selecaoAtual by rememberUpdatedState(selecao)
    // narrador por voz (só fala se ligado em Configurações)
    val fala = rememberFalaPesagem()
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
        val leitura = classificarLeituraMover(animais, selecaoAtual, limpo, removidos.toSet())
        ultima = leitura
        codigos = ArrayList(codigos + limpo)
        // voz (se ligada): o peão segue passando o bastão sem olhar a tela
        fala.falar(fraseMover(leitura.tipo, leitura.rotulo, leitura.animal?.lote, selecaoAtual.animais.size + 1))
        if (etapa == EtapaMover.DESTINO) {
            // na tela de destino a faixa não aparece: avisa por baixo
            when (leitura.tipo) {
                TipoLeituraMover.ADICIONADO -> avisar("Brinco ${leitura.rotulo} entrou na lista.")
                TipoLeituraMover.OUTRO_LOTE ->
                    avisar("Atenção: brinco ${leitura.rotulo} é do estágio ${leitura.animal?.lote?.trim().orEmpty()} e entrou na lista.")
                TipoLeituraMover.CONFERIDO -> avisar("Brinco ${leitura.rotulo} conferido.")
                TipoLeituraMover.FORA_DA_ORIGEM, TipoLeituraMover.TIRADO ->
                    avisar("Brinco ${leitura.rotulo} não está na lista. Volte para incluir.")
                TipoLeituraMover.NAO_CADASTRADO -> avisar("Código $limpo não está cadastrado.")
                TipoLeituraMover.REPETIDO -> Unit
            }
        }
    }

    /** Conferir sem bastão: tocar no animal da lista marca (ou desmarca) como conferido. */
    fun alternarConferido(animal: Animal) {
        if (animal.id in selecaoAtual.conferidos) {
            codigos = removerDaSelecao(animais, codigos, animal)
            if (ultima?.animal?.id == animal.id) ultima = null
        } else {
            registrarLeitura(animal.brinco)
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
        // o lote/pasto do dia sobe para o topo das listas da próxima vez
        UltimosUsados.usouLote(destino.lote)
        UltimosUsados.usouPasto(destino.pasto)
        desfeito = false
        desfazendo = false
        etapa = EtapaMover.MOVENDO
        progresso = 0 to lista.size
        onMover(
            lista,
            destino,
            { feitos, total -> progresso = feitos to total },
            { r -> resultado = r; etapa = EtapaMover.RESULTADO }
        )
    }

    fun desfazer() {
        val r = resultado ?: return
        if (r.anteriores.isEmpty()) return
        desfazendo = true
        etapa = EtapaMover.MOVENDO
        progresso = 0 to r.anteriores.size
        onDesfazer(
            r.anteriores,
            { feitos, total -> progresso = feitos to total },
            { r2 ->
                resultado = r2; desfeito = true; desfazendo = false; etapa = EtapaMover.RESULTADO
                // desfez: o "último usado" não pode continuar apontando para o lote que foi desfeito
                // (ficava um lote vazio no topo, que a pesagem nem mostra)
                UltimosUsados.usouLote(lotePredominante(r2.movidos))
                r2.movidos.groupingBy { it.pasto.trim() }.eachCount()
                    .filterKeys { it.isNotEmpty() }.maxByOrNull { it.value }?.key
                    ?.let { UltimosUsados.usouPasto(it) }
            }
        )
    }

    fun recomecar() {
        desfeito = false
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
    LaunchedEffect(codigoInicial) {
        val c = codigoInicial
        if (c != null) {
            onCodigoInicialUsado()
            registrarLeitura(c)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CabecalhoManejo(
                titulo = "Mover animais",
                subtitulo = when (etapa) {
                    EtapaMover.LEITURA -> origem?.let { "Todo o ${it.descricao}" } ?: "Passe o bastão"
                    EtapaMover.ORIGEM -> "Estágio ou pasto inteiro"
                    EtapaMover.DESTINO -> "Escolha o destino"
                    EtapaMover.MOVENDO -> "Movendo…"
                    EtapaMover.RESULTADO -> "Pronto"
                },
                // no resultado o contador mostra o que foi feito, não quantos sobraram na origem
                aplicados = if (etapa == EtapaMover.RESULTADO) resultado?.movidos?.size ?: 0 else selecao.animais.size,
                onVoltar = { if (etapa != EtapaMover.MOVENDO) onVoltar() },
                rotuloContador = when {
                    etapa != EtapaMover.RESULTADO -> "animais"
                    desfeito -> "devolvidos"
                    else -> "movidos"
                }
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
                onAlternarConferido = ::alternarConferido,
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

            EtapaMover.MOVENDO -> Movendo(progresso.first, progresso.second, destino, desfazendo, online, mod)

            EtapaMover.RESULTADO -> resultado?.let { r ->
                Resultado(
                    resultado = r,
                    destino = destino,
                    desfeito = desfeito,
                    // tentar de novo os que falharam só faz sentido no "mover" (no desfazer, o
                    // motivo é algo que o app não resolve sozinho)
                    onTentarDeNovo = if (desfeito) null else ({ executar(r.falhas.map { it.animal }) }),
                    onDesfazer = if (!desfeito && r.anteriores.isNotEmpty()) ({ confirmarDesfazer = true }) else null,
                    onNovaLeitura = ::recomecar,
                    onConcluir = onVoltar,
                    modifier = mod
                )
            }
        }
    }

    if (confirmarDesfazer) {
        val n = resultado?.anteriores?.size ?: 0
        AlertDialogPadrao(
            onDismissRequest = { confirmarDesfazer = false },
            title = { Text("Desfazer a transferência?") },
            text = {
                Text(
                    "${qtdTexto(n)} ${if (n == 1) "volta" else "voltam"} para o estágio e o pasto em que " +
                            "${if (n == 1) "estava" else "estavam"} antes. Fica registrado no histórico."
                )
            },
            // botões grandes (de luva): Desfazer em cima, Cancelar embaixo, na largura toda
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { confirmarDesfazer = false; desfazer() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                    ) { Text("Desfazer", style = MaterialTheme.typography.titleSmall) }
                    OutlinedButton(
                        onClick = { confirmarDesfazer = false },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Cancelar", style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
                }
            }
        )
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
    onAlternarConferido: (Animal) -> Unit,
    onLimparNaoCadastrados: () -> Unit,
    onZerar: () -> Unit,
    onEscolherOrigem: () -> Unit,
    onMontarNaMao: () -> Unit,
    onContinuar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val origem = selecao.origem
    LazyColumn(
        // imePadding: com o teclado aberto a lista encolhe e o campo "Brinco" sobe junto
        modifier = modifier.fillMaxSize().imePadding(),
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
                        modifier = Modifier.visivelComTeclado().weight(1f),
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
                    else -> "Outro estágio: ${ondeEsta(animal)} (a maioria é do estágio ${selecao.loteReferencia})"
                },
                conferido = if (origem == null) null else animal.id in selecao.conferidos,
                onTirar = { onTirar(animal) },
                // lote/pasto inteiro: um toque na linha confere o animal (sem bastão)
                onTocar = if (origem != null) ({ onAlternarConferido(animal) }) else null,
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
                WarningBg, WarningText, Icons.Outlined.WarningAmber, "ANIMAL DE OUTRO ESTÁGIO",
                "Brinco ${l.rotulo} é do estágio ${animal?.lote?.trim().orEmpty().ifBlank { "—" }}; " +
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
                    "Cada animal lido entra na lista. Depois você escolhe o estágio e/ou o pasto de destino e confirma uma vez só."
                fora > 0 -> "⚠ $fora de outro estágio (a maioria é do estágio ${selecao.loteReferencia})."
                selecao.loteReferencia != null -> "Todos do estágio ${selecao.loteReferencia}."
                else -> "Animais sem estágio."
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
                Text("  Mover um estágio ou pasto inteiro", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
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
                conferidos == 0 -> "Conferência opcional: passe o bastão (ou toque no animal da lista) para marcar quem está aqui."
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
    modifier: Modifier = Modifier,
    onTocar: (() -> Unit)? = null
) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(forma)
            .then(if (onTocar != null) Modifier.clickable(onClick = onTocar) else Modifier)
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
    "estágio ${a.lote.trim().ifBlank { "—" }} · pasto ${a.pasto.trim().ifBlank { "—" }}"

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
                    "Todos os animais do estágio ou do pasto entram na lista. Se quiser, confira no curral com o bastão antes de mover.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        item { TituloSecao("Estágios") }
        if (nomesLotes.isEmpty()) {
            item { Text("Nenhum estágio cadastrado.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
        }
        items(nomesLotes.comUltimoNoTopo(UltimosUsados.lote), key = { "ol_" + it.lowercase() }) { nome ->
            OpcaoDestino(nome, detalheComUltimo(porLote[nome.trim().lowercase()] ?: 0, ehUltimoUsado(nome, UltimosUsados.lote)), false) {
                UltimosUsados.usouLote(nome)
                onEscolher(OrigemMover(TipoOrigem.LOTE, nome))
            }
        }
        item { TituloSecao("Pastos", Modifier.padding(top = 12.dp)) }
        if (nomesPastos.isEmpty()) {
            item { Text("Nenhum pasto cadastrado.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
        }
        items(nomesPastos.comUltimoNoTopo(UltimosUsados.pasto), key = { "op_" + it.lowercase() }) { nome ->
            OpcaoDestino(nome, detalheComUltimo(porPasto[nome.trim().lowercase()] ?: 0, ehUltimoUsado(nome, UltimosUsados.pasto)), false) {
                UltimosUsados.usouPasto(nome)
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
            item {
                AvisoTranquilo(
                    "Sem internet, pode mover normalmente. Fica salvo no celular e vai para a base " +
                            "sozinho quando o sinal voltar."
                )
            }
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
                    if (origem == null) "⚠ ${qtdTexto(fora)} da lista ${if (fora == 1) "é" else "são"} de outro estágio."
                    else "⚠ ${qtdTexto(fora)} de fora do ${origem.descricao} na lista."
                )
            }
        }

        item { TituloSecao("Estágio de destino", Modifier.padding(top = 4.dp)) }
        item { OpcaoDestino("Não mudar o estágio", null, lote == null) { onLote(null) } }
        items(nomesLotes.comUltimoNoTopo(UltimosUsados.lote), key = { "l_" + it.lowercase() }) { nome ->
            OpcaoDestino(
                nome,
                detalheComUltimo(porLote[nome.trim().lowercase()] ?: 0, ehUltimoUsado(nome, UltimosUsados.lote)),
                lote.equals(nome, true)
            ) { onLote(nome) }
        }

        item { TituloSecao("Pasto de destino", Modifier.padding(top = 12.dp)) }
        item { OpcaoDestino("Não mudar o pasto", null, pasto == null) { onPasto(null) } }
        items(nomesPastos.comUltimoNoTopo(UltimosUsados.pasto), key = { "p_" + it.lowercase() }) { nome ->
            OpcaoDestino(
                nome,
                detalheComUltimo(porPasto[nome.trim().lowercase()] ?: 0, ehUltimoUsado(nome, UltimosUsados.pasto)),
                pasto.equals(nome, true)
            ) { onPasto(nome) }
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
                        destino.vazio -> "Escolha o estágio, o pasto ou os dois."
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

/**
 * Aviso de que está tudo bem (sem internet não é erro): azul, com o ícone da nuvem.
 * Antes era laranja e o peão lia como "deu errado".
 */
@Composable
private fun AvisoTranquilo(texto: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(InfoBg, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Outlined.CloudUpload, contentDescription = null, tint = InfoText, modifier = Modifier.size(24.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = InfoText)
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
        // letra grande: o detalhe ("último usado · 11 animais") desce para baixo do nome;
        // lado a lado ele cortava o nome do lote ("TESTE …")
        if (letraGrande() && detalhe != null) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = texto,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selecionado) SuccessText else TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(detalhe, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        } else {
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
}

private fun qtdTexto(n: Int) = if (n == 1) "1 animal" else "$n animais"

/** "12 animais" ou "último usado · 12 animais". */
private fun detalheComUltimo(qtd: Int, ultimo: Boolean) =
    if (ultimo) "último usado · ${qtdTexto(qtd)}" else qtdTexto(qtd)

// ============================================================ 3. movendo / resultado

@Composable
private fun Movendo(
    feitos: Int,
    total: Int,
    destino: DestinoMover,
    desfazendo: Boolean,
    online: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // gravar no celular é instantâneo; com internet, o fim é o envio para a base
        Text(
            text = when {
                feitos >= total && online -> "Enviando para a base…"
                desfazendo -> "Desfazendo $feitos de $total…"
                else -> "Movendo $feitos de $total…"
            },
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else feitos.toFloat() / total },
            modifier = Modifier.fillMaxWidth().heightIn(min = 10.dp),
            color = PrimaryGreen
        )
        Text(
            if (desfazendo) "Voltando para o estágio e o pasto de antes. Não feche o app até terminar."
            else "Para ${destino.descricao()}. Não feche o app até terminar.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun Resultado(
    resultado: ResultadoMoverVarios,
    destino: DestinoMover,
    desfeito: Boolean,
    onTentarDeNovo: (() -> Unit)?,
    onDesfazer: (() -> Unit)?,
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
                    val n = resultado.movidos.size
                    Text(
                        if (desfeito) "${qtdTexto(n)} devolvido${if (n == 1) "" else "s"}"
                        else "${qtdTexto(n)} movido${if (n == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cor
                    )
                    Text(
                        if (desfeito) "Voltaram para o estágio e o pasto de antes."
                        else "Para ${destino.descricao()}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cor
                    )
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

        // sem internet: já valeu no celular, falta subir
        if (resultado.aguardandoEnvio > 0) {
            item {
                AvisoTranquilo(
                    "Salvo no celular. Vai para a base sozinho quando o sinal voltar, " +
                            "não precisa fazer nada."
                )
            }
        }

        if (onDesfazer != null) {
            item {
                OutlinedButton(
                    onClick = onDesfazer,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, tint = AccentText, modifier = Modifier.size(20.dp))
                    Text("  Desfazer: voltar todos para onde estavam", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
            }
        }

        if (resultado.falhas.isNotEmpty()) {
            item {
                Text((if (desfeito) "Não voltaram" else "Não foram movidos") + " (${resultado.falhas.size})", style = MaterialTheme.typography.titleMedium, color = DangerText)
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
            if (onTentarDeNovo != null) item {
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
