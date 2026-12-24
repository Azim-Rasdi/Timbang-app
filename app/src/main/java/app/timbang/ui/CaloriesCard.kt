package app.timbang.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.timbang.core.Activity
import app.timbang.core.CaloriePlan
import app.timbang.core.Calories
import app.timbang.core.Pace
import app.timbang.core.Person
import java.util.Locale
import kotlin.math.roundToInt

/** "1,840" — calories rounded to the nearest 10. */
fun kcal(v: Double): String = String.format(Locale.ENGLISH, "%,d", (v / 10).roundToInt() * 10)

/** The four activity levels as radio rows, with a hint under each. */
@Composable
fun ActivityChoices(selected: Activity?, onPick: (Activity) -> Unit) {
    Column {
        Activity.entries.forEach { a ->
            Row(
                Modifier.fillMaxWidth().selectable(a == selected, role = Role.RadioButton) { onPick(a) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = a == selected, onClick = null)
                Column(Modifier.padding(start = 8.dp)) {
                    Text(a.label)
                    Small(a.hint)
                }
            }
        }
    }
}

/**
 * Daily calorie suggestion for [person]. [plan] is [CaloriePlan.of]; [hasGoal] shows the "By goal date" pace.
 * Changes go through [onSave] (activity and pace are kept on the person, so they are in the backup).
 */
@Composable
fun CaloriesCard(person: Person, plan: CaloriePlan?, hasGoal: Boolean, stepsSuggest: Activity? = null, onSave: (Person) -> Unit) {
    if (plan == null) return
    var picking by rememberSaveable { mutableStateOf(false) }
    Section("Calories") {
        when (plan) {
            CaloriePlan.NeedsActivity -> {
                Text("Get a daily calorie target from your BMR.")
                TextButton(onClick = { picking = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("Set activity level")
                }
            }
            CaloriePlan.NeedsDetails -> Small(
                "Add ${person.name}'s height, birth date and sex in Settings › People, or weigh in barefoot, to get a calorie target.",
            )
            is CaloriePlan.Ready -> Ready(person, plan, hasGoal, stepsSuggest, onPick = { onSave(person.copy(pace = it)) }, onChangeActivity = { picking = true })
        }
        Small("Estimate only, not medical advice. Check with a doctor if pregnant, diabetic or on medication.")
    }
    if (picking) {
        var chosen by rememberSaveable { mutableStateOf(person.activity) }
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("How active is ${person.name}?") },
            text = { ActivityChoices(chosen) { chosen = it } },
            confirmButton = {
                TextButton(enabled = chosen != null, onClick = { onSave(person.copy(activity = chosen)); picking = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Ready(person: Person, plan: CaloriePlan.Ready, hasGoal: Boolean, stepsSuggest: Activity?, onPick: (Pace) -> Unit, onChangeActivity: () -> Unit) {
    val t = plan.target
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pace.entries.filter { it != Pace.GOAL || hasGoal }.forEach { p ->
            FilterChip(selected = plan.pace == p, onClick = { onPick(p) }, label = { Text(p.label) })
        }
    }
    Small("Eat about")
    Stat("${kcal(t.kcal)} kcal/day")
    Text(
        if (t.deficit < 1) "Your daily burn — no deficit" else "≈ ${kg(t.kgPerWeek, 2)} kg a week (−${kcal(t.deficit)} kcal a day)",
        fontWeight = FontWeight.Medium, color = Teal,
    )
    when (t.limit) {
        Calories.Limit.MAX_RATE -> Text("Capped at 1% of body weight a week; the goal date needs faster.", color = Orange, fontSize = 13.sp)
        Calories.Limit.BMR -> Text("Kept at your BMR: eating less than that isn't advised.", color = Orange, fontSize = 13.sp)
        Calories.Limit.FLOOR -> Text("Kept at the safe minimum of ${kcal(if (person.sex == app.timbang.core.Sex.FEMALE) Calories.FLOOR_FEMALE else Calories.FLOOR_MALE)} kcal; more activity helps more than eating less.", color = Orange, fontSize = 13.sp)
        null -> {}
    }
    val from = if (plan.method == Calories.Method.LEAN_MASS) "lean mass" else "height, age and sex"
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Small(
            "Daily burn ≈ ${kcal(t.tdee)} kcal: BMR ${kcal(t.bmr)} (from $from) × ${person.activity?.label}" +
                (if (stepsSuggest != null && stepsSuggest != person.activity) " (steps suggest ${stepsSuggest.label})" else ""),
            Modifier.weight(1f),
        )
        TextButton(onClick = onChangeActivity) { Text("Change") }
    }
    plan.trendDeficit?.let { actual ->
        MintPanel(Modifier.padding(vertical = 6.dp)) {
            Text(
                if (actual >= 0) "Last 3 weeks your trend shows ≈ ${kcal(actual)} kcal/day under your burn."
                else "Last 3 weeks your trend shows ≈ ${kcal(-actual)} kcal/day over your burn.",
                fontSize = 13.sp,
            )
        }
    }
}
