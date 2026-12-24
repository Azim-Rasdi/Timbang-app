package app.timbang.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.timbang.core.ManualEntry
import app.timbang.core.Person
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * "+ Add weight": type in a weight taken without the scale (gym, clinic, travelling).
 * Defaults to [personId] and [now]; asks once if the weight is far from that person's [lastKg].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWeightDialog(
    people: List<Person>,
    personId: String?,
    lastKg: Map<String, Double>,
    now: LocalDateTime,
    zone: ZoneId,
    onSave: (personId: String?, timeMillis: Long, kg: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var who by rememberSaveable { mutableStateOf(personId) }
    var date by rememberSaveable { mutableStateOf(now.toLocalDate()) }
    var time by rememberSaveable { mutableStateOf(now.toLocalTime().withSecond(0).withNano(0)) }
    var text by rememberSaveable { mutableStateOf("") }
    var checking by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }

    val kg = ManualEntry.parseKg(text)
    val at = LocalDateTime.of(date, time)
    val future = at.isAfter(now.plusMinutes(1))
    val name = people.firstOrNull { it.id == who }?.name ?: "Someone else"
    val last = who?.let(lastKg::get)
    fun save() {
        val w = kg ?: return
        onSave(who, at.atZone(zone).toInstant().toEpochMilli(), w)
    }

    if (checking && kg != null) {
        AlertDialog(
            onDismissRequest = { checking = false },
            title = { Text("Is ${kg(kg)} kg right?") },
            text = { Text("$name's last weight was ${kg(last)} kg, ${kg(kotlin.math.abs(kg - (last ?: kg)))} kg away.") },
            confirmButton = { TextButton(onClick = { checking = false; save() }) { Text("Save anyway") } },
            dismissButton = { TextButton(onClick = { checking = false }) { Text("Fix it") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add weight") },
        text = {
            Column {
                Box {
                    TextButton(onClick = { choosing = true }) { Text("$name ▾") }
                    DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                        people.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { who = p.id; choosing = false }) }
                        DropdownMenuItem(text = { Text("Someone else") }, onClick = { who = null; choosing = false })
                    }
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(7) }, singleLine = true,
                    label = { Text("Weight (kg)") },
                    isError = text.isNotBlank() && kg == null,
                    supportingText = { if (text.isNotBlank() && kg == null) Text("Between 20 and 300 kg") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("weight"),
                )
                DateField("Date", date, { if (it != null) date = it }, allowed = { !it.isAfter(now.toLocalDate()) })
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Text("Time  ${time.format(DateTimeFormatter.ofPattern("HH:mm"))}", Modifier.weight(1f))
                    TextButton(onClick = { pickingTime = true }) { Text("Change time") }
                }
                if (future) Text("That time hasn't happened yet.", color = Orange)
                Small("Typed-in weights count towards your trend and goal. Body composition needs a barefoot weigh-in on the scale.")
            }
        },
        confirmButton = {
            TextButton(
                enabled = kg != null && !future,
                onClick = { if (ManualEntry.looksOff(kg!!, last)) checking = true else save() },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (pickingTime) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val use24Hour = android.text.format.DateFormat.is24HourFormat(context)
        val picker = rememberTimePickerState(time.hour, time.minute, is24Hour = use24Hour)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            confirmButton = { TextButton(onClick = { time = LocalTime.of(picker.hour, picker.minute); pickingTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
            text = { TimePicker(picker) },
        )
    }
}
