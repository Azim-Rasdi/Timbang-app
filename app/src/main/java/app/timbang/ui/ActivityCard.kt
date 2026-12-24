package app.timbang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.timbang.core.Activity
import app.timbang.core.ActivityStats
import app.timbang.core.ActivitySummary
import java.util.Locale

private fun count(n: Number) = String.format(Locale.US, "%,d", n.toLong())

/**
 * The owner's steps and workouts from Health Connect (read-only), and the activity level they point to.
 * The suggestion is only applied when the person taps it ([onUse]). [summary] is null until access is given.
 */
@Composable
fun ActivityCard(summary: ActivitySummary?, canRead: Boolean, current: Activity?, onConnect: () -> Unit, onUse: (Activity) -> Unit) {
    Section("Activity", collapsible = true) {
        if (!canRead || summary == null) {
            Text("See your steps and workouts here, and get a suggested activity level for the calorie target.")
            Small("Read-only. Timbang never changes your step or workout data.")
            OutlinedButton(onClick = onConnect, modifier = Modifier.padding(top = 8.dp)) { Text("Connect Health Connect") }
            return@Section
        }
        if (!summary.hasData) {
            Small(
                "No steps or workouts in Health Connect yet. Turn on Health Connect sync in the app that counts your steps " +
                    "(Samsung Health, Fitbit, Mi Fitness, Google Fit…) and they'll show up here.",
            )
            return@Section
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column {
                Small("Steps a day · 7 days")
                Stat(summary.avgSteps7?.let(::count) ?: "–")
                val now = summary.avgSteps7
                val prev = summary.avgStepsPrev7
                if (now != null && prev != null) {
                    val diff = now - prev
                    Small((if (diff >= 0) "+" else "−") + count(kotlin.math.abs(diff)) + " vs last week")
                }
            }
            Column {
                Small("Today so far")
                Stat(summary.todaySteps?.let(::count) ?: "–")
            }
        }
        StepBars(summary, Modifier.fillMaxWidth().height(44.dp).padding(top = 8.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column {
                Small("Exercise · last 7 days")
                Stat("${summary.exerciseMinWeek} min")
            }
            summary.activeKcal7?.let {
                Column {
                    Small("Active calories")
                    Stat("≈ ${count(it)}/day")
                }
            }
        }
        if (summary.recentWorkouts.isNotEmpty()) Small("Latest: " + summary.recentWorkouts.take(3).joinToString(" · "))
        if (summary.activeKcal7 != null) Small("Active calories are your watch or phone's estimate.")
        Suggestion(summary, current, onUse)
    }
}

@Composable
private fun Suggestion(summary: ActivitySummary, current: Activity?, onUse: (Activity) -> Unit) {
    val s = summary.suggestion
    MintPanel(Modifier.padding(top = 10.dp)) {
        if (s == null) {
            Text("A suggested activity level needs ${ActivityStats.MIN_DAYS} days of steps in the last 2 weeks.", fontSize = 13.sp)
            return@MintPanel
        }
        val why = listOfNotNull(
            summary.stepsLevel?.let { "steps → ${it.label}" },
            summary.exerciseLevel?.let { "exercise → ${it.label}" },
        ).joinToString(", ")
        if (s == current) {
            Text("Your activity level (${s.label}) matches the last 2 weeks.", fontSize = 13.sp, color = Teal, fontWeight = FontWeight.Medium)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Last 2 weeks look ${s.label}", Modifier.weight(1f), fontSize = 13.sp, color = Teal, fontWeight = FontWeight.Medium)
                TextButton(onClick = { onUse(s) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Use ${s.label}") }
            }
        }
        Small(why)
    }
}

/** The last 7 days of steps as bars, today on the right. */
@Composable
private fun StepBars(summary: ActivitySummary, modifier: Modifier) {
    val teal = Teal
    val mint = Mint
    val max = (summary.week.maxOfOrNull { it.steps } ?: 0L).coerceAtLeast(1L).toFloat()
    val label = summary.week.joinToString { "${it.date.dayOfWeek.name.take(3).lowercase()} ${count(it.steps)}" }
    Canvas(modifier.semantics { contentDescription = "Steps, last 7 days: $label" }) {
        val gap = 6.dp.toPx()
        val w = (size.width - gap * 6) / 7
        summary.week.forEachIndexed { i, bar ->
            val h = (bar.steps / max * size.height).coerceAtLeast(2.dp.toPx())
            val color = if (bar.steps >= ActivityStats.MIN_STEPS) teal else mint
            drawRoundRect(color, Offset(i * (w + gap), size.height - h), Size(w, h), CornerRadius(3.dp.toPx()))
        }
    }
}
