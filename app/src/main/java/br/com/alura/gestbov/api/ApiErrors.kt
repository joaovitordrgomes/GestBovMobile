package br.com.alura.gestbov.api

import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Collections
import java.util.WeakHashMap

/**
 * O corpo do erro é um stream: só pode ser lido UMA vez. Sem guardar, quem lia
 * primeiro (ex.: o log) deixava a tela com a mensagem genérica "erro 422".
 */
private val corposLidos: MutableMap<HttpException, String?> =
    Collections.synchronizedMap(WeakHashMap())

private fun HttpException.corpoErro(): String? = synchronized(corposLidos) {
    if (corposLidos.containsKey(this)) return corposLidos[this]
    val corpo = runCatching { response()?.errorBody()?.string() }.getOrNull()
    corposLidos[this] = corpo
    corpo
}

private fun HttpException.codigoApi(): String? = try {
    val corpo = corpoErro()
    if (corpo.isNullOrBlank()) null
    else Gson().fromJson(corpo, ApiErrorBody::class.java)?.code
} catch (_: Exception) {
    null
}

/**
 * Mensagem amigável da base para erros de escrita (422 validação, 409
 * duplicado...). `detail` pode ser texto simples OU lista de erros (FastAPI).
 */
fun Throwable.mensagemDaApi(): String? {
    if (this !is HttpException) return null
    // códigos de regra da base (dez/2026): frase pronta, que diz o que fazer
    mensagemDoCodigo(codigoApi())?.let { return it }
    if (code() == 403 && !pareceSessao()) {
        return "Seu cargo não tem permissão para isso. Peça ao gerente para fazer no site."
    }
    return mensagemBrutaDaApi()?.emLinguagemSimples(code())
}

/** Frase para os códigos de erro que a base manda em `code`. null = código sem frase própria. */
private fun mensagemDoCodigo(codigo: String?): String? = when (codigo) {
    "data_incoerente" -> "A data ou a idade não fecha (máximo 25 anos e nada no futuro). Confira o nascimento."
    "animal_inativo" -> "Esse animal não está mais ativo (vendido, morto ou baixado). Não dá para trocar o estágio dele."
    "animal_em_outra_compra" -> "Esse animal já está ligado a outra compra."
    "referencia_invalida" -> "A compra, o estágio ou o pasto escolhido não existe mais. Atualize e escolha de novo."
    "nao_se_aplica" -> "Esse dado não vale para animal de compra. Confira a origem e o fornecedor."
    else -> null
}

/**
 * 403 que fala de login (o FastAPI manda "Not authenticated" sem o token) é sessão, não cargo:
 * entrar de novo resolve. Os outros 403 da base são falta de permissão do cargo.
 */
private fun HttpException.pareceSessao(): Boolean {
    val bruto = (mensagemBrutaDaApi().orEmpty() + " " + codigoApi().orEmpty()).lowercase()
    return listOf("authenticat", "autentic", "token", "sess", "login").any { it in bruto }
}

/**
 * Recusa por falta de permissão do cargo (403 que não é de sessão). Nas filas do aparelho isso é
 * definitivo: tentar de novo não adianta e o item travaria a fila para sempre.
 */
fun HttpException.ehSemPermissao(): Boolean = code() == 403 && !pareceSessao()

/** O `code` do erro da base (ex.: "foto_ja_registrada"). null = a base não mandou. */
fun HttpException.codigoDaBase(): String? = codigoApi()

/**
 * O `detail` como a base mandou, sem trocar por frase do app: as de [mensagemDoCodigo] falam de
 * estágio e compra, e não servem para foto.
 */
fun HttpException.detalheOriginal(): String =
    mensagemBrutaDaApi() ?: "A base recusou a operação (erro ${code()})."

private fun HttpException.mensagemBrutaDaApi(): String? {
    return try {
        val corpo = corpoErro()
        if (corpo.isNullOrBlank()) return "A base recusou a operação (erro ${code()})."
        val erro = Gson().fromJson(corpo, ApiErrorBody::class.java) ?: return null
        val detalhe = erro.detail ?: return "A base recusou a operação (erro ${code()})."
        when {
            detalhe.isJsonPrimitive -> detalhe.asString
            detalhe.isJsonArray -> detalhe.asJsonArray
                .mapNotNull { item ->
                    if (item.isJsonObject) {
                        val obj = item.asJsonObject
                        obj.get("msg")?.asString ?: obj.get("detail")?.asString
                    } else if (item.isJsonPrimitive) item.asString else null
                }
                .joinToString("; ")
                .ifEmpty { null }
            else -> null
        } ?: "A base recusou a operação (erro ${code()})."
    } catch (_: Exception) {
        "A base recusou a operação (erro ${code()})."
    }
}

fun Throwable.mensagemDeLogin(): String = when (this) {
    is HttpException -> when (codigoApi()) {
        "credenciais_invalidas" -> "E-mail ou senha incorretos."
        "usuario_desativado" -> "Seu usuário está desativado. Fale com o administrador."
        "sem_acesso_fazenda" -> "Seu usuário não tem acesso a nenhuma fazenda."
        "senha_longa" -> "A senha é muito longa (máximo de 72 caracteres)."
        "validacao" -> "Confira se o e-mail e a senha foram preenchidos corretamente."
        else -> "Não foi possível entrar (erro ${code()}). Tente novamente."
    }
    is SocketTimeoutException ->
        "O servidor demorou para responder. Ele pode estar iniciando; tente de novo em instantes."
    is IOException ->
        "Sem conexão com o servidor. Verifique sua internet e tente novamente."
    else -> "Não foi possível entrar. Tente novamente."
}

/**
 * Troca o texto técnico da base (ou "erro 422") por uma frase que o campeiro entende,
 * dizendo o que fazer. Mensagens que já são claras passam como estão.
 */
fun String.emLinguagemSimples(codigoHttp: Int? = null): String {
    val m = lowercase()
    return when {
        "field required" in m || "field is required" in m ->
            "Falta preencher um campo obrigatório. Confira o brinco e o RFID."
        "value is not a valid" in m || "not a valid" in m || "valid number" in m || "valid decimal" in m ->
            "Algum número está num formato que a base não aceita. Confira o peso e a data."
        "valid date" in m || "invalid date" in m || "datetime" in m ->
            "Alguma data está num formato que a base não aceita. Confira as datas."
        "at least" in m && "character" in m -> "Algum campo está curto demais. Confira o texto digitado."
        "at most" in m || "ensure this value has at most" in m || "too long" in m ->
            "Algum campo passou do tamanho permitido. Encurte o texto."
        "greater than" in m || "less than" in m || "ensure this value" in m ->
            "Algum valor está fora do limite permitido. Confira o peso e a idade."
        "already exists" in m || "duplicate key" in m ->
            "Esse registro já existe na base. Confira o brinco e o RFID."
        // texto genérico montado pelo app: troca pelo que dá para fazer em cada caso
        "a base recusou a operação" in m || "a base recusou o cadastro" in m -> when (codigoHttp) {
            400, 422 -> "A base não aceitou algum dado. Confira os campos e toque no animal para corrigir."
            401, 403 -> "Você não tem permissão para isso, ou sua sessão expirou. Entre de novo."
            404 -> "Esse registro não existe mais na base. Atualize a lista."
            409 -> "Esse registro já existe na base. Confira o brinco e o RFID."
            in 500..599 -> "A base está com problema agora. Seus dados estão salvos no celular; tente de novo em alguns minutos."
            else -> "A base não aceitou o envio. Toque no animal para corrigir."
        }
        else -> this
    }
}
