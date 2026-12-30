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
        LocalPalette provides palette(dark, accent, if (dark) state.darkChart else state.lightChart),
        LocalKeypad provides state.keypad,
    ) { Frame(state) }
}

@Composable
private fun Frame(state: AppState) {
    val p = LocalPalette.current
    val screen = state.screen
    val sub = screen.ordinal > Screen.WORK.ordinal
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val intro = screen == Screen.INTRO
    val panel = screen == Screen.CALC && (state.month != null || state.time != null || state.monthList)
    BackHandler(enabled = sub) { if (intro && state.slide > 0) state.slide-- else state.back() }
    BackHandler(enabled = state.weekOpen) { state.closeWeek() }
    BackHandler(enabled = state.keypad.active != null) { state.keypad.close() }
    BackHandler(enabled = panel || state.moreUnits && screen == Screen.CALC) { state.closePanels() }

    Box(Modifier.fillMaxSize().background(p.background)) {
        Main(state, screen, sub, intro, panel, typing)
        if (state.weekOpen) WeekOverlay(state)
        state.notice?.let { NoticeBar(state, it) }
    }
}

@Composable
private fun Main(state: AppState, screen: Screen, sub: Boolean, intro: Boolean, panel: Boolean, typing: Boolean) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxSize().safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(stringResource(title(screen)), Modifier.weight(1f).semantics { heading() }, size = 22, weight = FontWeight.SemiBold)
            if (sub) Pill(stringResource(if (intro) R.string.skip else R.string.done), active = true, onClick = state::back)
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
                    Screen.CALC -> CalcScreen(state)
                    Screen.WORK -> WorkScreen(state)
                    Screen.PROFILE -> ProfileScreen(state)
                    Screen.SETTINGS -> SettingsScreen(state)
                    Screen.ACCENT -> AccentScreen(state)
                    Screen.ABOUT -> AboutScreen(state)
                    Screen.LICENSE -> LicenseScreen()
                    Screen.COMPONENTS -> ComponentsScreen()
                    Screen.INTRO -> IntroScreen(state)
                    Screen.CHART -> ChartScreen(state)
                    Screen.CHART_COLOR -> ChartColorScreen(state)
                }
            }
        }
        // The overview of the week shows its own keypad.
        val entering = state.keypad.active != null && !state.weekOpen
        when {
            entering -> EntryKeypad(state.keypad)
            intro -> IntroBar(state)
            screen == Screen.CALC -> CalcPanel(state)
        }
        if (!typing && !entering && !sub && !panel) {
            Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(p.line))
            Row(Modifier.fillMaxWidth().background(p.surface)) {
                val item = Modifier.weight(1f)
                NavItem(R.drawable.ic_calc, stringResource(R.string.tab_calc), screen == Screen.CALC, item) { state.open(Screen.CALC) }
                NavItem(R.drawable.ic_work, stringResource(R.string.tab_work), screen == Screen.WORK, item) { state.open(Screen.WORK) }
            }
        }
    }
}

/** The keypad, or whatever currently takes its place. */
@Composable
private fun CalcPanel(state: AppState) {
    val month = state.month
    val time = state.time
    when {
        month != null -> CalendarPanel(state, month)
        time != null -> TimeKeypad(state, time)
        state.monthList -> MonthPanel(state, monthsOf(state.calc.evaluate(state.zone)))
        else -> CalcKeypad(state)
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
    Screen.CALC -> R.string.tab_calc
    Screen.WORK -> R.string.tab_work
    Screen.PROFILE -> R.string.profile
    Screen.SETTINGS -> R.string.settings
    Screen.ACCENT -> R.string.accent
    Screen.ABOUT -> R.string.about
    Screen.LICENSE -> R.string.license
    Screen.COMPONENTS -> R.string.components
    Screen.INTRO -> R.string.intro
    Screen.CHART -> R.string.chart_colors
    Screen.CHART_COLOR -> R.string.change_color
}
