package app.timbang.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The words on a milestone share picture and its caption, in English or Malay.
 * Shows kg lost (or gained), % of the goal and how long it took; the actual weight only when asked for.
 */
data class ShareCard(
    val eyebrow: String,
    val big: String,
    val sub: String,
    val weightLine: String?,
    val done: Int,
    val total: Int,
    val progress: String,
    val count: String,
    val panel: String,
    val footer: String,
    val link: String,
    val caption: String,
) {
    enum class Lang { EN, MS }

    companion object {
        const val LINK = "tinyurl.com/timbang-apk"

        /** Null before the first milestone: nothing to celebrate yet. */
        fun of(goal: Goal, avgKg: Double, m: Milestones, today: LocalDate, lang: Lang, showWeight: Boolean): ShareCard? {
            if (m.done < 1) return null
            val losing = goal.goalKg < goal.startKg
            val reached = m.nextKg == null
            val change = kgText(avgKg - goal.startKg)
            val span = goal.startKg - goal.goalKg
            val pct = if (span == 0.0) 100 else (((goal.startKg - avgKg) / span).coerceIn(0.0, 1.0) * 100).roundToInt()
            val time = duration(ChronoUnit.DAYS.between(goal.startDate, today).coerceAtLeast(1), lang)
            val next = m.nextKg?.let { kgText(it - goal.startKg) }
            val en = lang == Lang.EN
            val step = if (losing) "Penurunan" else "Kenaikan"
            val footer = if (en) "Tracked with Timbang · free weight-tracking app" else "Direkod dengan Timbang · aplikasi penimbang berat badan percuma"
            val tail = if (en) "Tracked with Timbang, a free weight-tracking app: $LINK"
            else "Direkod dengan Timbang, aplikasi penimbang berat badan percuma: $LINK"
            return ShareCard(
                eyebrow = when {
                    reached -> if (en) "GOAL REACHED" else "SASARAN TERCAPAI"
                    en -> "MILESTONE ${m.done} OF ${m.total}"
                    else -> "${step.uppercase(Locale.ROOT)} ${m.done} DARIPADA ${m.total}"
                },
                big = change,
                sub = when {
                    !en -> "dalam masa $time"
                    reached -> "in $time"
                    else -> "since I started · $time"
                },
                weightLine = if (showWeight) "${one(goal.startKg)} → ${one(avgKg)} kg" else null,
                done = m.done,
                total = m.total,
                progress = if (en) "$pct% of goal done" else "$pct% sasaran dicapai",
                count = "${m.done} / ${m.total}",
                panel = when {
                    reached && en -> "All ${m.total} milestones done"
                    reached -> "Kesemua ${m.total} ${step.lowercase(Locale.ROOT)} selesai"
                    en -> "Next milestone: $next"
                    else -> "$step seterusnya: $next"
                },
                footer = footer,
                link = LINK,
                caption = when {
                    reached && en -> "Weight goal reached! $change in $time 🎉 $tail"
                    reached -> "Sasaran berat badan tercapai! $change dalam masa $time 🎉 $tail"
                    en -> "Milestone ${m.done} of ${m.total} on my weight goal: $change so far 💪 $tail"
                    else -> "$step ${m.done} daripada ${m.total} untuk sasaran berat badan saya: $change setakat ini 💪 $tail"
                },
            )
        }

        private fun one(v: Double) = String.format(Locale.ROOT, "%.1f", v)

        /** "−6.2 kg" / "+6.2 kg", with a real minus sign. */
        private fun kgText(v: Double): String = (if (v < 0) "−" else "+") + one(abs(v)) + " kg"

        /** Days under 2 weeks, weeks under 13 weeks, then months. */
        private fun duration(days: Long, lang: Lang): String {
            val en = lang == Lang.EN
            fun n(count: Long, one: String, many: String, ms: String) = "$count " + if (!en) ms else if (count == 1L) one else many
            return when {
                days < 14 -> n(days, "day", "days", "hari")
                days < 91 -> n(days / 7, "week", "weeks", "minggu")
                else -> n(floor(days / 30.44 + 0.5).toLong(), "month", "months", "bulan")
            }
        }
    }
}
