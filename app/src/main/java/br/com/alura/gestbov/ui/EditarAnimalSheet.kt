package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Fornecedor
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary

/** Folha inferior para ver/editar um animal já cadastrado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditarAnimalSheet(
    animal: Animal,
    lotesExistentes: List<String>,
    pastosExistentes: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSalvar: (Animal, (String?) -> Unit) -> Unit,
    onExcluir: () -> Unit,
    // brinco eletrônico lido pelo bastão com esta folha aberta (ainda sem dono)
    rfidLido: String? = null,
    /** false = o cargo do usuário não permite excluir (o servidor também precisa barrar). */
    podeExcluir: Boolean = true,
    /** Fornecedores da fazenda (origem = compra) e o cadastro de um novo, só com o nome. */
    fornecedores: List<Fornecedor> = emptyList(),
    onCadastrarFornecedor: (String, (Fornecedor?, String?) -> Unit) -> Unit = { _, r ->
        r(null, "Cadastro de fornecedor indisponível.")
    },
    /** Por que a base recusou este animal (só quando ele ainda não foi enviado). */
    erroEnvio: String? = null,
    /** Rebanho da fazenda: confere brinco e RFID repetidos antes de salvar. */
    animais: List<Animal> = emptyList()
) {
    // Com alterações não salvas, arrastar a folha para baixo não a fecha: pede confirmação.
    var bloquearSaida by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { novo -> novo != SheetValue.Hidden || !bloquearSaida }
    )
    var confirmarSaida by remember { mutableStateOf(false) }

    var brinco by remember { mutableStateOf(animal.brinco) }
    var nome by remember { mutableStateOf(animal.nome) }
    var raca by remember { mutableStateOf(animal.raca) }
    var sexo by remember { mutableStateOf(animal.sexo) }
    var categoria by remember { mutableStateOf(animal.categoria) }
    var lote by remember { mutableStateOf(animal.lote) }
    var pasto by remember { mutableStateOf(animal.pasto) }
    var peso by remember { mutableStateOf(animal.pesoAtual?.toString() ?: "") }
    // "compra" etc. Texto antigo (livre) fica como está até o usuário escolher uma opção.
    var origem by remember {
        mutableStateOf(animal.origem?.trim()?.let { o -> o.lowercase().takeIf { it in ORIGENS.map { p -> p.first } } ?: o } ?: "")
    }
    val origemAntiga = origem.isNotBlank() && origem !in ORIGENS.map { it.first }
    var fornecedorNome by remember {
        mutableStateOf(fornecedores.firstOrNull { it.id == animal.fornecedorId }?.nome ?: "")
    }
    var dialogoFornecedor by remember { mutableStateOf(false) }
    var novoFornecedor by remember { mutableStateOf("") }
    var erroNovoFornecedor by remember { mutableStateOf<String?>(null) }
    var salvandoFornecedor by remember { mutableStateOf(false) }
    val fornecedorSelecionado = fornecedores.firstOrNull {
        it.nome.equals(fornecedorNome.trim(), ignoreCase = true)
    }
    val fornecedorInvalido = origem == "compra" &&
            fornecedorNome.isNotBlank() && fornecedorSelecionado == null
    var rfid by remember { mutableStateOf(animal.rfid ?: "") }
    LaunchedEffect(rfidLido) { rfidLido?.let { rfid = it } }
    var sisbov by remember { mutableStateOf(animal.sisbov ?: "") }
    var rgd by remember { mutableStateOf(animal.rgd ?: "") }
    var rgn by remember { mutableStateOf(animal.rgn ?: "") }
    var pai by remember { mutableStateOf(animal.pai ?: "") }
    var matriz by remember { mutableStateOf(animal.matriz ?: "") }
    var protocolo by remember { mutableStateOf(animal.protocoloEntrada) }
    var observacoes by remember { mutableStateOf(animal.observacoes) }
    var dataNascimentoTexto by remember {
        mutableStateOf(animal.dataNascimento?.toDataTexto() ?: "")
    }
    // Nascimento: data ou idade em meses, como no cadastro
    var modoIdade by remember { mutableStateOf(false) }
    var idadeMesesTexto by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var salvando by remember { mutableStateOf(false) }

    val outros = animais.filter { it.id != animal.id }
    val brincoDuplicado = brinco.isNotBlank() &&
            outros.any { it.brinco.trim().equals(brinco.trim(), ignoreCase = true) }
    val rfidDono = rfid.trim().takeIf { it.isNotEmpty() }?.let { r ->
        outros.firstOrNull { it.rfid?.trim() == r }?.brinco
    }
    val idadeInvalida = modoIdade && idadeMesesTexto.isNotBlank() &&
            (idadeMesesTexto.toIntOrNull() == null || idadeMesesTexto.toInt() !in 0..999)

    val pesoInvalido = peso.isNotBlank() && peso.toPesoOrNull() == null
    val dataNascFutura =
        dataNascimentoTexto.toDataOrNull()?.let { it > System.currentTimeMillis() } == true
    val dataNascInvalida = !modoIdade && dataNascimentoTexto.isNotBlank() &&
            (dataNascimentoTexto.toDataOrNull() == null || dataNascFutura)
    val valido = brinco.isNotBlank() && !brincoDuplicado &&
            rfid.isNotBlank() && rfidDono == null &&
            raca.isNotBlank() && categoria.isNotBlank() && lote.isNotBlank() &&
            !pesoInvalido && !dataNascInvalida && !idadeInvalida && !fornecedorInvalido
    // Nunca deixa o botão desligado sem dizer o motivo
    val pendencias = listOfNotNull(
        "brinco".takeIf { brinco.isBlank() },
        "RFID".takeIf { rfid.isBlank() },
        "raça".takeIf { raca.isBlank() },
        "categoria".takeIf { categoria.isBlank() },
        "lote".takeIf { lote.isBlank() }
    )
    val problemas = listOfNotNull(
        "brinco repetido".takeIf { brincoDuplicado },
        "RFID repetido".takeIf { rfidDono != null },
        "peso inválido".takeIf { pesoInvalido },
        "nascimento inválido".takeIf { dataNascInvalida || idadeInvalida },
        "fornecedor não encontrado".takeIf { fornecedorInvalido }
    )

    // Alterou algo em relação ao que a folha mostrou ao abrir?
    val camposAgora = listOf(
        brinco, nome, raca, sexo, categoria, lote, pasto, peso, origem, fornecedorNome,
        rfid, sisbov, rgd, rgn, pai, matriz, protocolo, observacoes, dataNascimentoTexto,
        modoIdade, idadeMesesTexto
    )
    val camposAoAbrir = remember { camposAgora }
    val alterado = camposAgora != camposAoAbrir
    SideEffect { bloquearSaida = alterado && !salvando }
    fun pedirSaida() {
        if (alterado && !salvando) confirmarSaida = true else onDismiss()
    }

    if (confirmarSaida) {
        AlertDialogPadrao(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Descartar alterações?") },
            text = { Text("As mudanças feitas neste animal ainda não foram salvas.") },
            confirmButton = {
                TextButton(onClick = { confirmarSaida = false; onDismiss() }) {
                    Text("Descartar", color = TextSecondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSaida = false }) {
                    Text("Continuar editando", color = AccentText)
                }
            }
        )
    }

    if (dialogoFornecedor) {
        AlertDialogPadrao(
            onDismissRequest = { if (!salvandoFornecedor) dialogoFornecedor = false },
            title = { Text("Novo fornecedor") },
            text = {
                CampoRotulado(
                    valor = novoFornecedor,
                    onChange = { novoFornecedor = it; erroNovoFornecedor = null },
                    rotulo = "Nome do fornecedor",
                    placeholder = "Ex.: Fazenda Boa Vista",
                    capitalizacao = KeyboardCapitalization.Words,
                    isError = erroNovoFornecedor != null,
                    ajuda = erroNovoFornecedor ?: "Só o nome por enquanto; o resto você completa no site.",
                    imeAction = ImeAction.Done
                )
            },
            confirmButton = {
                TextButton(
                    enabled = novoFornecedor.isNotBlank() && !salvandoFornecedor,
                    onClick = {
                        salvandoFornecedor = true
                        onCadastrarFornecedor(novoFornecedor) { fornecedor, mensagem ->
                            salvandoFornecedor = false
                            if (fornecedor == null) {
                                erroNovoFornecedor = mensagem
                            } else {
                                fornecedorNome = fornecedor.nome
                                novoFornecedor = ""
                                dialogoFornecedor = false
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (salvandoFornecedor) "Salvando…" else "Salvar",
                        color = AccentText,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dialogoFornecedor = false },
                    enabled = !salvandoFornecedor
                ) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = { pedirSaida() },
        sheetState = sheetState,
        containerColor = Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Editar animal",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )

            if (erroEnvio != null && animal.remotoId == null) {
                Text(
                    text = "Este animal não foi enviado para a base: $erroEnvio\n" +
                            "Corrija o que for preciso e salve; o app tenta enviar de novo.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            CampoRotulado(
                valor = brinco,
                onChange = { brinco = it.filterNot { c -> c.isWhitespace() }.take(BRINCO_MAX_DIGITOS); erro = null },
                rotulo = "Brinco",
                capitalizacao = KeyboardCapitalization.Characters,
                isError = brincoDuplicado || erro != null,
                ajuda = when {
                    brincoDuplicado -> "Já existe outro animal com este brinco."
                    else -> erro
                }
            )

            CampoRotulado(
                valor = nome,
                onChange = { nome = it },
                rotulo = "Nome",
                placeholder = "Apelido do animal (opcional)"
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoRotulado(raca, { raca = it }, "Raça", capitalizacao = KeyboardCapitalization.Words)
                ChipsSugestao(RACAS, raca, { raca = it })
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sexo", style = MaterialTheme.typography.labelMedium,color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipOpcao("Macho", sexo == Sexo.MACHO, { sexo = Sexo.MACHO })
                    ChipOpcao("Fêmea", sexo == Sexo.FEMEA, { sexo = Sexo.FEMEA })
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoRotulado(categoria, { categoria = it }, "Categoria", capitalizacao = KeyboardCapitalization.Words)
                ChipsSugestao(categoriasPara(sexo), categoria, { categoria = it })
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Data de nascimento",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipOpcao("Data", !modoIdade, {
                        if (modoIdade) {
                            // leva a idade digitada para a data, para não perder o que foi feito
                            idadeMesesTexto.toIntOrNull()?.takeIf { it in 0..999 }?.let {
                                dataNascimentoTexto = mesesParaData(it).toDataTexto()
                            }
                        }
                        modoIdade = false
                    })
                    ChipOpcao("Idade (meses)", modoIdade, {
                        if (!modoIdade) {
                            dataNascimentoTexto.toDataOrNull()?.let { d ->
                                idadeEmMeses(d)?.let { idadeMesesTexto = it.toString() }
                            }
                        }
                        modoIdade = true
                    })
                }
                if (modoIdade) {
                    CampoRotulado(
                        valor = idadeMesesTexto,
                        onChange = { idadeMesesTexto = it.filter { c -> c.isDigit() }.take(3) },
                        rotulo = "Idade (meses)",
                        placeholder = "Ex.: 24",
                        teclado = KeyboardType.Number,
                        isError = idadeInvalida,
                        ajuda = if (idadeInvalida) "Informe um número de 0 a 999."
                        else "A data de nascimento é calculada a partir da idade.",
                        imeAction = ImeAction.Next
                    )
                } else {
                    CampoData(
                        valor = dataNascimentoTexto,
                        onChange = { dataNascimentoTexto = it },
                        rotulo = "Data de nascimento",
                        mostrarRotulo = false,
                        isError = dataNascInvalida,
                        ajuda = when {
                            dataNascFutura -> "A data de nascimento não pode ser futura."
                            dataNascInvalida -> "Use o formato dd/mm/aaaa."
                            else -> "Opcional."
                        },
                        imeAction = ImeAction.Next
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoRotulado(lote, { lote = it }, "Lote", capitalizacao = KeyboardCapitalization.Words)
                ChipsSugestao(lotesExistentes, lote, { lote = it })
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoRotulado(pasto, { pasto = it }, "Pasto (opcional)", capitalizacao = KeyboardCapitalization.Words)
                ChipsSugestao(pastosExistentes, pasto, { pasto = it })
            }

            CampoRotulado(
                valor = peso,
                onChange = { peso = it },
                rotulo = "Peso atual (kg)",
                placeholder = "Ex.: 480,5",
                teclado = KeyboardType.Decimal,
                isError = pesoInvalido,
                ajuda = if (pesoInvalido) "Peso inválido: use só números (ex.: 250 ou 250,5), até 2.000 kg." else null
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Origem",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ORIGENS.forEach { (valor, rotuloOrigem) ->
                        ChipOpcao(
                            texto = rotuloOrigem,
                            selecionado = origem == valor,
                            onClick = { origem = if (origem == valor) "" else valor },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (origemAntiga) {
                    Text(
                        text = "Origem anterior: \"$origem\". Escolha uma opção acima para padronizar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (origem == "compra") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelecaoDropdown(
                        valor = fornecedorNome,
                        onChange = { fornecedorNome = it },
                        rotulo = "Fornecedor",
                        opcoes = fornecedores.map { it.nome },
                        placeholder = "Digite o nome do fornecedor",
                        limparLabel = "—",
                        imeAction = ImeAction.Next
                    )
                    if (fornecedorInvalido) {
                        Text(
                            text = "Fornecedor não encontrado. Escolha um da lista ou cadastre abaixo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = "Fornecedor novo? Cadastrar",
                        modifier = Modifier
                            .clickable {
                                novoFornecedor = fornecedorNome.trim()
                                erroNovoFornecedor = null
                                dialogoFornecedor = true
                            }
                            .padding(vertical = 6.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = AccentText,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }

            CampoRotulado(
                valor = protocolo,
                onChange = { protocolo = it },
                rotulo = "Protocolo de entrada (opcional)",
                placeholder = "Ex.: vermifugação, vacina, quarentena",
                capitalizacao = KeyboardCapitalization.Words
            )

            Text(
                text = "Identificação e genealogia",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
            CampoRotulado(
                valor = rfid,
                onChange = { rfid = it; erro = null },
                rotulo = "RFID (obrigatório)",
                capitalizacao = KeyboardCapitalization.None,
                isError = rfidDono != null || rfid.isBlank(),
                ajuda = when {
                    rfidDono != null -> "Já é do brinco $rfidDono."
                    rfid.isBlank() -> "Informe ou leia com o bastão."
                    rfidLido != null && rfid == rfidLido && rfid != animal.rfid ->
                        "Lido pelo bastão. Salve para vincular a este animal."
                    else -> null
                }
            )
            CampoRotulado(sisbov, { sisbov = it }, "SISBOV", capitalizacao = KeyboardCapitalization.None)
            CampoRotulado(rgd, { rgd = it }, "RGD", capitalizacao = KeyboardCapitalization.None)
            CampoRotulado(rgn, { rgn = it }, "RGN", capitalizacao = KeyboardCapitalization.None)
            CampoRotulado(pai, { pai = it }, "Pai (brinco ou nome)")
            CampoRotulado(
                valor = matriz,
                onChange = { matriz = it },
                rotulo = "Matriz (brinco ou nome)",
                imeAction = ImeAction.Next
            )

            CampoRotulado(
                valor = observacoes,
                onChange = { observacoes = it },
                rotulo = "Observações (opcional)",
                placeholder = "Saúde, comportamento, tratos...",
                singleLine = false,
                minLines = 3,
                imeAction = ImeAction.Done
            )

            Spacer(Modifier.height(4.dp))

            // o motivo aparece junto do botão (antes ficava lá em cima, sob o brinco)
            val textoAviso = when {
                erro != null -> erro
                pendencias.isNotEmpty() -> "Falta preencher: ${pendencias.joinToString(", ")}."
                problemas.isNotEmpty() -> "Corrija: ${problemas.joinToString(", ")}."
                else -> null
            }
            if (textoAviso != null) {
                Text(
                    text = textoAviso,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    salvando = true
                    val editado = animal.copy(
                        brinco = brinco.trim(),
                        nome = nome.trim(),
                        raca = raca.trim(),
                        sexo = sexo,
                        categoria = categoria.trim(),
                        lote = lote.trim(),
                        pasto = pasto.trim(),
                        pesoAtual = peso.toPesoOrNull(),
                        origem = origem.trim().ifEmpty { null },
                        fornecedorId = if (origem == "compra") fornecedorSelecionado?.id else null,
                        rfid = rfid.trim().ifEmpty { null },
                        sisbov = sisbov.trim().ifEmpty { null },
                        rgd = rgd.trim().ifEmpty { null },
                        rgn = rgn.trim().ifEmpty { null },
                        pai = pai.trim().ifEmpty { null },
                        matriz = matriz.trim().ifEmpty { null },
                        protocoloEntrada = protocolo.trim(),
                        observacoes = observacoes.trim(),
                        dataNascimento = if (modoIdade) {
                            idadeMesesTexto.trim().toIntOrNull()?.let { mesesParaData(it) }
                        } else dataNascimentoTexto.toDataOrNull()
                    )
                    onSalvar(editado) { mensagem ->
                        salvando = false
                        if (mensagem == null) onDismiss() else erro = mensagem
                    }
                },
                enabled = valido && !salvando,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = OnBrand,
                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                    disabledContentColor = OnBrand
                )
            ) {
                Text("Salvar alterações", style = MaterialTheme.typography.titleMedium,)
            }

            if (podeExcluir) {
                TextButton(
                    onClick = onExcluir,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Excluir animal", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
