package br.com.alura.gestbov

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import br.com.alura.gestbov.ui.LinhaOuColuna
import br.com.alura.gestbov.ui.theme.letraGrande
import br.com.alura.gestbov.ui.theme.spLimitado
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AppRegistration
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.ui.AlertDialogPadrao
import br.com.alura.gestbov.ui.IndicadoresEquipamentos
import br.com.alura.gestbov.ui.OuvirBastao
import br.com.alura.gestbov.ui.ResumoRebanho
import br.com.alura.gestbov.ui.ResumoRebanhoRow
import br.com.alura.gestbov.ui.RolarParaAlvoTour
import br.com.alura.gestbov.ui.alvoTour
import br.com.alura.gestbov.ui.porCodigo
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.ForestGreen
import br.com.alura.gestbov.ui.theme.LightGreen
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextLightPrimary
import br.com.alura.gestbov.ui.theme.TextLightSecondary
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.Typography
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import br.com.alura.gestbov.ui.theme.logoFiltro
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Resumo mínimo de uma operação que ainda pode ser retomada no campo. */
data class OperacaoAtiva(
    val tipo: String,
    val detalhe: String,
    val quantidade: Int
)

@Composable
fun TelaInicialScreen(
    nomeUsuario: String,
    onAbrirAnimais: () -> Unit,
    onAbrirManejo: () -> Unit,
    onAbrirPesagem: () -> Unit,
    onAbrirHistorico: () -> Unit,
    onAbrirConferencia: () -> Unit = {},
    onAbrirMover: () -> Unit = {},
    onAbrirAnotacoes: () -> Unit = {},
    onAbrirCentral: () -> Unit = {},
    onAbrirAlertas: () -> Unit = {},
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
    /** Bastão: ler um brinco aqui pergunta o que fazer com o animal ([onAcaoAnimal]). */
    bastao: BastaoBluetooth? = null,
    /** Balança: só aparece o estado dela (a leitura de peso é na tela de pesagem). */
    balanca: BalancaBluetooth? = null,
    animais: List<Animal> = emptyList(),
    onAbrirFicha: (Animal) -> Unit = {},
    /** Animal lido pelo bastão + o que o peão escolheu fazer com ele. */
    onAcaoAnimal: (br.com.alura.gestbov.ui.AcaoAnimalLido, Animal, String) -> Unit = { _, a, _ -> onAbrirFicha(a) },
    onCadastrarComRfid: (String) -> Unit = {},
    onAbrirAparencia: () -> Unit = {},
    /** Resumo do dia (cadastrados, pendentes, erros) e o envio dele por WhatsApp. */
    resumoDia: br.com.alura.gestbov.ui.ResumoDia? = null,
    onCompartilharResumo: () -> Unit = {},
    /** Quantos alertas pedem ação (selo no sino). 0 = sem selo. */
    alertasPendentes: Int = 0,
    /** Algum deles é urgente (o selo fica vermelho em vez de amarelo). */
    alertasUrgentes: Boolean = false,
    operacoesAtivas: List<OperacaoAtiva> = emptyList(),
    /** O que este cargo vê (ver [br.com.alura.gestbov.ui.PerfilTelas]). */
    perfil: br.com.alura.gestbov.ui.PerfilTelas = br.com.alura.gestbov.ui.PerfilTelas.COMPLETO,
    /** Para os avisos da janela do animal lido: carência, pesagem, anotações, envio. */
    carencias: Map<String, String> = emptyMap(),
    ultimaPesagem: Map<String, Long> = emptyMap(),
    eventos: List<br.com.alura.gestbov.data.Evento> = emptyList(),
    errosAnimais: Map<Long, String> = emptyMap(),
    /** Foto depois da pesagem: quantos foram pesados hoje e quantos já têm foto. */
    pesadosHoje: Int = 0,
    fotografadosHoje: Int = 0,
    onAbrirFotosDepois: () -> Unit = {},
    /** Só o cargo dev vê o atalho para marcar o lado das fotos que subiram sem lado. */
    modoDesenvolvedor: Boolean = false,
    onAbrirClassificarFotos: () -> Unit = {},
    anotacoesDe: (Long) -> kotlinx.coroutines.flow.Flow<List<br.com.alura.gestbov.data.AnotacaoCampo>> = {
        kotlinx.coroutines.flow.flowOf(emptyList())
    }
) {
    var rfidNaoEncontrado by remember { mutableStateOf<String?>(null) }
    // animal lido (id local) e o código que o bastão mandou: abre a escolha do que fazer
    var lidoId by remember { mutableStateOf<Long?>(null) }
    var lidoCodigo by remember { mutableStateOf("") }
    // conta as leituras: ler o mesmo animal de novo também fala de novo
    var leituraSeq by remember { mutableStateOf(0) }
    val fala = br.com.alura.gestbov.ui.rememberFalaPesagem()

    // Tela inicial = "Ler brinco": passou o bastão, pergunta o que fazer com o animal.
    // Sem dono, oferece cadastrar. Com a escolha aberta, outra leitura troca o animal.
    OuvirBastao(bastao, jaCadastrado = { animais.porCodigo(it) != null }) { codigo ->
        val achado = animais.porCodigo(codigo)
        if (achado != null) {
            rfidNaoEncontrado = null
            lidoId = achado.id
            lidoCodigo = codigo.trim()
            leituraSeq++
        } else {
            lidoId = null
            rfidNaoEncontrado = codigo
        }
    }
    val lido = lidoId?.let { id -> animais.firstOrNull { it.id == id } }
    if (lido != null) {
        val anotacoesDoLido by remember(lido.id) { anotacoesDe(lido.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val avisos = remember(lido, carencias, ultimaPesagem, anotacoesDoLido, eventos, errosAnimais) {
            br.com.alura.gestbov.ui.avisosDoAnimal(
                lido, carencias, ultimaPesagem, anotacoesDoLido, eventos, errosAnimais[lido.id]
            )
        }
        // voz: brinco, lote e os avisos sérios (espera as anotações do animal carregarem)
        val avisosAtuais by androidx.compose.runtime.rememberUpdatedState(avisos)
        androidx.compose.runtime.LaunchedEffect(leituraSeq) {
            kotlinx.coroutines.delay(400)
            fala.falar(br.com.alura.gestbov.ui.fraseAnimalLidoInicio(lido, avisosAtuais))
        }
        br.com.alura.gestbov.ui.AcoesAnimalLidoSheet(
            animal = lido,
            avisos = avisos,
            acoes = br.com.alura.gestbov.ui.acoesDoPerfil(perfil),
            onEscolher = { acao ->
                lidoId = null
                onAcaoAnimal(acao, lido, lidoCodigo.ifEmpty { lido.brinco })
            },
            onFechar = { lidoId = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Topo(
            onAlertas = onAbrirAlertas,
            onAparencia = onAbrirAparencia,
            alertasPendentes = alertasPendentes,
            alertasUrgentes = alertasUrgentes,
            mostrarAlertas = perfil.alertas
        )

        Conteudo(
            nomeUsuario = nomeUsuario,
            resumo = resumo,
            onAbrirAnimais = onAbrirAnimais,
            onAbrirManejo = onAbrirManejo,
            onAbrirPesagem = onAbrirPesagem,
            onAbrirHistorico = onAbrirHistorico,
            onAbrirConferencia = onAbrirConferencia,
            onAbrirMover = onAbrirMover,
            onAbrirAnotacoes = onAbrirAnotacoes,
            onAbrirCentral = onAbrirCentral,
            pendentes = pendentes,
            online = online,
            ultimaSincronizacao = ultimaSincronizacao,
            onSincronizar = onSincronizar,
            sincronizando = sincronizando,
            bastao = bastao,
            balanca = balanca,
            resumoDia = resumoDia,
            onCompartilharResumo = onCompartilharResumo,
            operacoesAtivas = operacoesAtivas,
            perfil = perfil,
            pesadosHoje = pesadosHoje,
            fotografadosHoje = fotografadosHoje,
            onAbrirFotosDepois = onAbrirFotosDepois,
            modoDesenvolvedor = modoDesenvolvedor,
            onAbrirClassificarFotos = onAbrirClassificarFotos,
            modifier = Modifier.weight(1f)
        )
    }

    rfidNaoEncontrado?.let { codigo ->
        AlertDialogPadrao(
            onDismissRequest = { rfidNaoEncontrado = null },
            title = { Text("Brinco não cadastrado") },
            text = { Text("Nenhum animal tem o RFID $codigo.") },
            confirmButton = {
                if (perfil.cadastrar) TextButton(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Topo(
    onAlertas: () -> Unit,
    modifier: Modifier = Modifier,
    onAparencia: (() -> Unit)? = null,
    alertasPendentes: Int = 0,
    alertasUrgentes: Boolean = false,
    mostrarAlertas: Boolean = true
) {
    Row(
        modifier = modifier
            .statusBarsPadding()
            .padding(bottom = 8.dp)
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
                    .alvoTour("inicio.config")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Configurações",
                    tint = AccentText,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
        }

        if (mostrarAlertas) IconButton(
            onClick = onAlertas,
            modifier = Modifier
                .size(48.dp)
                .background(Surface, CircleShape)
                .border(1.5.dp, Border, CircleShape)
                .alvoTour("inicio.alertas")
        ) {
            BadgedBox(
                badge = {
                    if (alertasPendentes > 0) {
                        Badge(
                            containerColor = if (alertasUrgentes) MaterialTheme.colorScheme.error
                            else WarningText,
                            contentColor = if (alertasUrgentes) MaterialTheme.colorScheme.onError
                            else WarningBg
                        ) {
                            Text(if (alertasPendentes > 9) "9+" else alertasPendentes.toString())
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = when (alertasPendentes) {
                        0 -> "Alertas"
                        1 -> "Alertas: 1 pede atenção"
                        else -> "Alertas: $alertasPendentes pedem atenção"
                    },
                    tint = AccentText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(16.dp))
    }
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
    onAbrirConferencia: () -> Unit = {},
    onAbrirMover: () -> Unit = {},
    onAbrirAnotacoes: () -> Unit = {},
    onAbrirCentral: () -> Unit = {},
    pendentes: Int = 0,
    online: Boolean = true,
    ultimaSincronizacao: Long? = null,
    onSincronizar: () -> Unit = {},
    sincronizando: Boolean = false,
    bastao: BastaoBluetooth? = null,
    balanca: BalancaBluetooth? = null,
    resumoDia: br.com.alura.gestbov.ui.ResumoDia? = null,
    onCompartilharResumo: () -> Unit = {},
    operacoesAtivas: List<OperacaoAtiva> = emptyList(),
    perfil: br.com.alura.gestbov.ui.PerfilTelas = br.com.alura.gestbov.ui.PerfilTelas.COMPLETO,
    pesadosHoje: Int = 0,
    fotografadosHoje: Int = 0,
    onAbrirFotosDepois: () -> Unit = {},
    modoDesenvolvedor: Boolean = false,
    onAbrirClassificarFotos: () -> Unit = {}
) {
    val lazyListState = rememberLazyListState()

    // durante o tour, a lista rola até o item destacado (índices = ordem dos item {} abaixo)
    RolarParaAlvoTour(lazyListState) {
        mapOf(
            "inicio.dispositivos" to 1,
            "inicio.card.manejo" to 2,
            "inicio.card.pesagem" to 2,
            "inicio.card.animais" to 2,
            "inicio.card.historico" to 2,
            "inicio.sincronizacao" to 3,
            "inicio.resumo" to 4
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),

        state = lazyListState,

        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        ),

        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        // 0 · Cabeçalho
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

        if (operacoesAtivas.isNotEmpty()) {
            item {
                CardOperacoesEmAndamento(
                    operacoes = operacoesAtivas,
                    onAbrirPesagem = onAbrirPesagem,
                    onAbrirManejo = onAbrirManejo
                )
            }
        }

        // só aparece em dia de pesagem e enquanto falta foto de algum pesado de hoje
        if (perfil.pesagem && pesadosHoje > 0 && fotografadosHoje < pesadosHoje) {
            item {
                CardAtalhoLargo(
                    titulo = "Fotografar pesados de hoje",
                    descricao = "$fotografadosHoje de $pesadosHoje com foto · toque e escolha o brinco",
                    icone = Icons.Outlined.PhotoCamera,
                    onClick = onAbrirFotosDepois
                )
            }
        }

        if (modoDesenvolvedor) {
            item {
                CardAtalhoLargo(
                    titulo = "Classificar fotos (dev)",
                    descricao = "Marque de que lado é cada foto que subiu sem lado",
                    icone = Icons.Outlined.PhotoCamera,
                    onClick = onAbrirClassificarFotos
                )
            }
        }

        if (perfil.resumo) item {
            ResumoRebanhoRow(resumo = resumo, modifier = Modifier.alvoTour("inicio.resumo"))
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusEnvio(
                    pendentes = pendentes,
                    online = online,
                    ultimaSincronizacao = ultimaSincronizacao,
                    onSincronizar = onSincronizar,
                    sincronizando = sincronizando
                )

            }
        }

        // 1 · Bastão e balança: estado da conexão e o que o bastão faz nesta tela
        item {
            CardEquipamentos(
                bastao = bastao,
                balanca = balanca,
                onClick = onAbrirCentral,
                modifier = Modifier.alvoTour("inicio.dispositivos")
            )
        }

        // 2 · As quatro tarefas, sem rolar a tela
        item {
            GradeAtalhos(
                onAbrirManejo = onAbrirManejo,
                onAbrirPesagem = onAbrirPesagem,
                onAbrirAnimais = onAbrirAnimais,
                onAbrirHistorico = onAbrirHistorico,
                onAbrirConferencia = onAbrirConferencia,
                onAbrirMover = onAbrirMover,
                onAbrirAnotacoes = onAbrirAnotacoes,
                perfil = perfil
            )
        }

        if (perfil.resumo) item {
            if (resumoDia != null && !resumoDia.vazio) {
                br.com.alura.gestbov.ui.CardResumoDia(
                    resumo = resumoDia,
                    onCompartilhar = onCompartilharResumo
                )
            }
        }


        // Rodapé
        item {
            Text(
                text = "© 2026 GestBov - Gerenciamento de controle bovino",
                style = Typography.bodySmall,
                color = AccentText
            )
        }
    }
}

@Composable
private fun CardOperacoesEmAndamento(
    operacoes: List<OperacaoAtiva>,
    onAbrirPesagem: () -> Unit,
    onAbrirManejo: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, Border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Operações em andamento", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            operacoes.forEach { operacao ->
                val abrir = if (operacao.tipo == "Pesagem") onAbrirPesagem else onAbrirManejo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = abrir)
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (operacao.tipo == "Pesagem") Icons.Outlined.Scale else Icons.Outlined.HealthAndSafety,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(25.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(operacao.tipo, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(operacao.detalhe, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(operacao.quantidade.toString(), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("animais", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Retomar ${operacao.tipo}", tint = AccentText)
                }
            }
        }
    }
}

/**
 * Quadro único dos equipamentos de campo: estado do bastão e da balança e, embaixo, o que
 * fazer. Tocar abre a tela Dispositivos.
 */
@Composable
private fun CardEquipamentos(
    bastao: BastaoBluetooth?,
    balanca: BalancaBluetooth?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(18.dp)
    val estadoBastao = bastao?.estado?.collectAsStateWithLifecycle()?.value
    val bastaoConectado = estadoBastao?.status == StatusBastao.CONECTADO
    val dica = when {
        bastao == null -> "Toque para ver os dispositivos."
        bastaoConectado -> "Passe o bastão no brinco para ver o animal e escolher o que fazer."
        else -> "Toque para conectar o bastão e a balança."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .clickable(role = Role.Button, onClickLabel = "Abrir dispositivos", onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IndicadoresEquipamentos(bastao = bastao, balanca = balanca, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = dica,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = if (bastaoConectado) SuccessText else TextSecondary
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = AccentText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ============================================================ atalhos (grade 2×2)

@Composable
private fun GradeAtalhos(
    onAbrirManejo: () -> Unit,
    onAbrirPesagem: () -> Unit,
    onAbrirAnimais: () -> Unit,
    onAbrirHistorico: () -> Unit,
    onAbrirConferencia: () -> Unit,
    onAbrirMover: () -> Unit,
    onAbrirAnotacoes: () -> Unit,
    perfil: br.com.alura.gestbov.ui.PerfilTelas = br.com.alura.gestbov.ui.PerfilTelas.COMPLETO
) {
    // Só os atalhos que o cargo usa, na ordem de importância no curral. As cores se alternam
    // pela posição (escuro/claro), então a grade fica bonita com qualquer quantidade.
    data class Atalho(val titulo: String, val descricao: String, val icone: ImageVector, val alvo: String, val onClick: () -> Unit)
    val atalhos = buildList {
        if (perfil.manejo) add(Atalho("Manejo sanitário", "Vacinas, vermífugos e tratamentos", Icons.Outlined.HealthAndSafety, "inicio.card.manejo", onAbrirManejo))
        if (perfil.pesagem) add(Atalho("Pesagem", "Peso dos animais e ganho", Icons.Outlined.Scale, "inicio.card.pesagem", onAbrirPesagem))
        add(Atalho("Animais", if (perfil.cadastrar) "Ver a lista e cadastrar" else "Ver a lista e as fichas", Icons.Outlined.AppRegistration, "inicio.card.animais", onAbrirAnimais))
        if (perfil.mover) add(Atalho("Mover animais", "Passe o bastão e troque o estágio ou pasto de vários de uma vez", Icons.Outlined.SwapHoriz, "inicio.card.mover", onAbrirMover))
        if (perfil.anotacoes) add(Atalho("Anotações de campo", "Animal doente, bicheira e outras observações", Icons.Outlined.EditNote, "inicio.card.anotacoes", onAbrirAnotacoes))
        if (perfil.conferencia) add(Atalho("Conferência no curral", "Confira o estágio e ache animal misturado", Icons.Outlined.FactCheck, "inicio.card.conferencia", onAbrirConferencia))
    }
    // estilos: verde forte, verde floresta, claro (sálvia), superfície
    @Composable
    fun Cartao(a: Atalho, indice: Int, modifier: Modifier) {
        when (indice % 4) {
            0 -> CardAtalho(a.titulo, a.descricao, a.icone, fundo = PrimaryGreen, corTitulo = OnBrand,
                corDescricao = LightGreen, fundoIcone = Color.White.copy(alpha = 0.16f), onClick = a.onClick,
                modifier = modifier.alvoTour(a.alvo), borda = Border)
            1 -> CardAtalho(a.titulo, a.descricao, a.icone, fundo = ForestGreen, corTitulo = TextLightPrimary,
                corDescricao = LightGreen, fundoIcone = DarkGreen, onClick = a.onClick,
                modifier = modifier.alvoTour(a.alvo), borda = Border)
            2 -> CardAtalho(a.titulo, a.descricao, a.icone, fundo = SageSurface, corTitulo = TextPrimary,
                corDescricao = TextSecondary, fundoIcone = DarkGreen, onClick = a.onClick,
                modifier = modifier.alvoTour(a.alvo), borda = Border)
            else -> CardAtalho(a.titulo, a.descricao, a.icone, fundo = Surface, corTitulo = TextPrimary,
                corDescricao = TextSecondary, fundoIcone = SageSurface, corIcone = AccentText, onClick = a.onClick,
                modifier = modifier.alvoTour(a.alvo), borda = Border)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // sempre 2 por linha (com letra grande o cartão fica mais enxuto, ver CardAtalho)
        atalhos.chunked(2).forEachIndexed { linha, par ->
            LinhaOuColuna(espaco = 14.dp, mesmaAltura = true, empilhar = false) {
                par.forEachIndexed { k, a -> Cartao(a, linha * 2 + k, Modifier.parte()) }
            }
        }

        if (perfil.historico) CardAtalhoLargo(
            titulo = "Histórico",
            descricao = "Manejos e pesagens por mês",
            icone = Icons.Outlined.History,
            onClick = onAbrirHistorico
        )
    }
}

/** Atalho largo (uma linha): ícone, título, explicação e seta. */
@Composable
private fun CardAtalhoLargo(
    titulo: String,
    descricao: String,
    icone: ImageVector,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(24.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Border, forma),
        shape = forma,
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(44.dp).background(SageSurface, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icone,
                    contentDescription = null,
                    tint = AccentText,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    descricao,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = spLimitado(13f, maximo = 1.25f),
                    lineHeight = spLimitado(17f, maximo = 1.25f),
                    color = TextSecondary
                )
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = AccentText)
        }
    }
}

/** Atalho compacto: ícone em cima, título e uma linha de explicação embaixo. */
@Composable
private fun CardAtalho(
    titulo: String,
    descricao: String,
    icone: ImageVector,
    fundo: Color,
    corTitulo: Color,
    corDescricao: Color,
    fundoIcone: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    corIcone: Color = OnBrand,
    borda: Color? = null
) {
    val forma = RoundedCornerShape(24.dp)
    // O ícone virou marca d'água: grande, esverdeado e meio transparente no canto de baixo,
    // atrás do texto. Não ocupa mais espaço no layout, então o texto sobe para o topo e o
    // cartão fica mais baixo. Verde claro nos cartões escuros, verde da marca nos claros.
    val grande = letraGrande()
    val cartaoEscuro = fundo.luminance() < 0.4f
    val corMarca = if (cartaoEscuro) LightGreen.copy(alpha = 0.22f) else PrimaryGreen.copy(alpha = 0.14f)
    Card(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 104.dp)
            .then(if (borda != null) Modifier.border(1.dp, borda, forma) else Modifier),
        shape = forma, // o Card recorta: a marca d'água pode passar da borda
        colors = CardDefaults.cardColors(containerColor = fundo)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icone,
                contentDescription = null,
                tint = corMarca,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 14.dp, y = 14.dp)
                    .size(84.dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (grande) 12.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // com letra grande o título e a descrição crescem só até 1,25:
                // "Conferência" cabe na meia largura sem quebrar no meio da palavra
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = spLimitado(16f, maximo = 1.25f),
                    lineHeight = spLimitado(20f, maximo = 1.25f),
                    color = corTitulo,
                    maxLines = if (grande) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = descricao,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = spLimitado(13f, maximo = 1.25f),
                    lineHeight = spLimitado(17f, maximo = 1.25f),
                    color = corDescricao,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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
    val forma = RoundedCornerShape(18.dp)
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
    // letra grande: frase curta e botão só com o ícone (a frase quebrava em ": hoje às")
    val grande = letraGrande()
    val quando = ultimaSincronizacao?.let {
        if (grande) "Sincronizado ${textoQuando(it)}" else "Última sincronização: ${textoQuando(it)}"
    } ?: "Ainda não sincronizou neste celular"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alvoTour("inicio.sincronizacao")
            .border(1.dp, Border, forma)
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
            if (grande) {
                IconButton(onClick = onSincronizar, enabled = online, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = "Sincronizar",
                        tint = if (online) situacao.cor else situacao.cor.copy(alpha = 0.4f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else TextButton(onClick = onSincronizar, enabled = online) {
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
