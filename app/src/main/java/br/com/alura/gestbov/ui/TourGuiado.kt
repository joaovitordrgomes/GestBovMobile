package br.com.alura.gestbov.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/**
 * Lembra quem já viu o tour de primeiro uso.
 *
 * Arquivo próprio (o SessionStore limpa tudo a cada login). A marca é por usuário.
 */
object TourPrimeiroUsoPrefs {
    private const val ARQUIVO = "gestbov_tour"

    private fun chave(usuarioId: String) = "visto_$usuarioId"

    fun jaViu(contexto: Context, usuarioId: String): Boolean =
        contexto.applicationContext
            .getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
            .getBoolean(chave(usuarioId), false)

    fun marcarVisto(contexto: Context, usuarioId: String) {
        contexto.applicationContext
            .getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(chave(usuarioId), true)
            .apply()
    }
}

// ============================================================ registro dos alvos

/**
 * Onde está cada elemento destacável, em coordenadas da raiz.
 * As telas se registram com [alvoTour]; o tour só lê.
 */
class EstadoTour {
    val alvos = mutableStateMapOf<String, Rect>()

    /** Chave do elemento destacado agora (as listas rolam até ele). */
    var alvoAtual by mutableStateOf<String?>(null)
        internal set

    /** true enquanto o tour está na tela (ex.: o cadastro não abre o teclado). */
    var ativo by mutableStateOf(false)
        internal set

    /**
     * Quem quiser saber onde o usuário tocou (coordenadas da raiz) escuta aqui.
     * Só observa: o toque segue para o app normalmente.
     */
    internal var aoTocar: ((Offset) -> Unit)? = null
}

val LocalTour = staticCompositionLocalOf<EstadoTour?> { null }

/** Marca o elemento como alvo do tour. Sem tour na árvore, não faz nada. */
fun Modifier.alvoTour(chave: String): Modifier = composed {
    val tour = LocalTour.current ?: return@composed Modifier
    DisposableEffect(tour, chave) {
        onDispose { tour.alvos.remove(chave) }
    }
    Modifier.onGloballyPositioned { coords ->
        val r = coords.boundsInRoot()
        if (tour.alvos[chave] != r) tour.alvos[chave] = r
    }
}

/**
 * Coloque no contêiner que tem o app e o tour juntos. Avisa o tour de cada toque (sem
 * consumir nada), para ele avançar quando o usuário tocar no que está destacado.
 * Arrastar (rolar a tela) não conta como toque.
 */
fun Modifier.observarToquesTour(tour: EstadoTour): Modifier = composed {
    var origem by remember { mutableStateOf(Offset.Zero) }
    Modifier
        .onGloballyPositioned { origem = it.positionInRoot() }
        .pointerInput(tour) {
            val folga = viewConfiguration.touchSlop
            awaitEachGesture {
                val primeiro = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var ultima = primeiro.position
                var arrastou = false
                var segurando = true
                while (segurando) {
                    val evento = awaitPointerEvent(PointerEventPass.Initial)
                    val mudanca = evento.changes.firstOrNull { it.id == primeiro.id }
                    if (mudanca == null) {
                        arrastou = true
                        break
                    }
                    ultima = mudanca.position
                    if ((ultima - primeiro.position).getDistance() > folga) arrastou = true
                    segurando = mudanca.pressed
                }
                if (!arrastou && tour.ativo) tour.aoTocar?.invoke(origem + ultima)
            }
        }
}

/**
 * Lista preguiçosa: rola até o item do alvo atual. Necessário porque item fora da
 * tela não existe (não se registra) até a lista chegar nele.
 */
@Composable
fun RolarParaAlvoTour(lista: LazyListState, indices: () -> Map<String, Int>) {
    val tour = LocalTour.current ?: return
    val alvo = tour.alvoAtual
    val indicesAtuais by rememberUpdatedState(indices)
    LaunchedEffect(alvo) {
        val i = alvo?.let { indicesAtuais()[it] } ?: return@LaunchedEffect
        runCatching { lista.animateScrollToItem(i) }
    }
}

// ============================================================ roteiro

/** Telas por onde o tour passa (o MainActivity traduz para a navegação real). */
enum class DestinoTour { INICIAL, ANIMAIS, CADASTRO, MANEJO, PESAGEM, HISTORICO, CENTRAL }

private data class PassoGuiado(
    val destino: DestinoTour,
    /** null = sem destaque (cartão no centro). */
    val alvo: String?,
    val titulo: String,
    val texto: String,
    val redondo: Boolean = false,
    /**
     * true = o usuário toca de verdade no elemento destacado e o tour avança sozinho.
     * Só para toques seguros (abrir uma tela). Nada que grave dado: esses ficam só no destaque.
     */
    val tocar: Boolean = false
)

/** Para mudar o roteiro, é só editar esta lista. Alvo sem registro na tela vira cartão central. */
private val PASSOS_GUIADOS = listOf(
    PassoGuiado(
        DestinoTour.INICIAL, null,
        "Bem-vindo ao GestBov",
        "Vou te mostrar o app na prática: eu destaco o que tocar em cada tela. Quando o destaque pedir, toque nele de verdade."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.dispositivos",
        "Bastão e balança",
        "Este quadro mostra se o bastão RFID e a balança estão conectados. Toque nele para abrir Dispositivos e conectar.",
        tocar = true
    ),
    PassoGuiado(
        DestinoTour.CENTRAL, "central.equipamentos",
        "Bastão e balança",
        "Cada equipamento mostra se está conectado e a última leitura. Use o botão ao lado para conectar ou trocar; depois da primeira vez o app reconecta sozinho."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.sincronizacao",
        "Situação do envio",
        "Tudo fica salvo no celular, mesmo sem internet. Aqui você vê se falta enviar algo; \"Sincronizar\" envia na hora."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.resumo",
        "Resumo do rebanho",
        "Total de animais, quantos estão em carência e há quanto tempo foi a última pesagem. Número em tom de aviso merece atenção."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.card.manejo",
        "Manejo sanitário",
        "Para aplicar vacina, vermífugo ou tratamento em vários animais de uma vez. Toque no card para entrar.",
        tocar = true
    ),
    PassoGuiado(
        DestinoTour.MANEJO, "manejo.lote",
        "1. Estágio",
        "Escolha o estágio que vai passar no tronco: o app conta quantos já foram aplicados e quantos faltam. Sem estágio, vira manejo avulso."
    ),
    PassoGuiado(
        DestinoTour.MANEJO, "manejo.produto",
        "2. Produto e dose",
        "Escolha o produto do estoque, a dose por animal e a via. Vale para todos os animais da rodada. Depois toque em \"Pronto, começar a ler\"."
    ),
    PassoGuiado(
        DestinoTour.MANEJO, "manejo.leitura",
        "3. Leitura dos animais",
        "Passe o bastão no brinco de cada animal. Sem bastão, digite o brinco aqui e toque em \"Adicionar\"."
    ),
    PassoGuiado(
        DestinoTour.MANEJO, "manejo.finalizar",
        "Finalizar",
        "Terminou a leitura? Toque aqui. Você ainda tem alguns segundos para desfazer antes do envio."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.card.pesagem",
        "Pesagem",
        "Para pesar os animais e acompanhar o ganho de peso. Toque no card para entrar.",
        tocar = true
    ),
    PassoGuiado(
        DestinoTour.PESAGEM, "pesagem.balanca",
        "Balança",
        "O peso aparece aqui ao vivo e trava sozinho quando o animal para. Sem balança conectada, dá para digitar o peso."
    ),
    PassoGuiado(
        DestinoTour.PESAGEM, "pesagem.animal",
        "De quem é o peso",
        "Passe o bastão no brinco, ou digite o brinco e toque em \"Buscar\". O animal aparece aqui para você conferir."
    ),
    PassoGuiado(
        DestinoTour.PESAGEM, "pesagem.registrar",
        "Finalizar e salvar",
        "Cada animal pesado vai para a lista da sessão ao ler o próximo brinco. Quando terminar todos, toque aqui para salvar tudo de uma vez."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.card.animais",
        "Ver e cadastrar animais",
        "Sua lista de animais e o cadastro de novos. Toque no card para entrar.",
        tocar = true
    ),
    PassoGuiado(
        DestinoTour.ANIMAIS, "animais.busca",
        "Busca e filtros",
        "Busque pelo brinco (ou só o final), nome, RFID ou estágio. Os filtros separam por sexo, categoria, pasto, carência e mais. Tocar num animal abre a ficha."
    ),
    PassoGuiado(
        DestinoTour.ANIMAIS, "animais.cadastrar",
        "Cadastrar animal",
        "Este botão abre o cadastro. Toque nele para ver por dentro.",
        tocar = true
    ),
    PassoGuiado(
        DestinoTour.CADASTRO, "cadastro.identificacao",
        "Identificação",
        "Comece pelo brinco. O RFID pode ser lido direto com o bastão. Campos com * são obrigatórios."
    ),
    PassoGuiado(
        DestinoTour.CADASTRO, "cadastro.salvar",
        "Salvar",
        "\"Salvar e cadastrar outro\" mantém estágio, pasto e outros campos: ideal para cadastrar vários em sequência. Antes de salvar, o app mostra um resumo."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.card.historico",
        "Histórico",
        "Tudo o que aconteceu no rebanho, separado por mês. Toque no card para entrar.",
        tocar = true
    ),
    PassoGuiado(
        DestinoTour.HISTORICO, "historico.filtros",
        "Filtros do histórico",
        "Filtre por pesagem, aplicação, entrada, saída, transferência ou anotação. Toque num registro para ver os detalhes."
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.alertas",
        "Alertas",
        "Animais em carência, cadastros recusados, falhas de envio e equipamentos desconectados aparecem aqui.",
        redondo = true
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "inicio.config",
        "Configurações",
        "Tamanho da letra, alto contraste, backup e sair da conta.",
        redondo = true
    ),
    PassoGuiado(
        DestinoTour.INICIAL, "ajuda.botao",
        "Botão de ajuda",
        "Dúvida em alguma tela? Toque no \"?\" para ver o passo a passo dela. Dá para arrastá-lo para outro canto e rever este tour por ali.",
        redondo = true
    ),
    PassoGuiado(
        DestinoTour.INICIAL, null,
        "Tudo pronto!",
        "Agora é com você. Bom trabalho no curral!"
    )
)

// ============================================================ sobreposição

private enum class PosicaoBalao { ABAIXO, ACIMA, CENTRO, RODAPE }

/** Espera a tela nova deslizar antes de destacar (o AnimatedContent leva ~300ms). */
private const val ESPERA_TROCA_TELA_MS = 550L
private const val ESPERA_MESMA_TELA_MS = 280L

/** Espaço que o balão compacto precisa (com folga): o destaque tem que deixar isso livre. */
private val ESPACO_BALAO = 230.dp

/** Escurecimento do fundo: leve, para a tela continuar visível por baixo. */
private const val ESCURO_FUNDO = 0.55f

/**
 * Tour guiado: navega sozinho pelas telas, escurece o fundo e abre um "buraco" no
 * elemento explicado, com um balão pequeno ao lado (nunca por cima do destaque).
 *
 * Passo com [PassoGuiado.tocar]: o buraco deixa o toque passar para o app, e o tour avança
 * quando o usuário toca ali (o resto da tela fica travado). Nos demais passos o app fica
 * travado e tocar no destaque equivale a "Próximo".
 */
@Composable
fun TourGuiado(
    onIrPara: (DestinoTour) -> Unit,
    onConcluir: () -> Unit,
    /** Pula os passos das telas que este cargo não vê. */
    perfil: PerfilTelas = PerfilTelas.COMPLETO
) {
    val tour = LocalTour.current ?: return
    val passos = remember(perfil) {
        PASSOS_GUIADOS.filter { p ->
            when {
                p.alvo == "inicio.resumo" -> perfil.resumo
                p.alvo == "inicio.alertas" -> perfil.alertas
                p.alvo == "inicio.card.historico" || p.destino == DestinoTour.HISTORICO -> perfil.historico
                p.alvo == "inicio.card.pesagem" || p.destino == DestinoTour.PESAGEM -> perfil.pesagem
                p.alvo == "inicio.card.mover" -> perfil.mover
                p.destino == DestinoTour.CADASTRO -> perfil.cadastrar
                else -> true
            }
        }
    }
    var indice by rememberSaveable { mutableIntStateOf(0) }
    val passo = passos[indice.coerceIn(0, passos.lastIndex)]
    val total = passos.size
    val ultimo = indice >= passos.lastIndex

    val densidade = LocalDensity.current
    val foco = LocalFocusManager.current
    val teclado = LocalSoftwareKeyboardController.current

    DisposableEffect(tour) {
        tour.ativo = true
        onDispose {
            tour.ativo = false
            tour.alvoAtual = null
        }
    }

    val concluir: () -> Unit = {
        onIrPara(DestinoTour.INICIAL)
        onConcluir()
    }
    val avancar: () -> Unit = {
        if (ultimo) concluir()
        if (!ultimo) indice += 1
    }
    val voltar: () -> Unit = { if (indice > 0) indice -= 1 }

    // troca de passo: navega, fecha teclado, espera a tela assentar
    var pronto by remember { mutableStateOf(false) }
    var destinoAnterior by remember { mutableStateOf<DestinoTour?>(null) }
    LaunchedEffect(indice) {
        pronto = false
        foco.clearFocus(force = true)
        teclado?.hide()
        tour.alvoAtual = passo.alvo
        val trocouTela = destinoAnterior != passo.destino
        destinoAnterior = passo.destino
        onIrPara(passo.destino)
        delay(if (trocouTela) ESPERA_TROCA_TELA_MS else ESPERA_MESMA_TELA_MS)
        pronto = true
    }

    // re-registra depois de cada troca: o BackHandler mais recente vence o da tela
    key(indice, pronto) {
        BackHandler { if (indice > 0) voltar() else concluir() }
    }

    var origem by remember { mutableStateOf(Offset.Zero) }
    var tamanho by remember { mutableStateOf(IntSize.Zero) }

    val margem = with(densidade) { 8.dp.toPx() }
    val reserva = with(densidade) { ESPACO_BALAO.toPx() }
    val alturaMinima = with(densidade) { 56.dp.toPx() }
    val altura = tamanho.height.toFloat()

    val bruto = passo.alvo?.let { tour.alvos[it] }
    // área real do elemento (na raiz do tour); alvo muito alto é encurtado para sobrar lugar ao balão
    val alvo: Rect? = if (pronto && bruto != null && bruto.width > 1f && bruto.height > 1f && altura > 0f) {
        bruto.translate(-origem).cabendoBalao(altura, reserva, alturaMinima)
    } else null
    val buraco: Rect? = alvo?.inflate(margem)

    val centro = Offset(tamanho.width / 2f, tamanho.height / 2f)
    val buracoAnimado by animateValueAsState(
        targetValue = buraco ?: Rect(centro, 0f),
        typeConverter = Rect.VectorConverter,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "buraco"
    )

    val pulso by rememberInfiniteTransition(label = "pulso").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Restart),
        label = "pulsoValor"
    )

    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(300)) }

    val buracoAtual by rememberUpdatedState(buraco)
    val tocarDestaque by rememberUpdatedState(avancar)

    // passo "toque de verdade": o toque no elemento passa para o app e o tour avança junto
    val alvoNaRaiz by rememberUpdatedState(if (passo.tocar) alvo?.translate(origem) else null)
    DisposableEffect(tour) {
        tour.aoTocar = { posicao ->
            if (alvoNaRaiz?.contains(posicao) == true) tocarDestaque()
        }
        onDispose { tour.aoTocar = null }
    }
    val deixaTocar = passo.tocar && alvo != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = entrada.value }
            .onGloballyPositioned {
                origem = it.positionInRoot()
                tamanho = it.size
            }
    ) {
        // fundo escuro com o buraco (só desenha: não pega toque)
        Canvas(
            Modifier
                .fillMaxSize()
                // offscreen: o BlendMode.Clear fura só esta camada, não o app
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(Color.Black.copy(alpha = ESCURO_FUNDO))
            val b = buracoAnimado
            if (b.width > 1f && b.height > 1f) {
                val raio = if (passo.redondo) b.minDimension / 2f else 18.dp.toPx()
                drawRoundRect(
                    color = Color.Black,
                    topLeft = b.topLeft,
                    size = b.size,
                    cornerRadius = CornerRadius(raio),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = b.topLeft,
                    size = b.size,
                    cornerRadius = CornerRadius(raio),
                    style = Stroke(2.dp.toPx())
                )
                val extra = 12.dp.toPx() * pulso
                drawRoundRect(
                    color = SageGreen.copy(alpha = (1f - pulso) * 0.9f),
                    topLeft = b.topLeft - Offset(extra, extra),
                    size = Size(b.width + extra * 2, b.height + extra * 2),
                    cornerRadius = CornerRadius(raio + extra),
                    style = Stroke(3.dp.toPx())
                )
            }
        }

        // ------------------------------------------------ bloqueio de toque
        if (deixaTocar && alvo != null) {
            // quatro paredes ao redor: só o elemento destacado recebe o toque
            val largura = tamanho.width.toFloat()
            Parede(Rect(0f, 0f, largura, alvo.top))
            Parede(Rect(0f, alvo.bottom, largura, altura))
            Parede(Rect(0f, alvo.top, alvo.left, alvo.bottom))
            Parede(Rect(alvo.right, alvo.top, largura, alvo.bottom))
        } else {
            // engole todo toque: o app por baixo não reage; tocar no destaque = Próximo
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                            up.consume()
                            if (buracoAtual?.contains(up.position) == true) tocarDestaque()
                        }
                    }
            )
        }

        // ------------------------------------------------ balão (pequeno, fora do destaque)
        val posicao = when {
            buraco == null -> PosicaoBalao.CENTRO
            altura - buraco.bottom >= reserva && altura - buraco.bottom >= buraco.top -> PosicaoBalao.ABAIXO
            buraco.top >= reserva -> PosicaoBalao.ACIMA
            altura - buraco.bottom >= reserva -> PosicaoBalao.ABAIXO
            else -> PosicaoBalao.RODAPE
        }
        val posicaoModifier = with(densidade) {
            when (posicao) {
                PosicaoBalao.ABAIXO -> Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = buraco!!.bottom.toDp() + 12.dp)
                PosicaoBalao.ACIMA -> Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (altura - buraco!!.top).toDp() + 12.dp)
                PosicaoBalao.CENTRO -> Modifier
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                PosicaoBalao.RODAPE -> Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            }
        }

        AnimatedVisibility(
            visible = pronto,
            modifier = posicaoModifier.padding(horizontal = 16.dp),
            enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.94f),
            exit = ExitTransition.None
        ) {
            BalaoTour(
                passo = passo,
                numero = indice + 1,
                total = total,
                ultimo = ultimo,
                comDestaque = buraco != null,
                onPular = concluir,
                onVoltar = if (indice > 0) voltar else null,
                onProximo = avancar
            )
        }
    }
}

/**
 * Se o alvo é tão alto que não sobra espaço para o balão nem em cima nem embaixo,
 * encurta o destaque (mantém a ponta mais perto da borda) para o balão caber sem cobri-lo.
 */
private fun Rect.cabendoBalao(altura: Float, reserva: Float, alturaMinima: Float): Rect {
    val abaixo = altura - bottom
    if (abaixo >= reserva || top >= reserva) return this
    val encurtado = if (top > abaixo) {
        Rect(left, reserva, right, bottom) // balão em cima
    } else {
        Rect(left, top, right, altura - reserva) // balão embaixo
    }
    return if (encurtado.height >= alturaMinima) encurtado else this
}

/** Retângulo que engole o toque (usado em volta do destaque, que fica livre). */
@Composable
private fun Parede(r: Rect) {
    if (r.width < 1f || r.height < 1f) return
    val densidade = LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
            .size(
                with(densidade) { r.width.toDp() },
                with(densidade) { r.height.toDp() }
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    waitForUpOrCancellation()?.consume()
                }
            }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BalaoTour(
    passo: PassoGuiado,
    numero: Int,
    total: Int,
    ultimo: Boolean,
    comDestaque: Boolean,
    onPular: () -> Unit,
    onVoltar: (() -> Unit)?,
    onProximo: () -> Unit
) {
    val forma = RoundedCornerShape(20.dp)
    val pedeToque = passo.tocar && comDestaque && !ultimo
    Column(
        modifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .shadow(14.dp, forma)
            .background(Surface, forma)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                passo.titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text("$numero/$total", style = MaterialTheme.typography.labelMedium, color = AccentText)
        }

        Text(passo.texto, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

        if (pedeToque) {
            Text(
                "Toque no destaque para continuar",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = AccentText
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!ultimo) {
                TextButton(onClick = onPular) { Text("Pular tour", color = TextSecondary) }
            }
            Spacer(Modifier.weight(1f))
            if (onVoltar != null) {
                OutlinedButton(
                    onClick = onVoltar,
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Voltar", color = AccentText) }
            }
            if (pedeToque) {
                // o destaque é o botão principal; este só serve para não travar quem não conseguir tocar
                OutlinedButton(
                    onClick = onProximo,
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Pular passo", color = AccentText) }
            } else {
                Button(
                    onClick = onProximo,
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                ) { Text(if (ultimo) "Começar a usar" else "Próximo") }
            }
        }
    }
}