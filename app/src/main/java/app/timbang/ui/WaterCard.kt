package app.timbang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.timbang.core.Water
import app.timbang.core.WaterSummary
import java.util.Locale

/** Health Connect state for water: not on this phone, not allowed yet, or writing. */
enum class WaterHc { UNAVAILABLE, NEEDS_PERMISSION, ON }

/** Litres: one decimal for whole tenths (3.0), two otherwise (0.75). */
fun litres(ml: Int): String = String.format(Locale.US, if (ml % 100 == 0) "%.1f" else "%.2f", ml / 1000.0)

/** Today's drinking water against the goal, quick buttons, the last 7 days and the run of days at the goal. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterCard(
    summary: WaterSummary,
    canUndo: Boolean,
    hc: WaterHc,
    onAdd: (Int) -> Unit,
    onUndo: () -> Unit,
    onAllowHc: () -> Unit,
    lastUndoMl: Int? = null,
    lastUndoTime: String? = null,
) {
    var other by rememberSaveable { mutableStateOf(false) }
    Section("Water", collapsible = true) {
        val goal = summary.goalMl
        Stat(if (goal != null) "${litres(summary.todayMl)} / ${litres(goal)} L" else "${litres(summary.todayMl)} L")
        if (goal != null) {
            LinearProgressIndicator(
                progress = { (summary.todayMl.toFloat() / goal).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 4.dp),
                color = Teal, trackColor = Mint, drawStopIndicator = {},
            )
            Small(
                when {
                    summary.todayMl >= goal -> "Goal reached today ✓"
                    else -> "${litres(goal - summary.todayMl)} L to go"
                } + if (summary.streak > 0) " · ${summary.streak} ${if (summary.streak == 1) "day" else "days"} in a row" else "",
            )
        } else {
            Small("Weigh in or set a water goal in your profile to see a daily goal.")
        }
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Water.QUICK_ML.forEach { ml -> OutlinedButton(onClick = { onAdd(ml) }) { Text("+$ml ml") } }
            TextButton(onClick = { other = true }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Other…") }
        }
        if (canUndo) {
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val lastLabel = when {
                    lastUndoMl != null && lastUndoTime != null -> "Last: $lastUndoMl ml · $lastUndoTime"
                    lastUndoMl != null -> "Last: $lastUndoMl ml"
                    else -> "Remove last drink"
                }
                Small(lastLabel, Modifier.weight(1f))
                TextButton(
                    onClick = onUndo,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.testTag("water-undo").semantics {
                        contentDescription = if (lastUndoMl != null) "Delete last drink, $lastUndoMl ml" else "Delete last drink"
                    },
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Delete last", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        WaterBars(summary, Modifier.fillMaxWidth().height(44.dp).padding(top = 8.dp))
        when (hc) {
            WaterHc.NEEDS_PERMISSION -> Row(verticalAlignment = Alignment.CenterVertically) {
                Small("Save drinks to Health Connect too?", Modifier.weight(1f))
                TextButton(onClick = onAllowHc) { Text("Allow") }
            }
            WaterHc.ON -> Small("Saved to Health Connect.")
            WaterHc.UNAVAILABLE -> {}
        }
    }
    if (other) OtherAmount(onAdd = { onAdd(it); other = false }, onDismiss = { other = false })
}

@Composable
private fun OtherAmount(onAdd: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val ml = text.trim().toIntOrNull()?.takeIf { it in 1..3000 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add water") },
        text = {
            OutlinedTextField(
                text, { text = it }, label = { Text("Amount (ml)") }, singleLine = true,
                isError = text.isNotBlank() && ml == null,
                supportingText = { if (text.isNotBlank() && ml == null) Text("Enter 1 to 3,000 ml") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("water-ml"),
            )
        },
        confirmButton = { TextButton(enabled = ml != null, onClick = { ml?.let(onAdd) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Asked once, when another app already logs water in Health Connect. No turns water tracking off. */
@Composable
fun WaterQuestion(onChoose: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Track water in Timbang?") },
        text = {
            Text(
                "Health Connect already has water logged by another app. Track water here too? " +
                    "Its drinks will be counted with yours. Choose Don't track to keep water out of Timbang; " +
                    "you can change this in Settings.",
            )
        },
        confirmButton = { TextButton(onClick = { onChoose(true) }) { Text("Track water") } },
        dismissButton = { TextButton(onClick = { onChoose(false) }) { Text("Don't track") } },
    )
}

/** The last 7 days as bars against a dashed goal line, today on the right. */
@Composable
private fun WaterBars(summary: WaterSummary, modifier: Modifier) {
    val teal = Teal
    val mint = Mint
    val line = Muted
    val goal = summary.goalMl
    val top = maxOf(summary.week.maxOf { it.ml }, goal ?: 0, 1).toFloat()
    val label = summary.week.joinToString { "${it.date.dayOfWeek.name.take(3).lowercase()} ${litres(it.ml)} L" }
    Canvas(modifier.semantics { contentDescription = "Water, last 7 days: $label" }) {
        val gap = 6.dp.toPx()
        val w = (size.width - gap * 6) / 7
        summary.week.forEachIndexed { i, bar ->
            val h = (bar.ml / top * size.height).coerceAtLeast(2.dp.toPx())
            val reached = goal != null && bar.ml >= goal
            drawRoundRect(if (reached) teal else mint, Offset(i * (w + gap), size.height - h), Size(w, h), CornerRadius(3.dp.toPx()))
        }
        if (goal != null) {
            val y = size.height - goal / top * size.height
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
        }
    }
}
