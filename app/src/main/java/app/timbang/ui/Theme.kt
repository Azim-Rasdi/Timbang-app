package app.timbang.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Brand colours for one mode. Read them through [Teal], [Good] etc., which follow the phone's dark setting. */
data class TimbangColors(
    val teal: Color, val orange: Color, val good: Color, val muted: Color, val paper: Color,
    val surface: Color, val hairline: Color, val mint: Color, val hero: Color,
)

val LightColors = TimbangColors(
    teal = Color(0xFF0F5C5C), orange = Color(0xFFC46A12), good = Color(0xFF2E7D4F), muted = Color(0xFF6B7280),
    paper = Color(0xFFF6F5F1), surface = Color.White, hairline = Color(0xFFE4E2DB), mint = Color(0xFFE7F3F1),
    hero = Color(0xFF0F5C5C),
)

val DarkColors = TimbangColors(
    teal = Color(0xFF6CC0BA), orange = Color(0xFFE9A55C), good = Color(0xFF66C795), muted = Color(0xFF9CA3AF),
    paper = Color(0xFF111614), surface = Color(0xFF1A201E), hairline = Color(0xFF2D3532), mint = Color(0xFF1C2D2A),
    hero = Color(0xFF124B49),
)

val LocalTimbangColors = staticCompositionLocalOf { LightColors }

val Teal: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.teal
val Orange: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.orange
val Good: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.good
val Muted: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.muted
val Hairline: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.hairline
val Mint: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.mint
val Hero: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.hero

/** Digits all the same width, so numbers line up in tables and don't jiggle while the scale settles. */
private fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

@Composable
fun TimbangTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.teal, onPrimary = Color(0xFF00201F), secondary = c.orange, background = c.paper, surface = c.surface,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surface, surfaceContainerHighest = c.mint, outline = c.hairline,
        )
    } else {
        lightColorScheme(
            primary = c.teal, onPrimary = Color.White, secondary = c.orange, background = c.paper, surface = c.surface,
            surfaceContainer = c.surface, surfaceContainerHighest = c.mint, outline = c.hairline,
        )
    }
    val t = Typography()
    val type = t.copy(
        bodyLarge = t.bodyLarge.tabular(), bodyMedium = t.bodyMedium.tabular(), bodySmall = t.bodySmall.tabular(),
        labelLarge = t.labelLarge.tabular(), titleLarge = t.titleLarge.tabular(),
    )
    CompositionLocalProvider(LocalTimbangColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}

/** Small bold capitals over a section ("GOAL", "THIS WEEK"). */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) =
    Text(text.uppercase(), modifier, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Muted, letterSpacing = 1.sp)

/**
 * A flat card: hairline border, no shadow, as in calm finance apps. With [collapsible] the title
 * row opens and closes the content ([startOpen] says how it starts).
 */
@Composable
fun Section(
    title: String? = null,
    modifier: Modifier = Modifier,
    collapsible: Boolean = false,
    startOpen: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LocalTimbangColors.current.surface),
        border = BorderStroke(1.dp, Hairline),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                val row = if (collapsible) {
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { open = !open }
                        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                } else Modifier.fillMaxWidth()
                Row(row, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow(title, Modifier.weight(1f))
                    if (collapsible) Text(if (open) "Hide ▴" else "Show ▾", fontSize = 12.sp, color = Teal)
                }
                if (!collapsible || open) Spacer(Modifier.height(8.dp))
            }
            if (!collapsible || open) content()
        }
    }
}

/** A light-mint panel for a tip or a forecast, set apart from the numbers around it. */
@Composable
fun MintPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().background(Mint, RoundedCornerShape(8.dp)).padding(12.dp), content = content)

/**
 * "▼ 0.4 kg" in a tinted pill: green when the change is the good way, orange when not, grey when flat
 * or when neither way is better ([downIsGood] null).
 */
@Composable
fun ChangePill(change: Double?, unit: String = "kg", downIsGood: Boolean? = true, digits: Int = 1) {
    if (change == null) { Small("–"); return }
    val flat = kotlin.math.abs(change) < 0.05
    val good = when {
        flat || downIsGood == null -> null
        downIsGood -> change < 0
        else -> change > 0
    }
    val color = when (good) { true -> Good; false -> Orange; null -> Muted }
    val arrow = when { flat -> "●"; change < 0 -> "▼"; else -> "▲" }
    val amount = String.format(Locale.ROOT, "%.${digits}f", kotlin.math.abs(change))
    Text(
        "$arrow $amount${if (unit.isEmpty()) "" else " $unit"}",
        Modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
        color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
    )
}

fun kg(v: Double?, digits: Int = 1): String = v?.let { String.format(Locale.ROOT, "%.${digits}f", it) } ?: "–"

fun signed(v: Double?, digits: Int = 1): String = v?.let {
    val s = String.format(Locale.ROOT, "%.${digits}f", kotlin.math.abs(it))
    when {
        s.toDouble() == 0.0 -> "±$s"
        it < 0 -> "−$s"
        else -> "+$s"
    }
} ?: "–"

private val dayFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val timeFmt = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH)

fun date(d: java.time.LocalDate?): String = d?.format(dayFmt) ?: "–"
fun shortDate(d: java.time.LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
fun dateTime(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFmt)
