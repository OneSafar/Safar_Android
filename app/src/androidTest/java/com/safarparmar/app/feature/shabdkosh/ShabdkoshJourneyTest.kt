package com.safarparmar.app.feature.shabdkosh

import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.safarparmar.app.R
import com.safarparmar.app.ui.components.sharing.SafarStory
import com.safarparmar.app.ui.components.sharing.SafarStoryImage
import com.safarparmar.app.ui.dashboard.DashboardUiState
import com.safarparmar.app.ui.home.AllToolsSheet
import com.safarparmar.app.ui.home.HomeScreenTabletDashboard
import com.safarparmar.app.ui.home.PlumPhoneHome
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.ui.theme.SafarTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class ShabdkoshJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun homeWordsStayShareableAfterAnUnconfirmedVoteAndRetryRecordsOnce() {
        val api = TestApi()
        val model = ShabdkoshViewModel(api)
        var shared: ShabdkoshWord? = null
        compose.setContent {
            SafarTheme(darkTheme = true) {
                var open by remember { mutableStateOf(false) }
                var showTools by remember { mutableStateOf(false) }
                PlumPhoneHome(
                    isDarkTheme = true,
                    onNavigate = { if (it == SHABDKOSH_TOOL) open = true },
                    onMenu = {},
                    autoRotateCarousels = false,
                    onAllTools = { showTools = true },
                    actions = {},
                )
                if (showTools) AllToolsSheet(
                    onDismiss = { showTools = false },
                    onNavigate = { route -> showTools = false; open = route == SHABDKOSH_TOOL },
                )
                if (open) ShabdkoshSheet(onDismiss = { open = false }, onPostInMehfil = { shared = it }, viewModel = model)
            }
        }
        if (compose.onAllNodesWithText("Shabdkosh").fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithText("Your tools").performClick()
            compose.onNodeWithTag("home-all-tools-list").performScrollToNode(hasText("Shabdkosh"))
        }
        compose.onNodeWithText("Shabdkosh").performClick()
        compose.onNodeWithText("128 of 352 votes").assertExists()
        compose.onNodeWithText("Concise").performScrollTo().performClick()
        compose.onNodeWithText("Vote for Concise").performScrollTo().performClick()
        compose.onNodeWithText("Couldn’t confirm your vote. Tap again to retry.").assertExists()
        compose.onNodeWithText("Share with a friend").performScrollTo().performClick()
        compose.onNodeWithText("Post in Mehfil").performClick()
        compose.runOnIdle { assertEquals(api.words[0], shared) }
        Espresso.pressBack()
        compose.onNodeWithText("Vote for Concise").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("You voted for Concise").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("You voted for Concise").assertExists()
        compose.runOnIdle { assertEquals(2, api.attempts) }
    }

    @Test fun wideHomeAndItsToolsDirectoryExposeShabdkoshWithLargeText() {
        var opened: String? = null
        compose.setContent {
            SafarTheme(darkTheme = false) {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1.35f)) {
                    var showTools by remember { mutableStateOf(false) }
                    HomeScreenTabletDashboard(
                        dashboardUiState = DashboardUiState(),
                        isDarkTheme = false,
                        onNavigate = { opened = it },
                        onToggleGoal = {},
                        onRefresh = {},
                        userName = "Student",
                        userAvatar = null,
                        unreadNotifications = 0,
                        onOpenAnnouncements = {},
                        dataStore = null,
                        onAllTools = { showTools = true },
                    )
                    if (showTools) AllToolsSheet(
                        onDismiss = { showTools = false },
                        onNavigate = { route -> opened = route; showTools = false },
                    )
                }
            }
        }
        compose.onNodeWithText("All tools").performClick()
        compose.onNodeWithTag("home-all-tools-list").performScrollToNode(hasText("Shabdkosh"))
        compose.onNodeWithText("Shabdkosh").performClick()
        compose.runOnIdle { assertEquals(SHABDKOSH_TOOL, opened) }
        compose.onNodeWithText("All tools").performClick()
        compose.onNodeWithTag("home-all-tools-list").performScrollToNode(hasText("Leaderboard"))
        compose.onNodeWithText("Leaderboard").performClick()
        compose.runOnIdle { assertEquals(Routes.LEADERBOARD, opened) }
    }

    @Test fun exportsARealPngAtStorySizeAndSavesItToGallery() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = SafarStoryImage.render(context, SafarStory(
            heading = "Shabdkosh", title = "Concise", subtitle = "Clear and brief.",
            detail = "Keep your answer concise.", artwork = R.drawable.home_royal_shabdkosh,
        ))
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        assertEquals("image/png", options.outMimeType)
        assertEquals(1080, options.outWidth)
        assertEquals(1920, options.outHeight)
        if (Build.VERSION.SDK_INT >= 29) {
            SafarStoryImage.saveToGallery(context, file)
            val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val resolver = context.contentResolver
            val query = "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.RELATIVE_PATH} = ?"
            val saved = resolver.query(
                images,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.IS_PENDING),
                query,
                arrayOf(file.name, "Pictures/Safar/"),
                null,
            )
            val uri = saved?.use { cursor ->
                check(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(1))
                android.content.ContentUris.withAppendedId(images, cursor.getLong(0))
            }
            checkNotNull(uri)
            try {
                val length = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                assertTrue(length > 0L)
            } finally {
                resolver.delete(uri, null, null)
            }
        }
    }

    private class TestApi : ShabdkoshApi {
        val words = listOf(
            ShabdkoshWord("concise", "Concise", "Clear and brief.", "Keep your answer concise."),
            ShabdkoshWord("resilient", "Resilient", "Able to recover.", "She stayed resilient."),
            ShabdkoshWord("candid", "Candid", "Honest and direct.", "She gave candid feedback."),
        )
        var attempts = 0
            private set

        override suspend fun today() = Response.success(ShabdkoshDay(
            date = "2026-11-22", closesAt = "2026-11-22T18:30:00Z", serverTime = "2026-11-22T12:00:00Z",
            words = words, votedWordId = null,
            yesterday = ShabdkoshResult(words = listOf(words[1]), winningVotes = 128, totalVotes = 352, yourPickWon = true),
        ))

        override suspend fun vote(request: ShabdkoshVoteRequest): Response<ShabdkoshVote> {
            if (attempts++ == 0) throw IOException("Response unavailable")
            return Response.success(ShabdkoshVote(request.wordId))
        }
    }
}
