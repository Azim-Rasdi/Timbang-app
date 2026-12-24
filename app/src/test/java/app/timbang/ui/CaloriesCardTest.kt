package app.timbang.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.timbang.core.Activity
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

/** Invented people only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CaloriesCardTest {
    @get:Rule val compose = createComposeRule()

    private val me = Person("me", "Owner", Sex.MALE, LocalDate.of(1990, 1, 1), 175.0, true, null, Activity.MODERATE, Pace.STEADY)

    private fun ready(limit: Calories.Limit? = null) = CaloriePlan.Ready(
        Calories.Target(bmr = 1800.0, tdee = 2790.0, kcal = 2240.0, deficit = 550.0, kgPerWeek = 0.5, limit = limit),
        Calories.Method.HEIGHT_AGE, 90.0, Pace.STEADY, trendDeficit = 330.0,
    )

    @Test fun choosingAnActivityLevelSavesIt() {
        var saved: Person? = null
        compose.setContent { CaloriesCard(me.copy(activity = null), CaloriePlan.NeedsActivity, false) { saved = it } }
        compose.onNodeWithText("Set activity level").performClick()
        compose.onNodeWithText("Moderate").performClick()
        compose.onNodeWithText("Save").performClick()
        assertEquals(Activity.MODERATE, saved!!.activity)
    }

    @Test fun showsTheTargetTheBurnAndTheTrend() {
        compose.setContent { CaloriesCard(me, ready(), false) {} }
        compose.onNodeWithText("2,240 kcal/day").assertExists()
        compose.onNodeWithText("≈ 0.50 kg a week (−550 kcal a day)").assertExists()
        compose.onNodeWithText("Daily burn ≈ 2,790 kcal: BMR 1,800 (from height, age and sex) × Moderate").assertExists()
        compose.onNodeWithText("Last 3 weeks your trend shows ≈ 330 kcal/day under your burn.").assertExists()
        compose.onNodeWithText("By goal date").assertDoesNotExist()
    }

    @Test fun tappingAPaceSavesIt() {
        var saved: Person? = null
        compose.setContent { CaloriesCard(me, ready(), hasGoal = true) { saved = it } }
        compose.onNodeWithText("By goal date").assertExists()
        compose.onNodeWithText("Gentle").performClick()
        assertEquals(Pace.GENTLE, saved!!.pace)
    }

    @Test fun saysWhenASafetyLimitApplies() {
        compose.setContent { CaloriesCard(me, ready(Calories.Limit.BMR), false) {} }
        compose.onNodeWithText("Kept at your BMR: eating less than that isn't advised.").assertExists()
    }

    @Test fun missingDetailsSaysWhatToAdd() {
        compose.setContent { CaloriesCard(me, CaloriePlan.NeedsDetails, false) {} }
        compose.onNodeWithText("Add Owner's height, birth date and sex in Settings › People, or weigh in barefoot, to get a calorie target.").assertExists()
    }

    @Test fun editingAPersonKeepsActivityAndPace() {
        var saved: Person? = null
        compose.setContent { PersonEditor(me.copy(pace = Pace.GENTLE), onSave = { saved = it }, onDismiss = {}) }
        compose.onNodeWithText("Light").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        assertEquals(Activity.LIGHT, saved!!.activity)
        assertEquals(Pace.GENTLE, saved!!.pace)
    }
}
