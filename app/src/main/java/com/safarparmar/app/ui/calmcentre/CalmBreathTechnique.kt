package com.safarparmar.app.ui.calmcentre

import androidx.annotation.StringRes
import com.safarparmar.app.R
import kotlin.math.PI
import kotlin.math.cos

/**
 * Breathing patterns in whole seconds. [topUp] is the physiological sigh's second, shorter sip in.
 * [hum] turns the exhale into Bhramari's gentle hum. No-hold patterns come first: they are the defaults.
 * Deliberately absent: rapid or forceful breathing (Kapalbhati, Bhastrika) and holds longer than 7 s.
 */
internal enum class CalmBreathTechnique(
    @StringRes val titleRes: Int, @StringRes val patternRes: Int, @StringRes val descriptionRes: Int,
    val inhale: Int, val hold: Int, val exhale: Int, val rest: Int,
    val topUp: Int = 0, val hum: Boolean = false,
) {
    GENTLE(R.string.calm_tech_gentle, R.string.calm_tech_gentle_pattern, R.string.calm_tech_gentle_desc, 4, 0, 6, 0),
    BELLY(R.string.calm_tech_belly, R.string.calm_tech_belly_pattern, R.string.calm_tech_belly_desc, 4, 0, 4, 0),
    LONG_EXHALE(R.string.calm_tech_long_exhale, R.string.calm_tech_long_exhale_pattern, R.string.calm_tech_long_exhale_desc, 4, 0, 8, 0),
    SIGH(R.string.calm_tech_sigh, R.string.calm_tech_sigh_pattern, R.string.calm_tech_sigh_desc, 2, 0, 6, 0, topUp = 1),
    RESONANCE(R.string.calm_tech_resonance, R.string.calm_tech_resonance_pattern, R.string.calm_tech_resonance_desc, 5, 0, 5, 0),
    BHRAMARI(R.string.calm_tech_bhramari, R.string.calm_tech_bhramari_pattern, R.string.calm_tech_bhramari_desc, 4, 0, 7, 0, hum = true),
    BOX(R.string.calm_tech_box, R.string.calm_tech_box_pattern, R.string.calm_tech_box_desc, 4, 4, 4, 4),
    FOUR_SEVEN_EIGHT(R.string.calm_tech_478, R.string.calm_tech_478_pattern, R.string.calm_tech_478_desc, 4, 7, 8, 0);

    val hasHolds: Boolean get() = hold > 0 || rest > 0
    val cycleMillis: Long get() = (inhale + topUp + hold + exhale + rest) * 1000L
}

internal enum class CalmBreathPhase { IN, TOP_UP, HOLD, OUT, REST }

internal data class CalmBreathFrame(
    @StringRes val titleRes: Int, @StringRes val detailRes: Int, val count: Int,
    val expansion: Float, val progress: Float, val phase: CalmBreathPhase = CalmBreathPhase.IN,
)

/** How far the first sip of a sigh fills the shape; the top-up adds the rest. */
private const val SIGH_FIRST_SIP = 0.75f

internal fun calmBreathFrame(time: Long, technique: CalmBreathTechnique): CalmBreathFrame {
    val lengths = intArrayOf(technique.inhale, technique.topUp, technique.hold, technique.exhale, technique.rest)
    var position = time.coerceAtLeast(0L) % technique.cycleMillis
    val firstSip = if (technique.topUp > 0) SIGH_FIRST_SIP else 1f
    for (phase in lengths.indices) {
        val length = lengths[phase] * 1000L
        if (length > 0 && position < length) {
            val progress = position / length.toFloat()
            val eased = ((1.0 - cos(PI * progress)) * 0.5).toFloat()
            return when (phase) {
                0 -> CalmBreathFrame(R.string.calm_cue_breathe_in, R.string.calm_cue_breathe_in_detail, technique.inhale,
                    eased * firstSip, progress, CalmBreathPhase.IN)
                1 -> CalmBreathFrame(R.string.calm_cue_top_up, R.string.calm_cue_top_up_detail, technique.topUp,
                    firstSip + eased * (1f - firstSip), progress, CalmBreathPhase.TOP_UP)
                2 -> CalmBreathFrame(R.string.calm_cue_hold, R.string.calm_cue_hold_detail, technique.hold, 1f, progress, CalmBreathPhase.HOLD)
                3 -> if (technique.hum) CalmBreathFrame(R.string.calm_cue_hum, R.string.calm_cue_hum_detail, technique.exhale,
                        1f - eased, progress, CalmBreathPhase.OUT)
                    else CalmBreathFrame(R.string.calm_cue_breathe_out, R.string.calm_cue_breathe_out_detail, technique.exhale,
                        1f - eased, progress, CalmBreathPhase.OUT)
                else -> CalmBreathFrame(R.string.calm_cue_rest, R.string.calm_cue_rest_detail, technique.rest, 0f, progress, CalmBreathPhase.REST)
            }
        }
        position -= length
    }
    error("Breathing technique must have a positive cycle")
}

/** Index of the current phase within the whole session, so callers can fire one cue per phase change. */
internal fun calmBreathPhaseIndex(time: Long, technique: CalmBreathTechnique): Long {
    val cycle = time.coerceAtLeast(0L) / technique.cycleMillis
    val phase = calmBreathFrame(time, technique).phase.ordinal
    return cycle * CalmBreathPhase.entries.size + phase
}
