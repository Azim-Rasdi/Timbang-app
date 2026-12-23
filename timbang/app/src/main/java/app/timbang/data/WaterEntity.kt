package app.timbang.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.timbang.core.HcStatus
import app.timbang.core.WaterEntry

/** One drink for the owner. [fromOtherApp] rows were read from Health Connect and are never written back. */
@Entity(tableName = "water")
data class WaterEntity(
    @PrimaryKey val id: String,
    val timeMillis: Long,
    val zoneOffsetSeconds: Int,
    val ml: Int,
    val fromOtherApp: Boolean,
    val hcStatus: String,
) {
    fun toEntry() = WaterEntry(id, timeMillis, zoneOffsetSeconds, ml, fromOtherApp, HcStatus.valueOf(hcStatus))

    companion object {
        fun from(w: WaterEntry) = WaterEntity(w.id, w.timeMillis, w.zoneOffsetSeconds, w.ml, w.fromOtherApp, w.hcStatus.name)
    }
}
