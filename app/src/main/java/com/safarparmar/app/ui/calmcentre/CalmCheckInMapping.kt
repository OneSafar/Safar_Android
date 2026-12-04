package com.safarparmar.app.ui.calmcentre

/** Stable, language-independent check-in moods. Never derived from the stored (localized) mood string. */
enum class CheckInMoodKey { HAPPY, CALM, NEUTRAL, SAD, ANGRY, ANXIOUS, TIRED, EXCITED, MOTIVATED }

/** How Calm Centre was opened; decides where Back goes and how completion behaves. */
internal enum class CalmEntry { BROWSE, CHECK_IN }

/** A practice suggested for a check-in. [technique] is non-null only for [CalmPractice.BREATHE]. */
data class CalmSuggestion internal constructor(
    internal val practice: CalmPractice,
    internal val technique: CalmBreathTechnique?,
) {
    val practiceName: String get() = practice.name
    val techniqueName: String? get() = technique?.name
}

/** Pure mapping. Calm moods and anger get no-hold breathing; hard moods get the matching guided practice. */
fun calmSuggestionFor(mood: CheckInMoodKey): CalmSuggestion = when (mood) {
    CheckInMoodKey.ANXIOUS -> CalmSuggestion(CalmPractice.GROUND, null)
    CheckInMoodKey.SAD -> CalmSuggestion(CalmPractice.KINDNESS, null)
    CheckInMoodKey.TIRED -> CalmSuggestion(CalmPractice.REST, null)
    CheckInMoodKey.ANGRY -> CalmSuggestion(CalmPractice.BREATHE, CalmBreathTechnique.LONG_EXHALE)
    else -> CalmSuggestion(CalmPractice.BREATHE, CalmBreathTechnique.GENTLE)
}

/** Moods that get the optional practice offer after saving. */
fun isDifficultMood(mood: CheckInMoodKey): Boolean =
    mood == CheckInMoodKey.ANXIOUS || mood == CheckInMoodKey.SAD ||
        mood == CheckInMoodKey.ANGRY || mood == CheckInMoodKey.TIRED

/** Show a helpline line only for the heaviest self-reported states. Intensity is 1..5. */
fun showsSupportLine(mood: CheckInMoodKey, intensity: Int): Boolean =
    (mood == CheckInMoodKey.SAD || mood == CheckInMoodKey.ANXIOUS) && intensity >= 4

/** Tolerant parser for nav args; bad input returns null instead of throwing. */
fun parseCalmArgs(practice: String?, technique: String?): CalmSuggestion? {
    val p = practice?.let { runCatching { CalmPractice.valueOf(it) }.getOrNull() } ?: return null
    val t = if (p == CalmPractice.BREATHE) {
        technique?.let { runCatching { CalmBreathTechnique.valueOf(it) }.getOrNull() } ?: CalmBreathTechnique.GENTLE
    } else null
    return CalmSuggestion(p, t)
}

/** How the student feels after a check-in practice. Never stored as a mood. */
internal enum class CalmReflection { BETTER, SAME, WORSE }

/** What to call a suggestion on the check-in card: the technique when it isn't the default breath. */
data class CalmSuggestionLabels(@androidx.annotation.StringRes val titleRes: Int, @androidx.annotation.StringRes val descriptionRes: Int)

fun calmSuggestionLabels(suggestion: CalmSuggestion): CalmSuggestionLabels {
    val t = suggestion.technique
    return if (t != null && t != CalmBreathTechnique.GENTLE) CalmSuggestionLabels(t.titleRes, t.descriptionRes)
    else CalmSuggestionLabels(suggestion.practice.titleRes, suggestion.practice.descriptionRes)
}
