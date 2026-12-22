package br.com.alura.gestbov.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay

/**
 * Campo de texto: quando o usuário toca para digitar, a tela rola até o campo ficar acima do
 * teclado. Use no `modifier` de todo campo (OutlinedTextField, BasicTextField).
 *
 * Funciona dentro de uma área que rola (LazyColumn, verticalScroll) que encolhe com o teclado
 * (`imePadding` na tela ou no container). O pedido espera o teclado terminar de abrir: durante a
 * animação a altura muda a cada quadro, e cada mudança cancela o pedido anterior.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.visivelComTeclado(): Modifier = composed {
    val pedido = remember { BringIntoViewRequester() }
    var focado by remember { mutableStateOf(false) }
    val alturaTeclado = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focado, alturaTeclado) {
        if (focado && alturaTeclado > 0) {
            delay(ESPERA_TECLADO_MS)
            pedido.bringIntoView()
        }
    }
    this
        .bringIntoViewRequester(pedido)
        .onFocusChanged { focado = it.hasFocus }
}

private const val ESPERA_TECLADO_MS = 120L
