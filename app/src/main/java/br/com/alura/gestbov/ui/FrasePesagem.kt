package br.com.alura.gestbov.ui

import br.com.alura.gestbov.balanca.textoKg

// ------------------------------------------------------------------ o que a voz diz

/**
 * Brinco só com números e curto ("1234") é falado como número, do jeito que o peão fala.
 * Brinco longo (SISBOV de 15 dígitos) viraria um número gigante: sai dígito por dígito.
 */
fun brincoParaFala(brinco: String): String {
    val b = brinco.trim()
    val soNumeros = b.isNotEmpty() && b.all { it.isDigit() }
    return if (soNumeros && b.length > DIGITOS_FALADOS_COMO_NUMERO) b.toList().joinToString(" ") else b
}

private const val DIGITOS_FALADOS_COMO_NUMERO = 6

/** "brinco 1234, 412 quilos" (412,5 vira "412,5 quilos"; 412,0 vira "412 quilos"). */
fun frasePesagem(brinco: String, kg: Double): String {
    val numero = textoKg(kg).removeSuffix(",0")
    return "brinco ${brincoParaFala(brinco)}, $numero quilos"
}

// ------------------------------------------------------------ manejo sanitário

private fun animais(n: Int) = if (n == 1) "1 animal" else "$n animais"

/** Leitura que entrou na lista: "brinco 1234, 3 lidos". */
fun fraseAnimalLido(brinco: String, totalLidos: Int): String =
    "brinco ${brincoParaFala(brinco)}, $totalLidos ${if (totalLidos == 1) "lido" else "lidos"}"

/** Mesmo animal lido de novo. [brinco] null = código que não é de nenhum animal cadastrado. */
fun fraseJaLido(brinco: String?): String =
    if (brinco != null) "brinco ${brincoParaFala(brinco)}, já foi lido" else "Já foi lido"

/** O código (muitas vezes um RFID longo) não é falado: só o aviso. */
fun fraseNaoCadastrado(): String = "Atenção, animal não cadastrado"

/** Começo da contagem para desfazer, antes de enviar a aplicação. */
fun fraseAplicando(produto: String?, total: Int): String =
    "Aplicando ${produto?.trim()?.takeIf { it.isNotEmpty() } ?: "o produto"} em ${animais(total)}"

fun fraseSemSaldo(): String = "Atenção, o estoque vai ficar negativo nesta aplicação"

/** Fim do envio: [aplicados] inclui os que ficaram salvos no aparelho; [falhas] não foram aplicados. */
fun fraseResultadoAplicacao(aplicados: Int, falhas: Int): String =
    if (falhas == 0) "Aplicação concluída em ${animais(aplicados)}"
    else "Atenção, ${if (falhas == 1) "1 animal não foi aplicado" else "$falhas animais não foram aplicados"}. " +
        "Aplicado em $aplicados"

// ----------------------------------------------------------------------- animais

/**
 * Animal aberto pelo bastão: "brinco 1234, novilha, lote 3, 412 quilos". Se estiver em carência,
 * o aviso vai no fim. Campos vazios são pulados.
 */
fun fraseAnimalAberto(
    brinco: String,
    categoria: String,
    lote: String,
    pesoKg: Double?,
    emCarencia: Boolean
): String {
    val partes = buildList {
        add("brinco ${brincoParaFala(brinco)}")
        categoria.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
        lote.trim().takeIf { it.isNotEmpty() }?.let {
            // o nome já pode começar com "Estágio"/"Lote" ("Estágio 3"): não repete a palavra
            add(br.com.alura.gestbov.data.rotuloEstagio(it, minuscula = true))
        }
        if (pesoKg != null && pesoKg > 0) add("${textoKg(pesoKg).removeSuffix(",0")} quilos")
    }
    val base = partes.joinToString(", ")
    return if (emCarencia) "$base. Atenção, animal em carência" else base
}

// ------------------------------------------------------------- tela inicial

/**
 * Animal lido na tela inicial: "brinco 1234, lote 3. Atenção: em carência até 20/12".
 * Só os avisos sérios (carência, doença sem tratamento, dias sem pesar) são falados.
 */
fun fraseAnimalLidoInicio(animal: br.com.alura.gestbov.data.Animal, avisos: List<AvisoAnimal>): String {
    val base = fraseAnimalAberto(animal.brinco, animal.categoria, animal.lote, null, emCarencia = false)
    val serios = avisos.filter { it.nivel != NivelAviso.INFO }.map { it.texto.replace(Regex("\\(.*\\)"), "").trim() }
    return if (serios.isEmpty()) base else "$base. Atenção: " + serios.joinToString(". ")
}

// ------------------------------------------------------------ mover animais

fun fraseMover(tipo: br.com.alura.gestbov.data.TipoLeituraMover, brinco: String, loteDoAnimal: String?, naLista: Int): String {
    val b = "brinco ${brincoParaFala(brinco)}"
    return when (tipo) {
        br.com.alura.gestbov.data.TipoLeituraMover.ADICIONADO -> "$b, $naLista na lista"
        br.com.alura.gestbov.data.TipoLeituraMover.OUTRO_LOTE ->
            "Atenção, $b é do estágio ${loteDoAnimal?.trim().orEmpty()}. $naLista na lista"
        br.com.alura.gestbov.data.TipoLeituraMover.CONFERIDO -> "$b conferido"
        br.com.alura.gestbov.data.TipoLeituraMover.FORA_DA_ORIGEM -> "Atenção, $b não é deste grupo"
        br.com.alura.gestbov.data.TipoLeituraMover.TIRADO -> "Atenção, $b foi tirado da lista"
        br.com.alura.gestbov.data.TipoLeituraMover.REPETIDO -> "$b, já foi lido"
        br.com.alura.gestbov.data.TipoLeituraMover.NAO_CADASTRADO -> fraseNaoCadastrado()
    }
}

// ------------------------------------------------------- conferência no curral

/** Leitura da conferência: do lote fala quantos faltam; o resto fala o problema. */
fun fraseConferencia(leitura: br.com.alura.gestbov.data.LeituraCurral, repetido: Boolean, faltam: Int): String {
    val b = "brinco ${brincoParaFala(leitura.rotulo)}"
    if (repetido) return "$b, já foi lido"
    return when (leitura.resultado) {
        br.com.alura.gestbov.data.ResultadoLeitura.DO_LOTE ->
            if (faltam == 0) "$b. Estágio completo" else "$b. Faltam $faltam"
        br.com.alura.gestbov.data.ResultadoLeitura.OUTRO_LOTE ->
            "Atenção, $b é do estágio ${leitura.animal?.lote?.trim().orEmpty()}"
        br.com.alura.gestbov.data.ResultadoLeitura.SEM_LOTE -> "Atenção, $b está sem estágio"
        br.com.alura.gestbov.data.ResultadoLeitura.NAO_CADASTRADO -> fraseNaoCadastrado()
    }
}
