package app.timbang.hc

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Volume
import app.timbang.core.HcStatus
import app.timbang.core.WaterEntry
import app.timbang.data.Repository
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

fun waterClientRecordId(entryId: String) = "timbang-" + entryId

/** One drink as a Health Connect hydration record (a one-second interval at the time it was logged). */
fun hydrationRecordFor(w: WaterEntry): HydrationRecord {
    val start = Instant.ofEpochMilli(w.timeMillis)
    val offset = ZoneOffset.ofTotalSeconds(w.zoneOffsetSeconds)
    return HydrationRecord(
        start, offset, start.plusSeconds(1), offset, Volume.milliliters(w.ml.toDouble()),
        Metadata.manualEntry(clientRecordId = waterClientRecordId(w.id), clientRecordVersion = 1L),
    )
}

/** Drinks other apps logged, leaving out Timbang's own. */
fun otherAppsWater(
    records: List<HydrationRecord>,
    ownPackage: String,
    defaultOffset: (Instant) -> ZoneOffset = { ZoneId.systemDefault().rules.getOffset(it) },
): List<WaterEntry> = records
    .filterNot { it.metadata.clientRecordId?.startsWith("timbang-") == true || it.metadata.dataOrigin.packageName == ownPackage }
    .map {
        WaterEntry(
            "hc-" + it.metadata.id.ifBlank { "${it.startTime.toEpochMilli()}-${it.volume.inMilliliters}" },
            it.startTime.toEpochMilli(), (it.startZoneOffset ?: defaultOffset(it.startTime)).totalSeconds,
            it.volume.inMilliliters.roundToInt(), fromOtherApp = true,
        )
    }

/** Sends the owner's drinks to Health Connect and, when water is tracked, reads other apps' drinks in. */
class WaterHealthConnect(private val context: Context, private val repo: Repository) {
    private val write = HealthPermission.getWritePermission(HydrationRecord::class)
    private val read = HealthPermission.getReadPermission(HydrationRecord::class)
    val permissions: Set<String> = setOf(write, read)

    private fun client(): HealthConnectClient? =
        if (HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE) HealthConnectClient.getOrCreate(context) else null

    fun isAvailable(): Boolean = client() != null

    private suspend fun granted(): Set<String> = client()?.permissionController?.getGrantedPermissions().orEmpty()

    suspend fun canWrite(): Boolean = write in granted()

    suspend fun canRead(): Boolean = read in granted()

    /** True when another app has logged water in the last [LOOK_BACK_DAYS] days (needs read access). */
    suspend fun otherAppsHaveWater(today: LocalDate = LocalDate.now()): Boolean =
        readOthers(today.minusDays(LOOK_BACK_DAYS))?.isNotEmpty() == true

    /** Replaces the stored copy of other apps' drinks for the last [LOOK_BACK_DAYS] days. */
    suspend fun refreshOtherApps(today: LocalDate = LocalDate.now()) {
        val from = today.minusDays(LOOK_BACK_DAYS)
        val others = readOthers(from) ?: return
        repo.replaceOtherAppWater(from.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), others)
    }

    private suspend fun readOthers(from: LocalDate): List<WaterEntry>? {
        val c = client() ?: return null
        if (read !in c.permissionController.getGrantedPermissions()) return null
        val out = mutableListOf<HydrationRecord>()
        var token: String? = null
        do {
            val page = c.readRecords(
                ReadRecordsRequest(HydrationRecord::class, TimeRangeFilter.after(from.atStartOfDay()), pageSize = 1000, pageToken = token),
            )
            out += page.records
            token = page.pageToken
        } while (token != null)
        return otherAppsWater(out, context.packageName)
    }

    /** Writes drinks not yet in Health Connect; a failure is retried next time. */
    suspend fun pushPending() {
        val c = client() ?: return
        if (write !in c.permissionController.getGrantedPermissions()) return
        for (w in repo.pendingWater()) {
            try {
                c.insertRecords(listOf(hydrationRecordFor(w)))
                repo.setWaterHcStatus(w.id, HcStatus.WRITTEN)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                repo.setWaterHcStatus(w.id, HcStatus.FAILED)
            }
        }
    }

    /** Removes an undone drink from Health Connect. */
    suspend fun delete(entryId: String) {
        val c = client() ?: return
        if (write !in c.permissionController.getGrantedPermissions()) return
        c.deleteRecords(HydrationRecord::class, recordIdsList = emptyList(), clientRecordIdsList = listOf(waterClientRecordId(entryId)))
    }

    companion object {
        const val LOOK_BACK_DAYS = 30L
    }
}
