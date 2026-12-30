package io.github.ps_elektronik.duracalc

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.ps_elektronik.duracalc.core.CalcInput
import io.github.ps_elektronik.duracalc.core.CalcMoment
import io.github.ps_elektronik.duracalc.core.Deduct
import io.github.ps_elektronik.duracalc.core.Mode
import io.github.ps_elektronik.duracalc.core.NO_TIMES
import io.github.ps_elektronik.duracalc.core.Pause
import io.github.ps_elektronik.duracalc.core.PauseInput
import io.github.ps_elektronik.duracalc.core.Profile
import io.github.ps_elektronik.duracalc.core.ProfileCodec
import io.github.ps_elektronik.duracalc.core.TimeEntry
import io.github.ps_elektronik.duracalc.ui.Accent
import io.github.ps_elektronik.duracalc.ui.ChartPart
import io.github.ps_elektronik.duracalc.ui.DARK_ACCENTS
import io.github.ps_elektronik.duracalc.ui.KeypadState
import io.github.ps_elektronik.duracalc.ui.LIGHT_ACCENTS
import io.github.ps_elektronik.duracalc.ui.ThemeMode
import io.github.ps_elektronik.duracalc.ui.decodeChart
import io.github.ps_elektronik.duracalc.ui.encodeChart
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

enum class Screen { CALC, WORK, PROFILE, SETTINGS, ACCENT, ABOUT, LICENSE, COMPONENTS, INTRO, CHART, CHART_COLOR }

/** Shown after today was added to the week, so it can be undone. */
data class WeekNotice(val weekday: Int, val minutes: Int, val before: List<Int?>)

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
    var lightChart: String
        get() = prefs.getString("chartLight", "").orEmpty()
        set(value) = prefs.edit().putString("chartLight", value).apply()
    var darkChart: String
        get() = prefs.getString("chartDark", "").orEmpty()
        set(value) = prefs.edit().putString("chartDark", value).apply()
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

    /** Chart colors chosen by the user; everything else follows the accent. */
    var lightChart by mutableStateOf(decodeChart(store.lightChart))
        private set
    var darkChart by mutableStateOf(decodeChart(store.darkChart))
        private set
    var chartPart by mutableStateOf(ChartPart.OVERTIME)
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
    var profiles by mutableStateOf(listOf(Profile(cap = false)) + store.profiles)
        private set
    var selected by mutableStateOf(store.selected.coerceIn(0, profiles.lastIndex))
        private set
    val profile: Profile get() = profiles[selected]

    var start by mutableStateOf(420)
    var end by mutableStateOf(930)
    var pauseTotal by mutableStateOf(profile.pause)
    var pauses by mutableStateOf(listOf(Pause(minutes = 30)))
    /** Overview of the week, shown on top of the work time screen. */
    var weekOpen by mutableStateOf(false)
        private set
    var notice by mutableStateOf<WeekNotice?>(null)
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
    val hasProfile: Boolean get() = selected > 0
    private val today: Int get() = now.dayOfWeek.value - 1
    val profileTarget: Int get() = profile.targetOn(today)

    /** With a profile, an own target can only be set for the end of work. */
    val target: Int get() = if (hasProfile && effective.mode == Mode.WORKED) profileTarget else targetNow ?: profileTarget
    val pauseInput: PauseInput get() = PauseInput(effective.manual, pauseTotal, pauses)
    val nowMinute: Int get() = minuteOf(now.toLocalTime())

    val needsClock: Boolean
        get() = visible && countdown && screen == Screen.WORK

    fun refresh() {
        now = ZonedDateTime.now()
        forgetOldWeeks()
    }

    private val monday: Long get() = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()

    /** Times of earlier weeks are deleted; there are no statistics. */
    private fun forgetOldWeeks() {
        if (profiles.any { it.done != NO_TIMES && it.doneWeek != monday }) {
            replace(profiles.map { if (it.doneWeek != monday) it.copy(done = NO_TIMES) else it })
        }
    }

    private fun replace(all: List<Profile>) {
        profiles = all
        store.profiles = all.drop(1)
    }

    private fun setWeek(times: List<Int?>) =
        replace(profiles.mapIndexed { i, p -> if (i == selected && i > 0) p.copy(done = times, doneWeek = monday) else p })

    fun setDay(weekday: Int, minutes: Int?) = setWeek(profile.done.mapIndexed { i, old -> if (i == weekday) minutes else old })

    fun addToday(minutes: Int) {
        refresh()
        val before = profile.done
        setDay(today, minutes)
        notice = WeekNotice(today, minutes, before)
    }

    fun undoToday() {
        notice?.let { setWeek(it.before) }
        notice = null
    }

    fun openWeek() {
        refresh()
        notice = null
        weekOpen = true
    }

    fun closeWeek() {
        keypad.close()
        weekOpen = false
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
            Screen.ACCENT, Screen.ABOUT, Screen.CHART -> Screen.SETTINGS
            Screen.CHART_COLOR -> Screen.CHART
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
        weekOpen = false
        notice = null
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

    fun editChart(part: ChartPart) {
        chartPart = part
        open(Screen.CHART_COLOR)
    }

    /** Sets one chart color; null returns to the default. */
    fun chooseChart(part: ChartPart, value: Accent?, dark: Boolean) =
        setChart((if (dark) darkChart else lightChart).filterKeys { it != part } + listOfNotNull(value?.let { part to it }), dark)

    fun resetChart(dark: Boolean) = setChart(emptyMap(), dark)

    private fun setChart(colors: Map<ChartPart, Accent>, dark: Boolean) {
        if (dark) {
            darkChart = colors
            store.darkChart = encodeChart(colors)
        } else {
            lightChart = colors
            store.lightChart = encodeChart(colors)
        }
    }

    fun select(index: Int) {
        selected = index
        notice = null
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
        replace(profiles + Profile(name = name))
        select(profiles.lastIndex)
        open(Screen.PROFILE)
    }

    fun update(change: Profile) {
        if (selected == 0) return
        replace(profiles.mapIndexed { i, p -> if (i == selected) change else p })
        resetAdjustments()
    }

    fun deleteProfile() {
        val index = selected
        if (index == 0) return
        back()
        select(0)
        replace(profiles.filterIndexed { i, _ -> i != index })
    }

    private companion object {
        fun minuteOf(time: LocalTime) = time.hour * 60 + time.minute
    }
}
