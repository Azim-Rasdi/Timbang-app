package app.timbang.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.timbang.core.Goal
import app.timbang.core.Progress
import app.timbang.core.ShareCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Invented numbers only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ShareMilestoneTest {
    @get:Rule val compose = createComposeRule()

    private val start = LocalDate.of(2027, 1, 1)
    private val goal = Goal(start, 95.0, 80.0, LocalDate.of(2027, 7, 1))
    private val today = start.plusDays(63)
    private val m = Progress.milestones(goal, 88.8)

    @Test fun picturesArePortraitForStatusAndFeeds() {
        val card = ShareCard.of(goal, 88.8, m, today, ShareCard.Lang.MS, showWeight = true)!!
        val b = ShareImage.render(card)
        assertEquals(1080, b.width)
        assertEquals(1350, b.height)
    }

    @Test fun shareSendsThePictureAndTheCaption() {
        val uri = Uri.parse("content://app.timbang.files/export/timbang-share.png")
        val i = shareIntent(uri, "caption here")
        assertEquals(Intent.ACTION_SEND, i.action)
        assertEquals("image/png", i.type)
        assertEquals("caption here", i.getStringExtra(Intent.EXTRA_TEXT))
        @Suppress("DEPRECATION")
        assertEquals(uri, i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertTrue((i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    @Test fun previewSwitchesLanguageAndWeightBeforeSharing() {
        var shared: ShareCard? = null
        compose.setContent {
            ShareDialog(goal, 88.8, m, today, ShareCard.Lang.EN, onShare = { shared = it }, onDismiss = {})
        }
        compose.onNodeWithText("Milestone 4 of 10", substring = true).assertExists()
        compose.onNodeWithText("Bahasa Melayu").performClick()
        compose.onNodeWithText("Penurunan 4 daripada 10", substring = true).assertExists()
        compose.onNodeWithText("Show my weight").performClick()
        compose.onNodeWithText("Share").performClick()
        assertEquals("PENURUNAN 4 DARIPADA 10", shared!!.eyebrow)
        assertEquals("95.0 → 88.8 kg", shared!!.weightLine)
    }

    @Test fun weightIsHiddenUnlessSwitchedOn() {
        var shared: ShareCard? = null
        compose.setContent {
            ShareDialog(goal, 88.8, m, today, ShareCard.Lang.EN, onShare = { shared = it }, onDismiss = {})
        }
        compose.onNodeWithText("Share").performClick()
        assertNull(shared!!.weightLine)
    }
}
