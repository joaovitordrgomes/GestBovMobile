package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.Aparencia
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import kotlin.math.roundToInt
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela

/**
 * Assunto da ajuda: uma entrada por tela do app, com o passo a passo de uso.
 * Para mudar um texto do tutorial, é só editar a lista da tela correspondente.
 */
enum class TopicoAjuda(val titulo: String, val passos: List<String>) {
    INICIAL(
        "Tela inicial",
        listOf(
            "Passe o bastão em qualquer brinco: a ficha do animal abre na hora. Se o RFID ainda não estiver cadastrado, o app oferece cadastrar.",
            "Os números no topo resumem o rebanho. Os que aparecem em tom de aviso (carência, pesagem antiga) merecem atenção.",
            "Use os quatro atalhos: Manejo sanitário (vacinas, vermífugos e tratamentos), Pesagem, Animais (ver a lista e cadastrar) e Histórico.",
            "Sem internet, tudo o que você cadastra fica salvo no celular e sobe sozinho quando a conexão voltar. Para enviar na hora, toque em Sincronizar.",
            "No topo ficam os atalhos de Alertas (o número no sino diz quantos pedem atenção) e de Configurações. O quadro com Bastão e Balança mostra se estão conectados; toque nele para abrir Dispositivos."
        )
    ),
    ANIMAIS(
        "Lista de animais",
        listOf(
            "Use a busca para achar um animal pelo brinco (ou só o final dele), nome, RFID ou estágio.",
            "Os filtros em chips e menus ajudam a separar a lista. Toque em Limpar filtros para voltar a ver todos.",
            "Passar o bastão em um brinco mostra o animal e você escolhe o que fazer: abrir a ficha, pesar, manejo sanitário, mover de estágio ou pasto, ou fazer uma anotação. Se o RFID não existir, o app oferece cadastrar.",
            "As etiquetas na linha mostram a situação: Ativo, Carência, Pendente (ainda não enviado) ou Recusado (a base não aceitou).",
            "Toque em um animal para abrir a ficha. Para cadastrar novos, use o botão Cadastrar animais."
        )
    ),
    CADASTRO(
        "Cadastro de animais",
        listOf(
            "Preencha os dados do animal. O brinco e o RFID podem ser lidos pelo bastão, sem digitar.",
            "Se tiver balança conectada, o peso pode vir dela. Sem balança, é só digitar.",
            "Fornecedor novo? Dá para cadastrar ali mesmo, sem sair da tela.",
            "Antes de gravar, o app mostra um resumo para você conferir. Se algo estiver faltando, ele avisa o que é.",
            "Cadastrando vários seguidos, use Salvar e cadastrar outro: os dados em comum (estágio, origem, raça...) ficam preenchidos.",
            "Errou o último? Use Desfazer logo depois de cadastrar. Sem internet, o cadastro fica salvo no celular."
        )
    ),
    FICHA(
        "Ficha do animal",
        listOf(
            "No topo ficam brinco, nome, situação e dados básicos. O lápis abre a edição.",
            "Aplicar medicamento: escolha o produto do estoque, informe a dose e a data e confirme.",
            "Se houver carência, o aviso amarelo mostra até quando o animal não pode ser vendido nem abatido.",
            "Dados do animal reúne peso, estágio, pasto, origem, RFID e o resto da identificação.",
            "No Histórico de atividades, os chips Todos, Pesagem, Aplicação, Transferência e Anotação filtram o que você quer ver. Trocar estágio ou pasto na edição gera um registro de transferência.",
            "Passou o bastão em outro brinco? A ficha dele abre. Aviso de \"não foi enviado\": toque em Corrigir para ajustar o dado recusado."
        )
    ),
    MANEJO(
        "Manejo sanitário",
        listOf(
            "Se quiser conferir um estágio inteiro, escolha o estágio primeiro. O app mostra quantos já foram aplicados e quais faltam. Sem estágio, o manejo é avulso.",
            "Escolha o produto do estoque e informe a dose por animal. Vale para todos os animais desta aplicação.",
            "Toque em Pronto, começar a ler e passe o bastão nos brincos (ou digite o brinco e toque em Adicionar).",
            "O app avisa e bloqueia animal em carência ou de outro estágio, para você não aplicar errado.",
            "Terminou? Toque em Finalizar. A aplicação é enviada animal por animal.",
            "Sem internet, a aplicação fica salva no celular e sobe quando a conexão voltar."
        )
    ),
    PESAGEM(
        "Pesagem",
        listOf(
            "Conecte a balança e o bastão. Se estiver sem balança, dá para digitar o peso.",
            "Leia o brinco com o bastão (ou digite). A ordem não importa: pode ler o brinco antes ou depois de o peso estabilizar.",
            "Com o brinco e o peso prontos, o animal entra na lista \"Pesados nesta sessão\" (peso digitado entra ao ler o próximo brinco). Pesou o animal errado? Toque no X da linha para tirar da lista.",
            "Quando terminar todos os animais, toque em Finalizar e salvar: só nesse momento as pesagens são gravadas.",
            "Escolher o estágio antes de pesar mostra o andamento (ex.: pesou 45 de 48) e quem ainda falta. O app avisa antes de sair se faltar animal.",
            "Pesagem que destoa muito da anterior pede confirmação antes de gravar."
        )
    ),
    CONFERENCIA(
        "Conferência no curral",
        listOf(
            "Use quando animais podem ter fugido de um estágio para outro. Escolha o estágio-alvo: a lista vem dos estágios cadastrados na fazenda.",
            "Passe o bastão em cada animal (ou digite o brinco). Animal do estágio dá 1 bipe e a faixa fica verde.",
            "Animal de outro estágio, sem estágio ou sem cadastro dá 2 bipes, vibra duas vezes e mostra um aviso vermelho com o estágio em que ele está cadastrado.",
            "Tudo o que está fora do estágio fica na lista \"Fora do estágio\". Embaixo do andamento, o app mostra quais brincos do estágio ainda não foram lidos.",
            "Nada é gravado: é só conferência. Para trocar de estágio ou recomeçar, use Trocar estágio ou Zerar leituras."
        )
    ),
    MOVER(
        "Mover animais",
        listOf(
            "Use para levar vários animais de estágio ou de pasto de uma vez, em vez de editar um por um.",
            "Na mão: passe o bastão em cada animal (ou digite o brinco) e ele entra na lista. Se ele for de outro estágio que a maioria, a faixa fica laranja, o bastão dá 2 bipes e a linha fica destacada.",
            "Estágio ou pasto inteiro: toque em Mover um estágio ou pasto inteiro e escolha a origem. Todos entram na lista. Passar o bastão é opcional e serve para conferir quem está no curral (✓) e ver quem falta.",
            "Animal de fora da origem dá aviso laranja e só entra se você tocar em Incluir. Leu por engano? O X ao lado do brinco tira da lista.",
            "Toque em Escolher destino, escolha o estágio novo, o pasto novo ou os dois e confirme uma vez só. Com a conferência pela metade, escolha se vão só os conferidos ou todos.",
            "Cada animal ganha a transferência no histórico. Funciona sem internet: o animal muda no celular na hora e a troca sobe sozinha quando o sinal voltar.",
            "Moveu errado? No resultado, toque em Desfazer: todos voltam para o estágio e o pasto de antes. O último estágio e pasto usados aparecem no topo das listas."
        )
    ),
    ANOTACOES(
        "Anotações de campo",
        listOf(
            "Use para registrar o que você viu no pasto ou no curral. Primeiro escolha: \"Um animal\" (doente, bicheira, machucado, magro) ou \"Geral\" (cerca caída, falta de água, pasto).",
            "Anotação sobre um animal exige o animal: passe o bastão ou digite o brinco. Anotação geral não precisa de brinco, mas escreva onde e o que aconteceu.",
            "Toque no que você viu, marque Urgente se precisa de atenção hoje e escreva um detalhe se quiser. Em Outro e nas anotações gerais, o texto é obrigatório.",
            "Salvar guarda a anotação no celular na hora, mesmo sem internet. Errou? Toque no X da anotação que ainda não foi enviada. Se a base recusar uma anotação, ela fica marcada em vermelho com o motivo.",
            "Toque em Enviar para mandar as anotações para a base: o dashboard do site passa a mostrá-las. Elas também sobem sozinhas na sincronização.",
            "Anotação de animal doente ou com bicheira tem o atalho Aplicar tratamento, que abre a ficha já na aplicação. É opcional: sem remédio na mão, só anote e aplique depois. Na ficha do animal também aparecem as anotações dele, e todas ficam no Histórico (filtro Anotação)."
        )
    ),
    HISTORICO(
        "Histórico",
        listOf(
            "Aqui fica tudo o que aconteceu na fazenda, do mais recente para o mais antigo, separado por mês.",
            "Os chips filtram por tipo: Pesagem, Aplicação, Entrada, Saída, Transferência e Anotação. Todos mostra tudo.",
            "Toque em um registro para ver os detalhes. Ali você também pode abrir a ficha do animal."
        )
    ),
    CENTRAL(
        "Dispositivos",
        listOf(
            "Veja se o bastão RFID e a balança estão conectados, a última leitura e o peso recebido.",
            "Para trocar ou conectar um aparelho, use os botões do próprio cartão. Deixe o Bluetooth ligado e dê a permissão quando o celular pedir.",
            "O app tenta reconectar sozinho ao último bastão e à última balança usados quando você entra."
        )
    ),
    ALERTAS(
        "Alertas",
        listOf(
            "Reúne os avisos importantes, dos mais urgentes (cadastro recusado, falha de envio) para os menos: bastão ou balança desconectados, animais em carência e envios pendentes.",
            "Nos animais em carência, cada brinco é um botão: toque para abrir a ficha. Nos cadastros recusados, toque em Abrir ficha para corrigir.",
            "Para tirar um alerta da lista, toque no X dele ou arraste para o lado. O sino da tela inicial deixa de contá-lo. Se o problema mudar (por exemplo, mais animais em carência) o alerta volta; se o problema acabar e voltar depois, também.",
            "Dispensou sem querer? Embaixo da lista, toque em \"alertas dispensados · mostrar de novo\".",
            "Tudo em ordem? Então aparece a mensagem de que não há alertas no momento."
        )
    )
}

private val DICAS_GERAIS = listOf(
    "Sem internet o app continua funcionando: o que você registra fica salvo no celular e é enviado sozinho quando a conexão voltar.",
    "A faixa de conexão (embaixo) mostra quantos registros aguardam envio. Toque em Enviar agora para sincronizar na hora, ou no X para esconder o aviso.",
    "Bastão que não lê? Confira se o Bluetooth está ligado, se ele está conectado em Dispositivos e se o brinco está perto da antena.",
    "O botão de voltar do celular leva para a tela anterior. Na tela inicial, ele fecha o app (avisando antes se houver coisa só no celular).",
    "Este botão \"?\" pode ser arrastado: se ele estiver na frente de algo, segure e mova para outro canto. Para tirar de vez, arraste até a lixeira que aparece embaixo; em Configurações dá para trazer de volta."
)

/**
 * Botão "?" flutuante, disponível em qualquer tela: abre o tutorial da tela atual
 * (e as dicas gerais). Dá para arrastar para onde não atrapalhe; a posição fica guardada
 * no celular. Enquanto arrasta, aparece uma lixeira embaixo: soltar o "?" nela tira o botão
 * de todas as telas (Configurações > "Botão de ajuda (?)" traz de volta).
 *
 * Deve ser colocado dentro de um Box que ocupa a área toda da tela.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotaoAjuda(
    topico: TopicoAjuda,
    modifier: Modifier = Modifier,
    /** false = esconde o botão (ex.: teclado aberto). */
    visivel: Boolean = true,
    /** Se informado, a ajuda mostra o botão "Rever o tour do app". */
    onRever: (() -> Unit)? = null,
    /** false = sem a lixeira (no tour o botão precisa ficar). */
    podeRemover: Boolean = true
) {
    val contexto = LocalContext.current
    var aberto by rememberSaveable { mutableStateOf(false) }
    // posição em fração do espaço livre (0 = esquerda/topo, 1 = direita/baixo); começa onde foi deixado
    var fracaoX by remember { mutableStateOf(Aparencia.ajudaX) }
    var fracaoY by remember { mutableStateOf(Aparencia.ajudaY) }
    var arrastando by remember { mutableStateOf(false) }
    var sobreLixeira by remember { mutableStateOf(false) }
    val tamanho = 44.dp
    val tamanhoLixeira = 64.dp

    if (visivel) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val densidade = LocalDensity.current
            val tamanhoPx = with(densidade) { tamanho.toPx() }
            val larguraPx = with(densidade) { maxWidth.toPx() }
            val alturaPx = with(densidade) { maxHeight.toPx() }
            val folgaX = larguraPx - tamanhoPx
            val folgaY = alturaPx - tamanhoPx
            // centro da lixeira: embaixo, no meio
            val lixeiraX = larguraPx / 2f
            val lixeiraY = alturaPx - with(densidade) { (24.dp + tamanhoLixeira / 2).toPx() }
            val raioAlvo = with(densidade) { 56.dp.toPx() }

            fun pertoDaLixeira(): Boolean {
                val cx = fracaoX * folgaX + tamanhoPx / 2f
                val cy = fracaoY * folgaY + tamanhoPx / 2f
                val dx = cx - lixeiraX
                val dy = cy - lixeiraY
                return dx * dx + dy * dy <= raioAlvo * raioAlvo
            }

            if (arrastando && podeRemover) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        if (sobreLixeira) "Solte para tirar o botão" else "Arraste até aqui para tirar",
                        modifier = Modifier
                            .background(Surface, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .size(if (sobreLixeira) tamanhoLixeira + 12.dp else tamanhoLixeira)
                            .background(
                                if (sobreLixeira) DangerText else DangerBg,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = if (sobreLixeira) OnBrand else DangerText,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset((fracaoX * folgaX).roundToInt(), (fracaoY * folgaY).roundToInt()) }
                    .size(tamanho)
                    .alvoTour("ajuda.botao")
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        if (sobreLixeira) DangerText else PrimaryGreen.copy(alpha = 0.92f),
                        CircleShape
                    )
                    .pointerInput(folgaX, folgaY, podeRemover) {
                        detectDragGestures(
                            onDragStart = { arrastando = true },
                            onDragEnd = {
                                val tirar = podeRemover && pertoDaLixeira()
                                arrastando = false
                                sobreLixeira = false
                                if (tirar) {
                                    // volta para o lugar padrão, para quando for religado
                                    Aparencia.definirPosicaoAjuda(Aparencia.AJUDA_X_PADRAO, Aparencia.AJUDA_Y_PADRAO)
                                    Aparencia.definirBotaoAjuda(false)
                                    Toast.makeText(
                                        contexto,
                                        "Botão de ajuda tirado. Para trazer de volta: Configurações > Botão de ajuda (?).",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    Aparencia.definirPosicaoAjuda(fracaoX, fracaoY)
                                }
                            },
                            onDragCancel = {
                                arrastando = false
                                sobreLixeira = false
                                Aparencia.definirPosicaoAjuda(fracaoX, fracaoY)
                            }
                        ) { change, arrasto ->
                            change.consume()
                            if (folgaX > 0f) fracaoX = (fracaoX + arrasto.x / folgaX).coerceIn(0f, 1f)
                            if (folgaY > 0f) fracaoY = (fracaoY + arrasto.y / folgaY).coerceIn(0f, 1f)
                            sobreLixeira = podeRemover && pertoDaLixeira()
                        }
                    }
                    .clickable { aberto = true }
                    .semantics { contentDescription = "Ajuda: como usar esta tela" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "?",
                    color = OnBrand,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (aberto) {
        AjudaSheet(
            topico = topico,
            onDismiss = { aberto = false },
            onRever = onRever?.let { rever ->
                {
                    aberto = false
                    rever()
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AjudaSheet(topico: TopicoAjuda, onDismiss: () -> Unit, onRever: (() -> Unit)?) {
    var aba by rememberSaveable { mutableStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface
    ) {
        LetraDoAppEmJanela {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    "Como usar",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AccentText
                )
                Text(
                    if (aba == 0) topico.titulo else "Dicas gerais do app",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipOpcao("Esta tela", selecionado = aba == 0, onClick = { aba = 0 })
                ChipOpcao("Dicas gerais", selecionado = aba == 1, onClick = { aba = 1 })
            }

            val passos = if (aba == 0) topico.passos else DICAS_GERAIS
            passos.forEachIndexed { indice, texto ->
                PassoAjuda(numero = indice + 1, texto = texto)
            }

            LinhaQuebravel(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween) {
                if (onRever != null) {
                    TextButton(onClick = onRever) {
                        Text("Rever o tour do app", color = AccentText)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text("Entendi", color = AccentText)
                }
            }
        }
            }
    }
}

@Composable
private fun PassoAjuda(numero: Int, texto: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(SageSurface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "$numero",
                style = MaterialTheme.typography.labelLarge,
                color = AccentText
            )
        }
        Text(
            texto,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
    }
}