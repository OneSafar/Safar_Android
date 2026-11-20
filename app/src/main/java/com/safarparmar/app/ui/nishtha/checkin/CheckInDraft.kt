package com.safarparmar.app.ui.nishtha.checkin

import androidx.lifecycle.SavedStateHandle
import com.safarparmar.app.ui.calmcentre.CheckInMoodKey

/** The unsaved check-in. Survives a trip to Calm Centre, rotation and process death. */
data class CheckInDraft(
    val moodKey: CheckInMoodKey? = null,
    val intensity: Float = 0.5f,
    val note: String = "",
    val tags: Set<String> = emptySet(),
)

/**
 * What to show after a save attempt. [saved] = false means the save failed (for example offline):
 * the draft is kept and a difficult mood still gets the offline-safe Calm offer.
 */
data class CheckInOffer(val moodKey: CheckInMoodKey, val intensity: Int, val saved: Boolean)

/** 0..1 slider value → the 1..5 intensity that is sent to the server. Same rule as before. */
fun checkInIntensity(slider: Float): Int = (slider * 5).toInt().coerceIn(1, 5)

/** Primitive-only persistence so SavedStateHandle can restore it after process death. */
internal object CheckInDraftStore {
    private const val MOOD = "checkin_draft_mood"
    private const val INTENSITY = "checkin_draft_intensity"
    private const val NOTE = "checkin_draft_note"
    private const val TAGS = "checkin_draft_tags"

    fun read(handle: SavedStateHandle): CheckInDraft = CheckInDraft(
        moodKey = handle.get<String>(MOOD)?.let { runCatching { CheckInMoodKey.valueOf(it) }.getOrNull() },
        intensity = handle.get<Float>(INTENSITY) ?: 0.5f,
        note = handle.get<String>(NOTE) ?: "",
        tags = handle.get<ArrayList<String>>(TAGS)?.toSet() ?: emptySet(),
    )

    fun write(handle: SavedStateHandle, draft: CheckInDraft) {
        handle[MOOD] = draft.moodKey?.name
        handle[INTENSITY] = draft.intensity
        handle[NOTE] = draft.note
        handle[TAGS] = ArrayList(draft.tags.sorted())
    }
}
