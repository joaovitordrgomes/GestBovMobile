package br.com.alura.gestbov.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.api.AplicacaoSanitaria
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.AnotacaoCampo
import br.com.alura.gestbov.data.TipoAnotacao
import br.com.alura.gestbov.data.sugereTratamento
import br.com.alura.gestbov.data.tratadaEm
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.api.deDataParaMillis
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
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
import java.util.Calendar
import java.util.Locale
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela

/** Na pecuária, 1 arroba = 30 kg de peso vivo. */
private const val KG_ARROBA = 30.0

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

/**
 * Ficha do animal: identificação, dados de manejo, carência e histórico
 * sanitário. Daqui saem a edição (lápis) e a aplicação de medicamento.
 */
@Composable
fun FichaScreen(
    animal: Animal,
    ficha: FichaSanitaria,
    animais: List<Animal>,
    lotesExistentes: List<String>,
    pastosExistentes: List<String>,
    onVoltar: () -> Unit,
    onRecarregar: () -> Unit,
    onSalvarEdicao: (Animal, (String?) -> Unit) -> Unit,
    onExcluir: (Animal, (String?) -> Unit) -> Unit,
    onCarregarItens: ((Result<List<ItemSanitario>>) -> Unit) -> Unit,
    onAplicar: (itemId: String, dose: Double, data: Long, obs: String?, (String?) -> Unit) -> Unit,
    onAbrirOutro: (Animal) -> Unit,
    onCadastrarComRfid: (String) -> Unit,
    modifier: Modifier = Modifier,
    bastao: BastaoBluetooth? = null,
    /** false = o cargo do usuário não permite excluir animais. */
    podeExcluir: Boolean = true,
    /** false = o cargo não edita o cadastro (peão, veterinário): some o lápis. */
    podeEditar: Boolean = true,
    fornecedores: List<br.com.alura.gestbov.data.Fornecedor> = emptyList(),
    onCadastrarFornecedor: (String, (br.com.alura.gestbov.data.Fornecedor?, String?) -> Unit) -> Unit = { _, r ->
        r(null, "Cadastro de fornecedor indisponível.")
    },
    /** Por que a base recusou este animal (só quando ainda não foi enviado). */
    erroEnvio: String? = null,
    /** Veio do "deslizar para aplicar" na lista: abre a folha de aplicação ao entrar. */
    abrirAplicacaoAoEntrar: Boolean = false,
    onAplicacaoAberta: () -> Unit = {},
    /** Veio do "Corrigir" da faixa: abre a edição já no campo do erro. */
    corrigirAoEntrar: Boolean = false,
    onCorrecaoAberta: () -> Unit = {},
    /** Protocolos da base (lista no campo de protocolo da edição). */
    protocolosExistentes: List<String> = emptyList(),
    /** Recusa por estoque do protocolo: tira o protocolo e envia de novo. null = sem o botão. */
    onEnviarSemProtocolo: (() -> Unit)? = null,
    /** Botão de recarregar: ignora o cache e busca na base. null = usa [onRecarregar]. */
    onForcarRecarga: (() -> Unit)? = null,
    eventosAnimal: List<Evento> = emptyList(),
    /** Anotações de campo deste animal (as mais recentes primeiro). */
    anotacoes: List<AnotacaoCampo> = emptyList()
) {
    var editando by remember { mutableStateOf(false) }
    // campo em que a edição abre (null = topo)
    var campoFoco by remember { mutableStateOf<CampoAnimal?>(null) }
    var aplicando by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(abrirAplicacaoAoEntrar) {
        if (abrirAplicacaoAoEntrar) {
            aplicando = true
            onAplicacaoAberta()
        }
    }
    var confirmarExclusao by remember { mutableStateOf(false) }
    var erroExclusao by remember { mutableStateOf<String?>(null) }
    var rfidParaVincular by remember { mutableStateOf<String?>(null) }
    var rfidNaoEncontrado by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }

    fun corrigir() {
        rfidParaVincular = null
        campoFoco = campoDoErro(erroEnvio)
        editando = true
    }
    LaunchedEffect(corrigirAoEntrar) {
        if (corrigirAoEntrar) {
            corrigir()
            onCorrecaoAberta()
        }
    }

    // Mudou o animal (bastão leu outro): busca os dados dele na base.
    LaunchedEffect(animal.id, animal.remotoId) { onRecarregar() }

    LaunchedEffect(aviso) {
        if (aviso != null) {
            kotlinx.coroutines.delay(4_000)
            aviso = null
        }
    }

    // Bastão na ficha:
    // - outro animal → abre a ficha dele
    // - RFID sem dono e este animal sem chip → abre a edição já preenchida (vincular)
    // - RFID sem dono e este animal já tem chip → oferece cadastrar
    OuvirBastao(bastao, jaCadastrado = { animais.porCodigo(it) != null }) { codigo ->
        val achado = animais.porCodigo(codigo)
        when {
            achado?.id == animal.id -> aviso = "É este animal."
            achado != null -> onAbrirOutro(achado)
            animal.rfid.isNullOrBlank() && podeEditar -> {
                rfidParaVincular = codigo
                editando = true
            }

            else -> rfidNaoEncontrado = codigo
        }
    }

    val carenciaAte = ficha.carenciaAte

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "topo") {
            TopoFicha(
                animal = animal,
                status = ficha.detalhe?.status,
                emCarencia = carenciaAte != null,
                onVoltar = onVoltar,
                onEditar = if (podeEditar) ({ rfidParaVincular = null; campoFoco = null; editando = true }) else null,
                bastao = bastao
            )
        }

        if (animal.remotoId == null) {
            item(key = "naoEnviado") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(WarningBg, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (erroEnvio != null) {
                            "Este animal não foi enviado para a base: $erroEnvio"
                        } else {
                            "Este animal ainda não foi enviado para a base. Ele sobe sozinho quando houver internet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningText
                    )
                    if (erroEnvio != null) {
                        LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { corrigir() }) {
                                Text("Corrigir", color = WarningText, fontWeight = FontWeight.Bold)
                            }
                            if (onEnviarSemProtocolo != null && animal.protocoloEntrada.isNotBlank() &&
                                erroDeProtocolo(erroEnvio)
                            ) {
                                TextButton(onClick = onEnviarSemProtocolo) {
                                    Text("Enviar sem protocolo", color = WarningText)
                                }
                            }
                        }
                    }
                }
            }
        }

        aviso?.let { texto ->
            item(key = "aviso") {
                Text(
                    texto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SuccessBg, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    color = SuccessText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (carenciaAte != null) {
            item(key = "carencia") { BannerCarencia(carenciaAte) }
        }

        item(key = "acoes") {
            Button(
                onClick = { aplicando = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = !ficha.semSincronia,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = OnBrand,
                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                    disabledContentColor = OnBrand
                )
            ) {
                Icon(
                    Icons.Outlined.Vaccines,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(10.dp))
                Text("Aplicar medicamento", style = MaterialTheme.typography.titleSmall)
            }
        }

        if (anotacoes.isNotEmpty()) {
            item(key = "anotacoes") {
                CardAnotacoesAnimal(
                    anotacoes = anotacoes,
                    eventos = eventosAnimal,
                    // mesmo critério do botão "Aplicar medicamento" lá de cima
                    podeAplicar = !ficha.semSincronia,
                    onAplicarTratamento = { aplicando = true }
                )
            }
        }

        item(key = "resumo") { CardResumo(animal, ficha) }
        item(key = "desempenho") { CardDesempenho(animal, ficha, eventosAnimal) }

        item(key = "historicoAtividades") {
            CardHistoricoAtividades(
                eventos = eventosAnimal,
                ficha = ficha,
                onRecarregar = onForcarRecarga ?: onRecarregar
            )
        }
    }

    if (editando) {
        EditarAnimalSheet(
            animal = animal,
            lotesExistentes = lotesExistentes,
            pastosExistentes = pastosExistentes,
            onDismiss = { editando = false; rfidParaVincular = null; campoFoco = null },
            onSalvar = onSalvarEdicao,
            onExcluir = { confirmarExclusao = true },
            rfidLido = rfidParaVincular,
            podeExcluir = podeExcluir,
            fornecedores = fornecedores,
            onCadastrarFornecedor = onCadastrarFornecedor,
            erroEnvio = erroEnvio,
            animais = animais,
            protocolosExistentes = protocolosExistentes,
            focarCampo = campoFoco
        )
    }

    if (aplicando) {
        AplicarMedicamentoSheet(
            animal = animal,
            onCarregarItens = onCarregarItens,
            onAplicar = onAplicar,
            onDismiss = { aplicando = false },
            onAplicado = { aviso = "Aplicação registrada." }
        )
    }

    rfidNaoEncontrado?.let { codigo ->
        AlertDialogPadrao(
            onDismissRequest = { rfidNaoEncontrado = null },
            title = { Text("Brinco não cadastrado") },
            text = { Text("Nenhum animal tem o RFID $codigo.") },
            confirmButton = {
                TextButton(onClick = {
                    rfidNaoEncontrado = null
                    onCadastrarComRfid(codigo)
                }) { Text("Cadastrar animal") }
            },
            dismissButton = {
                TextButton(onClick = { rfidNaoEncontrado = null }) { Text("Fechar") }
            }
        )
    }

    if (confirmarExclusao) {
        AlertDialogPadrao(
            onDismissRequest = { confirmarExclusao = false; erroExclusao = null },
            title = { Text("Excluir animal") },
            text = {
                Column {
                    Text("Deseja excluir o brinco ${animal.brinco}? Essa ação não pode ser desfeita.")
                    erroExclusao?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onExcluir(animal) { erro ->
                        if (erro == null) {
                            confirmarExclusao = false
                            editando = false
                            onVoltar()
                        } else {
                            erroExclusao = erro
                        }
                    }
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarExclusao = false; erroExclusao = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

// ===================================================================== topo

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopoFicha(
    animal: Animal,
    status: String?,
    emCarencia: Boolean,
    onVoltar: () -> Unit,
    onEditar: (() -> Unit)?,
    bastao: BastaoBluetooth?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onVoltar)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    "Voltar para a lista",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            BotaoBastao(bastao)
            if (onEditar != null) IconButton(onClick = onEditar) {
                Icon(Icons.Outlined.Edit, contentDescription = "Editar animal", tint = AccentText)
            }
        }

        // FlowRow: brinco, nome e selos quebram de linha sozinhos em tela estreita
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "Brinco ${animal.brinco}",
                style = MaterialTheme.typography.headlineMedium,
                color = AccentText
            )
            if (animal.nome.isNotBlank()) {
                Text(
                    animal.nome,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
            }
            val situacao = status?.replaceFirstChar { it.uppercase() } ?: "Ativo"
            Badge(
                situacao,
                fundo = if (situacao.equals("ativo", true)) SuccessBg else Border,
                cor = if (situacao.equals("ativo", true)) SuccessText else TextSecondary
            )
            if (emCarencia) Badge("Em carência", fundo = WarningBg, cor = WarningText)
        }

        val partes = listOfNotNull(
            animal.categoria.takeIf { it.isNotBlank() },
            if (animal.sexo == Sexo.FEMEA) "Fêmea" else "Macho",
            animal.raca.takeIf { it.isNotBlank() },
            idadeTexto(idadeEmMeses(animal.dataNascimento))
        )
        Text(
            partes.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}


@Composable
private fun BannerCarencia(ate: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(WarningBg, RoundedCornerShape(12.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = WarningText)
        Column {
            Text(
                "Em carência até ${ate.dataBr()}",
                color = WarningText,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                "Não pode ser vendido nem abatido até essa data.",
                color = WarningText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

// =================================================================== resumo

@Composable
private fun CardFicha(
    titulo: String,
    acao: @Composable () -> Unit = {},
    conteudo: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = BorderStroke(1.dp, Border)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    titulo.uppercase(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 0.5.sp,
                    color = AccentText
                )
                acao()
            }
            conteudo()
        }
    }
}

@Composable
private fun CardResumo(animal: Animal, ficha: FichaSanitaria) {
    val d = ficha.detalhe
    val peso = animal.pesoAtual
    val nascimento = animal.dataNascimento

    // pares (rótulo, valor); valor null = campo vazio, nem aparece
    val campos = listOf(
        "Peso atual" to peso?.let { "${formatarPeso(it)} · ${(it / KG_ARROBA).fmt(1)} @" },
        "Peso de entrada" to d?.pesoEntrada?.let { formatarPeso(it) },
        "Estágio" to animal.lote.takeIf { it.isNotBlank() },
        "Pasto" to animal.pasto.takeIf { it.isNotBlank() },
        "Fornecedor" to d?.fornecedor,
        "Origem" to animal.origem?.takeIf { it.isNotBlank() },
        "Entrada" to d?.dataEntrada?.dataBr(),
        "Nascimento" to nascimento?.toDataTexto(),
        "RFID" to animal.rfid?.takeIf { it.isNotBlank() },
        "SISBOV" to animal.sisbov?.takeIf { it.isNotBlank() },
        "Mãe" to animal.matriz?.takeIf { it.isNotBlank() },
        "Pai" to animal.pai?.takeIf { it.isNotBlank() },
        "Protocolo de entrada" to animal.protocoloEntrada.takeIf { it.isNotBlank() }
    ).mapNotNull { (rotulo, valor) -> valor?.let { rotulo to it } }

    CardFicha("Dados do animal") {
        // 2 colunas: chunked(2) agrupa os campos de 2 em 2, um Row por par
        campos.chunked(2).forEach { par ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                par.forEach { (rotulo, valor) ->
                    InfoCampo(rotulo, valor, Modifier.weight(1f))
                }
                if (par.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (animal.observacoes.isNotBlank()) {
            InfoCampo("Observações", animal.observacoes)
        }
    }
}

/** Ganho por dia (GMD) e previsão de saída para abate. */
@Composable
private fun CardDesempenho(animal: Animal, ficha: FichaSanitaria, eventos: List<Evento>) {
    val d = ficha.detalhe
    val pesoAbate = br.com.alura.gestbov.ui.theme.Aparencia.pesoAbateKg
    val desempenho = remember(eventos, d?.dataEntrada, d?.pesoEntrada, animal.pesoAtual, animal.pesoEntrada, pesoAbate) {
        val pesoEntrada = d?.pesoEntrada ?: animal.pesoEntrada
        val entradaEm = d?.dataEntrada?.take(10)?.deDataParaMillis()
            ?: animal.criadoEm.takeIf { pesoEntrada != null }
        calcularDesempenho(pontosDePeso(eventos, entradaEm, pesoEntrada), animal.pesoAtual, pesoAbate.toDouble())
    }
    CardFicha("Desempenho") {
        if (desempenho == null) {
            Text(
                "O ganho por dia aparece depois de duas pesagens (ou do peso de entrada e uma pesagem).",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            return@CardFicha
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCampo(
                "Ganho por dia (última pesagem)",
                desempenho.gmdRecente?.let { g ->
                    textoGmd(g) + (desempenho.diasRecente?.let { " em $it ${if (it == 1) "dia" else "dias"}" } ?: "")
                } ?: "—",
                Modifier.weight(1f)
            )
            InfoCampo(
                "Desde ${desempenho.desde?.toDataTexto() ?: "a entrada"}",
                desempenho.gmdGeral?.let { textoGmd(it) } ?: "—",
                Modifier.weight(1f)
            )
        }
        InfoCampo(
            "Previsão de saída ($pesoAbate kg)",
            when {
                desempenho.jaNoPeso -> "Já está no peso de saída."
                desempenho.previsaoAbate != null -> "Por volta de ${desempenho.previsaoAbate.toDataTexto()}"
                else -> "Sem previsão: o animal não está ganhando peso."
            }
        )
        Text(
            "O peso de saída muda nas configurações do app.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun InfoCampo(rotulo: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(valor, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
    }
}

// ======================================================== histórico de atividades

/** Filtros do histórico de atividades da ficha. `tipo` null = sem filtro. */
private enum class FiltroAtividade(val rotulo: String, val tipo: String?, val vazio: String) {
    TODOS("Todos", null, "Nenhuma atividade registrada."),
    PESAGEM("Pesagem", TipoEvento.PESAGEM, "Nenhuma pesagem registrada."),
    APLICACAO("Aplicação", TipoEvento.APLICACAO, "Nenhuma aplicação registrada."),
    TRANSFERENCIA("Transferência", TipoEvento.TRANSFERENCIA, "Nenhuma transferência registrada."),
    ANOTACAO("Anotação", TipoEvento.ANOTACAO, "Nenhuma anotação registrada.")
}

/** Quantas anotações aparecem de início; as outras ficam atrás de "Ver todas". */
private const val ANOTACOES_VISIVEIS = 3

/**
 * O que o campeiro anotou sobre este animal. Em "doente" e "bicheira" há o atalho opcional
 * "Aplicar tratamento", que abre a mesma folha do "Aplicar medicamento". Nada obriga a usá-lo
 * (nem sempre há remédio na mão): a anotação vale sozinha. Já tratado, o atalho dá lugar à data.
 */
@Composable
private fun CardAnotacoesAnimal(
    anotacoes: List<AnotacaoCampo>,
    eventos: List<Evento>,
    podeAplicar: Boolean,
    onAplicarTratamento: () -> Unit
) {
    var verTodas by rememberSaveable { mutableStateOf(false) }
    val exibidas = if (verTodas) anotacoes else anotacoes.take(ANOTACOES_VISIVEIS)
    CardFicha(titulo = "Anotações do campo") {
        exibidas.forEachIndexed { indice, a ->
            if (indice > 0) HorizontalDivider(color = Border)
            LinhaAnotacaoAnimal(a, a.tratadaEm(eventos), podeAplicar, onAplicarTratamento)
        }
        if (anotacoes.size > ANOTACOES_VISIVEIS) {
            TextButton(onClick = { verTodas = !verTodas }) {
                Text(
                    if (verTodas) "Ver menos" else "Ver todas (${anotacoes.size})",
                    color = AccentText
                )
            }
        }
    }
}

@Composable
private fun LinhaAnotacaoAnimal(
    a: AnotacaoCampo,
    tratadaEm: Long?,
    podeAplicar: Boolean,
    onAplicarTratamento: () -> Unit
) {
    val data = remember(a.dataMillis) {
        java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", PT_BR).format(java.util.Date(a.dataMillis))
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = TipoAnotacao.rotuloDe(a.tipo) + if (a.urgente) " · URGENTE" else "",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (a.urgente) DangerText else TextPrimary
        )
        if (a.observacao.isNotBlank()) {
            Text(a.observacao, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
        Text(data, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        if (a.sugereTratamento) {
            if (tratadaEm != null) {
                val dia = java.text.SimpleDateFormat("dd/MM/yyyy", PT_BR).format(java.util.Date(tratadaEm))
                Text("Tratado em $dia", style = MaterialTheme.typography.bodySmall, color = SuccessText)
            } else if (podeAplicar) {
                OutlinedButton(
                    onClick = onAplicarTratamento,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentText)
                ) {
                    Icon(Icons.Outlined.Vaccines, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Aplicar tratamento", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CardHistoricoAtividades(
    eventos: List<Evento>,
    ficha: FichaSanitaria,
    onRecarregar: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    var filtro by rememberSaveable { mutableStateOf(FiltroAtividade.TODOS) }

    // As aplicações já são exibidas abaixo com dose, carência e observação.
    // Evita repetir o mesmo lançamento que também foi gravado como Evento.
    val eventosExibidos = eventos
        .filterNot { it.titulo.startsWith("Aplicação de ", ignoreCase = true) }
        .filter { filtro.tipo == null || it.tipo == filtro.tipo }
        .sortedByDescending { it.dataHora }

    // As aplicações vêm da base (ficha.aplicacoes), então só aparecem em "Todos" e "Aplicação".
    val mostrarAplicacoes = filtro == FiltroAtividade.TODOS || filtro == FiltroAtividade.APLICACAO
    val aplicacoes = if (mostrarAplicacoes) ficha.aplicacoes else emptyList()
    val semNada = eventosExibidos.isEmpty() && aplicacoes.isEmpty()

    CardFicha(
        titulo = "Histórico de atividades",
        acao = {
            if (ficha.carregando) {
                CircularProgressIndicator(
                    Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = AccentIcon
                )
            } else if (!ficha.semSincronia) {
                IconButton(onClick = onRecarregar, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.Refresh,
                        "Atualizar",
                        tint = AccentIcon,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },

        ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FiltroAtividade.entries) { f ->
                ChipOpcao(
                    texto = f.rotulo,
                    selecionado = filtro == f,
                    onClick = { filtro = f }
                )
            }
        }

        if (eventosExibidos.isNotEmpty()) {
            eventosExibidos.forEachIndexed { indice, evento ->
                if (indice > 0) HorizontalDivider(color = Border)
                LinhaEventoAtividade(evento)
            }
        }

        if (eventosExibidos.isNotEmpty() && aplicacoes.isNotEmpty()) {
            HorizontalDivider(color = Border)
        }

        when {
            mostrarAplicacoes && ficha.semSincronia -> Text(
                "Este animal foi cadastrado sem internet e ainda não subiu para a base. " +
                        "As aplicações sanitárias aparecem depois da sincronização.",
                style = MaterialTheme.typography.bodySmall, color = TextSecondary
            )

            mostrarAplicacoes && ficha.erro != null && ficha.aplicacoes.isEmpty() -> Text(
                ficha.erro,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )

            semNada && !ficha.carregando -> Text(
                filtro.vazio,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            semNada && ficha.carregando && mostrarAplicacoes -> EsqueletoLinhas(
                quantidade = 3
            )

            else -> aplicacoes.forEachIndexed { i, ap ->
                if (i > 0) HorizontalDivider(color = Border)
                LinhaAplicacao(ap)
            }
        }
    }
}

@Composable
private fun LinhaEventoAtividade(evento: Evento) {
    val data = remember(evento.dataHora, evento.comHora) {
        val formato = if (evento.comHora) "dd/MM/yyyy HH:mm" else "dd/MM/yyyy"
        java.text.SimpleDateFormat(formato, PT_BR).format(java.util.Date(evento.dataHora))
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(evento.titulo, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(data, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        evento.detalhe?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun LinhaAplicacao(ap: AplicacaoSanitaria) {
    val hoje = remember { System.currentTimeMillis().paraDataApi() }
    val detalhes = buildList {
        ap.dose?.let { add("Dose: ${it.fmt(2)} ${ap.unidade.orEmpty()}".trim()) }
        ap.carenciaAte?.let { ate ->
            add(if (ate >= hoje) "Carência até ${ate.dataBr()}" else "Carência encerrada")
        }
        ap.observacao?.takeIf { it.isNotBlank() }?.let(::add)
        ap.registradoPor?.takeIf { it.isNotBlank() }?.let { add("Responsável: $it") }
    }

    // Mantém exatamente a hierarquia visual dos demais registros da linha do tempo.
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            "Aplicação de ${ap.produto}",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        Text(
            ap.data?.dataBr() ?: "—",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        detalhes.forEach { detalhe ->
            Text(detalhe, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

// ============================================================ aplicar (folha)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AplicarMedicamentoSheet(
    animal: Animal,
    onCarregarItens: ((Result<List<ItemSanitario>>) -> Unit) -> Unit,
    onAplicar: (String, Double, Long, String?, (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onAplicado: () -> Unit
) {
    var itens by remember { mutableStateOf<List<ItemSanitario>?>(null) } // null = carregando
    var erroItens by remember { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableStateOf(0) }
    var item by remember { mutableStateOf<ItemSanitario?>(null) }
    var doseTexto by rememberSaveable { mutableStateOf("") }
    var dataTexto by rememberSaveable { mutableStateOf(System.currentTimeMillis().toDataTexto()) }
    var observacao by rememberSaveable { mutableStateOf("") }
    var salvando by remember { mutableStateOf(false) }
    var erroEnvio by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tentativa) {
        itens = null
        erroItens = null
        onCarregarItens { r ->
            r.onSuccess { itens = it }
                .onFailure {
                    itens = emptyList()
                    erroItens = "Não foi possível carregar o estoque. Verifique a internet."
                }
        }
    }

    // Abre com o último produto aplicado e a dose dele (o peão só confere); data = hoje.
    LaunchedEffect(itens) {
        val lista = itens
        if (item == null && !lista.isNullOrEmpty()) {
            lista.firstOrNull { it.id == UltimosUsados.produtoId }?.let { ultimo ->
                item = ultimo
                if (doseTexto.isBlank()) UltimosUsados.doseDoProduto(ultimo.id)?.let { doseTexto = it }
            }
        }
    }

    // validações ao vivo (mesma ideia do cadastro: o botão só liga quando está tudo ok)
    val dose = doseTexto.toDoseOrNull() // aceita vírgula, exige > 0
    val data = dataTexto.toDataOrNull()
    val dataFutura = data != null && data > System.currentTimeMillis()
    val saldo = item?.saldoAplicacao
    val semSaldo = dose != null && saldo != null && dose > saldo + 1e-9
    val erroDose = when {
        doseTexto.isNotBlank() && dose == null -> "Dose inválida: use só números (ex.: 2 ou 2,5)."
        else -> null
    }
    // estoque negativo é permitido: só avisa, não bloqueia
    val avisoSaldo = if (semSaldo && saldo != null)
        "Estoque vai ficar negativo: ${saldo.fmt(2)} ${item?.unidadeAplicacao.orEmpty()} disponíveis." else null
    val erroData = when {
        dataTexto.isNotBlank() && data == null -> "Use o formato dd/mm/aaaa."
        dataFutura -> "A data não pode ser futura."
        else -> null
    }
    val podeAplicar = item != null && dose != null && data != null &&
            erroDose == null && erroData == null && !salvando

    ModalBottomSheet(
        onDismissRequest = { if (!salvando) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface
    ) {
        LetraDoAppEmJanela {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    "Aplicar medicamento",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AccentText
                )
                Text(
                    "Brinco ${animal.brinco}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            // ------------------------------------------------------ produto
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Produto *", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                // cópias locais: itens e erroItens são estados delegados e não permitem smart cast
                val listaItens = itens
                val mensagemErroItens = erroItens
                when {
                    listaItens == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AccentIcon
                        )
                        Text(
                            "  Carregando estoque…",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    mensagemErroItens != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            mensagemErroItens,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(onClick = { tentativa++ }) { Text("Tentar de novo") }
                    }

                    listaItens.isEmpty() -> Text(
                        "Nenhum medicamento, vacina ou vermífugo no estoque.",
                        style = MaterialTheme.typography.bodySmall, color = TextSecondary
                    )

                    else -> SeletorItem(listaItens, item) { escolhido ->
                        // trocou de produto: já vem a dose que usou com ele da última vez
                        if (escolhido.id != item?.id) {
                            UltimosUsados.doseDoProduto(escolhido.id)?.let { doseTexto = it }
                        }
                        item = escolhido
                        erroEnvio = null
                    }
                }
                item?.let { i ->
                    val partes = buildList {
                        i.saldoAplicacao?.let { add("Saldo: ${it.fmt(2)} ${i.unidadeAplicacao}") }
                        val dias = i.carenciaDias ?: 0
                        if (dias > 0) {
                            val ate = (data ?: System.currentTimeMillis()).maisDias(dias)
                            add("Carência: $dias dias (até ${ate.toDataTexto()})")
                        } else add("Sem carência")
                    }
                    Text(
                        partes.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            CampoRotulado(
                valor = doseTexto,
                onChange = { doseTexto = it; erroEnvio = null },
                rotulo = "Dose por animal${
                    item?.unidadeAplicacao?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                } *",
                placeholder = "Ex.: 5",
                teclado = KeyboardType.Decimal,
                isError = erroDose != null,
                ajuda = erroDose ?: avisoSaldo
            )

            CampoData(
                valor = dataTexto,
                onChange = { dataTexto = it },
                rotulo = "Data da aplicação *",
                isError = erroData != null,
                ajuda = erroData
            )

            CampoRotulado(
                valor = observacao,
                onChange = { observacao = it },
                rotulo = "Observação",
                placeholder = "Opcional",
                singleLine = false,
                minLines = 2
            )

            erroEnvio?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val i = item ?: return@Button
                    val doseAplicada = dose ?: return@Button
                    val dataAplicada = data ?: return@Button
                    salvando = true
                    erroEnvio = null
                    onAplicar(i.id, doseAplicada, dataAplicada, observacao.trim().ifEmpty { null }) { erro ->
                        salvando = false
                        if (erro == null) {
                            UltimosUsados.usouProduto(i.id, doseTexto)
                            onAplicado()
                            onDismiss()
                        } else {
                            erroEnvio = erro
                        }
                    }
                },
                enabled = podeAplicar,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = OnBrand,
                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                    disabledContentColor = OnBrand
                )
            ) {
                if (salvando) {
                    CircularProgressIndicator(
                        Modifier.size(22.dp),
                        color = OnBrand,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text("Aplicar", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
            }
    }
}

/**
 * Campo de escolha do produto. Não é OutlinedTextField porque o campo de texto
 * "engole" o clique; uma Row clicável com a mesma aparência abre o menu.
 */
@Composable
fun SeletorItem(
    itens: List<ItemSanitario>,
    selecionado: ItemSanitario?,
    onSelecionar: (ItemSanitario) -> Unit
) {
    var aberto by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(10.dp)
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .border(1.dp, if (aberto) AccentIcon else Border, forma)
                .background(Surface, forma)
                .clickable { aberto = true }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                selecionado?.nome ?: "Selecione o produto",
                modifier = Modifier.weight(1f),
                color = if (selecionado == null) TextSecondary else TextPrimary,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = TextSecondary)
        }
        DropdownMenu(
            expanded = aberto,
            onDismissRequest = { aberto = false },
            modifier = Modifier.background(Surface)
        ) {
            itens.forEach { i ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                i.nome,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            val detalhe = listOfNotNull(
                                i.categoria?.let { categoriaTexto(it) },
                                i.saldoAplicacao?.let { "saldo ${it.fmt(2)} ${i.unidadeAplicacao}" }
                            ).joinToString(" · ")
                            if (detalhe.isNotEmpty()) Text(
                                detalhe,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    },
                    modifier = if (i.id == selecionado?.id) Modifier.background(SageSurface) else Modifier,
                    onClick = {
                        onSelecionar(i)
                        aberto = false
                    }
                )
            }
        }
    }
}

// ================================================================== formatos

private fun String.dataBr(): String {
    val p = take(10).split("-")
    return if (p.size == 3) "${p[2]}/${p[1]}/${p[0]}" else this
}

/** 5.0 -> "5"; 2.5 -> "2,5"; 0.125 com 2 casas -> "0,13". Sem zeros sobrando. */
private fun Double.fmt(casas: Int): String =
    String.format(PT_BR, "%.${casas}f", this).trimEnd('0').trimEnd(',')

private fun Long.maisDias(dias: Int): Long =
    Calendar.getInstance().apply {
        timeInMillis = this@maisDias
        add(Calendar.DAY_OF_YEAR, dias)
    }.timeInMillis

private fun idadeTexto(meses: Int?): String? = when {
    meses == null -> null
    meses < 12 -> "$meses ${if (meses == 1) "mês" else "meses"}"
    else -> {
        val anos = meses / 12
        val resto = meses % 12
        "$anos ${if (anos == 1) "ano" else "anos"}" +
                if (resto > 0) " e $resto ${if (resto == 1) "mês" else "meses"}" else ""
    }
}

fun categoriaTexto(c: String): String = when (c) {
    "vermifugo" -> "Vermífugo"
    "vacina" -> "Vacina"
    "medicamento" -> "Medicamento"
    else -> c.replaceFirstChar { it.uppercase() }
}