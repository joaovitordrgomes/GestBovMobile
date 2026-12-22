package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.ui.theme.campo
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.SurfaceSoft
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.LightGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// ------------------------------------------------------------------ opções

val RACAS = listOf(
    "Nelore", "Angus", "Brahman", "Hereford", "Girolando",
    "Gir", "Guzerá", "Senepol", "Tabapuã", "Cruzado"
)

/** Idade máxima que a base aceita (25 anos). Acima disso ela recusa com data_incoerente. */
const val IDADE_MAXIMA_MESES = 300

/** Meses completos entre o nascimento e hoje (null = sem data). */
fun mesesDeIdade(nascimento: Long?, agora: Long = System.currentTimeMillis()): Int? {
    if (nascimento == null) return null
    val n = Calendar.getInstance().apply { timeInMillis = nascimento }
    val h = Calendar.getInstance().apply { timeInMillis = agora }
    var meses = (h.get(Calendar.YEAR) - n.get(Calendar.YEAR)) * 12 + (h.get(Calendar.MONTH) - n.get(Calendar.MONTH))
    if (h.get(Calendar.DAY_OF_MONTH) < n.get(Calendar.DAY_OF_MONTH)) meses--
    return meses.coerceAtLeast(0)
}

/**
 * Categoria automática pela idade, a mesma regra da base (dez/2026):
 * fêmea: bezerra 0–12 meses, novilha 13–18, vaca 19+;
 * macho: bezerro até 11, garrote 12–23, boi 24+. Touro é sempre escolha manual.
 */
fun categoriaPelaIdade(sexo: String, meses: Int?): String? {
    if (meses == null || meses < 0) return null
    return if (sexo == Sexo.FEMEA) when {
        meses <= 12 -> "Bezerra"
        meses <= 18 -> "Novilha"
        else -> "Vaca"
    } else when {
        meses <= 11 -> "Bezerro"
        meses <= 23 -> "Garrote"
        else -> "Boi"
    }
}

fun categoriasPara(sexo: String): List<String> =
    if (sexo == Sexo.FEMEA) listOf("Bezerra", "Novilha", "Vaca")
    else listOf("Bezerro", "Garrote", "Boi", "Touro")

// --------------------------------------------------------------- formatação

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

fun formatarPeso(kg: Double?): String =
    if (kg == null) "—" else String.format(PT_BR, "%.1f kg", kg)

/** Maior peso aceito (kg). Um touro grande passa de 1.200 kg; 2.000 cobre com folga. */
const val PESO_MAXIMO_KG = 2_000.0

/** Maior dose aceita numa aplicação (na unidade do produto). */
const val DOSE_MAXIMA = 10_000.0

/** Maior quantidade de dígitos de um brinco (SISBOV tem 15). */
const val BRINCO_MAX_DIGITOS = 20

/**
 * Só dígitos, com no máximo um separador decimal (vírgula ou ponto) e [casas]
 * decimais. Recusa de propósito "Infinity", "1e308", "0x1p8", "1.000,5" etc.,
 * que o toDoubleOrNull do Kotlin aceitaria.
 */
private fun String.toNumeroPositivoOrNull(casas: Int, maximo: Double): Double? {
    val texto = trim()
    if (!Regex("^\\d{1,6}([.,]\\d{1,$casas})?$").matches(texto)) return null
    return texto.replace(',', '.').toDouble().takeIf { it > 0 && it <= maximo }
}

/** "512,5" ou "512.5" -> 512.5. Vazio, inválido, <= 0 ou acima de [PESO_MAXIMO_KG] -> null. */
fun String.toPesoOrNull(): Double? = toNumeroPositivoOrNull(casas = 2, maximo = PESO_MAXIMO_KG)

/** Dose de medicamento: "2,5" -> 2.5 (até 3 casas). Vazio, inválido, <= 0 ou acima de [DOSE_MAXIMA] -> null. */
fun String.toDoseOrNull(): Double? = toNumeroPositivoOrNull(casas = 3, maximo = DOSE_MAXIMA)

// ------------------------------------------------------------------- datas

/** Datas antes disso são erro de digitação (ex.: 01/01/0001). */
private const val ANO_MINIMO = 1900

/**
 * Máscara de digitação: só números, e as barras entram sozinhas (15032020 -> 15/03/2020).
 * A barra só aparece quando já há um dígito depois dela, então apagar não "trava".
 */
fun String.mascararData(): String {
    val digitos = filter { it.isDigit() }.take(8)
    return buildString {
        digitos.forEachIndexed { i, c ->
            if (i == 2 || i == 4) append('/')
            append(c)
        }
    }
}

/** "23/11/2026" -> epoch millis (meia-noite local). Vazio, inválido ou antes de 1900 -> null. */
fun String.toDataOrNull(): Long? {
    val texto = trim()
    if (texto.length != 10) return null
    // SimpleDateFormat não é seguro entre threads: um por chamada (é barato).
    val formato = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))
        .apply { isLenient = false }
    val pos = ParsePosition(0)
    val data = formato.parse(texto, pos) ?: return null
    if (pos.index != texto.length) return null
    if (Calendar.getInstance().apply { time = data }.get(Calendar.YEAR) < ANO_MINIMO) return null
    return Calendar.getInstance().apply {
        time = data
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

fun Long.toDataTexto(): String {
    val c = Calendar.getInstance().apply {
        timeInMillis = this@toDataTexto
    }

    return "%02d/%02d/%04d".format(
        Locale.forLanguageTag("pt-BR"),
        c.get(Calendar.DAY_OF_MONTH),
        c.get(Calendar.MONTH) + 1,
        c.get(Calendar.YEAR)
    )
}

/** Idade em meses corridos (0 = completou este mês). */
fun idadeEmMeses(nascimento: Long?): Int? {
    if (nascimento == null) return null
    val nasc = Calendar.getInstance().apply { timeInMillis = nascimento }
    val hoje = Calendar.getInstance()
    var meses = (hoje.get(Calendar.YEAR) - nasc.get(Calendar.YEAR)) * 12 +
            (hoje.get(Calendar.MONTH) - nasc.get(Calendar.MONTH))
    if (hoje.get(Calendar.DAY_OF_MONTH) < nasc.get(Calendar.DAY_OF_MONTH)) meses--
    return meses.coerceAtLeast(0)
}

/** "Idade em meses" -> data de nascimento equivalente (meia-noite de hoje menos N meses). */
fun mesesParaData(meses: Int): Long =
    Calendar.getInstance().apply {
        add(Calendar.MONTH, -meses)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

/** Data local em texto -> meia-noite UTC do mesmo calendário (para o DatePicker). */
private fun dataTextoParaUtcMillis(texto: String): Long? {
    val millis = texto.toDataOrNull() ?: return null
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

/** Meia-noite UTC do DatePicker -> "dd/MM/yyyy" (mesmo dia de calendário). */
private fun utcMillisParaDataTexto(millis: Long?): String {
    if (millis == null) return ""
    val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
    return "%02d/%02d/%04d".format(
        Locale.forLanguageTag("pt-BR"),
        c.get(Calendar.DAY_OF_MONTH),
        c.get(Calendar.MONTH) + 1,
        c.get(Calendar.YEAR)
    )
}

/** Meia-noite UTC de hoje (data local de hoje, para o DatePicker). */
private fun hojeUtcMillis(): Long {
    val hoje = Calendar.getInstance()
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(hoje.get(Calendar.YEAR), hoje.get(Calendar.MONTH), hoje.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

// ------------------------------------------------------------------ campos

@Composable
fun gestbovFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Surface,
    unfocusedContainerColor = Surface,
    focusedBorderColor = AccentIcon,
    unfocusedBorderColor = Border,
    focusedLabelColor = AccentIcon,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = AccentIcon,
    focusedLeadingIconColor = AccentIcon,
    unfocusedLeadingIconColor = AccentIcon,
    focusedTrailingIconColor = TextSecondary,
    unfocusedTrailingIconColor = TextSecondary,
    focusedPlaceholderColor = TextSecondary,
    unfocusedPlaceholderColor = TextSecondary
)

/** Campo no mesmo estilo da tela de login: rótulo em cima, campo arredondado embaixo. */
@Composable
fun CampoRotulado(
    valor: String,
    onChange: (String) -> Unit,
    rotulo: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    teclado: KeyboardType = KeyboardType.Text,
    capitalizacao: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    imeAction: ImeAction = ImeAction.Next,
    aoConfirmar: (() -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    isError: Boolean = false,
    ajuda: String? = null,
    /** Para abrir a tela já com o cursor neste campo (ex.: "Corrigir" de um erro). */
    focusRequester: FocusRequester? = null,
    aoAvancar: (() -> Unit)? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = rotulo,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        OutlinedTextField(
            value = valor,
            onValueChange = onChange,
            modifier = Modifier.visivelComTeclado().fillMaxWidth().heightIn(min = 68.dp).comFoco(focusRequester),
            textStyle = MaterialTheme.typography.campo,
            placeholder = placeholder?.let { { Text(it, style = MaterialTheme.typography.bodyLarge) } },
            singleLine = singleLine,
            minLines = minLines,
            isError = isError,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = teclado,
                capitalization = capitalizacao,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onNext = aoAvancar?.let { acao -> { acao() } },
                onDone = { aoConfirmar?.invoke() }
            ),
            colors = gestbovFieldColors()
        )
        if (ajuda != null) {
            Text(
                text = ajuda,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else TextSecondary
            )
        }
    }
}

/**
 * Campo de data (dd/MM/yyyy) com botão de calendário que abre o seletor
 * nativo do Material. Aceita digitação livre com validação em `isError`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampoData(
    valor: String,
    onChange: (String) -> Unit,
    rotulo: String,
    modifier: Modifier = Modifier,
    mostrarRotulo: Boolean = true,
    placeholder: String = "dd/mm/aaaa",
    isError: Boolean = false,
    ajuda: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    comPicker: Boolean = true,
    focusRequester: FocusRequester? = null,
    aoAvancar: (() -> Unit)? = null
) {
    var mostrarPicker by remember { mutableStateOf(false) }

    // Guardamos o cursor junto do texto: ao inserir as barras o texto muda de tamanho e,
    // sem isso, o cursor ficava para trás (digitar 09 virava 90).
    var campo by remember { mutableStateOf(TextFieldValue(valor, TextRange(valor.length))) }
    LaunchedEffect(valor) {
        // mudou por fora (calendário, limpar...): acompanha, com o cursor no fim
        if (campo.text != valor) campo = TextFieldValue(valor, TextRange(valor.length))
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (mostrarRotulo) {
            Text(
                text = rotulo,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }
        OutlinedTextField(
            value = campo,
            onValueChange = { novo ->
                val formatado = novo.text.mascararData()
                // cursor: mesma quantidade de dígitos antes dele, já contando as barras
                val digitosAntes = novo.text.take(novo.selection.end).count { it.isDigit() }.coerceAtMost(8)
                val posicao = (digitosAntes + (if (digitosAntes > 2) 1 else 0) +
                        (if (digitosAntes > 4) 1 else 0)).coerceAtMost(formatado.length)
                campo = TextFieldValue(formatado, TextRange(posicao))
                if (formatado != valor) onChange(formatado)
            },
            modifier = Modifier.visivelComTeclado().fillMaxWidth().heightIn(min = 68.dp).comFoco(focusRequester),
            textStyle = MaterialTheme.typography.campo,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyLarge) },
            singleLine = true,
            isError = isError,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = if (comPicker) {
                {
                    IconButton(onClick = { mostrarPicker = true }) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Escolher data"
                        )
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
            keyboardActions = KeyboardActions(onNext = aoAvancar?.let { acao -> { acao() } }),
            colors = gestbovFieldColors()
        )
        if (ajuda != null) {
            Text(
                text = ajuda,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else TextSecondary
            )
        }
    }

    if (mostrarPicker) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = dataTextoParaUtcMillis(valor) ?: hojeUtcMillis()
        )
        DatePickerDialog(
            onDismissRequest = { mostrarPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(utcMillisParaDataTexto(estado.selectedDateMillis))
                    mostrarPicker = false
                }) { Text("OK", color = AccentText) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarPicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = estado)
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Surface,
    labelColor = TextPrimary,
    selectedContainerColor = PrimaryGreen,
    selectedLabelColor = OnBrand
)

/** Linha rolável de sugestões: tocar preenche o campo acima. */
@Composable
fun ChipsSugestao(
    opcoes: List<String>,
    selecionado: String,
    onSelecionar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (opcoes.isEmpty()) return
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(opcoes) { opcao ->
            FilterChip(
                selected = selecionado.trim().equals(opcao, ignoreCase = true),
                onClick = { onSelecionar(opcao) },
                modifier = Modifier.heightIn(min = 44.dp),
                label = { Text(opcao, style = MaterialTheme.typography.bodyLarge) },
                colors = chipColors()
            )
        }
    }
}

/** Chip simples (Todos / Machos / Fêmeas, modos de adição etc.). */
@Composable
fun ChipOpcao(
    texto: String,
    selecionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selecionado,
        onClick = onClick,
        label = { Text(texto, style = MaterialTheme.typography.bodyLarge) },
        modifier = modifier.heightIn(min = 44.dp),
        colors = chipColors()
    )
}

@Composable
fun TituloSecao(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        style = MaterialTheme.typography.titleMedium,
        color = AccentText,
        modifier = modifier
    )
}

/** Botão redondo branco com borda, igual ao botão "Sair" da tela inicial. */
@Composable
fun BotaoCircular(
    icone: ImageVector,
    descricao: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .background(Surface, CircleShape)
            .border(1.5.dp, Border, CircleShape)
    ) {
        Icon(
            imageVector = icone,
            contentDescription = descricao,
            tint = AccentText,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Etiqueta de situação no estilo do site (ex.: "Ativo"). */
@Composable
fun Badge(
    texto: String,
    fundo: Color,
    cor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = texto,
        modifier = modifier
            .background(fundo, RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = cor,
        maxLines = 1
    )
}

/**
 * Seleção no estilo do site: rótulo em cima, campo com seta e lista suspensa.
 * O texto é editável (permite valores fora da lista), mas a seta abre as opções.
 */
@Composable
fun SelecaoDropdown(
    valor: String,
    onChange: (String) -> Unit,
    rotulo: String,
    opcoes: List<String>,
    modifier: Modifier = Modifier,
    placeholder: String = "Selecione",
    teclado: KeyboardType = KeyboardType.Text,
    capitalizacao: KeyboardCapitalization = KeyboardCapitalization.Words,
    imeAction: ImeAction = ImeAction.Next,
    limparLabel: String? = null,
    ajuda: String? = null,
    isError: Boolean = false,
    focusRequester: FocusRequester? = null,
    aoAvancar: (() -> Unit)? = null
) {
    var expandido by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = rotulo,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        Box {
            OutlinedTextField(
                value = valor,
                onValueChange = onChange,
                modifier = Modifier.visivelComTeclado().fillMaxWidth().heightIn(min = 68.dp).comFoco(focusRequester),
                textStyle = MaterialTheme.typography.campo,
                placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                isError = isError,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(onClick = { expandido = !expandido }) {
                        Icon(
                            imageVector = if (expandido) Icons.Outlined.ExpandLess
                            else Icons.Outlined.ExpandMore,
                            contentDescription = "Mostrar opções de $rotulo",
                            tint = TextSecondary
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = teclado,
                    capitalization = capitalizacao,
                    imeAction = imeAction
                ),
                keyboardActions = KeyboardActions(onNext = aoAvancar?.let { acao -> { acao() } }),
                colors = gestbovFieldColors()
            )

            DropdownMenu(
                expanded = expandido,
                onDismissRequest = { expandido = false }
            ) {
                if (limparLabel != null) {
                    DropdownMenuItem(
                        text = { Text(limparLabel, style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            onChange("")
                            expandido = false
                        }
                    )
                }
                opcoes.forEach { opcao ->
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = opcao,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1
                                )
                                if (opcao.equals(valor.trim(), ignoreCase = true)) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = AccentIcon,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        onClick = {
                            onChange(opcao)
                            expandido = false
                        }
                    )
                }
            }
        }
        if (ajuda != null) {
            Text(
                text = ajuda,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else TextSecondary
            )
        }
    }
}

/** Liga o [FocusRequester] ao campo só quando foi passado um. */
private fun Modifier.comFoco(focusRequester: FocusRequester?): Modifier =
    if (focusRequester != null) this.focusRequester(focusRequester) else this

/** Campo fixo (não editável), no mesmo estilo dos demais — ex.: "Data de entrada". */
@Composable
fun CampoSomenteLeitura(
    rotulo: String,
    valor: String,
    modifier: Modifier = Modifier,
    icone: ImageVector? = null,
    ajuda: String? = null
) {
    val forma = RoundedCornerShape(10.dp)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = rotulo,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceSoft, forma)
                .border(1.dp, Border, forma)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icone != null) {
                Icon(
                    imageVector = icone,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = valor,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1
            )
        }
        if (ajuda != null) {
            Text(
                text = ajuda,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

/** Origens aceitas pela base (valor guardado -> rótulo na tela). */
val ORIGENS = listOf(
    "nascimento" to "Nascimento",
    "compra" to "Compra",
    "transferencia" to "Transferência"
)

/** "compra" -> "Compra". Texto antigo/livre é mostrado como está. */
fun String?.rotuloOrigem(): String {
    val texto = this?.trim().orEmpty()
    return ORIGENS.firstOrNull { it.first == texto.lowercase() }?.second ?: texto
}

