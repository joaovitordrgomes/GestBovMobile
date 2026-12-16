package br.com.alura.gestbov.data

/**
 * "Mover vários": leva vários animais para outro lote e/ou pasto, confirmando uma vez só.
 * Dois jeitos de montar a lista:
 *  - na mão (sem origem): cada animal lido pelo bastão entra na lista;
 *  - lote ou pasto inteiro ([OrigemMover]): a lista já vem com todos os animais da origem, e o
 *    bastão serve para CONFERIR quem está mesmo no curral (opcional). Na hora de confirmar, dá
 *    para mover todos ou só os conferidos.
 * Aqui fica a parte sem tela (dá para testar sem Android).
 */

enum class TipoOrigem { LOTE, PASTO }

/** Lote ou pasto de onde saem todos os animais. */
data class OrigemMover(val tipo: TipoOrigem, val nome: String) {
    fun contem(a: Animal): Boolean = when (tipo) {
        TipoOrigem.LOTE -> mesmoLote(a.lote, nome)
        TipoOrigem.PASTO -> a.pasto.trim().equals(nome.trim(), ignoreCase = true)
    }

    /** "lote Engorda 2" / "pasto Baixada". */
    val descricao: String get() = (if (tipo == TipoOrigem.LOTE) "estágio " else "pasto ") + nome.trim()
}

/** Acha o animal pelo RFID (é o que o bastão lê) e, se não houver, pelo brinco visual. */
fun acharAnimalPorCodigo(rebanho: List<Animal>, codigo: String): Animal? {
    val c = codigo.trim()
    if (c.isEmpty()) return null
    return rebanho.firstOrNull { it.rfid?.trim() == c }
        ?: rebanho.firstOrNull { it.brinco.trim().equals(c, ignoreCase = true) }
}

/** Lote mais comum da lista (empate: o de quem foi lido primeiro). Vazio/sem lote = null. */
fun lotePredominante(animaisMaisAntigoPrimeiro: List<Animal>): String? {
    val contagem = LinkedHashMap<String, Int>()
    val nomes = HashMap<String, String>()
    for (a in animaisMaisAntigoPrimeiro) {
        val chave = a.lote.trim().lowercase()
        if (chave.isEmpty()) continue
        contagem[chave] = (contagem[chave] ?: 0) + 1
        nomes.putIfAbsent(chave, a.lote.trim())
    }
    val max = contagem.values.maxOrNull() ?: return null
    // LinkedHashMap: o primeiro com a contagem máxima é o que apareceu antes
    return contagem.entries.first { it.value == max }.key.let { nomes[it] }
}

/** Situação da lista. [animais] vem do mais recente para o mais antigo (modo na mão). */
data class SelecaoMover(
    /**
     * Todos os que estão na lista (no modo origem: os da origem + incluídos − tirados).
     * Ordem: na mão, do mais recente para o mais antigo; no modo origem, os conferidos em cima
     * (o último lido primeiro) e depois quem falta, na ordem do brinco.
     */
    val animais: List<Animal>,
    val naoCadastrados: List<String>,
    val origem: OrigemMover?,
    /** Modo origem: ids que passaram pelo bastão. */
    val conferidos: Set<Long>,
    /** Modo origem: animais de fora da origem que o peão incluiu de propósito. */
    val incluidos: Set<Long>,
    /** Modo na mão: lote da maioria; quem é de outro lote ganha destaque. */
    val loteReferencia: String?
) {
    val vazia: Boolean get() = animais.isEmpty() && naoCadastrados.isEmpty()

    /** Merece destaque na lista: de outro lote (na mão) ou incluído de fora (origem). */
    fun foraDoGrupo(a: Animal): Boolean = when {
        origem != null -> a.id in incluidos
        loteReferencia == null -> false
        else -> !mesmoLote(a.lote, loteReferencia)
    }

    val qtdForaDoGrupo: Int get() = animais.count { foraDoGrupo(it) }

    /** Modo origem: quem ainda não passou pelo bastão (ordem de brinco: 2, 10, 100). */
    val faltamConferir: List<Animal>
        get() = animais.filter { it.id !in conferidos }
            .sortedWith(compareBy<Animal>({ it.brinco.length }, { it.brinco.lowercase() }))

    /** Já começou a conferir (pelo menos um lido) e ainda falta alguém. */
    val conferenciaParcial: Boolean
        get() = origem != null && conferidos.isNotEmpty() && faltamConferir.isNotEmpty()

    /** O que vai de fato para o destino. */
    fun paraMover(soConferidos: Boolean): List<Animal> =
        if (origem != null && soConferidos && conferidos.isNotEmpty()) animais.filter { it.id in conferidos }
        else animais
}

/**
 * Monta a lista a partir dos códigos lidos (na ordem da leitura). Reclassifica a cada chamada:
 * se o cadastro mudar durante a sessão (sincronização), a lista acompanha.
 */
fun montarSelecaoMover(
    rebanho: List<Animal>,
    codigos: List<String>,
    origem: OrigemMover? = null,
    removidos: Set<Long> = emptySet(),
    incluidos: Set<Long> = emptySet()
): SelecaoMover {
    val semCadastro = LinkedHashSet<String>()
    val lidos = ArrayList<Animal>() // do mais recente para o mais antigo, sem repetir
    val vistos = HashSet<Long>()
    for (codigo in codigos.asReversed()) {
        val animal = acharAnimalPorCodigo(rebanho, codigo)
        if (animal == null) codigo.trim().takeIf { it.isNotEmpty() }?.let { semCadastro.add(it) }
        else if (vistos.add(animal.id)) lidos.add(animal)
    }

    if (origem == null) {
        val lista = lidos.filter { it.id !in removidos }
        return SelecaoMover(
            animais = lista,
            naoCadastrados = semCadastro.toList(),
            origem = null,
            conferidos = emptySet(),
            incluidos = emptySet(),
            loteReferencia = lotePredominante(lista.asReversed())
        )
    }

    val validosIncluidos = incluidos.filter { id -> rebanho.any { it.id == id } }.toSet()
    val daOrigem = rebanho
        .filter { (origem.contem(it) || it.id in validosIncluidos) && it.id !in removidos }
    val idsLista = daOrigem.map { it.id }.toSet()
    // posição na leitura (0 = mais recente): os conferidos sobem para o topo, o último lido
    // primeiro; quem falta fica embaixo, na ordem do brinco (2, 10, 100)
    val posicaoLeitura = HashMap<Long, Int>()
    lidos.forEachIndexed { i, a -> if (a.id in idsLista) posicaoLeitura[a.id] = i }
    val lista = daOrigem.sortedWith(
        compareBy<Animal>(
            { posicaoLeitura[it.id] ?: Int.MAX_VALUE },
            { it.brinco.length },
            { it.brinco.lowercase() }
        )
    )
    return SelecaoMover(
        animais = lista,
        naoCadastrados = semCadastro.toList(),
        origem = origem,
        conferidos = posicaoLeitura.keys.toSet(),
        incluidos = validosIncluidos,
        loteReferencia = null
    )
}

/** Tira da lista de códigos tudo que aponta para [animal] (RFID ou brinco). */
fun removerDaSelecao(rebanho: List<Animal>, codigos: List<String>, animal: Animal): List<String> =
    codigos.filter { acharAnimalPorCodigo(rebanho, it)?.id != animal.id }

/** O que aconteceu com a última leitura do bastão (decide cor da faixa e quantos bipes). */
enum class TipoLeituraMover(val ok: Boolean) {
    /** Na mão: entrou na lista e é do mesmo lote dos outros. */
    ADICIONADO(true),

    /** Na mão: entrou na lista, mas é de outro lote que a maioria. */
    OUTRO_LOTE(false),

    /** Origem: é da origem e foi conferido agora. */
    CONFERIDO(true),

    /** Origem: não é da origem (ainda não está na lista; o peão pode incluir). */
    FORA_DA_ORIGEM(false),

    /** Origem: é da origem, mas tinha sido tirado da lista. */
    TIRADO(false),

    /** Já estava na lista / já tinha sido conferido. */
    REPETIDO(true),

    /** Código que não é de nenhum animal. */
    NAO_CADASTRADO(false)
}

data class LeituraMover(
    val codigo: String,
    val animal: Animal?,
    val tipo: TipoLeituraMover,
    /** Lote da maioria (na mão) ou a origem: para a frase do aviso. */
    val referencia: String?
) {
    val rotulo: String get() = animal?.brinco?.takeIf { it.isNotBlank() } ?: codigo
}

/**
 * Classifica a leitura contra a lista ANTES dela entrar ([antes]). Na mão, a referência é o
 * lote predominante de quem já está na lista; o primeiro animal nunca é "de outro lote".
 */
fun classificarLeituraMover(
    rebanho: List<Animal>,
    antes: SelecaoMover,
    codigo: String,
    removidos: Set<Long> = emptySet()
): LeituraMover {
    val limpo = codigo.trim()
    val animal = acharAnimalPorCodigo(rebanho, limpo)
        ?: return LeituraMover(limpo, null, TipoLeituraMover.NAO_CADASTRADO, null)
    val naLista = antes.animais.any { it.id == animal.id }
    val origem = antes.origem
    if (origem != null) {
        val tipo = when {
            naLista && animal.id in antes.conferidos -> TipoLeituraMover.REPETIDO
            naLista -> TipoLeituraMover.CONFERIDO
            animal.id in removidos && origem.contem(animal) -> TipoLeituraMover.TIRADO
            else -> TipoLeituraMover.FORA_DA_ORIGEM
        }
        return LeituraMover(limpo, animal, tipo, origem.descricao)
    }
    val ref = antes.loteReferencia
    val tipo = when {
        naLista -> TipoLeituraMover.REPETIDO
        ref != null && !mesmoLote(animal.lote, ref) -> TipoLeituraMover.OUTRO_LOTE
        else -> TipoLeituraMover.ADICIONADO
    }
    return LeituraMover(limpo, animal, tipo, ref?.let { br.com.alura.gestbov.data.rotuloEstagio(it, minuscula = true) })
}

/**
 * Destino da transferência. null = "não mudar". String vazia não é aceita como destino
 * (tirar o animal do lote não é o objetivo desta tela).
 */
data class DestinoMover(val lote: String?, val pasto: String?) {
    val vazio: Boolean get() = lote.isNullOrBlank() && pasto.isNullOrBlank()

    /** "lote Engorda 2 e pasto Baixada", "lote Engorda 2", "pasto Baixada". */
    fun descricao(): String = listOfNotNull(
        lote?.trim()?.takeIf { it.isNotEmpty() }?.let { br.com.alura.gestbov.data.rotuloEstagio(it, minuscula = true) },
        pasto?.trim()?.takeIf { it.isNotEmpty() }?.let { "pasto $it" }
    ).joinToString(" e ")
}

/** O animal com o destino aplicado (o que não foi escolhido fica como está). */
fun Animal.comDestino(destino: DestinoMover): Animal = copy(
    lote = destino.lote?.trim()?.takeIf { it.isNotEmpty() } ?: lote,
    pasto = destino.pasto?.trim()?.takeIf { it.isNotEmpty() } ?: pasto
)

/** Já está no lote e no pasto escolhidos: não precisa mexer. */
fun Animal.jaEstaNoDestino(destino: DestinoMover): Boolean {
    val novo = comDestino(destino)
    return mesmoLote(novo.lote, lote) && novo.pasto.trim().equals(pasto.trim(), ignoreCase = true)
}

data class FalhaMover(val animal: Animal, val motivo: String)

/** Como terminou: quem foi movido, quem já estava lá e quem não deu (com o motivo). */
data class ResultadoMoverVarios(
    val movidos: List<Animal>,
    val jaEstavam: List<Animal>,
    val falhas: List<FalhaMover>,
    /** Como os movidos estavam antes (mesma ordem): é o que o "Desfazer" devolve. */
    val anteriores: List<Animal> = emptyList(),
    /** Movidos que já estão na base mas ainda esperam internet para subir (fila). */
    val aguardandoEnvio: Int = 0
) {
    val tudoCerto: Boolean get() = falhas.isEmpty()
}
