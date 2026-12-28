package io.github.ps_elektronik.duracalc

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.ps_elektronik.duracalc.core.Deduct
import io.github.ps_elektronik.duracalc.core.Mode
import io.github.ps_elektronik.duracalc.core.Pause
import io.github.ps_elektronik.duracalc.core.PauseInput
import io.github.ps_elektronik.duracalc.core.Profile
import io.github.ps_elektronik.duracalc.core.ProfileCodec
import io.github.ps_elektronik.duracalc.core.SumInput
import io.github.ps_elektronik.duracalc.ui.Accent
import io.github.ps_elektronik.duracalc.ui.DARK_ACCENTS
import io.github.ps_elektronik.duracalc.ui.KeypadState
import io.github.ps_elektronik.duracalc.ui.LIGHT_ACCENTS
import io.github.ps_elektronik.duracalc.ui.ThemeMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

enum class Screen { MOMENT, WORK, COUNTDOWN, SUM, PROFILE, SETTINGS, ACCENT }

/** Persists profiles and settings only. Calculator inputs are intentionally not stored. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("duracalc", Context.MODE_PRIVATE)

    var profiles: List<Profile>
        get() = ProfileCodec.decode(prefs.getString("profiles", "").orEmpty())
        set(value) = prefs.edit().putString("profiles", ProfileCodec.encode(value)).apply()
    var selected: Int
        get() = prefs.getInt("selected", 0)
        set(value) = prefs.edit().putInt("selected", value).apply()
    var theme: String
        get() = prefs.getString("theme", "").orEmpty()
        set(value) = prefs.edit().putString("theme", value).apply()
    var lightAccent: String
        get() = prefs.getString("accentLight", "").orEmpty()
        set(value) = prefs.edit().putString("accentLight", value).apply()
    var darkAccent: String
        get() = prefs.getString("accentDark", "").orEmpty()
        set(value) = prefs.edit().putString("accentDark", value).apply()
}

/** Holds everything the screens show. Lives as long as the activity. */
class AppState(private val store: Store) {
    val keypad = KeypadState()

    /** True only while the app is on screen; nothing is updated otherwise. */
    var visible by mutableStateOf(false)
    var now: ZonedDateTime by mutableStateOf(ZonedDateTime.now())
        private set

    var screen by mutableStateOf(Screen.MOMENT)
        private set
    private var previous = Screen.MOMENT

    var theme by mutableStateOf(ThemeMode.values().firstOrNull { it.name == store.theme } ?: ThemeMode.SYSTEM)
        private set
    var lightAccent by mutableStateOf(Accent.decode(store.lightAccent) ?: LIGHT_ACCENTS.first().second)
        private set
    var darkAccent by mutableStateOf(Accent.decode(store.darkAccent) ?: DARK_ACCENTS.first().second)
        private set

    // Moment and countdown share the starting point.
    var live by mutableStateOf(false)
        private set
    private var fixedDate: LocalDate by mutableStateOf(LocalDate.now())
    private var fixedTime: Int by mutableStateOf(minuteOf(LocalTime.now()))
    val fromDate: LocalDate get() = if (live) now.toLocalDate() else fixedDate
    val fromTime: Int get() = if (live) minuteOf(now.toLocalTime()) else fixedTime

    var negative by mutableStateOf(false)
    var days by mutableStateOf(0)
    var hours by mutableStateOf(0)
    var minutes by mutableStateOf(0)

    var toDate: LocalDate by mutableStateOf(LocalDate.of(LocalDate.now().year + 1, 1, 1))
    var toTime by mutableStateOf(0)

    var sum by mutableStateOf(SumInput())
    var withDays by mutableStateOf(true)

    /** Index 0 is the built-in default ("no profile") and is never stored. */
    var profiles by mutableStateOf(listOf(Profile()) + store.profiles)
        private set
    var selected by mutableStateOf(store.selected.coerceIn(0, profiles.lastIndex))
        private set
    val profile: Profile get() = profiles[selected]

    var start by mutableStateOf(420)
    var end by mutableStateOf(930)
    var pauseTotal by mutableStateOf(profile.pause)
    var pauses by mutableStateOf(listOf(Pause(minutes = 30)))
    var weekDone by mutableStateOf(0)
    var chart by mutableStateOf(false)
    var countdown by mutableStateOf(false)
    var adjust by mutableStateOf(false)

    // Changes for the current calculation; null = value from the profile.
    var modeNow by mutableStateOf<Mode?>(null)
    var manualNow by mutableStateOf<Boolean?>(null)
    var targetNow by mutableStateOf<Int?>(null)
    var limitNow by mutableStateOf<Int?>(null)
    var deductNow by mutableStateOf<Deduct?>(null)

    /** The selected profile including the changes for the current calculation. */
    val effective: Profile
        get() = profile.let {
            it.copy(
                mode = modeNow ?: it.mode,
                manual = manualNow ?: it.manual,
                limit = limitNow ?: it.limit,
                deduct = deductNow ?: it.deduct,
            )
        }
    val target: Int get() = targetNow ?: profile.targetOn(now.dayOfWeek.value - 1)
    val pauseInput: PauseInput get() = PauseInput(effective.manual, pauseTotal, pauses)
    val nowMinute: Int get() = minuteOf(now.toLocalTime())

    val needsClock: Boolean
        get() = visible && (live && (screen == Screen.MOMENT || screen == Screen.COUNTDOWN) || countdown && screen == Screen.WORK)

    fun refresh() {
        now = ZonedDateTime.now()
    }

    fun open(target: Screen) {
        keypad.close()
        if (screen.ordinal <= Screen.SUM.ordinal) previous = screen
        screen = target
        refresh()
    }

    fun back() {
        keypad.close()
        screen = if (screen == Screen.ACCENT) Screen.SETTINGS else previous
    }

    fun toggleLive() {
        refresh()
        fixedDate = now.toLocalDate()
        fixedTime = minuteOf(now.toLocalTime())
        live = !live
    }

    fun setFrom(date: LocalDate = fromDate, time: Int = fromTime) {
        fixedDate = date
        fixedTime = time
        live = false
    }

    fun toggleCountdown() {
        refresh()
        countdown = !countdown
    }

    fun choose(value: ThemeMode) {
        theme = value
        store.theme = value.name
    }

    fun choose(value: Accent, dark: Boolean) {
        if (dark) {
            darkAccent = value
            store.darkAccent = value.encode()
        } else {
            lightAccent = value
            store.lightAccent = value.encode()
        }
    }

    fun select(index: Int) {
        selected = index
        store.selected = index
        resetAdjustments()
    }

    private fun resetAdjustments() {
        pauseTotal = profile.pause
        modeNow = null
        manualNow = null
        targetNow = null
        limitNow = null
        deductNow = null
    }

    fun addProfile(name: String) {
        profiles = profiles + Profile(name = name)
        store.profiles = profiles.drop(1)
        select(profiles.lastIndex)
        open(Screen.PROFILE)
    }

    fun update(change: Profile) {
        if (selected == 0) return
        profiles = profiles.mapIndexed { i, p -> if (i == selected) change else p }
        store.profiles = profiles.drop(1)
        resetAdjustments()
    }

    fun deleteProfile() {
        val index = selected
        if (index == 0) return
        back()
        select(0)
        profiles = profiles.filterIndexed { i, _ -> i != index }
        store.profiles = profiles.drop(1)
    }

    private companion object {
        fun minuteOf(time: LocalTime) = time.hour * 60 + time.minute
    }
}
