package br.com.alura.gestbov.api

import android.util.Log
import com.google.gson.JsonElement
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * Login de 30 dias que se renova (POST /auth/renovar). A base responde
 * {"renovado": true|false, "expira_em": "2027-01-14T13:17:34+00:00", "manter_conectado": true}:
 * o MESMO token passa a valer mais 30 dias (visto no Samsung em 15/12; logo depois do login vem
 * "renovado": false, porque ainda não precisa). Se um dia ela mandar um token
 * novo ("access_token"/"token"), ele também é aceito.
 */
private const val TAG = "RenovacaoToken"

/** Resultado de uma renovação que deu certo. [token] null = continua o mesmo token. */
data class RenovacaoLogin(val token: String?, val expiraEm: Long?) {
    override fun toString(): String = "RenovacaoLogin(token=${if (token == null) "mesmo" else "novo"}, expiraEm=$expiraEm)"
}

/** Lê o token novo da resposta: "access_token" (igual ao login) ou "token". */
fun tokenDaRenovacao(corpo: JsonElement?): String? {
    val obj = corpo?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
    for (campo in listOf("access_token", "token", "accessToken")) {
        val v = obj.get(campo)
        if (v != null && v.isJsonPrimitive) v.asString.takeIf { it.isNotBlank() }?.let { return it }
    }
    return null
}

/** "expira_em" em millis: aceita ISO com fuso, ISO sem fuso (UTC), só a data ou epoch em segundos. */
fun expiraEmDaRenovacao(corpo: JsonElement?): Long? {
    val v = corpo?.takeIf { it.isJsonObject }?.asJsonObject?.get("expira_em")
        ?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: return null
    if (v.isNumber) return v.asLong.let { if (it < 10_000_000_000L) it * 1000 else it }
    val t = v.asString.trim()
    return runCatching { OffsetDateTime.parse(t).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(t).toEpochMilli() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(t).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { java.time.LocalDate.parse(t.take(10)).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli() }.getOrNull()
}

/**
 * Renova o login. null = não renovou (sem rede, base fora do ar, sessão que não é de manter
 * conectado): quem chama segue com o token atual. 401 é tratado pelo interceptor do app.
 */
suspend fun GestBovApi.renovarLogin(): RenovacaoLogin? = try {
    val resposta = renovarToken()
    if (!resposta.isSuccessful) {
        // a mensagem da base (sem o token) ajuda a entender a recusa
        val detalhe = runCatching { resposta.errorBody()?.string()?.take(300) }.getOrNull()
        Log.w(TAG, "Renovação recusada (HTTP ${resposta.code()}): $detalhe")
        null
    } else {
        val corpo = resposta.body()
        val obj = corpo?.takeIf { it.isJsonObject }?.asJsonObject
        val token = tokenDaRenovacao(corpo)
        val renovado = obj?.get("renovado")?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.equals("true", ignoreCase = true)
        val expiraEm = expiraEmDaRenovacao(corpo)
        val manter = obj?.get("manter_conectado")?.takeIf { it.isJsonPrimitive }?.asString
            ?.trim()?.equals("true", ignoreCase = true) == true
        // "renovado": false com "expira_em" = a base achou cedo para renovar (ex.: login de agora):
        // o login continua valendo até expira_em, e isso é o que interessa guardar
        if (token != null || renovado == true || (manter && expiraEm != null)) {
            Log.i(TAG, "Login válido até ${obj?.get("expira_em")} (renovado=${obj?.get("renovado")})")
            RenovacaoLogin(token, expiraEm)
        } else {
            // só os nomes dos campos vão para o log, nunca o token
            Log.w(
                TAG,
                "Renovação sem confirmação. Campos: ${obj?.keySet()} renovado=${obj?.get("renovado")} " +
                        "expira_em=${obj?.get("expira_em")} manter_conectado=${obj?.get("manter_conectado")}"
            )
            null
        }
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w(TAG, "Renovação falhou: $e")
    null
}
