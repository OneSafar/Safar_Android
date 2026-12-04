package com.safarparmar.app.ui.nishtha.checkin

import androidx.lifecycle.SavedStateHandle
import com.safarparmar.app.ui.calmcentre.CheckInMoodKey
import org.junit.Assert.assertEquals
import org.junit.Test

class CheckInDraftStoreTest {
    @Test fun draftSurvivesARestoreFromTheSameHandle() {
        val handle = SavedStateHandle()
        val draft = CheckInDraft(CheckInMoodKey.ANXIOUS, 0.8f, "test", setOf("Study", "Sleep"))
        CheckInDraftStore.write(handle, draft)
        assertEquals(draft, CheckInDraftStore.read(SavedStateHandle(mapOf(
            "checkin_draft_mood" to handle.get<String>("checkin_draft_mood"),
            "checkin_draft_intensity" to handle.get<Float>("checkin_draft_intensity"),
            "checkin_draft_note" to handle.get<String>("checkin_draft_note"),
            "checkin_draft_tags" to handle.get<ArrayList<String>>("checkin_draft_tags"),
        ))))
    }

    @Test fun emptyOrCorruptHandleGivesAnEmptyDraft() {
        assertEquals(CheckInDraft(), CheckInDraftStore.read(SavedStateHandle()))
        assertEquals(CheckInDraft(), CheckInDraftStore.read(SavedStateHandle(mapOf("checkin_draft_mood" to "NOT_A_MOOD"))))
    }

    @Test fun intensityMappingMatchesTheOldRule() {
        assertEquals(1, checkInIntensity(0f))
        assertEquals(2, checkInIntensity(0.5f))
        assertEquals(4, checkInIntensity(0.8f))
        assertEquals(5, checkInIntensity(1f))
    }
}
