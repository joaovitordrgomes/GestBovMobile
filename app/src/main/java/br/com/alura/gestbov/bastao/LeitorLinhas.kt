package br.com.alura.gestbov.bastao

/**
 * Camada 1 — framing. O Bluetooth SPP entrega um *fluxo* de bytes, não
 * mensagens: um brinco pode chegar partido em 2 pedaços ("98200047", "6402432\r\n")
 * ou dois brincos juntos no mesmo pedaço. Esta classe junta os pedaços e só
 * devolve linhas completas (terminadas em \r ou \n), igual ao split('\r\n') do site.
 *
 * Kotlin puro, sem Android: dá para testar no JVM (ver LeitorLinhasTest).
 */
class LeitorLinhas(private val tamanhoMaximo: Int = 64) {

    private val buffer = StringBuilder()

    /** Passou do tamanho máximo: ignora tudo até o próximo terminador. */
    private var descartando = false

    /** Recebe um pedaço cru do socket e devolve as linhas que ficaram completas. */
    fun alimentar(bytes: ByteArray, quantidade: Int = bytes.size): List<String> {
        val linhas = mutableListOf<String>()
        for (i in 0 until quantidade) {
            val c = (bytes[i].toInt() and 0xFF).toChar()
            if (c == '\r' || c == '\n') {
                if (buffer.isNotEmpty() && !descartando) linhas += buffer.toString()
                buffer.setLength(0)
                descartando = false
            } else if (!descartando) {
                buffer.append(c)
                // lixo sem terminador (velocidade errada, ruído): joga fora a linha
                // inteira, senão o resto do lixo grudaria na frente do próximo código
                if (buffer.length > tamanhoMaximo) {
                    buffer.setLength(0)
                    descartando = true
                }
            }
        }
        return linhas
    }

    /** Ao reconectar: o pedaço que sobrou da conexão anterior não vale mais. */
    fun limpar() {
        buffer.setLength(0)
        descartando = false
    }
}

/**
 * Camada 2 — validação. O RS420 manda o código ISO 11784/11785 com 15 dígitos
 * (ex.: 982000476402432 → 982 = fabricante, resto = animal). Aceita a variante
 * "982 000476402432" (com espaço/traço, outro formato de saída do menu) e
 * normaliza para só dígitos. Qualquer outra coisa (menu, lixo) volta null.
 *
 * Texto, não número: Long perderia zeros à esquerda (ex.: 076...).
 */
fun extrairCodigoRfid(linha: String): String? {
    val limpo = linha.trim().filter { it != ' ' && it != '-' && it != '_' }
    return limpo.takeIf { it.length == 15 && it.all(Char::isDigit) }
}

/**
 * Camada 3 — filtro de repetição imediata. Segurar o gatilho faz o bastão
 * reenviar o mesmo código várias vezes seguidas. Dentro da janela, o mesmo
 * código é ignorado; código diferente passa na hora. Leitura do mesmo animal
 * depois da janela passa (a tela decide o que fazer com ela).
 */
class FiltroRepetidas(
    private val janelaMs: Long = 1_500,
    private val agora: () -> Long = System::currentTimeMillis
) {
    private var ultimo: String? = null
    private var ultimoEm = 0L

    fun aceitar(codigo: String): Boolean {
        val t = agora()
        val repetida = codigo == ultimo && t - ultimoEm < janelaMs
        ultimo = codigo
        ultimoEm = t
        return !repetida
    }
}
