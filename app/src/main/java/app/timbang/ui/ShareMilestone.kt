package app.timbang.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import app.timbang.core.Goal
import app.timbang.core.Milestones
import app.timbang.core.ShareCard
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Locale

/** English, or Malay when the phone is set to Malay. */
fun phoneShareLang(): ShareCard.Lang = if (Locale.getDefault().language == "ms") ShareCard.Lang.MS else ShareCard.Lang.EN

/** Draws the 1080 × 1350 share picture: teal band with the big change, the 10-block bar, the next step, the link. */
object ShareImage {
    const val W = 1080
    const val H = 1350
    private const val TEAL = 0xFF0F5C5C.toInt()
    private const val PAPER = 0xFFF6F5F1.toInt()
    private const val MINT = 0xFFE7F3F1.toInt()
    private const val PALE = 0xFFD6E8E5.toInt()
    private const val LIGHT = 0xFFAAD6D0.toInt()
    private const val INK = 0xFF1C2824.toInt()
    private const val MUTED = 0xFF6B7280.toInt()
    private const val ORANGE = 0xFFC46A12.toInt()
    private const val HAIR = 0xFFE4E2DB.toInt()

    fun render(card: ShareCard): Bitmap {
        val b = createBitmap(W, H)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(PAPER)
        val band = 640f
        p.color = TEAL; c.drawRect(0f, 0f, W.toFloat(), band, p)
        confetti(c, p)
        icon(c, p, W / 2f, 111f)

        text(c, card.eyebrow, 236f, 34f, LIGHT, bold = true)
        text(c, card.big, if (card.weightLine == null) 400f else 380f, 190f, 0xFFFFFFFF.toInt(), bold = true, maxWidth = 900f)
        card.weightLine?.let { text(c, it, 462f, 40f, 0xFFE1F0EE.toInt(), bold = true) }
        text(c, card.sub, 540f, 40f, 0xFFE1F0EE.toInt())

        val x0 = 110f; val x1 = 970f; val gap = 12f; val bw = (x1 - x0 - 9 * gap) / 10
        for (i in 0 until card.total.coerceAtMost(10)) {
            val bx = x0 + i * (bw + gap)
            p.color = if (i < card.done) TEAL else PALE
            c.drawRoundRect(RectF(bx, 730f, bx + bw, 774f), 8f, 8f, p)
        }
        text(c, card.progress, 838f, 38f, INK, bold = true, align = Paint.Align.LEFT, x = x0)
        text(c, card.count, 838f, 38f, TEAL, bold = true, align = Paint.Align.RIGHT, x = x1)

        p.color = MINT; c.drawRoundRect(RectF(x0, 900f, x1, 1020f), 20f, 20f, p)
        text(c, card.panel, 975f, 40f, TEAL, bold = true, maxWidth = x1 - x0 - 40)

        p.color = HAIR; p.strokeWidth = 2f; c.drawLine(x0, 1130f, x1, 1130f, p)
        text(c, card.footer, 1200f, 32f, MUTED, maxWidth = x1 - x0)
        text(c, card.link, 1262f, 36f, TEAL, bold = true)
        return b
    }

    /** Centred (or aligned) text on its baseline, shrunk to [maxWidth] when too long. */
    private fun text(
        c: Canvas, s: String, baseline: Float, size: Float, color: Int, bold: Boolean = false,
        maxWidth: Float = 960f, align: Paint.Align = Paint.Align.CENTER, x: Float = W / 2f,
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textAlign = align; textSize = size
            typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        while (p.measureText(s) > maxWidth && p.textSize > 12f) p.textSize -= 1f
        c.drawText(s, x, baseline, p)
    }

    /** Sprinkles kept to the sides of the band, clear of the text. */
    private fun confetti(c: Canvas, p: Paint) {
        val r = java.util.Random(7)
        val colors = intArrayOf(0xFFFFFFFF.toInt(), 0xFFE8A55C.toInt(), LIGHT, 0xFFFFD678.toInt())
        repeat(46) {
            val x = 40f + r.nextInt(1000); val y = 30f + r.nextInt(570)
            if (x in 170f..910f) return@repeat
            p.color = colors[r.nextInt(colors.size)]
            val s = 5f + r.nextInt(6)
            if (r.nextBoolean()) c.drawCircle(x, y, s, p) else c.drawRoundRect(RectF(x - s, y - s / 2, x + s, y + s / 2), 3f, 3f, p)
        }
    }

    /** The Timbang mark (a scale with a dial) on a white tile. */
    private fun icon(c: Canvas, p: Paint, cx: Float, cy: Float) {
        val size = 110f; val u = size / 72f
        val left = cx - size / 2; val top = cy - size / 2
        fun x(v: Float) = left + (v - 18) * u
        fun y(v: Float) = top + (v - 18) * u
        p.style = Paint.Style.FILL
        p.color = 0xFFFFFFFF.toInt(); c.drawRoundRect(RectF(left, top, left + size, top + size), 26f, 26f, p)
        p.color = TEAL; c.drawRoundRect(RectF(x(28f), y(34f), x(80f), y(78f)), 8 * u, 8 * u, p)
        p.color = 0xFFFFFFFF.toInt()
        c.drawPath(Path().apply { addArc(RectF(x(42f), y(38f), x(66f), y(62f)), 180f, 180f); close() }, p)
        p.color = ORANGE; p.strokeWidth = 2.5f * u; p.strokeCap = Paint.Cap.ROUND
        c.drawLine(x(54f), y(50f), x(60f), y(42f), p)
    }
}

/** The share sheet's intent: the picture plus the caption, readable by the app chosen. */
fun shareIntent(picture: Uri, caption: String): Intent =
    Intent(Intent.ACTION_SEND).setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, picture)
        .putExtra(Intent.EXTRA_TEXT, caption)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

/** Saves the picture in the app's cache (shared through the FileProvider) and opens the share sheet. */
fun shareMilestone(context: Context, card: ShareCard) {
    val file = writeMilestonePng(context, card)
    openMilestoneShare(context, file, card.caption)
}

internal fun writeMilestonePng(context: Context, card: ShareCard): File {
    val dir = File(context.cacheDir, "export").apply { mkdirs() }
    val file = File(dir, "timbang-share.png")
    file.outputStream().use { ShareImage.render(card).compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}

private fun openMilestoneShare(context: Context, file: File, caption: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    runCatching { context.startActivity(Intent.createChooser(shareIntent(uri, caption), null)) }
}

/** Preview before sharing: language (English / Malay) and whether to show the actual weight (off by default). */
@Composable
fun ShareDialog(
    goal: Goal,
    avgKg: Double,
    milestones: Milestones,
    today: LocalDate,
    startLang: ShareCard.Lang,
    onShare: (ShareCard) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    var lang by rememberSaveable { mutableStateOf(startLang) }
    var showWeight by rememberSaveable { mutableStateOf(false) }
    val card = ShareCard.of(goal, avgKg, milestones, today, lang, showWeight) ?: return onDismiss()
    val picture = remember(card) { ShareImage.render(card).asImageBitmap() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share your progress") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(picture, contentDescription = "Share picture", modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = lang == ShareCard.Lang.EN, onClick = { lang = ShareCard.Lang.EN }, label = { Text("English") })
                    FilterChip(selected = lang == ShareCard.Lang.MS, onClick = { lang = ShareCard.Lang.MS }, label = { Text("Bahasa Melayu") })
                }
                Row(
                    Modifier.fillMaxWidth().toggleable(value = showWeight, role = Role.Switch, onValueChange = { showWeight = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Show my weight", Modifier.weight(1f))
                    Switch(checked = showWeight, onCheckedChange = null)
                }
                Small(card.caption)
                Small("Only the app you pick gets the picture. Your name isn't on it.")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !sharing,
                onClick = {
                    if (onShare !== DEFAULT_SHARE) {
                        onShare(card)
                    } else {
                        sharing = true
                        scope.launch {
                            val file = withContext(Dispatchers.IO) { runCatching { writeMilestonePng(context, card) }.getOrNull() }
                            sharing = false
                            if (file != null) openMilestoneShare(context, file, card.caption)
                            onDismiss()
                        }
                    }
                },
            ) { Text(if (sharing) "Preparing…" else "Share") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

internal val DEFAULT_SHARE: (ShareCard) -> Unit = {}
