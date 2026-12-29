package io.github.ps_elektronik.duracalc

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.ps_elektronik.duracalc.core.CalcInput
import io.github.ps_elektronik.duracalc.core.CalcMoment
import io.github.ps_elektronik.duracalc.core.Deduct
import io.github.ps_elektronik.duracalc.core.Mode
import io.github.ps_elektronik.duracalc.core.Pause
import io.github.ps_elektronik.duracalc.core.PauseInput
import io.github.ps_elektronik.duracalc.core.Profile
import io.github.ps_elektronik.duracalc.core.ProfileCodec
import io.github.ps_elektronik.duracalc.core.TimeEntry
import io.github.ps_elektronik.duracalc.ui.Accent
import io.github.ps_elektronik.duracalc.ui.DARK_ACCENTS
import io.github.ps_elektronik.duracalc.ui.KeypadState
import io.github.ps_elektronik.duracalc.ui.LIGHT_ACCENTS
import io.github.ps_elektronik.duracalc.ui.ThemeMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

enum class Screen { CALC, WORK, PROFILE, SETTINGS, ACCENT, ABOUT, LICENSE, COMPONENTS, INTRO }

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
    var clockChange: Boolean
        get() = prefs.getBoolean("clockChange", true)
        set(value) = prefs.edit().putBoolean("clockChange", value).apply()
    var introSeen: Boolean
        get() = prefs.getBoolean("introSeen", false)
        set(value) = prefs.edit().putBoolean("introSeen", value).apply()
}

/** Holds everything the screens show. Lives as long as the activity. */
class AppState(private val store: Store) {
    val keypad = KeypadState()

    /** True only while the app is on screen; nothing is updated otherwise. */
    var visible by mutableStateOf(false)
    var now: ZonedDateTime by mutableStateOf(ZonedDateTime.now())
        private set

    /** The introduction opens by itself until it was finished or skipped once. */
    var screen by mutableStateOf(if (store.introSeen) Screen.CALC else Screen.INTRO)
        private set
    var slide by mutableStateOf(0)
    private var introFromSettings = false
    private var previous = Screen.CALC

    var theme by mutableStateOf(ThemeMode.values().firstOrNull { it.name == store.theme } ?: ThemeMode.SYSTEM)
        private set
    var lightAccent by mutableStateOf(Accent.decode(store.lightAccent) ?: LIGHT_ACCENTS.first().second)
        private set
    var darkAccent by mutableStateOf(Accent.decode(store.darkAccent) ?: DARK_ACCENTS.first().second)
        private set

    var calc by mutableStateOf(CalcInput())
    /** Shows weeks, months and years on the keypad. */
    var moreUnits by mutableStateOf(false)
    var withDays by mutableStateOf(true)

    /** True if calculations follow the change between winter and summer time. */
    var clockChange by mutableStateOf(store.clockChange)
        private set

    /** With a fixed offset, every day has exactly 24 hours. */
    val zone: ZoneId get() = if (clockChange) ZoneId.systemDefault() else ZoneOffset.UTC

    // Panels that replace the keypad: first the month to pick a day from, then the time of that day.
    var month by mutableStateOf<YearMonth?>(null)
    var time by mutableStateOf<TimeEntry?>(null)
    var monthList by mutableStateOf(false)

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
        get() = visible && countdown && screen == Screen.WORK

    fun refresh() {
        now = ZonedDateTime.now()
    }

    fun open(target: Screen) {
        keypad.close()
        closePanels()
        if (screen.ordinal <= Screen.WORK.ordinal) previous = screen
        screen = target
        refresh()
    }

    fun back() {
        keypad.close()
        screen = when (screen) {
            Screen.ACCENT, Screen.ABOUT -> Screen.SETTINGS
            Screen.LICENSE, Screen.COMPONENTS -> Screen.ABOUT
            Screen.INTRO -> {
                store.introSeen = true
                if (introFromSettings) Screen.SETTINGS else Screen.CALC
            }
            else -> previous
        }
    }

    fun insertNow() {
        refresh()
        moreUnits = false
        calc = calc.moment(CalcMoment(now.toLocalDate(), nowMinute), zone)
    }

    /** Opens the calendar, unless a date makes no sense at this point. */
    fun startDate() {
        moreUnits = false
        calc = calc.checkMoment(zone)
        if (calc.error == null) month = YearMonth.now()
    }

    fun pickDay(date: LocalDate) {
        month = null
        time = TimeEntry(date)
    }

    fun changeDate() {
        month = time?.let { YearMonth.from(it.date) }
        time = null
    }

    /** Inserts the picked date; without a [minute] it counts from midnight. */
    fun finishDate(minute: Int?) {
        val date = time?.date ?: return
        time = null
        calc = calc.moment(CalcMoment(date, minute), zone)
    }

    fun closePanels() {
        month = null
        time = null
        monthList = false
        moreUnits = false
    }

    fun showIntro() {
        slide = 0
        introFromSettings = true
        open(Screen.INTRO)
    }

    fun followClockChange(value: Boolean) {
        clockChange = value
        store.clockChange = value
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
