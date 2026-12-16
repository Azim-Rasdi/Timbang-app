package app.timbang.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ThemeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changePillShowsDirectionAndSize() {
        compose.setContent {
            TimbangTheme(dark = true) {
                Column { ChangePill(-0.44); ChangePill(0.3); ChangePill(0.01); ChangePill(null) }
            }
        }
        compose.onNodeWithText("▼ 0.4 kg").assertExists()
        compose.onNodeWithText("▲ 0.3 kg").assertExists()
        compose.onNodeWithText("● 0.0 kg").assertExists()
        compose.onNodeWithText("–").assertExists()
    }

    @Test fun aCollapsedSectionOpensWhenTapped() {
        compose.setContent {
            TimbangTheme { Section("Monthly", collapsible = true, startOpen = false) { Text("Jan 2027") } }
        }
        compose.onNodeWithText("Jan 2027").assertDoesNotExist()
        compose.onNodeWithText("Show ▾").performClick()
        compose.onNodeWithText("Jan 2027").assertExists()
        compose.onNodeWithText("Hide ▴").assertExists()
    }
}
