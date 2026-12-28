package io.github.ps_elektronik.duracalc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.Screen
import kotlinx.coroutines.delay

@Composable
fun DuraCalcApp(state: AppState, onTheme: (Boolean) -> Unit) {
    val dark = when (state.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    LaunchedEffect(dark) { onTheme(dark) }

    // Runs only while a "now" option is active and the app is on screen.
    val needsClock = state.needsClock
    LaunchedEffect(needsClock) {
        while (needsClock) {
            state.refresh()
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }

    val accent = if (dark) state.darkAccent else state.lightAccent
    CompositionLocalProvider(
        LocalPalette provides palette(dark, accent.color),
        LocalKeypad provides state.keypad,
    ) { Frame(state) }
}

@Composable
private fun Frame(state: AppState) {
    val p = LocalPalette.current
    val screen = state.screen
    val sub = screen.ordinal > Screen.SUM.ordinal
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    BackHandler(enabled = sub) { state.back() }
    BackHandler(enabled = state.keypad.active != null) { state.keypad.close() }

    Column(
        Modifier.fillMaxSize().background(p.background).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(stringResource(title(screen)), Modifier.weight(1f).semantics { heading() }, size = 22, weight = FontWeight.SemiBold)
            if (sub) Pill(stringResource(R.string.done), active = true, onClick = state::back)
            else {
                val description = stringResource(R.string.settings)
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = leaving { state.open(Screen.SETTINGS) })
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.Center,
                ) { Icon(R.drawable.ic_settings, p.muted) }
            }
        }
        // A separate scroll position for every screen and profile.
        key(screen, state.selected) {
            Column(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth()) {
                when (screen) {
                    Screen.MOMENT -> MomentScreen(state)
                    Screen.WORK -> WorkScreen(state)
                    Screen.COUNTDOWN -> CountdownScreen(state)
                    Screen.SUM -> SumScreen(state)
                    Screen.PROFILE -> ProfileScreen(state)
                    Screen.SETTINGS -> SettingsScreen(state)
                    Screen.ACCENT -> AccentScreen(state)
                }
            }
        }
        val entering = state.keypad.active != null
        if (entering) EntryKeypad(state.keypad)
        else if (screen == Screen.SUM) SumKeypad(state.sum) { state.sum = it }
        if (!typing && !entering && !sub) {
            Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(p.line))
            Row(Modifier.fillMaxWidth().background(p.surface)) {
                val item = Modifier.weight(1f)
                NavItem(R.drawable.ic_moment, stringResource(R.string.tab_moment), screen == Screen.MOMENT, item) { state.open(Screen.MOMENT) }
                NavItem(R.drawable.ic_work, stringResource(R.string.tab_work), screen == Screen.WORK, item) { state.open(Screen.WORK) }
                NavItem(R.drawable.ic_countdown, stringResource(R.string.tab_countdown), screen == Screen.COUNTDOWN, item) { state.open(Screen.COUNTDOWN) }
                NavItem(R.drawable.ic_sum, stringResource(R.string.tab_sum), screen == Screen.SUM, item) { state.open(Screen.SUM) }
            }
        }
    }
}

/** Scrolling part of a screen below the result. */
@Composable
fun ColumnScope.Body(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    content = content,
)

private fun title(screen: Screen): Int = when (screen) {
    Screen.MOMENT -> R.string.tab_moment
    Screen.WORK -> R.string.tab_work
    Screen.COUNTDOWN -> R.string.tab_countdown
    Screen.SUM -> R.string.tab_sum
    Screen.PROFILE -> R.string.profile
    Screen.SETTINGS -> R.string.settings
    Screen.ACCENT -> R.string.accent
}
