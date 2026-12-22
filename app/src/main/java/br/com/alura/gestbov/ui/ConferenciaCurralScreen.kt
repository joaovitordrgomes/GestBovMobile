package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.ConferenciaCurral
import br.com.alura.gestbov.data.LeituraCurral
import br.com.alura.gestbov.data.ResultadoLeitura
import br.com.alura.gestbov.data.classificarLeitura
import br.com.alura.gestbov.data.conferirCurral
import br.com.alura.gestbov.data.lotesParaPesagem
import br.com.alura.gestbov.data.textoWhatsAppForaDoLote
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
import br.com.alura.gestbov.ui.theme.WarningText
import kotlinx.coroutines.launch

/** Quantos brincos que faltam aparecem no texto (o resto vira "e mais N"). */
private const val MAXIMO_FALTANTES_NO_TEXTO = 12

/**
 * Conferência no curral, para achar animal que fugiu de um lote e se misturou com outro.
 *
 * 1) O peão escolhe o lote-alvo, entre os lotes já cadastrados na base ([nomesLotes]).
 * 2) Passa o bastão em cada animal (ou digita o brinco). Cada leitura é comparada com o lote
 *    do cadastro; animal de outro lote, sem lote ou sem cadastro dispara um aviso grande no
 *    topo, bipe duplo e vibração dupla (dá para perceber sem olhar a tela).
 * 3) A lista embaixo mostra tudo que está fora do lote e quem do lote ainda não foi lido.
 * 4) Animal de outro lote ou sem lote ganha o botão "Mover para o lote X", na faixa de aviso e
 *    na lista. Ele usa a mesma transferência da edição do animal ([onMoverParaLote] chama o
 *    salvarEdicao do ViewModel: atualiza a base e registra a transferência no histórico).
 *    Movido, o animal passa a contar como lido do lote. Código sem cadastro não tem o que mover.
 * 5) "Enviar lista por WhatsApp" manda o "Fora do lote" no mesmo formato do resumo do dia.
 *
 * Fora a transferência, nada é gravado. As leituras ficam na tela (sobrevivem à rotação).
 *
 * [onMoverParaLote] recebe o animal, o lote de destino e um retorno que devolve null se deu
 * certo ou a mensagem de erro (o mesmo contrato do salvarEdicao).
 */
@Composable
fun ConferenciaCurralScreen(
    animais: List<Animal>,
    nomesLotes: List<String>,
    bastao: BastaoBluetooth?,
    onMoverParaLote: (animal: Animal, lote: String, aoTerminar: (String?) -> Unit) -> Unit,
    fazenda: String?,
    usuario: String?,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contexto = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val escopo = rememberCoroutineScope()
    // animais com a transferência em andamento: o botão fica travado (evita toque duplo)
    var movendo by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var lote by rememberSaveable { mutableStateOf<String?>(null) }
    // só os códigos lidos ficam guardados: a classificação é refeita com o cadastro atual
    var codigos by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var brincoManual by rememberSaveable { mutableStateOf("") }

    // narrador por voz (só fala se ligado em Configurações)
    val fala = rememberFalaPesagem()

    fun registrarLeitura(codigo: String) {
        val limpo = codigo.trim()
        val alvo = lote
        if (alvo == null || limpo.isEmpty()) return
        val antes = conferirCurral(animais, alvo, codigos).leituras.size
        codigos = ArrayList(codigos + limpo)
        val depois = conferirCurral(animais, alvo, codigos)
        fala.falar(
            fraseConferencia(
                classificarLeitura(animais, alvo, limpo),
                repetido = depois.leituras.size == antes,
                faltam = depois.faltam.size
            )
        )
    }

    fun mover(leitura: LeituraCurral) {
        val animal = leitura.animal ?: return
        val alvo = lote ?: return
        if (animal.id in movendo) return
        movendo = movendo + animal.id
        onMoverParaLote(animal, alvo) { erro ->
            movendo = movendo - animal.id
            escopo.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(erro ?: "Brinco ${leitura.rotulo} movido para o estágio $alvo.")
            }
        }
    }

    // Bastão: animal do lote = 1 bipe; qualquer outra coisa = 2 bipes (chama atenção)
    OuvirBastao(
        bastao = bastao,
        jaCadastrado = { codigo ->
            val alvo = lote
            alvo == null || classificarLeitura(animais, alvo, codigo).resultado == ResultadoLeitura.DO_LOTE
        }
    ) { codigo -> registrarLeitura(codigo) }

    val conferencia = remember(animais, lote, codigos) {
        lote?.let { conferirCurral(animais, it, codigos) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CabecalhoManejo(
                titulo = "Conferência",
                subtitulo = lote?.let { br.com.alura.gestbov.data.rotuloEstagio(it) } ?: "Curral",
                aplicados = conferencia?.leituras?.size ?: 0,
                onVoltar = onVoltar,
                rotuloContador = "lidos"
            )
        }
    ) { padding ->
        if (conferencia == null) {
            EscolherLote(
                animais = animais,
                nomesLotes = nomesLotes,
                onEscolher = { lote = it; codigos = emptyList(); UltimosUsados.usouLote(it) },
                modifier = Modifier.padding(padding)
            )
        } else {
            Conferindo(
                conferencia = conferencia,
                movendo = movendo,
                onMover = ::mover,
                onCompartilhar = {
                    compartilharNoWhatsApp(
                        contexto,
                        conferencia.textoWhatsAppForaDoLote(fazenda, usuario),
                        tituloSeletor = "Enviar lista fora do estágio"
                    )
                },
                brincoManual = brincoManual,
                onBrincoManual = { brincoManual = it.filterNot { c -> c.isWhitespace() } },
                onConferirManual = {
                    registrarLeitura(brincoManual)
                    brincoManual = ""
                },
                onZerar = { codigos = emptyList() },
                onConferirBrinco = { registrarLeitura(it) },
                onTrocarLote = { lote = null; codigos = emptyList(); brincoManual = "" },
                modifier = Modifier.padding(padding)
            )
        }
    }
}

// ============================================================ 1. escolher o lote

@Composable
private fun EscolherLote(
    animais: List<Animal>,
    nomesLotes: List<String>,
    onEscolher: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // quantos animais cada lote tem hoje (lote cadastrado sem animal aparece com 0)
    val quantidades = remember(animais) {
        lotesParaPesagem(animais).associate { it.nome.trim().lowercase() to it.quantidade }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Qual estágio você vai conferir?", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    "Escolha o estágio-alvo. Depois, passe o bastão em cada animal: o app avisa se algum não for dele.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        if (nomesLotes.isEmpty()) {
            item {
                Text(
                    "Nenhum estágio cadastrado. Sincronize para trazer os estágios da fazenda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        // o lote usado por último (pesagem, conferência, mover) vem primeiro, marcado
        items(nomesLotes.comUltimoNoTopo(UltimosUsados.lote), key = { it.lowercase() }) { nome ->
            val qtd = quantidades[nome.trim().lowercase()] ?: 0
            val ultimo = ehUltimoUsado(nome, UltimosUsados.lote)
            OutlinedButton(
                onClick = { onEscolher(nome) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp), // botão grande, para usar de luva
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = nome,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = (if (ultimo) "último usado · " else "") + if (qtd == 1) "1 animal" else "$qtd animais",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ultimo) AccentText else TextSecondary
                )
            }
        }
    }
}

// ============================================================ 2. conferindo

@Composable
private fun Conferindo(
    conferencia: ConferenciaCurral,
    movendo: Set<Long>,
    onMover: (LeituraCurral) -> Unit,
    onCompartilhar: () -> Unit,
    brincoManual: String,
    onBrincoManual: (String) -> Unit,
    onConferirManual: () -> Unit,
    onZerar: () -> Unit,
    /** Conferir sem bastão: tocar num brinco que falta conta como lido. */
    onConferirBrinco: (String) -> Unit,
    onTrocarLote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fora = conferencia.foraDoLote
    LazyColumn(
        // imePadding: com o teclado aberto a lista encolhe e o campo "Brinco" sobe junto
        modifier = modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // aviso/retorno da última leitura: é o que o peão olha primeiro
        item { UltimaLeitura(conferencia, movendo, onMover) }

        item { Andamento(conferencia, onConferirBrinco) }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sem bastão? Digite o brinco", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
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
                        keyboardActions = KeyboardActions(onDone = { if (brincoManual.isNotBlank()) onConferirManual() }),
                        colors = gestbovFieldColors()
                    )
                    Button(
                        onClick = onConferirManual,
                        enabled = brincoManual.isNotBlank(),
                        modifier = Modifier.heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                    ) { Text("Conferir") }
                }
            }
        }

        if (fora.isNotEmpty()) {
            item {
                Text(
                    text = "Fora do estágio (${fora.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = DangerText
                )
            }
            item {
                Button(
                    onClick = onCompartilhar,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  Enviar lista por WhatsApp", style = MaterialTheme.typography.labelLarge)
                }
            }
            items(fora, key = { "f_" + (it.animal?.id?.toString() ?: it.codigo) }) { leitura ->
                LinhaForaDoLote(leitura, conferencia.lote, leitura.animal?.id in movendo, onMover)
            }
        }

        item {
            LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onTrocarLote) { Text("Trocar estágio", color = AccentText) }
                if (conferencia.leituras.isNotEmpty()) {
                    TextButton(onClick = onZerar) { Text("Zerar leituras", color = TextSecondary) }
                }
            }
        }
    }
}

/** Faixa grande: vermelha se o último animal lido não é do lote, verde se é. */
@Composable
private fun UltimaLeitura(c: ConferenciaCurral, movendo: Set<Long>, onMover: (LeituraCurral) -> Unit) {
    val ultima = c.ultima
    val forma = RoundedCornerShape(20.dp)
    when {
        ultima == null -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SageSurface, forma)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Passe o bastão no primeiro animal", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                "Conferindo o estágio ${c.lote} · ${c.totalNoLote} ${if (c.totalNoLote == 1) "animal" else "animais"} cadastrados.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        ultima.temAviso -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DangerBg, forma)
                .border(2.dp, DangerText, forma)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = DangerText, modifier = Modifier.size(36.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = when (ultima.resultado) {
                        ResultadoLeitura.NAO_CADASTRADO -> "ANIMAL NÃO CADASTRADO"
                        ResultadoLeitura.SEM_LOTE -> "ANIMAL SEM ESTÁGIO"
                        else -> "ANIMAL DE OUTRO ESTÁGIO"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DangerText
                )
                Text(
                    text = ultima.textoAviso(c.lote).orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = DangerText
                )
                if (ultima.animal != null) {
                    BotaoMoverParaLote(c.lote, ultima.animal.id in movendo) { onMover(ultima) }
                }
            }
        }

        else -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SuccessBg, forma)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SuccessText, modifier = Modifier.size(36.dp))
            Column {
                Text("Brinco ${ultima.rotulo}", style = MaterialTheme.typography.titleMedium, color = SuccessText)
                Text("É do estágio ${c.lote}.", style = MaterialTheme.typography.bodyMedium, color = SuccessText)
            }
        }
    }
}

/** "12 de 48 do lote lidos" + quem ainda não passou pelo bastão. */
@Composable
private fun Andamento(c: ConferenciaCurral, onConferirBrinco: (String) -> Unit) {
    val lidos = c.doLote.size
    val forma = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(br.com.alura.gestbov.data.rotuloEstagio(c.lote), style = MaterialTheme.typography.titleSmall, color = TextSecondary)
        Text(
            text = "$lidos de ${c.totalNoLote} lidos",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (c.loteCompleto) SuccessText else TextPrimary
        )
        Text(
            text = when {
                c.totalNoLote == 0 -> "Este estágio não tem animais cadastrados."
                c.loteCompleto -> "Todos os animais do estágio foram lidos."
                c.faltam.size == 1 -> "Falta ler: ${c.faltam.first()}"
                else -> "Faltam ler: ${textoFaltantes(c.faltam)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (c.loteCompleto) SuccessText else WarningText
        )
        // sem bastão: tocar no brinco que falta conta como lido (botões grandes, para luva)
        if (c.faltam.isNotEmpty() && c.totalNoLote > 0) {
            Text("Sem bastão? Toque no brinco que está no curral:", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            LinhaQuebravel(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                c.faltam.take(MAXIMO_BOTOES_FALTANTES).forEach { brinco ->
                    OutlinedButton(
                        onClick = { onConferirBrinco(brinco) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(brinco, style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
                }
            }
            if (c.faltam.size > MAXIMO_BOTOES_FALTANTES) {
                Text(
                    "e mais ${c.faltam.size - MAXIMO_BOTOES_FALTANTES}: use o bastão ou digite o brinco.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

/** Quantos brincos que faltam viram botão (o resto: bastão ou digitar). */
private const val MAXIMO_BOTOES_FALTANTES = 40

@Composable
private fun LinhaForaDoLote(
    leitura: LeituraCurral,
    loteAlvo: String,
    movendo: Boolean,
    onMover: (LeituraCurral) -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    val animal = leitura.animal
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DangerBg, forma)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(leitura.rotulo, style = MaterialTheme.typography.titleSmall, color = DangerText, fontWeight = FontWeight.Bold)
            Text(
                text = when (leitura.resultado) {
                    ResultadoLeitura.OUTRO_LOTE -> br.com.alura.gestbov.data.rotuloEstagio(animal?.lote?.trim().orEmpty())
                    ResultadoLeitura.SEM_LOTE -> "Sem estágio cadastrado"
                    else -> "Não cadastrado"
                },
                style = MaterialTheme.typography.bodySmall,
                color = DangerText
            )
        }
        // sem cadastro não há animal para transferir
        if (animal != null) {
            BotaoMoverParaLote(loteAlvo, movendo) { onMover(leitura) }
        }
    }
}

/** Botão grande (luva) que leva o animal lido para o lote que está sendo conferido. */
@Composable
private fun BotaoMoverParaLote(loteAlvo: String, movendo: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !movendo,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
    ) {
        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(
            text = if (movendo) "  Movendo…" else "  Mover para o estágio $loteAlvo",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** "1033, 1041 e mais 7": [MAXIMO_FALTANTES_NO_TEXTO] brincos, o resto vira contagem. */
private fun textoFaltantes(faltam: List<String>): String =
    if (faltam.size <= MAXIMO_FALTANTES_NO_TEXTO) faltam.joinToString(", ")
    else faltam.take(MAXIMO_FALTANTES_NO_TEXTO).joinToString(", ") +
            " e mais ${faltam.size - MAXIMO_FALTANTES_NO_TEXTO}"
