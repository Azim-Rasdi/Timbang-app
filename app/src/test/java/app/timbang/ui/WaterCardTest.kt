package app.timbang.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.timbang.core.Person
import app.timbang.core.Sex
import app.timbang.core.Water
import app.timbang.core.WaterEntry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

/** Invented numbers only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class WaterCardTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2027, 3, 15)
    private fun drink(daysAgo: Long, ml: Int) =
        WaterEntry("w$daysAgo-$ml", today.minusDays(daysAgo).atTime(10, 0).toInstant(ZoneOffset.ofHours(8)).toEpochMilli(), 8 * 3600, ml)
    private val summary = Water.summary(listOf(drink(0, 250), drink(0, 500), drink(1, 3000), drink(2, 3000)), 3000, today)

    @Test fun showsTodayAgainstTheGoalAndLogsDrinks() {
        val added = mutableListOf<Int>()
        var undone = false
        compose.setContent {
            WaterCard(
                summary, canUndo = true, hc = WaterHc.ON,
                onAdd = { added += it }, onUndo = { undone = true }, onAllowHc = {},
                lastUndoMl = 500, lastUndoTime = "10:00",
            )
        }
        compose.onNodeWithText("0.75 / 3.0 L").assertExists()
        compose.onNodeWithText("2 days in a row", substring = true).assertExists()
        compose.onNodeWithText("Last: 500 ml · 10:00").assertExists()
        compose.onNodeWithText("+250 ml").performClick()
        compose.onNodeWithText("+500 ml").performClick()
        compose.onNodeWithText("Delete last").performClick()
        assertEquals(listOf(250, 500), added)
        assertEquals(true, undone)
    }

    @Test fun hidesDeleteLastWhenNothingToRemove() {
        compose.setContent {
            WaterCard(summary, canUndo = false, hc = WaterHc.ON, onAdd = {}, onUndo = {}, onAllowHc = {})
        }
        compose.onNodeWithText("Delete last").assertDoesNotExist()
    }

    @Test fun offersHealthConnectWhenNotAllowed() {
        var asked = false
        compose.setContent { WaterCard(summary, canUndo = false, hc = WaterHc.NEEDS_PERMISSION, onAdd = {}, onUndo = {}, onAllowHc = { asked = true }) }
        compose.onNodeWithText("Allow").performClick()
        assertEquals(true, asked)
    }

    @Test fun askingWhetherToTrackWhenAnotherAppLogsWater() {
        var choice: Boolean? = null
        compose.setContent { WaterQuestion(onChoose = { choice = it }) }
        compose.onNodeWithText("another app", substring = true).assertExists()
        compose.onNodeWithText("Don't track").performClick()
        assertEquals(false, choice)
    }
}

/** Typing into a dialog only settles in Robolectric on its default screen, so these run without a screen size. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WaterEntryTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2027, 3, 15)
    private val summary = Water.summary(emptyList(), 3000, today)

    @Test fun anyAmountThroughOther() {
        val added = mutableListOf<Int>()
        compose.setContent { WaterCard(summary, canUndo = false, hc = WaterHc.ON, onAdd = { added += it }, onUndo = {}, onAllowHc = {}) }
        compose.onNodeWithText("Other…").performClick()
        compose.onNodeWithTag("water-ml").performTextInput("330")
        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf(330), added)
    }

    @Test fun ownerCanSetAWaterGoalInLitres() {
        val me = Person("me", "Owner", Sex.MALE, LocalDate.of(1990, 1, 1), 175.0, true, null)
        var saved: Person? = null
        compose.setContent { PersonEditor(me, onSave = { saved = it }, onDismiss = {}) }
        compose.onNodeWithTag("water-goal").performScrollTo().performTextInput("2.5")
        compose.onNodeWithText("Save").performClick()
        assertEquals(2500, saved!!.waterGoalMl)
    }
}
