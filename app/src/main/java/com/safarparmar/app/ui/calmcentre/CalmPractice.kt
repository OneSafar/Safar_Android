package com.safarparmar.app.ui.calmcentre

import androidx.annotation.StringRes
import com.safarparmar.app.R

import kotlin.math.cos
import kotlin.math.PI

internal enum class CalmMood(@StringRes val titleRes: Int, @StringRes val detailRes: Int) {
    OVERWHELMED(R.string.calm_mood_overwhelmed, R.string.calm_mood_overwhelmed_detail),
    LOW(R.string.calm_mood_low, R.string.calm_mood_low_detail),
    RESTLESS(R.string.calm_mood_restless, R.string.calm_mood_restless_detail),
    TIRED(R.string.calm_mood_tired, R.string.calm_mood_tired_detail),
    OKAY(R.string.calm_mood_okay, R.string.calm_mood_okay_detail),
}

internal enum class CalmIntention(@StringRes val titleRes: Int, @StringRes val detailRes: Int) {
    RESET(R.string.calm_intent_reset, R.string.calm_intent_reset_detail),
    SUPPORT(R.string.calm_intent_support, R.string.calm_intent_support_detail),
    FOCUS(R.string.calm_intent_focus, R.string.calm_intent_focus_detail),
    REST(R.string.calm_intent_rest, R.string.calm_intent_rest_detail),
}

/** The four original illustrations. New practices reuse one, so every practice has artwork and a stage colour. */
internal enum class CalmArtFamily { BREATHE, KINDNESS, GROUND, REST }

/** Enum names are stable nav-arg values; only the resources are shown to people. */
internal enum class CalmPractice(
    @StringRes val titleRes: Int, @StringRes val categoryRes: Int, @StringRes val descriptionRes: Int,
    val family: CalmArtFamily,
) {
    BREATHE(R.string.calm_practice_breathe, R.string.calm_practice_breathe_category, R.string.calm_practice_breathe_desc, CalmArtFamily.BREATHE),
    KINDNESS(R.string.calm_practice_kindness, R.string.calm_practice_kindness_category, R.string.calm_practice_kindness_desc, CalmArtFamily.KINDNESS),
    GROUND(R.string.calm_practice_ground, R.string.calm_practice_ground_category, R.string.calm_practice_ground_desc, CalmArtFamily.GROUND),
    REST(R.string.calm_practice_rest, R.string.calm_practice_rest_category, R.string.calm_practice_rest_desc, CalmArtFamily.REST),
    BODY_SCAN(R.string.calm_practice_body_scan, R.string.calm_practice_body_scan_category, R.string.calm_practice_body_scan_desc, CalmArtFamily.REST),
    PMR(R.string.calm_practice_pmr, R.string.calm_practice_pmr_category, R.string.calm_practice_pmr_desc, CalmArtFamily.GROUND),
    THOUGHTS(R.string.calm_practice_thoughts, R.string.calm_practice_thoughts_category, R.string.calm_practice_thoughts_desc, CalmArtFamily.REST),
    STUDY_RESET(R.string.calm_practice_study_reset, R.string.calm_practice_study_reset_category, R.string.calm_practice_study_reset_desc, CalmArtFamily.BREATHE),
    GRATITUDE(R.string.calm_practice_gratitude, R.string.calm_practice_gratitude_category, R.string.calm_practice_gratitude_desc, CalmArtFamily.KINDNESS),
}

internal data class CalmRecommendation(
    val practice: CalmPractice,
    @StringRes val reasonRes: Int,
    val technique: CalmBreathTechnique? = null,
)

internal fun recommendCalmPractice(mood: CalmMood, intention: CalmIntention): CalmRecommendation {
    // An explicit request for kindness, presence or rest takes priority over a mood label.
    val practice = when (intention) {
        CalmIntention.SUPPORT -> CalmPractice.KINDNESS
        CalmIntention.FOCUS -> CalmPractice.GROUND
        CalmIntention.REST -> CalmPractice.REST
        CalmIntention.RESET -> when (mood) {
            CalmMood.LOW -> CalmPractice.KINDNESS
            CalmMood.RESTLESS -> CalmPractice.GROUND
            CalmMood.TIRED -> CalmPractice.REST
            else -> CalmPractice.BREATHE
        }
    }
    val reason = when (practice) {
        CalmPractice.BREATHE -> R.string.calm_reason_breathe
        CalmPractice.KINDNESS -> R.string.calm_reason_kindness
        CalmPractice.GROUND -> R.string.calm_reason_ground
        CalmPractice.REST -> R.string.calm_reason_rest
        else -> R.string.calm_reason_default
    }
    return CalmRecommendation(practice, reason, if (practice == CalmPractice.BREATHE) CalmBreathTechnique.GENTLE else null)
}

/** A cue is resources, so it renders in the app language. [count] fills a %1$d in [detailRes]. */
internal data class CalmCue(@StringRes val titleRes: Int, @StringRes val detailRes: Int, val count: Int? = null)

private fun cues(vararg pairs: Pair<Int, Int>) = pairs.map { (t, d) -> CalmCue(t, d) }

/** Step-by-step guidance for every guided practice. BREATHE is timed by breath instead (see [calmCue]). */
internal fun calmGuidedCues(practice: CalmPractice): List<CalmCue> = when (practice) {
    CalmPractice.BREATHE -> emptyList()
    CalmPractice.KINDNESS -> cues(R.string.calm_cue_kindness_1 to R.string.calm_cue_kindness_1_detail,
        R.string.calm_cue_kindness_2 to R.string.calm_cue_kindness_2_detail, R.string.calm_cue_kindness_3 to R.string.calm_cue_kindness_3_detail,
        R.string.calm_cue_kindness_4 to R.string.calm_cue_kindness_4_detail)
    CalmPractice.GROUND -> cues(R.string.calm_cue_ground_1 to R.string.calm_cue_ground_1_detail,
        R.string.calm_cue_ground_2 to R.string.calm_cue_ground_2_detail, R.string.calm_cue_ground_3 to R.string.calm_cue_ground_3_detail,
        R.string.calm_cue_ground_4 to R.string.calm_cue_ground_4_detail, R.string.calm_cue_ground_5 to R.string.calm_cue_ground_5_detail)
    CalmPractice.REST -> cues(R.string.calm_cue_rest_1 to R.string.calm_cue_rest_1_detail,
        R.string.calm_cue_rest_2 to R.string.calm_cue_rest_2_detail, R.string.calm_cue_rest_3 to R.string.calm_cue_rest_3_detail,
        R.string.calm_cue_rest_4 to R.string.calm_cue_rest_4_detail)
    CalmPractice.BODY_SCAN -> cues(R.string.calm_cue_scan_1 to R.string.calm_cue_scan_1_detail,
        R.string.calm_cue_scan_2 to R.string.calm_cue_scan_2_detail, R.string.calm_cue_scan_3 to R.string.calm_cue_scan_3_detail,
        R.string.calm_cue_scan_4 to R.string.calm_cue_scan_4_detail)
    CalmPractice.PMR -> cues(R.string.calm_cue_pmr_1 to R.string.calm_cue_pmr_1_detail,
        R.string.calm_cue_pmr_2 to R.string.calm_cue_pmr_2_detail, R.string.calm_cue_pmr_3 to R.string.calm_cue_pmr_3_detail,
        R.string.calm_cue_pmr_4 to R.string.calm_cue_pmr_4_detail)
    CalmPractice.THOUGHTS -> cues(R.string.calm_cue_thoughts_1 to R.string.calm_cue_thoughts_1_detail,
        R.string.calm_cue_thoughts_2 to R.string.calm_cue_thoughts_2_detail, R.string.calm_cue_thoughts_3 to R.string.calm_cue_thoughts_3_detail,
        R.string.calm_cue_thoughts_4 to R.string.calm_cue_thoughts_4_detail)
    CalmPractice.STUDY_RESET -> cues(R.string.calm_cue_study_1 to R.string.calm_cue_study_1_detail,
        R.string.calm_cue_study_2 to R.string.calm_cue_study_2_detail, R.string.calm_cue_study_3 to R.string.calm_cue_study_3_detail,
        R.string.calm_cue_study_4 to R.string.calm_cue_study_4_detail)
    CalmPractice.GRATITUDE -> cues(R.string.calm_cue_gratitude_1 to R.string.calm_cue_gratitude_1_detail,
        R.string.calm_cue_gratitude_2 to R.string.calm_cue_gratitude_2_detail, R.string.calm_cue_gratitude_3 to R.string.calm_cue_gratitude_3_detail,
        R.string.calm_cue_gratitude_4 to R.string.calm_cue_gratitude_4_detail)
}

internal fun calmCue(practice: CalmPractice, elapsedMillis: Long, durationMillis: Long): CalmCue {
    val elapsed = elapsedMillis.coerceIn(0L, durationMillis.coerceAtLeast(1L) - 1L)
    if (practice == CalmPractice.BREATHE) {
        return if (elapsed % 10_000L < 4_000L) CalmCue(R.string.calm_cue_breathe_in, R.string.calm_cue_breathe_in_detail, 4)
        else CalmCue(R.string.calm_cue_breathe_out, R.string.calm_cue_breathe_out_detail, 6)
    }
    val list = calmGuidedCues(practice)
    return list[((elapsed * list.size) / durationMillis.coerceAtLeast(1L)).toInt().coerceIn(0, list.lastIndex)]
}

/** One continuous curve, shared by the blossom and breathing instructions. */
internal fun calmBreathExpansion(elapsedMillis: Long): Float {
    val position = elapsedMillis.coerceAtLeast(0L) % 10_000L
    val linear = if (position < 4_000L) position / 4_000f else 1f - (position - 4_000L) / 6_000f
    return ((1.0 - cos(PI * linear)) * 0.5).toFloat()
}

internal fun calmTimeLabel(remainingMillis: Long): String {
    val seconds = (remainingMillis.coerceAtLeast(0L) + 999L) / 1000L
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
