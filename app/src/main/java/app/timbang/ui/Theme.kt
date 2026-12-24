package app.timbang.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.timbang.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Inter variable font bundled locally, approximating Sohne with ss01 stylistic set and tnum numerics. */
val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Light),
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

/** Brand colours for one mode. Read them through [Teal], [Ink], [Good] etc., which follow dark mode. */
data class TimbangColors(
    val teal: Color,           // Primary CTA / Indigo accent (#533afd)
    val indigoDeep: Color,     // Deeper indigo for tags & pressed accents (#4434d4)
    val indigoPress: Color,    // Pressed state (#2e2b8c)
    val indigoSoft: Color,     // Lighter indigo for charts (#665efd)
    val indigoSubdued: Color,  // Soft tag background (#b9b9f9)
    val ruby: Color,           // Gradient/chart accent (#ea2261)
    val magenta: Color,        // Bright accent dot (#f96bee)
    val orange: Color,         // Warm sherbet/lemon semantic caution (#9b6829)
    val good: Color,           // Dashboard semantic positive
    val ink: Color,            // Primary deep-navy body text (#0d253d)
    val inkSecondary: Color,   // Secondary text (#273951)
    val muted: Color,          // Helper text & labels (#64748d)
    val paper: Color,          // Default canvas (#ffffff)
    val canvasSoft: Color,     // Cool off-white band (#f6f9fc)
    val cream: Color,          // Warm cream interlude card (#f5e9d4)
    val surface: Color,        // Card surface (#ffffff)
    val hairline: Color,       // 1dp card/table border (#e3e8ee)
    val hairlineInput: Color,  // Input border (#a8c3de)
    val mint: Color,           // Progress track / soft indigo wash
    val hero: Color,           // Deep navy dashboard chrome (#1c1e54)
    val isDark: Boolean,
)

val LightColors = TimbangColors(
    teal = Color(0xFF533AFD),
    indigoDeep = Color(0xFF4434D4),
    indigoPress = Color(0xFF2E2B8C),
    indigoSoft = Color(0xFF665EFD),
    indigoSubdued = Color(0xFFB9B9F9),
    ruby = Color(0xFFEA2261),
    magenta = Color(0xFFF96BEE),
    orange = Color(0xFF9B6829),
    good = Color(0xFF157F5F),
    ink = Color(0xFF0D253D),
    inkSecondary = Color(0xFF273951),
    muted = Color(0xFF64748D),
    paper = Color(0xFFFFFFFF),
    canvasSoft = Color(0xFFF6F9FC),
    cream = Color(0xFFF5E9D4),
    surface = Color(0xFFFFFFFF),
    hairline = Color(0xFFE3E8EE),
    hairlineInput = Color(0xFFA8C3DE),
    mint = Color(0xFFECEBFE),
    hero = Color(0xFF1C1E54),
    isDark = false,
)

val DarkColors = TimbangColors(
    teal = Color(0xFF7B6BFF),
    indigoDeep = Color(0xFF665EFD),
    indigoPress = Color(0xFF4434D4),
    indigoSoft = Color(0xFF8C82FF),
    indigoSubdued = Color(0xFF2E2B8C),
    ruby = Color(0xFFF45B8A),
    magenta = Color(0xFFF96BEE),
    orange = Color(0xFFE6A95C),
    good = Color(0xFF4CC399),
    ink = Color(0xFFF6F9FC),
    inkSecondary = Color(0xFFCBD5E1),
    muted = Color(0xFF94A3B8),
    paper = Color(0xFF0D1626),
    canvasSoft = Color(0xFF132033),
    cream = Color(0xFF26211A),
    surface = Color(0xFF142136),
    hairline = Color(0xFF24344D),
    hairlineInput = Color(0xFF3B5272),
    mint = Color(0xFF23265A),
    hero = Color(0xFF1C1E54),
    isDark = true,
)

val LocalTimbangColors = staticCompositionLocalOf { LightColors }

val Teal: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.teal
val IndigoDeep: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.indigoDeep
val IndigoSoft: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.indigoSoft
val IndigoSubdued: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.indigoSubdued
val Ruby: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.ruby
val Magenta: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.magenta
val Orange: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.orange
val Good: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.good
val Ink: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.ink
val InkSecondary: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.inkSecondary
val Muted: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.muted
val Hairline: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.hairline
val HairlineInput: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.hairlineInput
val Mint: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.mint
val Cream: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.cream
val CanvasSoft: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.canvasSoft
val Hero: Color @Composable @ReadOnlyComposable get() = LocalTimbangColors.current.hero

private val ShadowAmbient = Color(0x14003770)
private val ShadowSpot = Color(0x14003770)

/** Global ss01 stylistic set with Inter; use [tabular] for numeric cells and money/weight displays. */
private fun TextStyle.stripe(weight: FontWeight = FontWeight.Light, tabular: Boolean = false): TextStyle = copy(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    fontFeatureSettings = if (tabular) "tnum, ss01" else "ss01",
)

val TimbangShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun TimbangTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.teal,
            onPrimary = Color.White,
            primaryContainer = c.indigoSubdued,
            onPrimaryContainer = Color.White,
            secondary = c.orange,
            onSecondary = Color(0xFF0D1626),
            secondaryContainer = c.cream,
            onSecondaryContainer = c.ink,
            tertiary = c.ruby,
            background = c.paper,
            onBackground = c.ink,
            surface = c.surface,
            onSurface = c.ink,
            surfaceVariant = c.canvasSoft,
            onSurfaceVariant = c.muted,
            surfaceContainer = c.surface,
            surfaceContainerHigh = c.surface,
            surfaceContainerHighest = c.mint,
            outline = c.hairlineInput,
            outlineVariant = c.hairline,
            error = Color(0xFFF47174),
        )
    } else {
        lightColorScheme(
            primary = c.teal,
            onPrimary = Color.White,
            primaryContainer = c.indigoSubdued,
            onPrimaryContainer = c.indigoDeep,
            secondary = c.orange,
            onSecondary = Color.White,
            secondaryContainer = c.cream,
            onSecondaryContainer = c.ink,
            tertiary = c.ruby,
            background = c.paper,
            onBackground = c.ink,
            surface = c.surface,
            onSurface = c.ink,
            surfaceVariant = c.canvasSoft,
            onSurfaceVariant = c.muted,
            surfaceContainer = c.surface,
            surfaceContainerHigh = c.canvasSoft,
            surfaceContainerHighest = c.mint,
            outline = c.hairlineInput,
            outlineVariant = c.hairline,
            error = Color(0xFFC81E4B),
        )
    }
    val type = Typography(
        displayLarge = TextStyle(fontSize = 56.sp, lineHeight = 58.sp, letterSpacing = (-1.4).sp).stripe(FontWeight.Light, tabular = true),
        displayMedium = TextStyle(fontSize = 48.sp, lineHeight = 55.sp, letterSpacing = (-0.96).sp).stripe(FontWeight.Light, tabular = true),
        displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 35.sp, letterSpacing = (-0.64).sp).stripe(FontWeight.Light),
        headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 29.sp, letterSpacing = (-0.26).sp).stripe(FontWeight.Light, tabular = true),
        headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = (-0.22).sp).stripe(FontWeight.Light),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp).stripe(FontWeight.Light),
        titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 25.sp, letterSpacing = 0.sp).stripe(FontWeight.Light),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp).stripe(FontWeight.Normal),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp).stripe(FontWeight.Light),
        bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp).stripe(FontWeight.Light, tabular = true),
        bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = (-0.39).sp).stripe(FontWeight.Normal, tabular = true),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 16.sp, letterSpacing = 0.sp).stripe(FontWeight.Normal),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp).stripe(FontWeight.Normal, tabular = true),
        labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.4.sp).stripe(FontWeight.Medium),
    )
    CompositionLocalProvider(LocalTimbangColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = type, shapes = TimbangShapes, content = content)
    }
}

/** Organic gradient-mesh atmospheric backdrop fading smoothly into the page canvas. */
@Composable
fun GradientMeshBackdrop(modifier: Modifier = Modifier) {
    val c = LocalTimbangColors.current
    Box(modifier.fillMaxWidth().height(250.dp)) {
        Image(
            painter = painterResource(R.drawable.img_gradient_mesh_1798086243967),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(if (c.isDark) 0.34f else 0.9f),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to c.paper.copy(alpha = 0.25f),
                    1f to c.paper,
                ),
            ),
        )
    }
}

/** All-caps micro eyebrow over a section ("GOAL", "THIS WEEK"). */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) = Text(
    text.uppercase(),
    modifier,
    fontFamily = InterFontFamily,
    fontSize = 10.sp,
    fontWeight = FontWeight.Medium,
    color = Muted,
    letterSpacing = 0.8.sp,
)

/**
 * Light feature card: pure surface, hairline border, subtle navy-tinted lift. With [collapsible] the title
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
    val shape = RoundedCornerShape(12.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = shape, ambientColor = ShadowAmbient, spotColor = ShadowSpot),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = LocalTimbangColors.current.surface, contentColor = Ink),
        border = BorderStroke(1.dp, Hairline),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            if (title != null) {
                val row = if (collapsible) {
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { open = !open }
                        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                } else Modifier.fillMaxWidth()
                Row(row, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow(title, Modifier.weight(1f))
                    if (collapsible) Text(if (open) "Hide ▴" else "Show ▾", fontSize = 12.sp, fontWeight = FontWeight.Normal, color = Teal)
                }
                if (!collapsible || open) Spacer(Modifier.height(8.dp))
            }
            if (!collapsible || open) content()
        }
    }
}

/** Warm cream interlude panel for forecasts, tips, and suggestions. */
@Composable
fun MintPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(
        modifier.fillMaxWidth().background(Cream, RoundedCornerShape(12.dp)).padding(14.dp),
        content = content,
    )

/**
 * "▼ 0.4 kg" in a soft pill tag with tabular digits: green when moving the right way,
 * warm amber when not, subdued ink when flat or neutral.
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
        Modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        style = TextStyle(fontFamily = InterFontFamily, fontFeatureSettings = "tnum, ss01", letterSpacing = (-0.3).sp),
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
