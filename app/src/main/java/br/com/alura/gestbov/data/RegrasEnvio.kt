package br.com.alura.gestbov.data

import br.com.alura.gestbov.api.ehSemPermissao
import retrofit2.HttpException
import java.net.ConnectException
import java.net.UnknownHostException

/*
 * Regras de envio compartilhadas pelas filas do aparelho ([FilaPesagens] e [FilaAplicacoes]):
 * quando um erro da base é definitivo, quando é "já existe" e quando o envio pode ter sido gravado.
 */

/**
 * Erro 4xx em que repetir o envio não adianta (dado inválido, animal que não existe mais...): a
 * pesagem/aplicação sai da fila. Ficam de fora:
 *  - 401 (token vencido) e 403 (permissão/sessão): não dizem nada sobre o dado, então o registro
 *    espera até a pessoa entrar de novo em vez de ser descartado;
 *  - 408 (tempo esgotado) e 429 (muitas chamadas): passam depois de um tempo;
 *  - 409 (duplicado): a base pode já ter o registro. Quem chama confere antes de decidir
 *    ([codigoHttpEhConflito]).
 * 5xx também fica: a base está fora do ar.
 */
fun codigoHttpEhDefinitivo(codigo: Int): Boolean =
    codigo in 400..499 && codigo != 401 && codigo != 403 && codigo != 408 && codigo != 409 && codigo != 429

/** 409: "já existe". Pode ser o mesmo registro (envio que subiu e perdeu a resposta) ou outro conflito. */
fun codigoHttpEhConflito(codigo: Int): Boolean = codigo == 409

/**
 * A base PODE ter gravado antes de a resposta se perder? Timeout (408), 5xx e erros de conexão no
 * meio do envio, sim. 401/403/429 a base recusou antes de gravar, e sem rota até o servidor
 * (DNS, conexão recusada) o pedido nem saiu.
 */
fun envioPodeTerSidoGravado(e: Exception): Boolean = when (e) {
    is HttpException -> e.code() == 408 || e.code() >= 500
    is UnknownHostException, is ConnectException -> false
    else -> true
}

/**
 * Recusa definitiva: 4xx de dado ([codigoHttpEhDefinitivo]) ou 403 de cargo sem permissão
 * (regras novas da base, dez/2026). O item sai da fila com o motivo, em vez de travar o resto.
 */
fun HttpException.recusaDefinitiva(): Boolean =
    codigoHttpEhDefinitivo(code()) || ehSemPermissao()
