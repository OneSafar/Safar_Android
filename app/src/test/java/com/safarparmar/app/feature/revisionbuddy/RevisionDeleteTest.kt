package com.safarparmar.app.feature.revisionbuddy

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.google.gson.Gson
import com.safarparmar.app.data.local.SafarDataStore
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RevisionDeleteTest {
    @get:Rule val folder = TemporaryFolder()
    private val alarms = mockk<AlarmManager>(relaxed = true)
    private val notifications = mockk<NotificationManager>(relaxed = true)
    private val pending = mockk<PendingIntent>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)
    private val note = "11111111-1111-1111-1111-111111111111.m4a"
    private val keptNote = "22222222-2222-2222-2222-222222222222.m4a"
    private val mine = Revision("mine", "me", "Maths", "Fractions", 1_000, 0, voiceNote = note)
    private val done = Revision("done", "me", "Maths", "Algebra", 1_000, 0, completedAt = 2_000, voiceNote = keptNote)
    private val other = Revision("other", "someone", "Maths", "Sets", 1_000, 0)
    private var stored = Gson().toJson(listOf(mine, done, other))

    @Before fun setUp() {
        mockkStatic(PendingIntent::class)
        val intent = mockk<Intent>(relaxed = true)
        every { intent.setData(any()) } returns intent
        every { intent.putExtra(any(), any<String>()) } returns intent
        mockkConstructor(Intent::class)
        every { anyConstructed<Intent>().setAction(any()) } returns intent
        every { PendingIntent.getBroadcast(any(), any(), any(), any()) } returns pending
        val prefs = mockk<SharedPreferences>()
        val editor = mockk<SharedPreferences.Editor>()
        val json = slot<String>()
        every { prefs.getString("entries", any()) } answers { stored }
        every { prefs.edit() } returns editor
        every { editor.putString("entries", capture(json)) } answers { stored = json.captured; editor }
        every { editor.commit() } returns true
        every { context.getSharedPreferences(any(), any()) } returns prefs
        every { context.filesDir } returns folder.root
        every { context.getSystemService(AlarmManager::class.java) } returns alarms
        every { context.getSystemService(NotificationManager::class.java) } returns notifications
        listOf(note, keptNote).forEach { voice(it).apply { parentFile!!.mkdirs(); writeText("audio") } }
    }

    @After fun tearDown() = unmockkAll()

    private fun voice(name: String) = File(folder.root, "revision_voice/$name")
    private fun ids() = Gson().fromJson(stored, Array<Revision>::class.java).map { it.id }
    private fun reminders(): RevisionBuddyReminders {
        val account = mockk<SafarDataStore>(relaxed = true)
        every { account.userId } returns flowOf("me")
        every { account.isLoggedIn } returns flowOf(true)
        return RevisionBuddyReminders(context, account)
    }

    @Test fun deleteRemovesOnlyThatRevisionItsAlarmNotificationAndNote() = runTest {
        reminders().delete("mine")
        assertEquals(listOf("done", "other"), ids())
        assertFalse(voice(note).exists())
        assertTrue(voice(keptNote).exists())
        verify { alarms.cancel(pending) }
        verify { notifications.cancel("revision-buddy:mine", 0) }
    }

    @Test fun completedRevisionsCanBeDeleted() = runTest {
        reminders().delete("done")
        assertEquals(listOf("mine", "other"), ids())
        assertFalse(voice(keptNote).exists())
    }

    @Test fun anotherAccountsRevisionIsLeftAlone() = runTest {
        reminders().delete("other")
        assertEquals(listOf("mine", "done", "other"), ids())
    }
}
