package br.com.alura.gestbov

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AppRegistration
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.text.format.DateUtils
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.ui.AlertDialogPadrao
import br.com.alura.gestbov.ui.BotaoBastao
import br.com.alura.gestbov.ui.OuvirBastao
import br.com.alura.gestbov.ui.porCodigo
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import br.com.alura.gestbov.ui.ResumoRebanho
import br.com.alura.gestbov.ui.ResumoRebanhoRow
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.logoFiltro
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.ForestGreen
import br.com.alura.gestbov.ui.theme.GestBovTheme
import br.com.alura.gestbov.ui.theme.LightGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextLightPrimary
import br.com.alura.gestbov.ui.theme.TextLightSecondary
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.Typography
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

//class TelaInicial : ComponentActivity() {
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        enableEdgeToEdge()
//
//        setContent {
//            GestBovTheme {
//                TelaInicialScreen()
//            }
//        }
//    }
//}

@Composable
fun TelaInicialScreen(
    nomeUsuario: String,
    onAbrirAnimais: () -> Unit,
    onAbrirManejo: () -> Unit,
    onAbrirPesagem: () -> Unit,
    onAbrirHistorico: () -> Unit,
    onSair: () -> Unit,
    modifier: Modifier = Modifier,
    resumo: ResumoRebanho = ResumoRebanho(),
    /** Registros que só existem no celular (animais + aplicações). */
    pendentes: Int = 0,
    online: Boolean = true,
    /** Quando a última sincronização terminou (millis). null = ainda não sincronizou. */
    ultimaSincronizacao: Long? = null,
    /** Sincroniza na mão (quando o app não sincronizou sozinho). */
    onSincronizar: () -> Unit = {},
    /** true enquanto uma sincronização está rodando. */
    sincronizando: Boolean = false,
    /** Bastão: ler um brinco aqui abre a ficha do animal. */
    bastao: BastaoBluetooth? = null,
    animais: List<Animal> = emptyList(),
    onAbrirFicha: (Animal) -> Unit = {},
    onCadastrarComRfid: (String) -> Unit = {},
    onAbrirAparencia: () -> Unit = {},
    /** Resumo do dia (cadastrados, pendentes, erros) e o envio dele por WhatsApp. */
    resumoDia: br.com.alura.gestbov.ui.ResumoDia? = null,
    onCompartilharResumo: () -> Unit = {}
) {
    var rfidNaoEncontrado by remember { mutableStateOf<String?>(null) }

    // Tela inicial = "Ler brinco": passou o bastão, abre a ficha. Sem dono, oferece cadastrar.
    OuvirBastao(bastao, jaCadastrado = { animais.porCodigo(it) != null }) { codigo ->
        val achado = animais.porCodigo(codigo)
        if (achado != null) onAbrirFicha(achado) else rfidNaoEncontrado = codigo
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Topo(onClick = onSair, onAparencia = onAbrirAparencia)

        Conteudo(
            nomeUsuario = nomeUsuario,
            resumo = resumo,
            onAbrirAnimais = onAbrirAnimais,
            onAbrirManejo = onAbrirManejo,
            onAbrirPesagem = onAbrirPesagem,
            onAbrirHistorico = onAbrirHistorico,
            pendentes = pendentes,
            online = online,
            ultimaSincronizacao = ultimaSincronizacao,
            onSincronizar = onSincronizar,
            sincronizando = sincronizando,
            bastao = bastao,
            resumoDia = resumoDia,
            onCompartilharResumo = onCompartilharResumo,
            modifier = Modifier.weight(1f)
        )
    }

    rfidNaoEncontrado?.let { codigo ->
        AlertDialogPadrao(
            onDismissRequest = { rfidNaoEncontrado = null },
            title = { Text("Brinco não cadastrado") },
            text = { Text("Nenhum animal tem o RFID $codigo.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        rfidNaoEncontrado = null
                        onCadastrarComRfid(codigo)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cadastrar animal") }
            },
            dismissButton = {
                TextButton(
                    onClick = { rfidNaoEncontrado = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Fechar") }
            }
        )
    }
}

@Composable
fun Topo(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAparencia: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .padding(top = 30.dp, bottom = 15.dp)
            .statusBarsPadding()
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.logo2),
            contentDescription = "Logo topo",
            // no tema escuro a logo (verde escuro) é pintada de verde claro, como no splash e no login
            colorFilter = logoFiltro(),
            modifier = Modifier
                .width(200.dp)
                .height(40.dp)
        )

        Spacer(Modifier.weight(1f))

        if (onAparencia != null) {
            IconButton(
                onClick = onAparencia,
                modifier = Modifier
                    .size(48.dp)
                    .background(Surface, CircleShape)
                    .border(1.5.dp, Border, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Aparência e uso",
                    tint = AccentText,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
        }

        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .background(Surface, CircleShape)
                .border(1.5.dp, Border, CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Logout,
                contentDescription = "Sair",
                tint = AccentText,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
    }
}

/** Itens da lista antes dos cards arrastáveis: cabeçalho + atalhos de campo + números do rebanho. */
private const val ITENS_ANTES_DOS_CARDS = 3

enum class TipoCard {
    MANEJO,
    PESAGEM,
    CADASTRO,
    HISTORICO
}


@Composable
fun Conteudo(
    modifier: Modifier = Modifier,
    nomeUsuario: String = "",
    resumo: ResumoRebanho = ResumoRebanho(),
    onAbrirAnimais: () -> Unit = {},
    onAbrirManejo: () -> Unit = {},
    onAbrirPesagem: () -> Unit = {},
    onAbrirHistorico: () -> Unit = {},
    pendentes: Int = 0,
    online: Boolean = true,
    ultimaSincronizacao: Long? = null,
    onSincronizar: () -> Unit = {},
    sincronizando: Boolean = false,
    bastao: BastaoBluetooth? = null,
    resumoDia: br.com.alura.gestbov.ui.ResumoDia? = null,
    onCompartilharResumo: () -> Unit = {}
) {

    val cards = remember {
        mutableStateListOf(
            TipoCard.MANEJO,
            TipoCard.PESAGEM,
            TipoCard.CADASTRO,
            TipoCard.HISTORICO
        )
    }

    val lazyListState = rememberLazyListState()

    val reorderableState = rememberReorderableLazyListState(
        lazyListState
    ) { from, to ->

        // Ignora o cabeçalho, os atalhos e os números do rebanho (3 itens antes dos cards)
        val origem = from.index - ITENS_ANTES_DOS_CARDS
        val destino = to.index - ITENS_ANTES_DOS_CARDS

        if (
            origem in cards.indices &&
            destino in cards.indices
        ) {
            cards.add(
                destino,
                cards.removeAt(origem)
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),

        state = lazyListState,

        contentPadding = PaddingValues(
            top = 24.dp,
            bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        ),

        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // Cabeçalho
        item {
            Column {
                Text(
                    text = if (nomeUsuario.isBlank()) "Olá!" else "Olá, $nomeUsuario!",
                    style = Typography.headlineLarge
                )

                Text(
                    text = "O que você quer fazer hoje?"
                )
            }
        }

        // Atalhos do dia a dia no curral: bastão e o que falta enviar
        item {
            AtalhosCampo(
                bastao = bastao,
                pendentes = pendentes,
                online = online,
                ultimaSincronizacao = ultimaSincronizacao,
                onSincronizar = onSincronizar,
                sincronizando = sincronizando,
                resumoDia = resumoDia,
                onCompartilharResumo = onCompartilharResumo
            )
        }

        // Números do rebanho (animais, carência, última pesagem)
        item {
            ResumoRebanhoRow(resumo = resumo)
        }

        // Lista de cards
        items(
            cards,
            key = { it }
        ) { tipo ->

            ReorderableItem(
                state = reorderableState,
                key = tipo
            ) { isDragging ->

                when (tipo) {

                    TipoCard.MANEJO -> {
                        CardManejoSanitario(
                            onClick = onAbrirManejo,
                            modifier = Modifier
                                .longPressDraggableHandle()
                        )
                    }

                    TipoCard.PESAGEM -> {
                        CardPesagem(
                            onClick = onAbrirPesagem,
                            modifier = Modifier
                                .longPressDraggableHandle()
                        )
                    }

                    TipoCard.CADASTRO -> {
                        CardCadastro(
                            onClick = onAbrirAnimais,
                            modifier = Modifier
                                .longPressDraggableHandle()
                        )
                    }

                    TipoCard.HISTORICO -> {
                        CardHistorico(
                            onClick = onAbrirHistorico,
                            modifier = Modifier
                                .longPressDraggableHandle()
                        )
                    }
                }
            }
        }

        // Rodapé
        item {
            Text(
                text = "© 2025 TrackBov - Gerenciamento de controle bovino",
                style = Typography.bodySmall,
                color = AccentText
            )
        }
    }
}


/** Parte de cima da tela inicial: situação do bastão e do envio ao site. */
@Composable
private fun AtalhosCampo(
    bastao: BastaoBluetooth?,
    pendentes: Int,
    online: Boolean,
    ultimaSincronizacao: Long?,
    onSincronizar: () -> Unit,
    sincronizando: Boolean,
    resumoDia: br.com.alura.gestbov.ui.ResumoDia? = null,
    onCompartilharResumo: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (bastao != null && bastao.disponivel) {
            CartaoLerBrinco(bastao)
        }

        StatusEnvio(
            pendentes = pendentes,
            online = online,
            ultimaSincronizacao = ultimaSincronizacao,
            onSincronizar = onSincronizar,
            sincronizando = sincronizando
        )

        // fica no mesmo item da lista: os cards arrastáveis contam a posição a partir daqui
        if (resumoDia != null && !resumoDia.vazio) {
            br.com.alura.gestbov.ui.CardResumoDia(
                resumo = resumoDia,
                onCompartilhar = onCompartilharResumo
            )
        }
    }
}

@Composable
private fun CartaoLerBrinco(bastao: BastaoBluetooth) {
    val estado by bastao.estado.collectAsState()
    val conectado = estado.status == StatusBastao.CONECTADO
    val forma = RoundedCornerShape(20.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(SageSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Sensors,
                contentDescription = null,
                tint = AccentText,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = when (estado.status) {
                StatusBastao.CONECTADO -> "Bastão conectado"
                StatusBastao.CONECTANDO, StatusBastao.RECONECTANDO -> "Conectando…"
                else -> "Bastão desconectado"
            },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = if (conectado) SuccessText else TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // o texto ao lado já diz o estado: aqui só o ícone, para não espremer o texto com fonte grande
        BotaoBastao(bastao, compacto = true)
    }
}

private data class SituacaoEnvio(
    val titulo: String,
    val fundo: Color,
    val cor: Color,
    val icone: ImageVector
)

@Composable
private fun StatusEnvio(
    pendentes: Int,
    online: Boolean,
    ultimaSincronizacao: Long?,
    onSincronizar: () -> Unit,
    sincronizando: Boolean
) {
    val situacao = when {
        !online -> SituacaoEnvio(
            titulo = if (pendentes > 0) "Sem internet · $pendentes aguardando envio"
            else "Sem internet · o que cadastrar fica salvo no celular",
            fundo = WarningBg, cor = WarningText, icone = Icons.Outlined.CloudOff
        )
        pendentes > 0 -> SituacaoEnvio(
            titulo = "$pendentes ${if (pendentes == 1) "registro aguardando" else "registros aguardando"} envio",
            fundo = WarningBg, cor = WarningText, icone = Icons.Outlined.CloudUpload
        )
        else -> SituacaoEnvio(
            titulo = "Tudo enviado",
            fundo = SuccessBg, cor = SuccessText, icone = Icons.Outlined.CloudDone
        )
    }
    val quando = ultimaSincronizacao?.let { "Última sincronização: ${textoQuando(it)}" }
        ?: "Ainda não sincronizou neste celular"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(situacao.fundo, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = situacao.icone,
            contentDescription = null,
            tint = situacao.cor,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = situacao.titulo,
                style = MaterialTheme.typography.titleSmall,
                color = situacao.cor
            )
            Text(
                text = if (sincronizando) "Sincronizando…" else quando,
                style = MaterialTheme.typography.bodySmall,
                color = situacao.cor
            )
        }
        // Sincronização manual: para quando o app não sincronizou sozinho (sinal fraco, faixa
        // fechada, dado desatualizado). Sem internet não adianta tocar: fica desligado.
        if (sincronizando) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
                color = situacao.cor
            )
        } else {
            TextButton(onClick = onSincronizar, enabled = online) {
                Icon(
                    imageVector = Icons.Outlined.Sync,
                    contentDescription = null,
                    tint = if (online) situacao.cor else situacao.cor.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Sincronizar",
                    modifier = Modifier.padding(start = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (online) situacao.cor else situacao.cor.copy(alpha = 0.4f)
                )
            }
        }
    }
}

/** "hoje às 14:32" ou "28/11 às 09:05". */
private fun textoQuando(millis: Long): String {
    val local = Locale.forLanguageTag("pt-BR")
    val hora = SimpleDateFormat("HH:mm", local).format(Date(millis))
    return if (DateUtils.isToday(millis)) {
        "hoje às $hora"
    } else {
        SimpleDateFormat("dd/MM", local).format(Date(millis)) + " às " + hora
    }
}

/** Atalho compacto para o histórico (os outros cards são grandes, este é uma faixa). */
@Composable
fun CardHistorico(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val forma = RoundedCornerShape(24.dp)

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Border, forma),
        shape = forma,
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(SageSurface, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = AccentText,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Histórico",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Manejos, entradas, saídas e pesagens por mês",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = AccentText,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun CardManejoSanitario(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val forma = RoundedCornerShape(28.dp)

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .shadow(
                elevation = 12.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.26f),
                spotColor = PrimaryGreen.copy(alpha = 0.26f)
            ),
        shape = forma,
        colors = CardDefaults.cardColors(containerColor = PrimaryGreen)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {

            // Círculos decorativos no canto superior direito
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

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Quadrado do ícone
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HealthAndSafety,
                        contentDescription = null,
                        tint = OnBrand,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Manejo sanitário",
                            style = MaterialTheme.typography.titleLarge,
                            lineHeight = 30.sp,
                            color = OnBrand
                        )
                        Text(
                            text = "Vacinas, vermífugos e tratamentos do rebanho.",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp,
                            color = LightGreen
                        )
                    }

                    // Botão circular com a seta
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(Background, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Acessar manejo sanitário",
                            tint = AccentText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CardPesagem(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val forma = RoundedCornerShape(28.dp)

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .shadow(
                elevation = 12.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.26f),
                spotColor = PrimaryGreen.copy(alpha = 0.26f)
            ),
        shape = forma,
        colors = CardDefaults.cardColors(containerColor = SageSurface)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 70.dp, y = (-70).dp)
                    .size(210.dp)
                    .background(PrimaryGreen.copy(alpha = 0.07f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 20.dp, y = (-20).dp)
                    .size(110.dp)
                    .background(PrimaryGreen.copy(alpha = 0.07f), CircleShape)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Quadrado do ícone
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(DarkGreen, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Scale,
                        contentDescription = null,
                        tint = OnBrand,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Pesagem",
                            style = MaterialTheme.typography.titleLarge,
                            lineHeight = 30.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Registre o peso dos animais e acompanhe o ganho.",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp,
                            color = TextSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(PrimaryGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Acessar pesagem",
                            tint = OnBrand,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CardCadastro(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val forma = RoundedCornerShape(28.dp)

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .shadow(
                elevation = 12.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.26f),
                spotColor = PrimaryGreen.copy(alpha = 0.26f)
            ),
        shape = forma,
        colors = CardDefaults.cardColors(containerColor = ForestGreen)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 70.dp, y = (-70).dp)
                    .size(210.dp)
                    .background(LightGreen.copy(alpha = 0.07f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 20.dp, y = (-20).dp)
                    .size(110.dp)
                    .background(LightGreen.copy(alpha = 0.07f), CircleShape)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Quadrado do ícone
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(DarkGreen, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AppRegistration,
                        contentDescription = null,
                        tint = OnBrand,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Ver e Cadastrar Animais",
                            style = MaterialTheme.typography.titleLarge,
                            lineHeight = 30.sp,
                            color = TextLightPrimary
                        )
                        Text(
                            text = "Veja seus animais cadastrados e cadastre outros",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp,
                            color = TextLightSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(PrimaryGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Ver e cadastrar animais",
                            tint = OnBrand,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}