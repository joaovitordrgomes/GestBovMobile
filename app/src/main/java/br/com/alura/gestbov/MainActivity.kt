package br.com.alura.gestbov

import br.com.alura.gestbov.ui.AlertDialogPadrao

import br.com.alura.gestbov.api.UsuarioDto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.platform.LocalDensity
import br.com.alura.gestbov.ui.FaixaConexao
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.ui.AnimaisScreen
import br.com.alura.gestbov.ui.AplicacaoManejoScreen
import br.com.alura.gestbov.ui.CadastroAnimaisScreen
import br.com.alura.gestbov.ui.FichaSanitaria
import br.com.alura.gestbov.ui.FichaScreen
import br.com.alura.gestbov.ui.GestBovViewModel
import br.com.alura.gestbov.ui.HistoricoScreen
import br.com.alura.gestbov.ui.calcularResumo
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.GestBovTheme
import br.com.alura.gestbov.ui.theme.LightGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary


private enum class Tela { INICIAL, ANIMAIS, CADASTRO, FICHA, MANEJO, HISTORICO }

class MainActivity : ComponentActivity() {

    private val viewModel: GestBovViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GestBovTheme {
                val pronto by viewModel.pronto.collectAsState()
                val sessao by viewModel.sessao.collectAsState()
                val erroLogin by viewModel.erroLogin.collectAsState()
                val carregando by viewModel.carregando.collectAsState()
                val animais by viewModel.animais.collectAsState()
                val fornecedores by viewModel.fornecedores.collectAsState()
                val errosAnimais by viewModel.errosAnimais.collectAsState()
                val carencias by viewModel.carencias.collectAsState()

                // Mantém a abertura por pelo menos 1,8s e também espera o ViewModel
                // terminar a inicialização antes de mostrar login ou tela principal.
                var splashMinimoConcluido by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(1800)
                    splashMinimoConcluido = true
                }
                val ctx = LocalContext.current

                var tela by rememberSaveable { mutableStateOf(Tela.INICIAL) }
                // RFID lido na lista que não existia: o cadastro abre já com ele
                var rfidNovo by rememberSaveable { mutableStateOf<String?>(null) }
                // id local (Room) do animal da ficha. Guarda o id, não o objeto: assim a
                // ficha sempre mostra a versão atual da lista (depois de editar, sincronizar...)
                var fichaId by rememberSaveable { mutableStateOf<Long?>(null) }
                val ficha by viewModel.ficha.collectAsState()

                // Saiu (ou a sessão expirou): o próximo login começa na tela inicial.
                LaunchedEffect(sessao == null) {
                    if (sessao == null) tela = Tela.INICIAL
                }

                val usuario = sessao?.usuario

                // Entrou: reconecta sozinho ao último bastão usado (se houver e tiver permissão)
                LaunchedEffect(usuario != null) {
                    if (usuario != null) viewModel.bastao.conectarSalvo()
                }

                val online by viewModel.online.collectAsState()
                val pendentes by viewModel.pendentes.collectAsState()
                val pendentesAnimais by viewModel.pendentesAnimais.collectAsState()
                val pendentesAplicacoes by viewModel.pendentesAplicacoes.collectAsState()
                val enviando by viewModel.enviando.collectAsState()
                val erroEnvio by viewModel.erroEnvio.collectAsState()
                var confirmarSaida by rememberSaveable { mutableStateOf(false) }
                var confirmarExcluirErros by rememberSaveable { mutableStateOf(false) }
                val qtdComErro = errosAnimais.size
                // com o teclado aberto a faixa sai da frente
                val tecladoAberto = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                // O usuário pode fechar o aviso. Ele só volta se algo mudar (conexão, contagem
                // ou o motivo do erro); um erro que não some não fica na tela para sempre.
                var faixaFechada by rememberSaveable { mutableStateOf<String?>(null) }
                val chaveFaixa = "$online|$pendentesAnimais|$pendentesAplicacoes|$erroEnvio"
                val mostrarFaixa = usuario != null && pronto && splashMinimoConcluido &&
                        (!online || pendentes > 0) && !tecladoAberto && faixaFechada != chaveFaixa

                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            // a faixa já ocupa a área dos botões do sistema: a tela não repete esse espaço
                            .then(
                                if (mostrarFaixa) Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                                else Modifier
                            )
                    ) {
                        when {
                            !splashMinimoConcluido || !pronto -> SplashGestBovScreen()

                            usuario == null -> LoginScreen(
                                erroLogin = erroLogin,
                                carregando = carregando,
                                onLoginClick = viewModel::login,
                                onCampoEditado = viewModel::limparErro,
                                onForgotPasswordClick = {
                                    android.widget.Toast.makeText(
                                        ctx,
                                        "Recuperação de senha será disponibilizada em breve. Entre em contato com o administrador da fazenda.",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            )

                            else -> when (tela) {
                                Tela.INICIAL -> {
                                    val eventosInicio by viewModel.eventos.collectAsState()
                                    val resumo = remember(animais, carencias, eventosInicio) {
                                        calcularResumo(animais, carencias, eventosInicio)
                                    }
                                    TelaInicialScreen(
                                        nomeUsuario = (usuario.name?.trim()?.takeIf { it.isNotEmpty() }
                                            ?: usuario.email.substringBefore('@'))
                                            .substringBefore(' '),
                                        resumo = resumo,
                                        onAbrirAnimais = { tela = Tela.ANIMAIS },
                                        onAbrirManejo = { tela = Tela.MANEJO },
                                        onAbrirHistorico = { tela = Tela.HISTORICO },
                                        onSair = {
                                            // com coisa só no celular, confirma antes (um toque sem querer não tira o usuário)
                                            if (pendentes > 0) confirmarSaida = true else viewModel.logout()
                                        }
                                    )
                                    if (confirmarSaida) {
                                        AlertDialogPadrao(
                                            onDismissRequest = { confirmarSaida = false },
                                            title = { Text("Dados ainda não enviados") },
                                            text = {
                                                Text(
                                                    (if (pendentes == 1) {
                                                        "Há 1 registro que ainda não subiu para a base. "
                                                    } else {
                                                        "Há $pendentes registros que ainda não subiram para a base. "
                                                    }) + "Ao sair, os dados da fazenda são apagados deste celular " +
                                                            "e esses registros serão PERDIDOS.\n\n" +
                                                            "Conecte-se à internet e espere o envio terminar antes de sair."
                                                )
                                            },
                                            confirmButton = {
                                                TextButton(onClick = {
                                                    confirmarSaida = false
                                                    viewModel.logout()
                                                }) {
                                                    Text("Sair e apagar", color = MaterialTheme.colorScheme.error)
                                                }
                                            },
                                            dismissButton = {
                                                TextButton(onClick = { confirmarSaida = false }) {
                                                    Text("Continuar no app")
                                                }
                                            }
                                        )
                                    }
                                }

                                Tela.MANEJO -> {
                                    val lote by viewModel.lote.collectAsState()
                                    val itensDesatualizados by viewModel.itensDesatualizados.collectAsState()
                                    // Não sai no meio do envio (a aplicação segue no ViewModel, mas
                                    // o resultado precisa ser visto)
                                    BackHandler { if (!lote.aplicando) tela = Tela.INICIAL }
                                    // Ao abrir: puxa o rebanho para ter os animais atualizados
                                    LaunchedEffect(Unit) { viewModel.sincronizar() }
                                    AplicacaoManejoScreen(
                                        animais = animais,
                                        bastao = viewModel.bastao,
                                        // produtos já cadastrados no estoque (mesma fonte da ficha)
                                        onCarregarItens = viewModel::carregarItensSanitarios,
                                        lote = lote,
                                        online = online,
                                        itensDesatualizados = itensDesatualizados,
                                        onFinalizar = viewModel::aplicarEmLote,
                                        onTentarNovamente = viewModel::tentarNovamenteLote,
                                        onFecharLote = viewModel::fecharLote,
                                        onConcluir = {
                                            viewModel.fecharLote()
                                            tela = Tela.INICIAL
                                        },
                                        onVoltar = { tela = Tela.INICIAL }
                                    )
                                }

                                Tela.HISTORICO -> {
                                    BackHandler { tela = Tela.INICIAL }
                                    val eventos by viewModel.eventos.collectAsState()
                                    HistoricoScreen(
                                        eventos = eventos,
                                        onVoltar = { tela = Tela.INICIAL }
                                    )
                                }

                                Tela.ANIMAIS -> {
                                    BackHandler { tela = Tela.INICIAL }
                                    // Ao abrir a lista: puxa o rebanho da fazenda no banco.
                                    LaunchedEffect(Unit) { viewModel.sincronizar() }
                                    // última pesagem de cada animal (do histórico), para o filtro "sem pesagem recente"
                                    val eventosAnimais by viewModel.eventos.collectAsState()
                                    val ultimaPesagem = remember(eventosAnimais) {
                                        eventosAnimais
                                            .filter { it.tipo == TipoEvento.PESAGEM }
                                            .groupBy { it.brinco.trim().lowercase() }
                                            .mapValues { (_, lista) -> lista.maxOf { it.dataHora } }
                                    }
                                    AnimaisScreen(
                                        animais = animais,
                                        onVoltar = { tela = Tela.INICIAL },
                                        onCadastrar = { rfidNovo = null; tela = Tela.CADASTRO },
                                        onAbrirFicha = { fichaId = it.id; tela = Tela.FICHA },
                                        nomeFazenda = usuario.fazenda?.nome,
                                        bastao = viewModel.bastao,
                                        onCadastrarComRfid = { rfidNovo = it; tela = Tela.CADASTRO },
                                        carencias = carencias,
                                        ultimaPesagem = ultimaPesagem,
                                        errosEnvio = errosAnimais
                                    )
                                }

                                Tela.FICHA -> {
                                    BackHandler { tela = Tela.ANIMAIS }
                                    val animal = animais.firstOrNull { it.id == fichaId }
                                    if (animal == null) {
                                        // excluído ou removido na sincronia: volta para a lista
                                        // (lista vazia = ainda carregando do Room; espera)
                                        LaunchedEffect(animais) {
                                            if (animais.isNotEmpty()) tela = Tela.ANIMAIS
                                        }
                                        Box(Modifier.fillMaxSize().background(Background))
                                    } else {
                                        FichaScreen(
                                            animal = animal,
                                            ficha = ficha.takeIf { it.animalId == animal.id }
                                                ?: FichaSanitaria(animalId = animal.id, carregando = true),
                                            animais = animais,
                                            lotesExistentes = animais.map { it.lote }
                                                .filter { it.isNotBlank() }.distinct().sorted(),
                                            pastosExistentes = animais.map { it.pasto }
                                                .filter { it.isNotBlank() }.distinct().sorted(),
                                            onVoltar = { tela = Tela.ANIMAIS },
                                            onRecarregar = { viewModel.carregarFicha(animal) },
                                            onSalvarEdicao = viewModel::salvarEdicao,
                                            onExcluir = viewModel::excluirAnimal,
                                            podeExcluir = usuario.podeExcluirAnimais(),
                                            fornecedores = fornecedores,
                                            onCadastrarFornecedor = viewModel::cadastrarFornecedor,
                                            erroEnvio = errosAnimais[animal.id],
                                            onCarregarItens = viewModel::carregarItensSanitarios,
                                            onAplicar = { itemId, dose, data, obs, resultado ->
                                                viewModel.aplicarMedicamento(animal, itemId, dose, data, obs, resultado)
                                            },
                                            onAbrirOutro = { fichaId = it.id },
                                            onCadastrarComRfid = { rfidNovo = it; tela = Tela.CADASTRO },
                                            bastao = viewModel.bastao
                                        )
                                    }
                                }

                                Tela.CADASTRO -> {
                                    BackHandler { tela = Tela.ANIMAIS }
                                    CadastroAnimaisScreen(
                                        brincosExistentes = animais.map { it.brinco }.toSet(),
                                        lotesExistentes = animais.map { it.lote }.distinct().sorted(),
                                        pastosExistentes = animais
                                            .map { it.pasto }
                                            .filter { it.isNotBlank() }
                                            .distinct()
                                            .sorted(),
                                        onVoltar = { tela = Tela.ANIMAIS },
                                        onSalvar = viewModel::cadastrarAnimais,
                                        femeasExistentes = animais
                                            .filter { it.sexo == Sexo.FEMEA }
                                            .map { it.brinco }
                                            .toSet(),
                                        machosExistentes = animais
                                            .filter { it.sexo == Sexo.MACHO }
                                            .map { it.brinco }
                                            .toSet(),
                                        rfidsExistentes = animais
                                            .filter { !it.rfid.isNullOrBlank() }
                                            .associate { it.rfid!!.trim() to it.brinco },
                                        bastao = viewModel.bastao,
                                        rfidInicial = rfidNovo,
                                        fornecedores = fornecedores,
                                        onCadastrarFornecedor = viewModel::cadastrarFornecedor
                                    )
                                }
                            }
                        }
                    } // Box
                    if (mostrarFaixa) {
                        FaixaConexao(
                            online = online,
                            pendentesAnimais = pendentesAnimais,
                            pendentesAplicacoes = pendentesAplicacoes,
                            onEnviarAgora = viewModel::sincronizar,
                            erro = erroEnvio,
                            enviando = enviando,
                            onFechar = { faixaFechada = chaveFaixa },
                            animaisComErro = qtdComErro,
                            onExcluirComErro = { confirmarExcluirErros = true }
                        )
                    }
                    if (confirmarExcluirErros && qtdComErro > 0) {
                        AlertDialogPadrao(
                            onDismissRequest = { confirmarExcluirErros = false },
                            title = {
                                Text(if (qtdComErro == 1) "Excluir este animal?" else "Excluir $qtdComErro animais?")
                            },
                            text = {
                                Text(
                                    "Os dados ${if (qtdComErro == 1) "dele" else "deles"} existem só neste celular " +
                                            "e a base recusou o envio. Ao excluir, eles serão PERDIDOS, junto com " +
                                            "as aplicações que ainda não subiram. Nada é apagado na base."
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirmarExcluirErros = false
                                    viewModel.descartarNaoEnviados()
                                }) {
                                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmarExcluirErros = false }) { Text("Cancelar") }
                            }
                        )
                    }
                } // Column
            }
        }
    }
}

@Composable
private fun SplashGestBovScreen() {
    var iniciarAnimacao by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(120)
        iniciarAnimacao = true
    }

    val logoAlpha by animateFloatAsState(
        targetValue = if (iniciarAnimacao) 1f else 0f,
        animationSpec = tween(durationMillis = 850),
        label = "logoAlpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (iniciarAnimacao) 1f else 0.82f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 180f
        ),
        label = "logoScale"
    )
    val textoAlpha by animateFloatAsState(
        targetValue = if (iniciarAnimacao) 1f else 0f,
        animationSpec = tween(durationMillis = 700, delayMillis = 350),
        label = "textoAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "Logo GestBov",
                modifier = Modifier
                    .width(235.dp)
                    .height(205.dp)
                    .graphicsLayer {
                        alpha = logoAlpha
                        scaleX = logoScale
                        scaleY = logoScale
                    },
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "GESTÃO BOVINA",
                modifier = Modifier.graphicsLayer { alpha = textoAlpha },
                color = DarkGreen,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 4.sp
            )

            Spacer(modifier = Modifier.height(34.dp))

            CircularProgressIndicator(
                modifier = Modifier
                    .size(25.dp)
                    .graphicsLayer { alpha = textoAlpha },
                color = PrimaryGreen,
                strokeWidth = 2.5.dp
            )
        }
    }
}

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    erroLogin: String? = null,
    carregando: Boolean = false,
    onLoginClick: (email: String, password: String, keepSignedIn: Boolean) -> Unit = { _, _, _ -> },
    onCampoEditado: () -> Unit = {},
    onForgotPasswordClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
            .statusBarsPadding()
            .imePadding() // sobe junto com o teclado
    ) {
        // Área da logo: ocupa todo o espaço que sobrar
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "Logo GestBov",
                modifier = Modifier
                    .padding(top = 90.dp)
                    .width(210.dp)
                    .height(170.dp),
                contentScale = ContentScale.Fit
            )
        }

        // Card colado no rodapé
        CardLogin(
            erroLogin = erroLogin,
            carregando = carregando,
            onLoginClick = onLoginClick,
            onForgotPasswordClick = onForgotPasswordClick,
            onCampoEditado = onCampoEditado
        )
    }
}

@Composable
fun CardLogin(
    modifier: Modifier = Modifier,
    erroLogin: String? = null,
    carregando: Boolean = false,
    onLoginClick: (email: String, password: String, keepSignedIn: Boolean) -> Unit = { _, _, _ -> },
    onForgotPasswordClick: () -> Unit = {},
    onCampoEditado: () -> Unit = {}
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var keepSignedIn by rememberSaveable { mutableStateOf(false) }
    // a última edição da senha passou do limite da API e foi recusada
    var senhaLongaDemais by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Surface,
        unfocusedContainerColor = Surface,
        focusedBorderColor = PrimaryGreen,
        unfocusedBorderColor = Border,
        focusedLabelColor = PrimaryGreen,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = PrimaryGreen,
        focusedLeadingIconColor = PrimaryGreen,
        unfocusedLeadingIconColor = PrimaryGreen,
        focusedTrailingIconColor = TextSecondary,
        unfocusedTrailingIconColor = TextSecondary,
        focusedPlaceholderColor = TextSecondary,
        unfocusedPlaceholderColor = TextSecondary
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 435.dp),
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        colors = CardDefaults.cardColors(
            containerColor = LightGreen,
            contentColor = TextPrimary
        )
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 28.dp)
                .navigationBarsPadding() // não fica embaixo dos botões do sistema
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Entrar",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Acesse sua conta para gerenciar o rebanho.",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            }

            Spacer(Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Email",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; onCampoEditado() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    placeholder = { Text("seu@email.com") },
                    leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    colors = fieldColors
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Senha",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        // a API aceita senha de até 72 bytes: o excesso é recusado, com aviso
                        senhaLongaDemais = it.toByteArray(Charsets.UTF_8).size > 72
                        if (!senhaLongaDemais) password = it
                        onCampoEditado()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    placeholder = { Text("Digite sua senha") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff
                                else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Ocultar senha"
                                else "Mostrar senha"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    isError = erroLogin != null || senhaLongaDemais,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!carregando && email.isNotBlank() && password.isNotBlank())
                                onLoginClick(email.trim(), password, keepSignedIn)
                        }
                    ),
                    colors = fieldColors
                )
                if (senhaLongaDemais) {
                    Text(
                        text = "A senha pode ter no máximo 72 caracteres.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (erroLogin != null) {
                    Text(
                        text = erroLogin,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Área inteira clicável (checkbox + texto)
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = keepSignedIn,
                            onValueChange = { keepSignedIn = it },
                            role = Role.Checkbox
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = keepSignedIn,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = PrimaryGreen,
                            uncheckedColor = TextSecondary,
                            checkmarkColor = Surface
                        )
                    )
                    Text(
                        text = "Manter conectado",
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                }

                TextButton(
                    onClick = onForgotPasswordClick,
                    colors = ButtonDefaults.textButtonColors(contentColor = DarkGreen)
                ) {
                    Text(
                        text = "Esqueci a senha?",
                        fontWeight = FontWeight.Medium,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }

            Button(
                onClick = { onLoginClick(email.trim(), password, keepSignedIn) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = email.isNotBlank() && password.isNotBlank() && !carregando,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Surface,
                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                    disabledContentColor = Surface
                )
            ) {
                if (carregando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Surface,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text("Entrar", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (carregando) {
                Text(
                    text = "Conectando ao servidor… na primeira vez do dia pode levar até 1 minuto.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
    GestBovTheme {
        LoginScreen()
    }
}

/**
 * Só admin e gerente excluem animais (operador, veterinário e pecuarista não veem o botão).
 * Cargo desconhecido ou ausente mantém o botão: quem decide de verdade é o servidor.
 */
private fun UsuarioDto.podeExcluirAnimais(): Boolean =
    when (cargo?.trim()?.lowercase()) {
        null, "", "admin", "gerente" -> true
        "operador", "veterinario", "pecuarista" -> false
        else -> true
    }
