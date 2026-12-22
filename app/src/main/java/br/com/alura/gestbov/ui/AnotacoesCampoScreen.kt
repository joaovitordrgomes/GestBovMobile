@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.AnotacaoCampo
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.EscopoAnotacao
import br.com.alura.gestbov.data.RegrasAnotacao
import br.com.alura.gestbov.data.ResultadoEnvioAnotacoes
import br.com.alura.gestbov.data.TipoAnotacao
import br.com.alura.gestbov.data.sugereTratamento
import br.com.alura.gestbov.data.tratadaEm
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerBg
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AvisoAnotacao(val texto: String, val erro: Boolean, val acao: AcaoAviso? = null)

/**
 * Anotações de campo: o peão registra o que viu (animal doente, com bicheira, machucado...) e
 * depois envia para a base, de onde o dashboard do site lê.
 *
 * 1) Sobre o quê: "Um animal" (doente, bicheira...) ou "Geral" (cerca caída, falta de água...).
 * 2) Se for um animal, ele é obrigatório: passa o bastão ou digita o brinco. Anotação geral não
 *    tem animal, mas precisa de um texto dizendo onde e o quê.
 * 3) O que viu: um toque no tipo, "urgente" se for o caso e um texto curto.
 * 4) Salvar guarda no celular na hora (funciona sem internet). O botão de baixo, "Enviar", sobe
 *    tudo o que ainda não foi; a sincronização também sobe sozinha.
 * 5) Na lista, anotação de animal doente ou com bicheira ganha o atalho opcional "Aplicar
 *    tratamento" ([onAplicarTratamento]): abre a ficha do animal já na folha de aplicação.
 *    Não é etapa do registro: sem medicamento na mão, o peão só anota e segue. Depois de
 *    tratado (aplicação registrada no histórico, [eventos]), o atalho vira "Tratado em ...".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnotacoesCampoScreen(
    animais: List<Animal>,
    anotacoes: List<AnotacaoCampo>,
    pendentes: Int,
    online: Boolean,
    bastao: BastaoBluetooth?,
    onRegistrar: (EscopoAnotacao, Animal?, TipoAnotacao?, Boolean, String, (String?) -> Unit) -> Unit,
    onExcluirPendente: (Long) -> Unit,
    onTentarDeNovo: (Long) -> Unit,
    onEnviar: ((ResultadoEnvioAnotacoes?) -> Unit) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Histórico da fazenda: serve para saber se o animal já foi tratado depois da anotação. */
    eventos: List<Evento> = emptyList(),
    /** Abre a aplicação para o animal da anotação (id local). null = sem o atalho. */
    onAplicarTratamento: ((animalId: Long) -> Unit)? = null,
    /** Código lido que não é de nenhum animal: o aviso oferece "Cadastrar". null = sem o botão. */
    onCadastrarComRfid: ((String) -> Unit)? = null,
    /** Brinco lido na tela inicial: entra sozinho ao abrir (uma vez). */
    codigoInicial: String? = null,
    onCodigoInicialUsado: () -> Unit = {}
) {
    var escopoCodigo by rememberSaveable { mutableStateOf(EscopoAnotacao.ANIMAL.name) }
    var animalId by rememberSaveable { mutableStateOf<Long?>(null) }
    var brincoManual by rememberSaveable { mutableStateOf("") }
    var tipoCodigo by rememberSaveable { mutableStateOf<String?>(null) }
    var urgente by rememberSaveable { mutableStateOf(false) }
    var observacao by rememberSaveable { mutableStateOf("") }
    var aviso by remember { mutableStateOf<AvisoAnotacao?>(null) }
    var enviando by remember { mutableStateOf(false) }

    val escopo = EscopoAnotacao.values().firstOrNull { it.name == escopoCodigo } ?: EscopoAnotacao.ANIMAL
    val animal = if (escopo == EscopoAnotacao.ANIMAL) animalId?.let { id -> animais.firstOrNull { it.id == id } } else null
    val tipo = tipoCodigo?.let { TipoAnotacao.deCodigo(it) }

    fun mudarEscopo(novo: EscopoAnotacao) {
        escopoCodigo = novo.name
        // o tipo escolhido só continua se também vale no novo escopo (ex.: "Outro")
        if (tipo != null && novo !in tipo.escopos) tipoCodigo = null
        if (novo == EscopoAnotacao.GERAL) {
            animalId = null
            brincoManual = ""
        }
        aviso = null
    }

    fun escolherPorCodigo(codigo: String) {
        val achado = animais.porCodigo(codigo.trim())
        if (achado != null) {
            // leu um animal: a anotação passa a ser sobre ele
            if (escopo != EscopoAnotacao.ANIMAL) mudarEscopo(EscopoAnotacao.ANIMAL)
            animalId = achado.id
            aviso = null
        } else {
            aviso = AvisoAnotacao(
                "O código ${codigo.trim()} não é de nenhum animal cadastrado.", erro = true,
                acao = onCadastrarComRfid?.let { cadastrar -> AcaoAviso("Cadastrar") { cadastrar(codigo.trim()) } }
            )
        }
    }

    // Bastão: leu um animal, ele entra na anotação (som de cadastrado/novo igual ao resto do app)
    OuvirBastao(bastao, jaCadastrado = { animais.porCodigo(it) != null }) { codigo -> escolherPorCodigo(codigo) }
    LaunchedEffect(codigoInicial) {
        val c = codigoInicial
        if (c != null) {
            onCodigoInicialUsado()
            escolherPorCodigo(c)
        }
    }

    fun salvar() {
        // brinco digitado e não buscado ainda: salvar já usa ele (ninguém precisa tocar em Buscar antes)
        var alvo: Animal? = null
        if (escopo == EscopoAnotacao.ANIMAL) {
            val digitado = brincoManual.trim()
            alvo = animal ?: digitado.takeIf { it.isNotEmpty() }?.let { animais.porCodigo(it) }
            if (alvo == null) {
                aviso = AvisoAnotacao(
                    if (digitado.isEmpty()) "Informe o animal: passe o bastão ou digite o brinco."
                    else "O código $digitado não é de nenhum animal cadastrado.",
                    erro = true
                )
                return
            }
        }
        onRegistrar(escopo, alvo, tipo, urgente, observacao) { erro ->
            if (erro == null) {
                aviso = AvisoAnotacao(
                    if (online) "Anotação salva. Toque em Enviar para mandar para a base."
                    else "Anotação salva no celular. Sobe quando a internet voltar.",
                    erro = false
                )
                animalId = null
                brincoManual = ""
                tipoCodigo = null
                urgente = false
                observacao = ""
            } else {
                aviso = AvisoAnotacao(erro, erro = true)
            }
        }
    }

    fun enviar() {
        if (enviando) return
        enviando = true
        onEnviar { r ->
            enviando = false
            aviso = textoResultadoEnvio(r).let { a ->
                // não enviou nada: o botão tenta de novo na hora
                if (r == null) a.copy(acao = AcaoAviso("Tentar de novo") { enviar() }) else a
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            CabecalhoManejo(
                titulo = "Anotações",
                subtitulo = "Campo",
                aplicados = pendentes,
                onVoltar = onVoltar,
                rotuloContador = "a enviar"
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp)
                    .background(Surface)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                aviso?.let { AvisoComAcao(it.texto, it.erro, it.acao) }
                if (!online && pendentes > 0) {
                    Text(
                        text = "Sem internet: as anotações ficam guardadas no celular e podem ser enviadas depois.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningText
                    )
                }
                Button(
                    onClick = { enviar() },
                    enabled = pendentes > 0 && online && !enviando,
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
                    Text(
                        text = when {
                            enviando -> "Enviando…"
                            pendentes == 0 -> "Nada para enviar"
                            else -> "Enviar $pendentes ${if (pendentes == 1) "anotação" else "anotações"}"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // teclado aberto: a lista encolhe (sem contar a barra de baixo) e o campo sobe
                .consumeWindowInsets(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ------------------------------------------------ 1. sobre o quê
            item {
                CartaoAnotacao(
                    numero = 1,
                    titulo = "Sobre o quê?",
                    subtitulo = "Escolha o tipo de anotação"
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EscopoAnotacao.values().forEach { e ->
                            ChipOpcao(
                                texto = e.rotulo,
                                selecionado = escopo == e,
                                onClick = { mudarEscopo(e) }
                            )
                        }
                    }
                    Text(
                        text = if (escopo == EscopoAnotacao.ANIMAL)
                            "Doente, bicheira, machucado... O animal é obrigatório."
                        else
                            "Cerca caída, falta de água, pasto... Não precisa de brinco.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // ------------------------------------------------ 2. animal (só quando é sobre um animal)
            if (escopo == EscopoAnotacao.ANIMAL) item {
                CartaoAnotacao(
                    numero = 2,
                    titulo = "Animal",
                    subtitulo = "Obrigatório · passe o bastão ou digite o brinco"
                ) {
                    if (animal != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SageSurface, RoundedCornerShape(14.dp))
                                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Brinco ${animal.brinco}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = listOfNotNull(
                                        animal.lote.trim().takeIf { it.isNotEmpty() }?.let { br.com.alura.gestbov.data.rotuloEstagio(it) },
                                        animal.pasto.trim().takeIf { it.isNotEmpty() }?.let { "Pasto $it" }
                                    ).joinToString(" · ").ifEmpty { "Sem estágio" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            TextButton(onClick = { animalId = null }) { Text("Tirar", color = AccentText) }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = brincoManual,
                                onValueChange = { brincoManual = it.filterNot { c -> c.isWhitespace() } },
                                modifier = Modifier.visivelComTeclado().weight(1f),
                                singleLine = true,
                                label = { Text("Brinco") },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    if (brincoManual.isNotBlank()) {
                                        escolherPorCodigo(brincoManual)
                                        brincoManual = ""
                                    }
                                }),
                                colors = gestbovFieldColors()
                            )
                            Button(
                                onClick = {
                                    escolherPorCodigo(brincoManual)
                                    brincoManual = ""
                                },
                                enabled = brincoManual.isNotBlank(),
                                modifier = Modifier.heightIn(min = 56.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                            ) { Text("Buscar") }
                        }
                    }
                }
            }

            // ------------------------------------------------ 3. o que viu
            item {
                CartaoAnotacao(
                    numero = if (escopo == EscopoAnotacao.ANIMAL) 3 else 2,
                    titulo = if (escopo == EscopoAnotacao.ANIMAL) "O que você viu?" else "O que aconteceu?",
                    subtitulo = "Toque no que mais combina"
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TipoAnotacao.doEscopo(escopo).forEach { t ->
                            ChipOpcao(
                                texto = t.rotulo,
                                selecionado = tipo == t,
                                onClick = { tipoCodigo = t.codigo }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Urgente", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "Precisa de atenção hoje: aparece em destaque no site.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = urgente,
                            onCheckedChange = { urgente = it },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = PrimaryGreen,
                                checkedThumbColor = OnBrand
                            )
                        )
                    }

                    OutlinedTextField(
                        value = observacao,
                        onValueChange = { if (it.length <= RegrasAnotacao.MAXIMO_OBSERVACAO) observacao = it },
                        modifier = Modifier.visivelComTeclado().fillMaxWidth(),
                        minLines = 2,
                        maxLines = 5,
                        label = {
                            Text(
                                when {
                                    escopo == EscopoAnotacao.GERAL -> "Onde e o que aconteceu? (ex.: cerca do pasto 3)"
                                    tipo == TipoAnotacao.OUTRO -> "Descreva o que viu"
                                    else -> "Detalhes (opcional)"
                                }
                            )
                        },
                        colors = gestbovFieldColors()
                    )

                    Button(
                        onClick = { salvar() },
                        enabled = tipo != null &&
                                (escopo == EscopoAnotacao.GERAL || animal != null || brincoManual.isNotBlank()) &&
                                (escopo == EscopoAnotacao.ANIMAL || observacao.isNotBlank()),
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
                        Text(
                            text = when {
                                escopo == EscopoAnotacao.ANIMAL && animal == null && brincoManual.isBlank() -> "Informe o animal"
                                tipo == null -> "Escolha o que você viu"
                                escopo == EscopoAnotacao.GERAL && observacao.isBlank() -> "Escreva onde e o que foi"
                                else -> "Salvar anotação"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            // ------------------------------------------------ 3. anotações recentes
            if (anotacoes.isNotEmpty()) {
                item {
                    Text("Anotações recentes", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                // só animal já enviado à base pode receber aplicação (igual ao botão da ficha)
                val aplicaveis = animais.filter { it.remotoId != null }.mapTo(HashSet()) { it.id }
                items(anotacoes, key = { it.id }) { a ->
                    val podeAplicar = onAplicarTratamento != null && a.animalId in aplicaveis
                    LinhaAnotacao(
                        a = a,
                        onExcluirPendente = onExcluirPendente,
                        onTentarDeNovo = onTentarDeNovo,
                        mostrarAtalho = podeAplicar && a.sugereTratamento,
                        tratadaEm = if (a.sugereTratamento) a.tratadaEm(eventos) else null,
                        onAplicarTratamento = { a.animalId?.let { onAplicarTratamento?.invoke(it) } }
                    )
                }
            }
        }
    }
}

/** Frase para o rodapé depois de tocar em Enviar. */
private fun textoResultadoEnvio(r: ResultadoEnvioAnotacoes?): AvisoAnotacao {
    if (r == null) {
        return AvisoAnotacao("Não consegui enviar agora. As anotações continuam salvas no celular.", erro = true)
    }
    val partes = buildList {
        if (r.enviadas > 0) add("${r.enviadas} ${if (r.enviadas == 1) "enviada" else "enviadas"}")
        if (r.recusadas > 0) add("${r.recusadas} recusada${if (r.recusadas == 1) "" else "s"} pela base (veja na lista)")
        if (r.aguardando > 0) {
            add("${r.aguardando} ${if (r.aguardando == 1) "continua" else "continuam"} no celular, esperando")
        }
    }
    val erro = r.aguardando > 0 || r.recusadas > 0
    return AvisoAnotacao(
        texto = if (partes.isEmpty()) "Nada para enviar." else partes.joinToString(" · ") + ".",
        erro = erro
    )
}

@Composable
private fun LinhaAnotacao(
    a: AnotacaoCampo,
    onExcluirPendente: (Long) -> Unit,
    onTentarDeNovo: (Long) -> Unit,
    mostrarAtalho: Boolean,
    tratadaEm: Long?,
    onAplicarTratamento: () -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    val fundo = if (a.urgente || a.recusada) DangerBg else Surface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(fundo, forma)
            .border(1.dp, if (a.urgente || a.recusada) DangerText else Border, forma)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = buildString {
                    append(TipoAnotacao.rotuloDe(a.tipo))
                    if (a.urgente) append(" · URGENTE")
                    a.brinco?.takeIf { it.isNotBlank() }?.let { append(" · brinco $it") }
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (a.urgente) DangerText else TextPrimary
            )
            if (a.observacao.isNotBlank()) {
                Text(a.observacao, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
            val hora = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR")).format(Date(a.dataMillis))
            Text(
                text = when {
                    a.recusada -> "$hora · recusada pela base: ${a.erroEnvio}"
                    a.pendente -> "$hora · aguardando envio"
                    else -> "$hora · enviada"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    a.recusada -> DangerText
                    a.pendente -> WarningText
                    else -> SuccessText
                }
            )
            if (a.recusada) {
                TextButton(onClick = { onTentarDeNovo(a.id) }) {
                    Text("Tentar de novo", fontWeight = FontWeight.Bold)
                }
            }
            if (tratadaEm != null) {
                val dia = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).format(Date(tratadaEm))
                Text("Tratado em $dia", style = MaterialTheme.typography.bodySmall, color = SuccessText)
            } else if (mostrarAtalho) {
                // opcional: o peão pode aplicar agora ou só deixar anotado
                OutlinedButton(
                    onClick = onAplicarTratamento,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentText)
                ) {
                    Icon(Icons.Outlined.Vaccines, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  Aplicar tratamento", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (a.enviadaEm == null) {
            IconButton(onClick = { onExcluirPendente(a.id) }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Apagar anotação",
                    tint = TextSecondary
                )
            }
        }
    }
}

/** Cartão numerado (mesmo desenho da pesagem e do manejo). */
@Composable
private fun CartaoAnotacao(
    numero: Int,
    titulo: String,
    subtitulo: String,
    conteudo: @Composable () -> Unit
) {
    val forma = RoundedCornerShape(28.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = forma,
                ambientColor = PrimaryGreen.copy(alpha = 0.10f),
                spotColor = PrimaryGreen.copy(alpha = 0.10f)
            )
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(PrimaryGreen, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(numero.toString(), style = MaterialTheme.typography.titleMedium, color = OnBrand)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        conteudo()
    }
}
