package br.com.alura.gestbov.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Enquanto esta tela está aberta, a tela do celular não apaga sozinha (no curral o peão não
 * toca no aparelho por minutos). Ao sair da tela, o comportamento normal volta.
 */
@Composable
fun ManterTelaLigada() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
