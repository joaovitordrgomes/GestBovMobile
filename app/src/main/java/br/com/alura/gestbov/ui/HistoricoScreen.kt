package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.InfoBg
import br.com.alura.gestbov.ui.theme.InfoText
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.SageGreen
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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll

private enum class FiltroHistorico(val rotulo: String, val tipo: String?) {
    TODOS("Todos", null),
    PESAGEM("Pesagem", TipoEvento.PESAGEM),
    APLICACAO("Aplicação", TipoEvento.APLICACAO),
    ENTRADA("Entrada", TipoEvento.ENTRADA),
    SAIDA("Saída", TipoEvento.SAIDA),
    TRANSFERENCIA("Transferência", TipoEvento.TRANSFERENCIA),
    ANOTACAO("Anotação", TipoEvento.ANOTACAO)
}



private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

/**
 * Histórico da fazenda: manejos, cadastros, pesagens, saídas, transferências e anotações de campo,
 * do mais recente para o mais antigo, separados por mês e com filtro por tipo.
 */
@Composable
fun HistoricoScreen(
    eventos: List<Evento>,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    /** true enquanto o histórico desce da base: com a lista vazia mostra o esqueleto. */
    carregando: Boolean = false,
    /** Agrupamento por mês já calculado no ViewModel (null = calcula aqui, como antes). */
    porMesCache: List<MesHistorico>? = null
) {
    var filtro by rememberSaveable { mutableStateOf(FiltroHistorico.TODOS) }

    val filtrados = remember(eventos, filtro) {
        eventos.filter { filtro.tipo == null || it.tipo == filtro.tipo }
    }

    var eventoSelecionado by remember { mutableStateOf<Evento?>(null) }

    BackHandler(enabled = eventoSelecionado != null) {
        eventoSelecionado = null
    }

    // um bloco por mês (a lista já vem do mais novo para o mais antigo). Com o cache, o
    // filtro só separa os eventos de cada mês: nenhuma data é formatada ao abrir a tela.
    val porMes = remember(filtrados, porMesCache, filtro) {
        val meses = porMesCache ?: agruparPorMes(filtrados)
        meses.mapNotNull { m ->
            val lista = if (filtro.tipo == null) m.eventos else m.eventos.filter { it.tipo == filtro.tipo }
            if (lista.isEmpty()) null else Triple(m.chave, m.titulo, lista)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        topBar = {
            val selecionado = eventoSelecionado
            CabecalhoManejo(
                titulo = if (selecionado == null) "Histórico" else "Detalhes do registro",
                subtitulo = selecionado?.titulo ?: "Tudo o que aconteceu",
                aplicados = if (selecionado == null) filtrados.size else 1,
                onVoltar = {
                    if (selecionado != null) {
                        eventoSelecionado = null
                    } else {
                        onVoltar()
                    }
                },
                rotuloContador = if (selecionado == null) "registros" else "registro"
            )
        }
    ) { padding ->
        val selecionado = eventoSelecionado

        if (selecionado != null) {
            DetalhesEventoScreen(
                evento = selecionado,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        } else Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .alvoTour("historico.filtros"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FiltroHistorico.values().forEach { f ->
                    ChipManejo(f.rotulo, filtro == f, { filtro = f })
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtrados.isEmpty()) {
                    item(key = "vazio") {
                        if (eventos.isEmpty() && carregando) EsqueletoCartoes()
                        else HistoricoVazio(temRegistros = eventos.isNotEmpty())
                    }
                }

                porMes.forEach { (chave, titulo, lista) ->
                    item(key = "mes-$chave") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = titulo,
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentText
                            )
                            Text(
                                text = "${lista.size} registro${if (lista.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    items(lista, key = { "e${it.id}" }) { evento ->
                        LinhaHistorico(evento) {
                            eventoSelecionado = evento
                        }
                    }
                }
            }
        }
    }
}

private val FORMATO_DIA = SimpleDateFormat("dd/MM", PT_BR)
private val FORMATO_HORA = SimpleDateFormat("HH:mm", PT_BR)

private data class VisualEvento(val icone: ImageVector, val fundo: Color, val cor: Color)

private fun visualDe(tipo: String): VisualEvento = when (tipo) {
    TipoEvento.PESAGEM -> VisualEvento(Icons.Outlined.Scale, InfoBg, InfoText)
    TipoEvento.APLICACAO -> VisualEvento(Icons.Outlined.HealthAndSafety, SuccessBg, SuccessText)
    TipoEvento.ENTRADA -> VisualEvento(Icons.AutoMirrored.Outlined.Login, SageSurface, AccentText)
    TipoEvento.SAIDA -> VisualEvento(Icons.AutoMirrored.Outlined.Logout, DangerBg, DangerText)
    TipoEvento.TRANSFERENCIA -> VisualEvento(Icons.Outlined.SwapHoriz, WarningBg, WarningText)
    TipoEvento.ANOTACAO -> VisualEvento(Icons.Outlined.EditNote, SageSurface, AccentText)
    else -> VisualEvento(Icons.Outlined.History, SageSurface, AccentText)
}

@Composable
private fun LinhaHistorico(
    evento: Evento,
    onClick: () -> Unit
) {
    val visual = visualDe(evento.tipo)
    val forma = RoundedCornerShape(18.dp)
    val data = Date(evento.dataHora)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(visual.fundo, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(visual.icone, contentDescription = null, tint = visual.cor, modifier = Modifier.size(22.dp))
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = evento.titulo,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(evento.rotuloDoAnimal(), evento.detalhe).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier.width(48.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = FORMATO_DIA.format(data),
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                textAlign = TextAlign.End,
                maxLines = 1
            )
            if (evento.comHora) {
                Text(
                    text = FORMATO_HORA.format(data),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
            }
        }
    }
}

/** "Brinco 1033"; anotação geral (cerca, água, pasto) não tem animal. */
private fun Evento.rotuloDoAnimal(): String =
    if (tipo == TipoEvento.ANOTACAO && brinco.isBlank()) "Anotação geral" else "Brinco $brinco"

@Composable
private fun HistoricoVazio(temRegistros: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (temRegistros) "Nenhum registro deste tipo." else "Nada registrado ainda.",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        if (!temRegistros) {
            Text(
                text = "Os registros da fazenda aparecem aqui assim que o app sincronizar com a base.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Um mês do histórico: chave "yyyy-MM", título "Dezembro de 2026" e os eventos dele. */
data class MesHistorico(val chave: String, val titulo: String, val eventos: List<Evento>)

/** Agrupa por mês (a lista já vem do mais novo para o mais antigo). Pesado: roda fora da tela. */
fun agruparPorMes(eventos: List<Evento>): List<MesHistorico> {
    val chave = SimpleDateFormat("yyyy-MM", PT_BR)
    val nome = SimpleDateFormat("MMMM 'de' yyyy", PT_BR)
    return eventos.groupBy { chave.format(Date(it.dataHora)) }
        .map { (k, lista) ->
            MesHistorico(
                chave = k,
                titulo = nome.format(Date(lista.first().dataHora)).replaceFirstChar { it.uppercase() },
                eventos = lista
            )
        }
}

@Composable
private fun DetalhesEventoScreen(
    evento: Evento,
    modifier: Modifier = Modifier
) {
    val visual = visualDe(evento.tipo)
    val data = Date(evento.dataHora)

    val formatoData = remember {
        SimpleDateFormat("dd/MM/yyyy", PT_BR)
    }

    val formatoHora = remember {
        SimpleDateFormat("HH:mm:ss", PT_BR)
    }

    val tipo = when (evento.tipo) {
        TipoEvento.PESAGEM -> "Pesagem"
        TipoEvento.APLICACAO -> "Aplicação de manejo"
        TipoEvento.ENTRADA -> "Entrada / cadastro"
        TipoEvento.SAIDA -> "Saída"
        TipoEvento.TRANSFERENCIA -> "Transferência"
        TipoEvento.ANOTACAO -> "Anotação de campo"
        TipoEvento.FOTO -> "Foto da pesagem"
        else -> "Outro registro"
    }

    Column(
        modifier = modifier
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface, RoundedCornerShape(18.dp))
                .border(1.dp, Border, RoundedCornerShape(18.dp))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(visual.fundo, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    visual.icone,
                    contentDescription = null,
                    tint = visual.cor,
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    tipo,
                    style = MaterialTheme.typography.labelLarge,
                    color = visual.cor
                )

                Text(
                    evento.titulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
        }

        ColunaDetalhesEvento("Identificação do animal") {
            LinhaDetalheEvento(
                "Brinco",
                evento.brinco.ifBlank {
                    if (evento.tipo == TipoEvento.ANOTACAO) "Anotação geral (sem animal)" else "Não informado"
                }
            )
        }

        ColunaDetalhesEvento("Data e horário") {
            LinhaDetalheEvento(
                "Data",
                formatoData.format(data)
            )

            LinhaDetalheEvento(
                "Horário",
                if (evento.comHora) formatoHora.format(data)
                else "Não informado"
            )
        }

        ColunaDetalhesEvento("Informações do registro") {
            LinhaDetalheEvento("Tipo", tipo)

            LinhaDetalheEvento(
                "Descrição",
                evento.detalhe?.takeIf { it.isNotBlank() }
                    ?: "Sem informações adicionais registradas."
            )

            LinhaDetalheEvento(
                "Identificador",
                evento.id.toString()
            )
        }

        ColunaDetalhesEvento("Sincronização") {
            LinhaDetalheEvento(
                "Situação",
                if (evento.tipo == TipoEvento.ANOTACAO)
                    "Registro do aparelho. O envio à base é feito na tela Anotações."
                else if (evento.remotoId != null)
                    "Sincronizado com o servidor"
                else
                    "Registro salvo no aparelho"
            )
        }
    }
}

@Composable
private fun ColunaDetalhesEvento(
    titulo: String,
    conteudo: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(18.dp))
            .border(1.dp, Border, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            titulo,
            style = MaterialTheme.typography.titleSmall,
            color = AccentText
        )

        conteudo()
    }
}

@Composable
private fun LinhaDetalheEvento(
    rotulo: String,
    valor: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            rotulo,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )

        Text(
            valor,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary
        )
    }
}
