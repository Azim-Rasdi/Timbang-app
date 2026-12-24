package app.timbang.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.timbang.core.Person
import app.timbang.core.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Invented people only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AddWeightDialogTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("Asia/Kuala_Lumpur")
    private val now = LocalDateTime.of(2027, 2, 15, 7, 30)
    private val me = Person("me", "Owner", Sex.MALE, LocalDate.of(1990, 1, 1), 175.0, true, null)
    private val kid = Person("kid", "Child", Sex.FEMALE, LocalDate.of(2015, 1, 1), 140.0, false, null)

    private data class Saved(val personId: String?, val millis: Long, val kg: Double)

    private fun show(onSave: (Saved) -> Unit) = compose.setContent {
        AddWeightDialog(
            people = listOf(me, kid), personId = "kid", lastKg = mapOf("me" to 90.0, "kid" to 35.0),
            now = now, zone = zone, onSave = { p, t, kg -> onSave(Saved(p, t, kg)) }, onDismiss = {},
        )
    }

    @Test fun savesTheTypedWeightForTheSelectedPersonNow() {
        var saved: Saved? = null
        show { saved = it }
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithTag("weight").performTextInput("35,6")
        compose.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals(Saved("kid", now.atZone(zone).toInstant().toEpochMilli(), 35.6), saved)
    }

    @Test fun nonsenseCannotBeSaved() {
        show { }
        compose.onNodeWithTag("weight").performTextInput("abc")
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test fun aFarOffWeightAsksBeforeSaving() {
        var saved: Saved? = null
        show { saved = it }
        compose.onNodeWithTag("weight").performTextInput("53.0")
        compose.onNodeWithText("Save").performClick()
        assertNull(saved)
        compose.onNodeWithText("Save anyway").performClick()
        assertEquals(53.0, saved!!.kg, 0.0)
    }

    @Test fun anotherPersonCanBeChosen() {
        var saved: Saved? = null
        show { saved = it }
        compose.onNodeWithText("Child ▾").performClick()
        compose.onNodeWithText("Owner").performClick()
        compose.onNodeWithTag("weight").performTextInput("89.5")
        compose.onNodeWithText("Save").performClick()
        assertEquals("me", saved!!.personId)
    }
}
