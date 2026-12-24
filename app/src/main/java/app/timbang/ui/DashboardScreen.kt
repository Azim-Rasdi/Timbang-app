package app.timbang.ui

import app.timbang.core.Person
import app.timbang.core.Water
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import app.timbang.core.ActivitySummary
import app.timbang.core.ActivityStats
import androidx.health.connect.client.PermissionController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.timbang.core.CaloriePlan
import app.timbang.core.ManualEntry
import app.timbang.core.PersonAssigner
import java.time.LocalDateTime
import java.time.ZoneId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import app.timbang.Graph
import app.timbang.core.Milestones
import app.timbang.core.BodyChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.timbang.core.Reading
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(state: UiState, today: LocalDate, vm: MainViewModel) {
    // The owner reads the number while standing on the scale: keep the screen on here.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val d = state.dashboard
    Box(Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background)) {
        GradientMeshBackdrop()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header(state, today, vm)
            WeighCard(state.session, state.people, vm::choosePerson, vm::changePerson)
            AddWeightButton(state, vm)
        Section("This week") {
            Row(Modifier.height(IntrinsicSize.Min)) {
                Column(Modifier.weight(1f)) {
                    Small("7-day average")
                    Stat("${kg(d.headline.avg7)} kg")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChangePill(d.headline.weeklyRate)
                        Small("in a week")
                    }
                }
                VerticalDivider(Modifier.padding(horizontal = 12.dp), color = Hairline)
                Column(Modifier.weight(1f)) {
                    Small("Latest")
                    Stat("${kg(d.headline.latestKg)} kg")
                    Small(d.latest?.let { dateTime(it.timeMillis) + if (ManualEntry.isManual(it.id)) " · manual" else "" } ?: "–")
                }
            }
        }
        GoalCard(state, today)
        d.person?.let { p ->
            // Steps and workouts are only read for the owner (the person whose weigh-ins go to Health Connect).
            val activity = if (p.sendsToHealthConnect) rememberActivity(today) else null
            // Calorie targets are for losing (or keeping) weight, not for gaining.
            val g = p.goal
            if (g == null || g.goalKg < g.startKg) {
                CaloriesCard(p, CaloriePlan.of(p, d.points, today, d.goal?.neededKgPerWeek), p.goal != null, activity?.summary?.suggestion, vm::savePerson)
            }
            activity?.let { a ->
                ActivityCard(a.summary, a.canRead, p.activity, onConnect = a.connect, onUse = { vm.savePerson(p.copy(activity = it)) })
            }
            if (p.sendsToHealthConnect) WaterSection(p, d.headline.avg7 ?: d.headline.latestKg, today)
        }
        TrendChart(d.points, d.person?.goal, today)
        BodyCard(d.points, today, d.bodyChange)
        MonthlyTable(d.monthly, d.person?.goal?.startDate, today)
        BackupLine(state)
        AppFooter()
    }
    }
}

@Composable
private fun Header(state: UiState, today: LocalDate, vm: MainViewModel) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                "Timbang",
                fontFamily = InterFontFamily,
                fontSize = 28.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-0.7).sp,
                color = Ink,
            )
            Text(
                today.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)),
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = InkSecondary,
            )
        }
        AppIcon()
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            TextButton(onClick = { open = true }) {
                Text(
                    (state.dashboard.person?.name ?: "No one") + " ▾",
                    color = Ink,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                state.people.forEach { p ->
                    DropdownMenuItem(text = { Text(p.name) }, onClick = { vm.selectPerson(p.id); open = false })
                }
            }
        }
    }
}

@Composable
private fun GoalCard(state: UiState, today: LocalDate) {
    val goal = state.dashboard.person?.goal ?: return
    val s = state.dashboard.goal
    Section("Goal ${kg(goal.goalKg, 0)} kg · ${date(goal.goalDate)}") {
        if (s == null) {
            Small("Weigh in for a 7-day average to track the goal.")
            return@Section
        }
        val behind = s.behindKg > 0.05
        Text(
            if (behind) "⚠ Behind ${kg(s.behindKg)} kg" else "✓ Ahead ${kg(-s.behindKg)} kg",
            color = if (behind) Orange else Good, fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { s.pctDone.toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp),
            color = Teal, trackColor = Mint, drawStopIndicator = {},
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Small("${kg(goal.startKg)} kg · ${shortDate(goal.startDate)}")
            Spacer(Modifier.weight(1f))
            Small("${(s.pctDone * 100).roundToInt()}% done")
            Spacer(Modifier.weight(1f))
            Small("${kg(goal.goalKg, 0)} kg")
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column { Small("To go"); Stat("${kg(s.toGoKg)} kg") }
            Column {
                Small("Needed from now")
                Stat(s.neededKgPerWeek?.let { "${kg(it, 2)} kg/week" } ?: "Goal date passed")
            }
        }
        val d = state.dashboard
        var sharing by remember { mutableStateOf(false) }
        d.milestones?.let {
            MilestoneBar(it, Modifier.padding(top = 14.dp))
            Small(milestoneText(it))
            if (it.done >= 1 && d.headline.avg7 != null) {
                TextButton(onClick = { sharing = true }, contentPadding = PaddingValues(0.dp)) { Text("Share progress") }
            }
        }
        if (sharing) MilestoneShare(state, today) { sharing = false }
        if (s.pctDone < 1.0) MintPanel(Modifier.padding(top = 12.dp)) {
            Text(
                forecastText(d.forecast, goal.goalKg),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = Ink,
            )
        }
    }
    MilestoneCelebration(state, today)
}

/** The share preview for the current milestone; it opens the share sheet when the person taps Share. */
@Composable
private fun MilestoneShare(state: UiState, today: LocalDate, onClose: () -> Unit) {
    val d = state.dashboard
    val goal = d.person?.goal
    val avg = d.headline.avg7
    val m = d.milestones
    if (goal == null || avg == null || m == null) return onClose()
    ShareDialog(goal, avg, m, today, phoneShareLang(), onShare = DEFAULT_SHARE, onDismiss = onClose)
}

/** A one-time "well done" when the 7-day average passes a new milestone. */
@Composable
private fun MilestoneCelebration(state: UiState, today: LocalDate) {
    val personId = state.dashboard.person?.id
    val m = state.dashboard.milestones
    if (personId == null || m == null) return
    val context = LocalContext.current
    var show by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(personId, m.done) {
        if (Graph.repo(context).settings.newMilestone(personId, m.done)) show = m.done
    }
    var sharing by remember { mutableStateOf(false) }
    if (sharing) MilestoneShare(state, today) { sharing = false }
    val done = show ?: return
    AlertDialog(
        onDismissRequest = { show = null },
        confirmButton = { TextButton(onClick = { show = null }) { Text("Nice!") } },
        dismissButton = { TextButton(onClick = { show = null; sharing = true }) { Text("Share") } },
        title = { Text("🎉 Milestone $done of ${m.total}") },
        text = {
            Text(
                if (m.nextKg == null) "Goal reached on your 7-day average. Well done!"
                else "Your 7-day average passed milestone $done. Next one: ${kg(m.nextKg)} kg. Keep going!",
            )
        },
    )
}

@Composable
private fun BackupLine(state: UiState) {
    val text = when {
        state.backupFolder == null -> "⚠ No backup folder — choose one in Settings"
        state.lastBackupError != null -> "⚠ Backup: ${state.lastBackupError}"
        state.lastBackupMillis != null -> "Last backup ${dateTime(state.lastBackupMillis)} ✅"
        else -> "Backup not run yet"
    }
    Text(text, fontSize = 12.sp, color = Muted, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun Line(label: String, value: String, change: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
        if (change != null) Text("  $change", fontSize = 12.sp, color = Muted)
    }
}

@Composable
fun Big(text: String, color: androidx.compose.ui.graphics.Color = Ink) = Text(
    text,
    fontFamily = InterFontFamily,
    fontSize = 22.sp,
    fontWeight = FontWeight.Light,
    letterSpacing = (-0.22).sp,
    color = color,
    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum, ss01"),
)

@Composable
fun Small(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier,
    fontFamily = InterFontFamily,
    fontSize = 12.sp,
    fontWeight = FontWeight.Normal,
    letterSpacing = (-0.2).sp,
    color = Muted,
    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum, ss01"),
)

/** A headline number: thin editorial weight, crisp tabular alignment. */
@Composable
fun Stat(text: String, color: androidx.compose.ui.graphics.Color = Ink) = Text(
    text,
    fontFamily = InterFontFamily,
    fontSize = 26.sp,
    fontWeight = FontWeight.Light,
    letterSpacing = (-0.4).sp,
    color = color,
    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum, ss01"),
)

/** Ten blocks that fill in as the 7-day average passes each milestone. */
@Composable
fun MilestoneBar(m: Milestones, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(m.total) { i ->
            Box(
                Modifier.weight(1f).height(8.dp)
                    .background(if (i < m.done) Teal else Mint, RoundedCornerShape(50))
                    .semantics { contentDescription = if (i < m.done) "Milestone ${i + 1} done" else "Milestone ${i + 1} to go" },
            )
        }
    }
}

/** "+ Add weight": primary filled indigo pill CTA. */
@Composable
fun AddWeightButton(state: UiState, vm: MainViewModel, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    androidx.compose.material3.Button(
        onClick = { open = true },
        modifier = modifier,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    ) { Text("+ Add weight", fontWeight = FontWeight.Normal) }
    if (open) {
        AddWeightDialog(
            people = state.people, personId = state.selectedPersonId,
            lastKg = PersonAssigner.latestWeights(state.readings),
            now = LocalDateTime.now(), zone = ZoneId.systemDefault(),
            onSave = { p, t, kg -> vm.addManual(p, t, kg); open = false },
            onDismiss = { open = false },
        )
    }
}

/** What the Activity card needs: the summary, whether access is given, and how to ask for it. */
private class ActivityState(val summary: ActivitySummary?, val canRead: Boolean, val connect: () -> Unit)

/** Reads Health Connect when the dashboard opens (and after access is given), then follows the stored days. */
@Composable
private fun rememberActivity(today: LocalDate): ActivityState? {
    val context = LocalContext.current
    val reader = remember { Graph.activity(context) }
    if (!reader.isAvailable()) return null
    var canRead by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { asked++ }
    LaunchedEffect(asked, today) {
        canRead = withContext(Dispatchers.IO) { runCatching { reader.canRead() }.getOrDefault(false) }
        if (canRead) withContext(Dispatchers.IO) { runCatching { reader.sync(today) } }
    }
    val days by remember { Graph.repo(context).activityFlow() }.collectAsState(initial = emptyList())
    val summary = remember(days, today) { ActivityStats.summary(days, today) }
    return ActivityState(if (canRead) summary else null, canRead) { launcher.launch(reader.permissions) }
}

/** The track-water choice as loaded: [on] null means not decided yet. */
private data class WaterChoice(val on: Boolean?)

/**
 * The owner's water. Tracked until they say otherwise; when Health Connect shows another app already logs water,
 * they're asked once whether to track it here (Don't track hides it all; Settings turns it back on).
 */
@Composable
private fun WaterSection(person: Person, weightKg: Double?, today: LocalDate) {
    val context = LocalContext.current
    val repo = remember { Graph.repo(context) }
    val hcWater = remember { Graph.water(context) }
    val scope = rememberCoroutineScope()
    val choice by remember { repo.settings.waterTracking.map { WaterChoice(it) } }.collectAsState(initial = null)
    val on = choice?.on
    if (choice == null || on == false) return
    var hc by remember { mutableStateOf(WaterHc.UNAVAILABLE) }
    var asking by remember { mutableStateOf(false) }
    var checked by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { checked++ }
    LaunchedEffect(checked, on, today) {
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hcWater.isAvailable()) {
                    hc = WaterHc.UNAVAILABLE
                    if (on == null) repo.settings.setWaterTracking(true) // nothing to check against
                    return@runCatching
                }
                hc = if (hcWater.canWrite()) WaterHc.ON else WaterHc.NEEDS_PERMISSION
                if (on == null && hcWater.canRead()) {
                    if (hcWater.otherAppsHaveWater(today)) asking = true else repo.settings.setWaterTracking(true)
                }
                if (on == true) hcWater.refreshOtherApps(today)
                hcWater.pushPending()
            }
        }
    }
    val entries by remember { repo.waterFlow() }.collectAsState(initial = emptyList())
    val summary = remember(entries, today, person.waterGoalMl, weightKg) {
        Water.summary(entries, Water.goalMl(person.waterGoalMl, weightKg), today)
    }
    val undo = Water.undoable(entries, today)
    val waterLock = remember { kotlinx.coroutines.sync.Mutex() }
    val lastTime = remember(undo?.id, undo?.timeMillis, undo?.zoneOffsetSeconds) {
        undo?.let { w ->
            val fmt = if (android.text.format.DateFormat.is24HourFormat(context)) {
                DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
            } else {
                DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
            }
            java.time.Instant.ofEpochMilli(w.timeMillis)
                .atOffset(java.time.ZoneOffset.ofTotalSeconds(w.zoneOffsetSeconds))
                .format(fmt)
        }
    }
    WaterCard(
        summary, canUndo = undo != null, hc = hc,
        lastUndoMl = undo?.ml,
        lastUndoTime = lastTime,
        onAdd = { ml ->
            scope.launch(Dispatchers.IO) {
                waterLock.lock()
                try {
                    repo.addWater(ml)
                    runCatching { hcWater.pushPending() }
                } finally {
                    waterLock.unlock()
                }
            }
        },
        onUndo = {
            undo?.let { w ->
                scope.launch(Dispatchers.IO) {
                    waterLock.lock()
                    try {
                        repo.deleteWater(w.id)
                        runCatching { hcWater.delete(w.id) }
                    } finally {
                        waterLock.unlock()
                    }
                }
            }
        },
        onAllowHc = { launcher.launch(hcWater.permissions) },
    )
    if (asking) WaterQuestion { yes ->
        asking = false
        scope.launch(Dispatchers.IO) { repo.settings.setWaterTracking(yes) }
    }
}
