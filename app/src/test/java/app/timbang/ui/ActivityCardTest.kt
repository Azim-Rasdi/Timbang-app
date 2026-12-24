package app.timbang.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.timbang.core.Activity
import app.timbang.core.ActivityDay
import app.timbang.core.ActivityStats
import app.timbang.core.CaloriePlan
import app.timbang.core.Calories
import app.timbang.core.Pace
import app.timbang.core.Person
import app.timbang.core.Sex
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Invented numbers only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ActivityCardTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2027, 3, 15)
    private val days = (0 until 14).map {
        ActivityDay(today.minusDays(it.toLong()), if (it < 7) 9000L else 6000L, if (it == 1) 32 else 0, 250.0, if (it == 1) listOf("Run 32 min") else emptyList())
    }
    private val summary = ActivityStats.summary(days, today)

    @Test fun withoutAccessItOffersToConnect() {
        var asked = false
        compose.setContent { ActivityCard(summary = null, canRead = false, current = null, onConnect = { asked = true }, onUse = {}) }
        compose.onNodeWithText("Connect Health Connect").performClick()
        assertEquals(true, asked)
    }

    @Test fun withAccessButNoDataItSaysWhereStepsComeFrom() {
        compose.setContent { ActivityCard(ActivityStats.summary(emptyList(), today), canRead = true, current = null, onConnect = {}, onUse = {}) }
        compose.onNodeWithText("Samsung Health", substring = true).assertExists()
    }

    @Test fun showsStepsWorkoutsAndAppliesTheSuggestionOnlyWhenTapped() {
        var used: Activity? = null
        compose.setContent { ActivityCard(summary, canRead = true, current = Activity.LIGHT, onConnect = {}, onUse = { used = it }) }
        compose.onNodeWithText("8,571").assertExists()
        compose.onNodeWithText("+2,571 vs last week", substring = true).assertExists()
        compose.onNodeWithText("Run 32 min", substring = true).assertExists()
        compose.onNodeWithText("estimate", substring = true).assertExists()
        assertEquals(null, used)
        compose.onNodeWithText("Use Moderate").performClick()
        assertEquals(Activity.MODERATE, used)
    }

    @Test fun noButtonWhenTheLevelAlreadyMatches() {
        compose.setContent { ActivityCard(summary, canRead = true, current = Activity.MODERATE, onConnect = {}, onUse = {}) }
        compose.onNodeWithText("Use Moderate").assertDoesNotExist()
        compose.onNodeWithText("matches", substring = true).assertExists()
    }

    @Test fun calorieCardMentionsWhatStepsSuggest() {
        val me = Person("me", "Owner", Sex.MALE, LocalDate.of(1990, 1, 1), 175.0, true, null, Activity.LIGHT, Pace.STEADY)
        val plan = CaloriePlan.Ready(
            Calories.Target(bmr = 1800.0, tdee = 2475.0, kcal = 1925.0, deficit = 550.0, kgPerWeek = 0.5, limit = null),
            Calories.Method.HEIGHT_AGE, 90.0, Pace.STEADY, trendDeficit = null,
        )
        compose.setContent { CaloriesCard(me, plan, hasGoal = false, stepsSuggest = Activity.MODERATE, onSave = {}) }
        compose.onNodeWithText("steps suggest Moderate", substring = true).assertExists()
    }
}
