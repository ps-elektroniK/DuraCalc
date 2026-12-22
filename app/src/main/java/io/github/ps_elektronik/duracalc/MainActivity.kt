package io.github.ps_elektronik.duracalc

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.ps_elektronik.duracalc.ui.DuraCalcApp

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        state = AppState(Store(this))
        setContent { DuraCalcApp(state, ::styleSystemBars) }
    }

    override fun onStart() {
        super.onStart()
        state.refresh()
        state.visible = true
    }

    override fun onStop() {
        // Stops the minute update, so nothing runs while the app is in the background.
        state.visible = false
        super.onStop()
    }

    private fun styleSystemBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(style, style)
    }
}
