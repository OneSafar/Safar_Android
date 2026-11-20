package com.safarparmar.app.ui.calmcentre

import android.content.Context
import androidx.annotation.StringRes
import com.safarparmar.app.R

/** One practice the student ran, remembered on this device only (never sent anywhere). */
internal data class CalmRecent(val practice: CalmPractice, val technique: CalmBreathTechnique?, val minutes: Int)

internal fun encodeCalmRecent(items: List<CalmRecent>): String =
    items.joinToString(";") { "${it.practice.name}|${it.technique?.name.orEmpty()}|${it.minutes}" }

internal fun decodeCalmRecent(raw: String?): List<CalmRecent> = raw.orEmpty().split(";").mapNotNull { row ->
    val parts = row.split("|")
    if (parts.size != 3) return@mapNotNull null
    val practice = runCatching { CalmPractice.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
    val technique = parts[1].takeIf { it.isNotEmpty() }?.let { runCatching { CalmBreathTechnique.valueOf(it) }.getOrNull() }
    val minutes = parts[2].toIntOrNull()?.takeIf { it in setOf(1, 2, 5) } ?: return@mapNotNull null
    CalmRecent(practice, if (practice == CalmPractice.BREATHE) technique ?: CalmBreathTechnique.GENTLE else null, minutes)
}

/** Newest first, no duplicates of the same practice + technique, at most [limit]. */
internal fun pushCalmRecent(current: List<CalmRecent>, item: CalmRecent, limit: Int = 2): List<CalmRecent> =
    (listOf(item) + current.filterNot { it.practice == item.practice && it.technique == item.technique }).take(limit)

/** Small SharedPreferences store; the catalogue works the same if it is empty or unreadable. */
internal class CalmPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("calm_centre_prefs", Context.MODE_PRIVATE)

    fun recent(): List<CalmRecent> = runCatching { decodeCalmRecent(prefs.getString(KEY_RECENT, null)) }.getOrDefault(emptyList())
    fun remember(item: CalmRecent) {
        prefs.edit().putString(KEY_RECENT, encodeCalmRecent(pushCalmRecent(recent(), item)))
            .putInt(KEY_MINUTES, item.minutes).apply()
    }
    fun lastMinutes(): Int = prefs.getInt(KEY_MINUTES, 2).takeIf { it in setOf(1, 2, 5) } ?: 2
    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) { prefs.edit().putBoolean(KEY_HAPTICS, value).apply() }

    private companion object {
        const val KEY_RECENT = "recent"
        const val KEY_MINUTES = "minutes"
        const val KEY_HAPTICS = "haptics"
    }
}

/** The hero suggestion when nothing is known about the student's mood: honest about why it was picked. */
internal fun calmTimeOfDayRecommendation(hour: Int): CalmRecommendation = when (hour) {
    in 21..23, in 0..4 -> CalmRecommendation(CalmPractice.REST, R.string.calm_reason_evening)
    in 5..9 -> CalmRecommendation(CalmPractice.BREATHE, R.string.calm_reason_morning, CalmBreathTechnique.GENTLE)
    else -> CalmRecommendation(CalmPractice.BREATHE, R.string.calm_reason_default, CalmBreathTechnique.GENTLE)
}

/** One tap from the catalogue to a ready session for the moments students actually arrive in. */
internal enum class CalmQuickReset(@StringRes val labelRes: Int, val practice: CalmPractice, val technique: CalmBreathTechnique?, val minutes: Int) {
    EXAM(R.string.calm_quick_exam, CalmPractice.BREATHE, CalmBreathTechnique.SIGH, 1),
    SETTLE(R.string.calm_quick_settle, CalmPractice.GROUND, null, 2),
    SLEEP(R.string.calm_quick_sleep, CalmPractice.REST, null, 5),
}
