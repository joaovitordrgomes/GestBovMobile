package br.com.alura.gestbov.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import br.com.alura.gestbov.TelaInicialScreen
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Sexo
import br.com.alura.gestbov.ui.theme.GestBovTheme

/**
 * Prévias com letra normal, grande e no máximo (teto de 1,5 de LetraGrande.kt), para conferir
 * no painel "Split/Design" do Android Studio se alguma tela quebra antes de rodar no celular.
 * O fontScale da prévia faz o papel da letra do sistema; o "Aparência" do app fica em Normal.
 */
@Preview(name = "1 · Letra normal", fontScale = 1f, widthDp = 360, heightDp = 780, showBackground = true)
@Preview(name = "2 · Letra grande (1,3)", fontScale = 1.3f, widthDp = 360, heightDp = 780, showBackground = true)
@Preview(name = "3 · Letra no máximo (1,5)", fontScale = 1.5f, widthDp = 360, heightDp = 780, showBackground = true)
annotation class PreviewLetras

private fun exemplo(id: Long, brinco: String, lote: String, pasto: String, sexo: String = Sexo.MACHO) = Animal(
    id = id,
    fazendaId = "previa",
    brinco = brinco,
    raca = "Nelore",
    sexo = sexo,
    categoria = "Garrote",
    lote = lote,
    pasto = pasto,
    rfid = "98200000000$id",
    pesoAtual = 320.0 + id
)

private val rebanhoExemplo = listOf(
    exemplo(1, "1033", "Engorda 2", "Baixada"),
    exemplo(2, "1041", "Engorda 2", "Baixada"),
    exemplo(3, "BR-01-1207", "Engorda 2", "Baixada", Sexo.FEMEA),
    exemplo(4, "88", "Recria", "Morro"),
    exemplo(5, "2210", "Recria", "Morro", Sexo.FEMEA)
)

@PreviewLetras
@Composable
private fun PreviaTelaInicial() = GestBovTheme(darkTheme = false) {
    TelaInicialScreen(
        nomeUsuario = "Dourado",
        onAbrirAnimais = {}, onAbrirManejo = {}, onAbrirPesagem = {}, onAbrirHistorico = {},
        resumo = ResumoRebanho(totalAnimais = 1248, emCarencia = 3, diasDesdeUltimaPesagem = 12),
        animais = rebanhoExemplo
    )
}

@PreviewLetras
@Composable
private fun PreviaAnimais() = GestBovTheme(darkTheme = false) {
    AnimaisScreen(animais = rebanhoExemplo, onVoltar = {}, onCadastrar = {}, onAbrirFicha = {})
}

@PreviewLetras
@Composable
private fun PreviaMoverVarios() = GestBovTheme(darkTheme = false) {
    MoverVariosScreen(
        animais = rebanhoExemplo,
        nomesLotes = listOf("Engorda 2", "Recria"),
        nomesPastos = listOf("Baixada", "Morro"),
        bastao = null,
        online = true,
        onMover = { _, _, _, _ -> },
        onVoltar = {}
    )
}

@PreviewLetras
@Composable
private fun PreviaConferencia() = GestBovTheme(darkTheme = false) {
    ConferenciaCurralScreen(
        animais = rebanhoExemplo,
        nomesLotes = listOf("Engorda 2", "Recria"),
        bastao = null,
        onMoverParaLote = { _, _, _ -> },
        fazenda = "Fazenda Exemplo",
        usuario = "Dourado",
        onVoltar = {}
    )
}
