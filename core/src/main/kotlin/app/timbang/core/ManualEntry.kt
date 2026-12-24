package app.timbang.core

import java.util.UUID
import kotlin.math.abs
import kotlin.math.round

/** Weights typed in by hand (no scale nearby, or weighed elsewhere). */
object ManualEntry {
    const val MIN_KG = 20.0
    const val MAX_KG = 300.0
    /** Further than this from the person's last weight and we ask "Is that right?". */
    const val CHECK_KG = 3.0
    private const val ID_PREFIX = "manual-"

    /** "72.4" or "72,4" → 72.4; null for text or a weight outside [MIN_KG]..[MAX_KG]. */
    fun parseKg(text: String): Double? {
        val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (v.isNaN() || v < MIN_KG || v > MAX_KG) return null
        return round(v * 100) / 100
    }

    fun looksOff(kg: Double, lastKg: Double?): Boolean = lastKg != null && abs(kg - lastKg) > CHECK_KG + 1e-9

    fun newId(): String = ID_PREFIX + UUID.randomUUID()

    fun isManual(readingId: String): Boolean = readingId.startsWith(ID_PREFIX)
}
