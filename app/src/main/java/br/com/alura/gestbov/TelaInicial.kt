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
import androidx.compose.material.icons.outlined.AppRegistration
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.ui.ResumoRebanho
import br.com.alura.gestbov.ui.ResumoRebanhoRow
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
    onAbrirHistorico: () -> Unit,
    onSair: () -> Unit,
    modifier: Modifier = Modifier,
    resumo: ResumoRebanho = ResumoRebanho()
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Topo(onClick = onSair)

        Conteudo(
            nomeUsuario = nomeUsuario,
            resumo = resumo,
            onAbrirAnimais = onAbrirAnimais,
            onAbrirManejo = onAbrirManejo,
            onAbrirHistorico = onAbrirHistorico,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun Topo(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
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
            modifier = Modifier
                .padding(end = 115.dp)
                .width(200.dp)
                .height(40.dp)
        )

        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(44.dp)
                .background(Surface, CircleShape)
                .border(1.5.dp, Border, CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Logout,
                contentDescription = "Sair",
                tint = DarkGreen,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Itens da lista antes dos cards arrastáveis: cabeçalho + números do rebanho. */
private const val ITENS_ANTES_DOS_CARDS = 2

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
    onAbrirHistorico: () -> Unit = {}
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

        // Ignora o cabeçalho, os números do rebanho e o rodapé (2 itens antes dos cards)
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
                color = DarkGreen
            )
        }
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
                    .background(SageGreen, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = DarkGreen,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Histórico",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Manejos, entradas, saídas e pesagens por mês",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = DarkGreen,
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
                        tint = Surface,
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
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Surface
                        )
                        Text(
                            text = "Vacinas, vermífugos e tratamentos do rebanho.",
                            fontSize = 14.sp,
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
                            tint = DarkGreen,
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
        colors = CardDefaults.cardColors(containerColor = SageGreen)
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
                        tint = Surface,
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
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Registre o peso dos animais e acompanhe o ganho.",
                            fontSize = 14.sp,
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
                            tint = Surface,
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
                        tint = Surface,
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
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextLightPrimary
                        )
                        Text(
                            text = "Veja seus animais cadastrados e cadastre outros",
                            fontSize = 14.sp,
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
                            tint = Surface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}