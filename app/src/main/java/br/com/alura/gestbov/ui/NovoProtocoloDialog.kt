package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary

/** "2,5" ou "2.5" -> 2.5 (até 4 casas, como a base). Null se vazio, zero ou inválido. */
private fun String.paraDose(): Double? =
    trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it > 0 && it < 1_000_000 }
        ?.let { Math.round(it * 10_000) / 10_000.0 }

/**
 * Cadastro de um protocolo novo. A base exige o nome e pelo menos um produto do estoque
 * (medicamento, vacina ou vermífugo) com a dose, então a tela pede os dois.
 *
 * @param onCarregarItens traz os produtos sanitários do estoque (ou os guardados no aparelho)
 * @param onCadastrar     envia para a base; devolve (nome salvo, null) ou (null, motivo)
 * @param onCadastrado    chamado com o nome do protocolo criado
 */
@Composable
fun NovoProtocoloDialog(
    nomeInicial: String,
    onCarregarItens: ((Result<List<ItemSanitario>>) -> Unit) -> Unit,
    onCadastrar: (String, List<Pair<String, Double>>, (String?, String?) -> Unit) -> Unit,
    onCadastrado: (String) -> Unit,
    onFechar: () -> Unit
) {
    var nome by rememberSaveable { mutableStateOf(nomeInicial) }
    var itens by remember { mutableStateOf<List<ItemSanitario>?>(null) }
    var erroItens by remember { mutableStateOf<String?>(null) }
    // produto marcado -> dose digitada ("" = marcado, ainda sem dose)
    val doses = remember { mutableStateMapOf<String, String>() }
    var salvando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onCarregarItens { resultado ->
            resultado
                .onSuccess { itens = it }
                .onFailure {
                    erroItens = "Não consegui trazer os produtos do estoque. " +
                        "Confira a internet e tente de novo."
                }
        }
    }

    val marcados = itens.orEmpty().filter { it.id in doses }
    val dosesValidas = marcados.isNotEmpty() && marcados.all { doses[it.id]?.paraDose() != null }
    val podeSalvar = nome.trim().length >= 2 && dosesValidas && !salvando

    AlertDialogPadrao(
        onDismissRequest = { if (!salvando) onFechar() },
        title = { Text("Novo protocolo") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampoRotulado(
                    valor = nome,
                    onChange = { nome = it; erro = null },
                    rotulo = "Nome do protocolo",
                    placeholder = "Ex.: Vermifugação + vacinas",
                    isError = erro != null,
                    ajuda = erro,
                    imeAction = ImeAction.Next
                )

                Text(
                    text = "Produtos e doses",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Marque o que entra no protocolo e informe a dose de cada um. " +
                        "Ao aplicar, o estoque baixa essas doses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                val mensagemErroItens = erroItens // cópia local: a delegada não permite smart cast
                when {
                    mensagemErroItens != null -> Text(
                        text = mensagemErroItens,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )

                    itens == null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = AccentText
                        )
                        Text(
                            "Carregando o estoque…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    itens.orEmpty().isEmpty() -> Text(
                        text = "Não há medicamento, vacina ou vermífugo no estoque. " +
                            "Cadastre os produtos no site primeiro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )

                    else -> itens.orEmpty().forEach { item ->
                        val dose = doses[item.id]
                        val marcado = dose != null
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = marcado,
                                    onCheckedChange = { ligado ->
                                        erro = null
                                        if (ligado) doses[item.id] = "" else doses.remove(item.id)
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = AccentIcon,
                                        checkmarkColor = OnBrand,
                                        uncheckedColor = TextSecondary
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.nome,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary
                                    )
                                    item.categoria?.let {
                                        Text(
                                            text = it.replaceFirstChar { c -> c.uppercase() },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                            if (marcado) {
                                val invalida = dose.orEmpty().isNotBlank() && dose?.paraDose() == null
                                OutlinedTextField(
                                    value = dose.orEmpty(),
                                    onValueChange = { novo ->
                                        // só dígitos e um separador decimal
                                        if (novo.all { it.isDigit() || it == ',' || it == '.' }) {
                                            doses[item.id] = novo
                                        }
                                    },
                                    modifier = Modifier.visivelComTeclado()
                                        .fillMaxWidth()
                                        .padding(start = 48.dp),
                                    singleLine = true,
                                    isError = invalida,
                                    label = { Text("Dose por animal") },
                                    suffix = {
                                        if (item.unidadeAplicacao.isNotBlank()) {
                                            Text(item.unidadeAplicacao)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = MaterialTheme.typography.bodyLarge,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Done
                                    ),
                                    colors = gestbovFieldColors()
                                )
                            }
                        }
                    }
                }

                if (itens != null && marcados.isEmpty() && itens.orEmpty().isNotEmpty()) {
                    Text(
                        text = "Escolha pelo menos um produto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = podeSalvar,
                onClick = {
                    salvando = true
                    erro = null
                    val lista = marcados.mapNotNull { item ->
                        doses[item.id]?.paraDose()?.let { item.id to it }
                    }
                    onCadastrar(nome, lista) { nomeSalvo, mensagem ->
                        salvando = false
                        if (nomeSalvo == null) erro = mensagem else onCadastrado(nomeSalvo)
                    }
                }
            ) {
                Text(
                    text = if (salvando) "Salvando…" else "Salvar",
                    color = if (podeSalvar || salvando) AccentText else TextSecondary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onFechar, enabled = !salvando) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}
