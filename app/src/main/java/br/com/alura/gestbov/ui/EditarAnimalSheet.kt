package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.data.Animal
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
    podeExcluir: Boolean = true
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var brinco by remember { mutableStateOf(animal.brinco) }
    var nome by remember { mutableStateOf(animal.nome) }
    var raca by remember { mutableStateOf(animal.raca) }
    var sexo by remember { mutableStateOf(animal.sexo) }
    var categoria by remember { mutableStateOf(animal.categoria) }
    var lote by remember { mutableStateOf(animal.lote) }
    var pasto by remember { mutableStateOf(animal.pasto) }
    var peso by remember { mutableStateOf(animal.pesoAtual?.toString() ?: "") }
    var origem by remember { mutableStateOf(animal.origem ?: "") }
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
    var erro by remember { mutableStateOf<String?>(null) }
    var salvando by remember { mutableStateOf(false) }

    val pesoInvalido = peso.isNotBlank() && peso.toPesoOrNull() == null
    val dataNascInvalida = dataNascimentoTexto.isNotBlank() &&
        dataNascimentoTexto.toDataOrNull() == null
    val valido = brinco.isNotBlank() && raca.isNotBlank() &&
        categoria.isNotBlank() && lote.isNotBlank() &&
        !pesoInvalido && !dataNascInvalida

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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

            CampoRotulado(
                valor = brinco,
                onChange = { brinco = it.filterNot { c -> c.isWhitespace() }.take(BRINCO_MAX_DIGITOS); erro = null },
                rotulo = "Brinco",
                capitalizacao = KeyboardCapitalization.Characters,
                isError = erro != null,
                ajuda = erro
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
                Text("Sexo", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipOpcao("Macho", sexo == Sexo.MACHO, { sexo = Sexo.MACHO })
                    ChipOpcao("Fêmea", sexo == Sexo.FEMEA, { sexo = Sexo.FEMEA })
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoRotulado(categoria, { categoria = it }, "Categoria", capitalizacao = KeyboardCapitalization.Words)
                ChipsSugestao(categoriasPara(sexo), categoria, { categoria = it })
            }

            CampoData(
                valor = dataNascimentoTexto,
                onChange = { dataNascimentoTexto = it },
                rotulo = "Data de nascimento",
                isError = dataNascInvalida,
                ajuda = if (dataNascInvalida) "Use o formato dd/mm/aaaa." else "Opcional.",
                imeAction = ImeAction.Next
            )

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

            CampoRotulado(origem, { origem = it }, "Origem / compra (opcional)")

            CampoRotulado(
                valor = protocolo,
                onChange = { protocolo = it },
                rotulo = "Protocolo de entrada (opcional)",
                placeholder = "Ex.: vermifugação, vacina, quarentena",
                capitalizacao = KeyboardCapitalization.Words
            )

            Text(
                text = "Identificação e genealogia (opcional)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
            CampoRotulado(
                valor = rfid,
                onChange = { rfid = it },
                rotulo = "RFID",
                capitalizacao = KeyboardCapitalization.None,
                ajuda = if (rfidLido != null && rfid == rfidLido && rfid != animal.rfid) {
                    "Lido pelo bastão. Salve para vincular a este animal."
                } else null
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
                        rfid = rfid.trim().ifEmpty { null },
                        sisbov = sisbov.trim().ifEmpty { null },
                        rgd = rgd.trim().ifEmpty { null },
                        rgn = rgn.trim().ifEmpty { null },
                        pai = pai.trim().ifEmpty { null },
                        matriz = matriz.trim().ifEmpty { null },
                        protocoloEntrada = protocolo.trim(),
                        observacoes = observacoes.trim(),
                        dataNascimento = dataNascimentoTexto.toDataOrNull()
                    )
                    onSalvar(editado) { mensagem ->
                        salvando = false
                        if (mensagem == null) onDismiss() else erro = mensagem
                    }
                },
                enabled = valido && !salvando,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Surface,
                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                    disabledContentColor = Surface
                )
            ) {
                Text("Salvar alterações", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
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
