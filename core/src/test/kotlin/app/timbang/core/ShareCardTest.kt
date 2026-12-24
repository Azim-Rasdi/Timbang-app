package app.timbang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Invented numbers only. */
class ShareCardTest {
    private val start = LocalDate.of(2027, 1, 1)
    private val lose = Goal(start, 95.0, 80.0, LocalDate.of(2027, 7, 1))
    private val gain = Goal(start, 50.0, 65.0, LocalDate.of(2027, 7, 1))

    private fun card(goal: Goal, avg: Double, days: Long, lang: ShareCard.Lang, weight: Boolean = false) =
        ShareCard.of(goal, avg, Progress.milestones(goal, avg), start.plusDays(days), lang, weight)!!

    @Test fun englishMilestone() {
        val c = card(lose, 88.8, 63, ShareCard.Lang.EN)
        assertEquals("MILESTONE 4 OF 10", c.eyebrow)
        assertEquals("−6.2 kg", c.big)
        assertEquals("since I started · 9 weeks", c.sub)
        assertEquals("41% of goal done", c.progress)
        assertEquals("4 / 10", c.count)
        assertEquals(4, c.done)
        assertEquals("Next milestone: −7.5 kg", c.panel)
        assertEquals("Tracked with Timbang · free weight-tracking app", c.footer)
        assertEquals("tinyurl.com/timbang-apk", c.link)
        assertNull(c.weightLine)
        assertEquals(
            "Milestone 4 of 10 on my weight goal: −6.2 kg so far 💪 Tracked with Timbang, a free weight-tracking app: tinyurl.com/timbang-apk",
            c.caption,
        )
    }

    @Test fun malayMilestone() {
        val c = card(lose, 88.8, 63, ShareCard.Lang.MS)
        assertEquals("PENURUNAN 4 DARIPADA 10", c.eyebrow)
        assertEquals("dalam masa 9 minggu", c.sub)
        assertEquals("41% sasaran dicapai", c.progress)
        assertEquals("Penurunan seterusnya: −7.5 kg", c.panel)
        assertEquals("Direkod dengan Timbang · aplikasi penimbang berat badan percuma", c.footer)
        assertEquals(
            "Penurunan 4 daripada 10 untuk sasaran berat badan saya: −6.2 kg setakat ini 💪 " +
                "Direkod dengan Timbang, aplikasi penimbang berat badan percuma: tinyurl.com/timbang-apk",
            c.caption,
        )
    }

    @Test fun gainingSaysKenaikanAndPlus() {
        val c = card(gain, 56.2, 63, ShareCard.Lang.MS)
        assertEquals("KENAIKAN 4 DARIPADA 10", c.eyebrow)
        assertEquals("+6.2 kg", c.big)
        assertEquals("Kenaikan seterusnya: +7.5 kg", c.panel)
        assertEquals("Next milestone: +7.5 kg", card(gain, 56.2, 63, ShareCard.Lang.EN).panel)
    }

    @Test fun goalReached() {
        val en = card(lose, 80.0, 151, ShareCard.Lang.EN)
        assertEquals("GOAL REACHED", en.eyebrow)
        assertEquals("−15.0 kg", en.big)
        assertEquals("in 5 months", en.sub)
        assertEquals("100% of goal done", en.progress)
        assertEquals("All 10 milestones done", en.panel)
        assertEquals(
            "Weight goal reached! −15.0 kg in 5 months 🎉 Tracked with Timbang, a free weight-tracking app: tinyurl.com/timbang-apk",
            en.caption,
        )
        val ms = card(lose, 80.0, 151, ShareCard.Lang.MS)
        assertEquals("SASARAN TERCAPAI", ms.eyebrow)
        assertEquals("dalam masa 5 bulan", ms.sub)
        assertEquals("Kesemua 10 penurunan selesai", ms.panel)
        assertEquals(
            "Sasaran berat badan tercapai! −15.0 kg dalam masa 5 bulan 🎉 " +
                "Direkod dengan Timbang, aplikasi penimbang berat badan percuma: tinyurl.com/timbang-apk",
            ms.caption,
        )
        assertEquals("Kesemua 10 kenaikan selesai", card(gain, 65.0, 151, ShareCard.Lang.MS).panel)
    }

    @Test fun durationsInDaysWeeksAndMonths() {
        assertEquals("since I started · 1 day", card(lose, 93.4, 1, ShareCard.Lang.EN).sub)
        assertEquals("since I started · 13 days", card(lose, 93.4, 13, ShareCard.Lang.EN).sub)
        assertEquals("since I started · 2 weeks", card(lose, 93.4, 14, ShareCard.Lang.EN).sub)
        assertEquals("since I started · 12 weeks", card(lose, 93.4, 90, ShareCard.Lang.EN).sub)
        assertEquals("since I started · 3 months", card(lose, 93.4, 91, ShareCard.Lang.EN).sub)
        assertEquals("since I started · 7 days", card(lose, 93.4, 7, ShareCard.Lang.EN).sub)
        assertEquals("dalam masa 13 hari", card(lose, 93.4, 13, ShareCard.Lang.MS).sub)
    }

    @Test fun weightOnlyWhenAskedFor() {
        assertEquals("95.0 → 88.8 kg", card(lose, 88.8, 63, ShareCard.Lang.EN, weight = true).weightLine)
    }

    @Test fun nothingToShareBeforeTheFirstMilestone() {
        assertNull(ShareCard.of(lose, 94.0, Progress.milestones(lose, 94.0), start.plusDays(10), ShareCard.Lang.EN, false))
    }
}
