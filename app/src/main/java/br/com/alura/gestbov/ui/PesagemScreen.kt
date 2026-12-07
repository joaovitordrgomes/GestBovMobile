package br.com.alura.gestbov.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.balanca.PESO_MINIMO_ANIMAL_KG
import br.com.alura.gestbov.balanca.PesoAoVivo
import br.com.alura.gestbov.balanca.capturaAindaVale
import br.com.alura.gestbov.balanca.textoKg
import br.com.alura.gestbov.balanca.textoVariacao
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.ConferenciaLote
import br.com.alura.gestbov.data.LoteResumo
import br.com.alura.gestbov.data.conferirLote
import br.com.alura.gestbov.data.lotesParaPesagem
import br.com.alura.gestbov.data.mesmoLote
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
import br.com.alura.gestbov.ui.theme.campo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ================================================================== estado da tela

/** Uma pesagem registrada nesta sessão (some ao sair da tela; o histórico guarda o resto). */
private data class PesagemFeita(
    val brinco: String,
    val animalId: Long,
    val peso: Double,
    /** Peso antes desta pesagem (null = primeira). */
    val anterior: Double?,
    val hora: String
)

private val pesagensSaver = listSaver<SnapshotStateList<PesagemFeita>, String>(
    save = { lista ->
        lista.map { "${it.brinco}\t${it.animalId}\t${it.peso}\t${it.anterior ?: ""}\t${it.hora}" }
    },
    restore = { salvos ->
        salvos.mapNotNull {
            val p = it.split('\t')
            val id = p.getOrNull(1)?.toLongOrNull()
            val peso = p.getOrNull(2)?.toDoubleOrNull()
            if (id == null || peso == null) null
            else PesagemFeita(p[0], id, peso, p.getOrNull(3)?.toDoubleOrNull(), p.getOrElse(4) { "" })
        }.toMutableStateList()
    }
)

private data class AvisoPesagem(val texto: String, val erro: Boolean)

/** O que o visor da balança está dizendo agora. */
private enum class SituacaoVisor {
    SEM_BLUETOOTH, DESCONECTADA, AGUARDANDO, SEM_SINAL, VAZIA, PESANDO, ESTAVEL, ACIMA_DO_LIMITE
}

/** Tempo para o peão cancelar antes de a pesagem ser gravada (mesmo jeito do manejo). */
private const val SEGUNDOS_PARA_DESFAZER_PESAGEM = 3

/** A balança manda ~4 leituras por segundo: tanto tempo calada = sem sinal. */
private const val MILIS_SEM_SINAL = 3_000L

private val SEM_LEITURA: StateFlow<PesoAoVivo?> = MutableStateFlow(null)
private val SEM_ESTADO: StateFlow<EstadoBastao> =
    MutableStateFlow(EstadoBastao(StatusBastao.DESCONECTADO))

private val LIMITE_TEXTO: String =
    String.format(Locale.forLanguageTag("pt-BR"), "%,.0f", PESO_MAXIMO_KG)

// ===================================================================== a tela

/**
 * Pesagem no curral:
 * 1) a balança manda o peso ao vivo; quando o animal para, o peso é travado (o filtro
 *    de estabilidade está no [BalancaBluetooth]);
 * 2) o bastão lê o brinco (ou digita-se o brinco);
 * 3) com os dois em mãos, a pesagem é registrada depois de [SEGUNDOS_PARA_DESFAZER_PESAGEM]
 *    segundos — dá tempo de cancelar se o animal lido não era o da balança.
 * A ordem não importa: pode ler o brinco antes ou depois do peso assentar.
 * Sem balança, o peso pode ser digitado.
 * Opcional: escolher o lote antes de pesar mostra "pesou 45 de 48; faltam 1033, 1041..." e avisa
 * antes de sair se ainda falta animal.
 *
 * @param onRegistrar grava a pesagem e devolve null (deu certo) ou a mensagem de erro.
 */
@Composable
fun PesagemScreen(
    animais: List<Animal>,
    bastao: BastaoBluetooth?,
    balanca: BalancaBluetooth?,
    onRegistrar: (Animal, Double, (String?) -> Unit) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    /** false = sem internet: a pesagem fica guardada no celular e sobe quando a rede voltar. */
    online: Boolean = true,
    /** Só usuários com cargo dev/desenvolvedor podem habilitar a leitura instável. */
    modoDesenvolvedor: Boolean = false
) {
    // curral: a tela não apaga sozinha
    ManterTelaLigada()
    val animaisAtual by rememberUpdatedState(animais)

    // ---- o que está sendo pesado agora
    var animalId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pesoCapturado by rememberSaveable { mutableStateOf<Double?>(null) }
    var pesoManual by rememberSaveable { mutableStateOf("") }
    var brincoManual by rememberSaveable { mutableStateOf("") }
    val pesagens = rememberSaveable(saver = pesagensSaver) { mutableStateListOf<PesagemFeita>() }
    var aviso by remember { mutableStateOf<AvisoPesagem?>(null) }
    // TESTE (sem célula de carga): ao ler o brinco, pega o último peso ao vivo mesmo oscilando
    var modoTeste by rememberSaveable { mutableStateOf(false) }
    var confirmarVariacao by remember { mutableStateOf<Pair<Animal, Double>?>(null) }
    // lote em conferência (opcional; sem lote a pesagem é avulsa, como sempre foi)
    var lote by rememberSaveable { mutableStateOf<String?>(null) }
    var escolhendoLote by remember { mutableStateOf(false) }
    var confirmarSaida by remember { mutableStateOf(false) }
    // voz (só fala se ligada em Aparência)
    val fala = rememberFalaPesagem()

    LaunchedEffect(modoDesenvolvedor) {
        if (!modoDesenvolvedor) modoTeste = false
    }

    // "Desfazer": o animal + peso que vão ser gravados quando a contagem acabar
    var pendente by remember { mutableStateOf<Pair<Animal, Double>?>(null) }
    var segundos by remember { mutableIntStateOf(0) }
    var salvando by remember { mutableStateOf(false) }
    val ocupado = pendente != null || salvando

    val feedback = rememberFeedbackLeitura()

    // ---- animal
    val animal = animalId?.let { id -> animais.firstOrNull { it.id == id } }

    fun acharAnimal(codigo: String): Animal? {
        val c = codigo.trim()
        return animaisAtual.porCodigo(c)
            ?: animaisAtual.firstOrNull { it.brinco.trim().equals(c, ignoreCase = true) }
    }

    fun selecionar(codigo: String) {
        val c = codigo.trim()
        if (c.isEmpty()) return
        val achado = acharAnimal(c)
        if (achado == null) {
            aviso = AvisoPesagem("$c não está cadastrado.", erro = true)
        } else {
            animalId = achado.id
            val loteAlvo = lote
            aviso = if (loteAlvo != null && !mesmoLote(achado.lote, loteAlvo)) {
                AvisoPesagem(
                    if (achado.lote.isBlank()) "Brinco ${achado.brinco} está sem lote (você está conferindo o lote $loteAlvo)."
                    else "Brinco ${achado.brinco} é do lote ${achado.lote.trim()}, não do lote $loteAlvo.",
                    erro = false
                )
            } else null
        }
    }

    // ---- balança
    val vivo = (balanca?.aoVivo ?: SEM_LEITURA).collectAsState().value
    val estadoBalanca = (balanca?.estado ?: SEM_ESTADO).collectAsState().value
    val conectada = estadoBalanca.status == StatusBastao.CONECTADO

    // relógio para notar a balança calada (número parado na tela é perigoso)
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            agora = System.currentTimeMillis()
        }
    }
    val semSinal = conectada && vivo != null && agora - vivo.em > MILIS_SEM_SINAL

    // ---- peso que vai ser gravado: o da balança (travado) ou o digitado
    val pesoParaSalvar = pesoCapturado ?: pesoManual.toPesoOrNull()
    val jaPesado = animal != null && pesagens.any { it.animalId == animal.id }

    // ---- conferência do lote: quem já foi pesado nesta sessão e quem falta
    val lotes = remember(animais) { lotesParaPesagem(animais) }
    val conferencia = remember(animais, lote, pesagens.size) {
        lote?.let { conferirLote(animais, it, pesagens.map { p -> p.animalId }.toSet()) }
    }
    // só incomoda quem já começou a pesar o lote
    val faltaPesar = conferencia != null && conferencia.pesados > 0 && conferencia.faltam.isNotEmpty()
    val tentarSair: () -> Unit = { if (faltaPesar) confirmarSaida = true else onVoltar() }

    LaunchedEffect(conferencia?.completo, lote) {
        val c = conferencia
        if (c != null && c.completo) {
            aviso = AvisoPesagem("Lote ${c.lote} completo: ${c.pesados} de ${c.total} pesados.", erro = false)
            fala.falar("Lote ${c.lote} completo")
        }
    }
    LaunchedEffect(confirmarVariacao) {
        confirmarVariacao?.let { (a, p) ->
            fala.falar("Atenção, peso fora do padrão. " + frasePesagem(a.brinco, p))
        }
    }

    // O peso assentou na balança (chega uma vez por animal)
    val ativa by rememberUpdatedState(LocalTelaAtiva.current)
    val aoEstabilizar by rememberUpdatedState<(Double) -> Unit>({ kg ->
        if (ativa && !ocupado) {
            if (kg > PESO_MAXIMO_KG) {
                aviso = AvisoPesagem(
                    "A balança marcou ${textoKg(kg)} kg, acima do limite de $LIMITE_TEXTO kg. Confira a balança.",
                    erro = true
                )
            } else {
                pesoCapturado = kg
                pesoManual = ""
                aviso = null
                feedback.cadastrado() // bipe: o peão sabe que o peso foi pego sem olhar a tela
            }
        }
    })
    LaunchedEffect(balanca) {
        balanca?.pesosEstaveis?.collect { aoEstabilizar(it) }
    }

    // O animal saiu da balança (ou entrou outro): o peso guardado não vale mais
    LaunchedEffect(vivo) {
        val leitura = vivo
        val capturado = pesoCapturado
        if (!modoTeste && leitura != null && capturado != null && !ocupado &&
            !capturaAindaVale(capturado, leitura.kg)
        ) {
            pesoCapturado = null
        }
    }

    // MODO TESTE: leu o brinco e ainda não há peso travado → usa o último peso ao vivo
    val vivoAtual by rememberUpdatedState(vivo)
    LaunchedEffect(animal?.id, modoTeste) {
        val leitura = vivoAtual
        if (modoTeste && animal != null && pesoCapturado == null && !ocupado &&
            conectada && leitura != null &&
            System.currentTimeMillis() - leitura.em <= MILIS_SEM_SINAL &&
            leitura.kg in PESO_MINIMO_ANIMAL_KG..PESO_MAXIMO_KG
        ) {
            pesoCapturado = leitura.kg
            pesoManual = ""
            aviso = AvisoPesagem("Modo teste: peso ao vivo (${textoKg(leitura.kg)} kg) pego ao ler o brinco.", erro = false)
        }
    }

    // Animal + peso prontos: começa a contagem (ordem não importa). Animal já pesado
    // nesta sessão não vai sozinho: precisa tocar no botão.
    LaunchedEffect(animal?.id, pesoCapturado) {
        val a = animal
        val p = pesoCapturado
        if (a != null && p != null && !jaPesado && !ocupado && confirmarVariacao == null) {
            val anterior = a.pesoAtual
            val variacao = anterior?.takeIf { it > 0.0 }?.let { (p - it) / it }
            val destoante = variacao != null && (variacao <= -0.30 || variacao >= 0.40)
            if (destoante) confirmarVariacao = a to p else pendente = a to p
        }
    }

    // Contagem e gravação
    LaunchedEffect(pendente) {
        val alvo = pendente ?: return@LaunchedEffect
        fala.falar(frasePesagem(alvo.first.brinco, alvo.second)) // dá para conferir de ouvido antes de gravar
        for (s in SEGUNDOS_PARA_DESFAZER_PESAGEM downTo 1) {
            segundos = s
            delay(1_000)
        }
        salvando = true
        onRegistrar(alvo.first, alvo.second) { erro ->
            salvando = false
            pendente = null
            if (erro == null) {
                pesagens.add(
                    0,
                    PesagemFeita(
                        brinco = alvo.first.brinco,
                        animalId = alvo.first.id,
                        peso = alvo.second,
                        anterior = alvo.first.pesoAtual,
                        hora = horaAgoraPesagem()
                    )
                )
                aviso = AvisoPesagem(
                    "Brinco ${alvo.first.brinco}: ${textoKg(alvo.second)} kg registrado." +
                            if (!online) " Guardado no celular; sobe quando houver internet." else "",
                    erro = false
                )
                animalId = null
                pesoCapturado = null
                pesoManual = ""
            } else {
                aviso = AvisoPesagem(erro, erro = true) // mantém animal e peso para tentar de novo
                feedback.novo()
                fala.falar("Pesagem não registrada")
            }
        }
    }
    // voltar durante a contagem = cancelar (não sai da tela)
    BackHandler(enabled = pendente != null && !salvando) { pendente = null }
    // voltar com animal do lote sem pesar = pergunta antes de sair
    BackHandler(enabled = faltaPesar && pendente == null) { confirmarSaida = true }

    // O bastão lê o brinco
    OuvirBastao(bastao, jaCadastrado = { acharAnimal(it) != null }) { codigo ->
        if (ocupado) {
            aviso = AvisoPesagem(
                "Termine ou cancele a pesagem atual antes de ler outro animal.",
                erro = true
            )
        } else {
            selecionar(codigo)
        }
    }

    // ---- o que o visor mostra
    val situacao = when {
        balanca == null || !balanca.disponivel -> SituacaoVisor.SEM_BLUETOOTH
        !conectada -> SituacaoVisor.DESCONECTADA
        pesoCapturado != null -> SituacaoVisor.ESTAVEL
        vivo == null -> SituacaoVisor.AGUARDANDO
        semSinal -> SituacaoVisor.SEM_SINAL
        vivo.kg > PESO_MAXIMO_KG -> SituacaoVisor.ACIMA_DO_LIMITE
        vivo.kg < PESO_MINIMO_ANIMAL_KG -> SituacaoVisor.VAZIA
        else -> SituacaoVisor.PESANDO
    }
    val kgVisor: Double? = pesoCapturado ?: if (conectada && !semSinal) vivo?.kg else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            CabecalhoManejo(
                titulo = "Pesagem",
                subtitulo = "Balança no curral",
                aplicados = pesagens.size,
                onVoltar = tentarSair,
                rotuloContador = "pesados"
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
                pendente?.let { (a, p) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SageSurface, RoundedCornerShape(14.dp))
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Brinco ${a.brinco} · ${textoKg(p)} kg",
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentText
                            )
                            Text(
                                text = if (salvando) "Registrando…" else "Registrando em ${segundos}s",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        if (!salvando) {
                            TextButton(onClick = { pendente = null }) {
                                Text("Cancelar", color = AccentText)
                            }
                        }
                    }
                }

                aviso?.let {
                    Text(
                        text = it.texto,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (it.erro) MaterialTheme.colorScheme.error else AccentText
                    )
                }

                if (!online) {
                    Text(
                        text = "Sem internet: pode continuar pesando. As pesagens ficam guardadas " +
                                "no celular e sobem quando a rede voltar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningText
                    )
                }

                Button(
                    onClick = {
                        if (animal != null && pesoParaSalvar != null) {
                            pendente = animal to pesoParaSalvar
                        }
                    },
                    enabled = animal != null && pesoParaSalvar != null && !ocupado,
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
                            animal == null && pesoCapturado != null ->
                                "Peso pego: leia o brinco do animal"
                            animal == null -> "Leia o brinco do animal"
                            pesoParaSalvar == null -> "Aguardando o peso"
                            jaPesado -> "Pesar de novo · brinco ${animal.brinco}"
                            else -> "Registrar · brinco ${animal.brinco} · ${textoKg(pesoParaSalvar)} kg"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ------------------------------------------------ 1. lote
            item {
                CartaoPesagem(
                    numero = 1,
                    titulo = "Lote",
                    subtitulo = "Escolha o lote para saber quem falta pesar",
                    acao = {
                        TextButton(onClick = { escolhendoLote = true }) {
                            Text(if (lote == null) "Escolher" else "Trocar", color = AccentText)
                        }
                    }
                ) {
                    if (conferencia == null) {
                        Text(
                            text = "Nenhum lote escolhido: pesagem avulsa.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        ConferenciaDoLote(conferencia)
                        TextButton(onClick = { lote = null }) {
                            Text("Pesar sem lote", color = TextSecondary)
                        }
                    }
                }
            }

            // ------------------------------------------------ 2. balança
            item {
                CartaoPesagem(
                    numero = 2,
                    titulo = "Balança",
                    subtitulo = "Peso ao vivo · trava quando o animal para",
                    acao = { BotaoBalanca(balanca, compacto = true) }
                ) {
                    VisorBalanca(kg = kgVisor, situacao = situacao)

                    if (modoDesenvolvedor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Modo teste", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = "Pega o último peso ao vivo quando você ler o brinco, mesmo sem a balança estabilizar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = modoTeste,
                                onCheckedChange = { modoTeste = it },
                                enabled = !ocupado,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = PrimaryGreen,
                                    checkedThumbColor = OnBrand
                                )
                            )
                        }
                    }

                    if (pesoCapturado != null) {
                        TextButton(
                            onClick = { pesoCapturado = null },
                            enabled = !ocupado
                        ) { Text("Descartar este peso", color = MaterialTheme.colorScheme.error) }
                    } else {
                        // Sem balança (ou balança fora do ar): digita o peso
                        OutlinedTextField(
                            value = pesoManual,
                            onValueChange = { novo ->
                                pesoManual = novo.filter { it.isDigit() || it == ',' || it == '.' }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp),
                            textStyle = MaterialTheme.typography.campo,
                            placeholder = {
                                Text("Ou digite o peso (kg)", style = MaterialTheme.typography.bodyLarge)
                            },
                            singleLine = true,
                            enabled = !ocupado,
                            isError = pesoManual.isNotBlank() && pesoManual.toPesoOrNull() == null,
                            supportingText = {
                                if (pesoManual.isNotBlank() && pesoManual.toPesoOrNull() == null) {
                                    Text("Informe um peso entre 0 e $LIMITE_TEXTO kg.")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            colors = gestbovFieldColors()
                        )
                    }
                }
            }

            // ------------------------------------------------ 3. animal
            item {
                CartaoPesagem(
                    numero = 3,
                    titulo = "Animal",
                    subtitulo = "Passe o bastão ou digite o brinco",
                    acao = { BotaoBastao(bastao, compacto = true) }
                ) {
                    if (animal != null) {
                        AnimalSelecionado(
                            animal = animal,
                            jaPesado = jaPesado,
                            variacao = pesoParaSalvar?.let { textoVariacao(animal.pesoAtual, it) },
                            onLimpar = if (ocupado) null else ({ animalId = null; aviso = null })
                        )
                    } else {
                        Text(
                            text = "Nenhum animal lido ainda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = brincoManual,
                            onValueChange = { brincoManual = it.filterNot { c -> c.isWhitespace() } },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 68.dp),
                            textStyle = MaterialTheme.typography.campo,
                            placeholder = { Text("Digitar brinco", style = MaterialTheme.typography.bodyLarge) },
                            singleLine = true,
                            enabled = !ocupado,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    selecionar(brincoManual)
                                    brincoManual = ""
                                }
                            ),
                            colors = gestbovFieldColors()
                        )
                        Button(
                            onClick = {
                                selecionar(brincoManual)
                                brincoManual = ""
                            },
                            enabled = brincoManual.isNotBlank() && !ocupado,
                            modifier = Modifier.heightIn(min = 68.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = OnBrand,
                                disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                                disabledContentColor = OnBrand
                            )
                        ) { Text("Buscar") }
                    }
                }
            }

            // ------------------------------------------------ 3. pesados
            item {
                Text(
                    text = "Pesados nesta sessão (${pesagens.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            if (pesagens.isNotEmpty()) {
                item {
                    val mediaPeso = pesagens.map { it.peso }.average()
                    val variacoes = pesagens.mapNotNull { p -> p.anterior?.let { p.peso - it } }
                    val ganhoMedio = variacoes.takeIf { it.isNotEmpty() }?.average()
                    CartaoPesagem(numero = 4, titulo = "Resumo da sessão", subtitulo = "Resultado das pesagens realizadas") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ResumoMetricaPesagem("Pesados", pesagens.size.toString(), Modifier.weight(1f))
                            ResumoMetricaPesagem("Peso médio", "${textoKg(mediaPeso)} kg", Modifier.weight(1f))
                        }
                        ResumoMetricaPesagem(
                            "Variação média (${variacoes.size} com pesagem anterior)",
                            ganhoMedio?.let { "${if (it > 0) "+" else ""}${textoKg(it)} kg" } ?: "Sem pesagem anterior",
                            Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (pesagens.isEmpty()) {
                item {
                    Text(
                        text = "Nenhum animal pesado ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            items(pesagens) { p ->
                LinhaPesagem(p)
            }
        }
    }

    if (escolhendoLote) {
        EscolherLoteDialog(
            lotes = lotes,
            atual = lote,
            onEscolher = { lote = it; escolhendoLote = false },
            onFechar = { escolhendoLote = false }
        )
    }

    if (confirmarSaida && conferencia != null) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Ainda faltam animais") },
            text = { Text("Lote ${conferencia.lote}: ${conferencia.resumo()}.") },
            confirmButton = {
                TextButton(onClick = { confirmarSaida = false }) { Text("Continuar pesando") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSaida = false; onVoltar() }) {
                    Text("Sair assim mesmo", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    confirmarVariacao?.let { (animalAlvo, pesoAlvo) ->
        val anterior = animalAlvo.pesoAtual ?: 0.0
        val percentual = if (anterior > 0.0) ((pesoAlvo - anterior) / anterior) * 100.0 else 0.0
        val sinal = if (percentual > 0) "+" else ""
        AlertDialog(
            onDismissRequest = {
                confirmarVariacao = null
                pesoCapturado = null
                pesoManual = ""
            },
            title = { Text("Confirmar peso fora do padrão?") },
            text = {
                Text(
                    "O brinco ${animalAlvo.brinco} tinha ${textoKg(anterior)} kg e agora marcou ${textoKg(pesoAlvo)} kg " +
                            "($sinal${String.format(Locale.forLanguageTag("pt-BR"), "%.1f", percentual)}%). " +
                            "Confira se o brinco e a leitura da balança estão corretos antes de gravar."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarVariacao = null
                    pendente = animalAlvo to pesoAlvo
                }) { Text("Confirmar pesagem") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmarVariacao = null
                    pesoCapturado = null
                    pesoManual = ""
                }) { Text("Corrigir") }
            }
        )
    }
}

/** "pesou 45 de 48" + barra + quem falta. */
@Composable
private fun ConferenciaDoLote(c: ConferenciaLote) {
    val fracao = if (c.total == 0) 0f else (c.pesados.toFloat() / c.total).coerceIn(0f, 1f)
    val cor = if (c.completo) SuccessText else PrimaryGreen
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Lote ${c.lote}",
            style = MaterialTheme.typography.titleSmall,
            color = TextSecondary
        )
        Text(
            text = "pesou ${c.pesados} de ${c.total}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (c.completo) SuccessText else TextPrimary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(SageSurface, RoundedCornerShape(5.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fracao)
                    .height(10.dp)
                    .background(cor, RoundedCornerShape(5.dp))
            )
        }
        Text(
            text = when {
                c.total == 0 -> "Este lote não tem animais."
                c.completo -> "Lote completo."
                c.faltam.size == 1 -> "Falta: ${c.faltam.first()}"
                else -> "Faltam: ${c.listaDeFaltantes()}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (c.completo) SuccessText else WarningText
        )
    }
}

/** Lista de lotes com animal (toque para escolher). "Pesar sem lote" volta ao modo avulso. */
@Composable
private fun EscolherLoteDialog(
    lotes: List<LoteResumo>,
    atual: String?,
    onEscolher: (String?) -> Unit,
    onFechar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Escolher lote") },
        text = {
            if (lotes.isEmpty()) {
                Text("Nenhum animal com lote cadastrado.")
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(lotes) { l ->
                        val escolhido = atual != null && mesmoLote(l.nome, atual)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable { onEscolher(l.nome) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = l.nome,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (escolhido) FontWeight.Bold else FontWeight.Normal,
                                color = if (escolhido) AccentText else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (l.quantidade == 1) "1 animal" else "${l.quantidade} animais",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
        dismissButton = { TextButton(onClick = { onEscolher(null) }) { Text("Pesar sem lote") } }
    )
}

@Composable
private fun ResumoMetricaPesagem(rotulo: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(valor, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
    }
}

// ============================================================== componentes

/** Cartão numerado (mesmo desenho do manejo). */
@Composable
private fun CartaoPesagem(
    numero: Int,
    titulo: String,
    subtitulo: String,
    acao: @Composable (() -> Unit)? = null,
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
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(PrimaryGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = numero.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = OnBrand
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = titulo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = subtitulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            acao?.invoke()
        }
        conteudo()
    }
}

/** O número grande da balança + uma frase dizendo o que está acontecendo. */
@Composable
private fun VisorBalanca(kg: Double?, situacao: SituacaoVisor) {
    val (texto, fundo, cor) = when (situacao) {
        SituacaoVisor.ESTAVEL -> Triple("Peso estável: pego.", SuccessBg, SuccessText)
        SituacaoVisor.PESANDO -> Triple("Pesando… espere o animal parar.", WarningBg, WarningText)
        SituacaoVisor.VAZIA -> Triple("Balança vazia. Aguardando o animal.", SageSurface, AccentText)
        SituacaoVisor.ACIMA_DO_LIMITE ->
            Triple("Acima de $LIMITE_TEXTO kg. Confira a balança.", DangerBg, DangerText)
        SituacaoVisor.SEM_SINAL -> Triple("Sem sinal da balança. Confira se está ligada.", DangerBg, DangerText)
        SituacaoVisor.AGUARDANDO -> Triple("Conectada. Aguardando a primeira leitura…", SageSurface, AccentText)
        SituacaoVisor.DESCONECTADA ->
            Triple("Balança desconectada. Toque em Balança para conectar, ou digite o peso.", SageSurface, TextSecondary)
        SituacaoVisor.SEM_BLUETOOTH ->
            Triple("Este aparelho não tem Bluetooth. Digite o peso.", SageSurface, TextSecondary)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = kg?.let { textoKg(it) } ?: "—",
                fontSize = 56.sp,
                lineHeight = 60.sp,
                fontWeight = FontWeight.Bold,
                color = if (situacao == SituacaoVisor.ESTAVEL) SuccessText else TextPrimary,
                maxLines = 1
            )
            Text(
                text = "kg",
                style = MaterialTheme.typography.titleLarge,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Text(
            text = texto,
            modifier = Modifier
                .fillMaxWidth()
                .background(fundo, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = cor
        )
    }
}

@Composable
private fun AnimalSelecionado(
    animal: Animal,
    jaPesado: Boolean,
    variacao: String?,
    onLimpar: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SageSurface, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Brinco ${animal.brinco}",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detalhe = listOf(animal.categoria, animal.lote.takeIf { it.isNotBlank() }?.let { "lote $it" })
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (detalhe.isNotEmpty()) {
                Text(detalhe, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(
                text = "Última pesagem: ${formatarPeso(animal.pesoAtual)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            variacao?.let {
                Text(
                    text = "Variação: $it",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentText
                )
            }
            if (jaPesado) {
                Text(
                    text = "Já pesado nesta sessão. Toque no botão para pesar de novo.",
                    style = MaterialTheme.typography.labelMedium,
                    color = WarningText
                )
            }
        }
        if (onLimpar != null) {
            IconButton(onClick = onLimpar, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Trocar de animal",
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun LinhaPesagem(p: PesagemFeita) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Brinco ${p.brinco}",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = textoVariacao(p.anterior, p.peso) ?: "primeira pesagem",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${textoKg(p.peso)} kg",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AccentText
            )
            Text(text = p.hora, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

private fun horaAgoraPesagem(): String =
    SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")).format(Date())