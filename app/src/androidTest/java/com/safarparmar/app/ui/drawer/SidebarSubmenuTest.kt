package com.safarparmar.app.ui.drawer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.safarparmar.app.R
import com.safarparmar.app.ui.navigation.Routes
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SidebarSubmenuTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun label(id: Int) = context.getString(id)

    @Test fun homeStartsDirectlyBelowProfileHeader() {
        val userName = "Safar Test User"
        compose.setContent {
            MaterialTheme {
                SafarDrawer(Routes.HOME, false, false, false, userName = userName,
                    onNavigate = {}, onToggleDarkTheme = {}, onCloseDrawer = {})
            }
        }

        val profile = compose.onNodeWithText(userName).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val home = compose.onNodeWithText(label(R.string.nav_home)).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val gap = with(compose.density) { (home.top - profile.bottom).toDp() }
        assertTrue("Home should follow the profile header closely, was $gap", gap in 0.dp..36.dp)
    }

    @Test fun studyOpensInPlaceAndFeatureSelectionNavigatesAndClosesDrawer() {
        val navigated = mutableListOf<String>()
        var closed = 0
        compose.setContent {
            MaterialTheme {
                SafarDrawer(Routes.HOME, false, false, false,
                    onNavigate = { navigated += it }, onToggleDarkTheme = {}, onCloseDrawer = { closed++ })
            }
        }
        val study = sidebarAreas().first { it.route == Routes.STUDY_HUB }
        val anchor = compose.onNodeWithText(label(study.title))
        val anchorY = anchor.fetchSemanticsNode().boundsInRoot.center.y
        anchor.performClick()
        val option = compose.onNodeWithText(label(study.items.first().labelRes)).assertIsDisplayed()
        assertTrue("Upper category must open downward", option.fetchSemanticsNode().boundsInRoot.center.y > anchorY)
        compose.runOnIdle {
            assertEquals(emptyList<String>(), navigated)
            assertEquals(0, closed)
        }
        val feature = study.items.first { it.route == Routes.EKAGRA }
        compose.onNodeWithText(label(feature.labelRes)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(label(feature.labelRes)).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf(Routes.EKAGRA), navigated)
            assertEquals(1, closed)
        }
    }

    @Test fun backDismissesCategoryWithoutNavigatingOrClosingDrawer() {
        var navigations = 0
        var closed = 0
        compose.setContent {
            MaterialTheme {
                SafarDrawer(Routes.HOME, false, false, true,
                    onNavigate = { navigations++ }, onToggleDarkTheme = {}, onCloseDrawer = { closed++ })
            }
        }
        sidebarAreas().filter { it.items.isNotEmpty() }.forEach { area ->
            val anchor = compose.onNodeWithText(label(area.title)).performScrollTo()
            val anchorY = anchor.fetchSemanticsNode().boundsInRoot.center.y
            anchor.performClick()
            val option = compose.onNodeWithText(label(area.items.first().labelRes)).assertIsDisplayed()
            if (area.route == Routes.PROGRESS_HUB) {
                assertTrue("Lower category must open upward", option.fetchSemanticsNode().boundsInRoot.center.y < anchorY)
            }
            InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            compose.waitForIdle()
            compose.onNodeWithText(label(area.items.first().labelRes)).assertDoesNotExist()
        }
        compose.runOnIdle {
            assertEquals(0, navigations)
            assertEquals(0, closed)
        }
    }

    @Test fun coursesIsAStandaloneDestinationAfterAnalytics() {
        val navigated = mutableListOf<String>()
        var closed = 0
        compose.setContent {
            MaterialTheme {
                SafarDrawer(Routes.HOME, false, false, false,
                    onNavigate = { navigated += it }, onToggleDarkTheme = {}, onCloseDrawer = { closed++ })
            }
        }

        val coursesLabel = label(R.string.dhyan_courses_label)
        val wellbeingLabel = label(R.string.sidebar_section_wellbeing)
        compose.onNodeWithText(wellbeingLabel).performScrollTo().performClick()
        compose.onNodeWithText(coursesLabel).assertExists()
        compose.onNode(hasText(coursesLabel) and hasAnyAncestor(isPopup()))
            .assertDoesNotExist()
        InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(
            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        compose.waitForIdle()

        val analytics = compose.onNodeWithText(label(R.string.sidebar_progress)).performScrollTo()
        val courses = compose.onNodeWithText(coursesLabel).performScrollTo().assertIsDisplayed()
        val settings = compose.onNodeWithText(label(R.string.profile_section_settings))
        val coursesY = courses.fetchSemanticsNode().boundsInRoot.center.y
        assertTrue(analytics.fetchSemanticsNode().boundsInRoot.center.y < coursesY)
        assertTrue(settings.fetchSemanticsNode().boundsInRoot.center.y > coursesY)
        courses.performClick()
        compose.runOnIdle {
            assertEquals(listOf(Routes.COURSES), navigated)
            assertEquals(1, closed)
            assertEquals(Routes.COURSES, selectedSidebarArea(Routes.COURSES))
        }
    }

    @Test fun compactDarkRailOpensStudyOptionsAndNavigatesDirectly() {
        val navigated = mutableListOf<String>()
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize()) {
                    SafarNavigationRail(Routes.HOME, true, { navigated += it }, {},
                        isExpanded = false, onExpandedChange = {})
                }
            }
        }
        val study = sidebarAreas().first { it.route == Routes.STUDY_HUB }
        compose.onNodeWithText(label(study.title)).performClick()
        val feature = study.items.first { it.route == Routes.HABIT_TRACKER }
        compose.onNodeWithText(label(feature.labelRes)).assertIsDisplayed()
        compose.onNodeWithText(label(feature.labelRes)).performClick()
        compose.runOnIdle { assertEquals(listOf(Routes.HABIT_TRACKER), navigated) }
    }
}
