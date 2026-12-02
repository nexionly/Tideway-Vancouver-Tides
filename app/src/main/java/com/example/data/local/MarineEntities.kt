package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tide_points")
data class TidePointEntity(
    @PrimaryKey val epochMs: Long,
    val heightMeters: Double,
)

@Entity(tableName = "tide_extremes")
data class TideExtremeEntity(
    @PrimaryKey val epochMs: Long,
    val heightMeters: Double,
    val isHigh: Boolean,
)

@Entity(tableName = "marine_context")
data class MarineContextEntity(
    @PrimaryKey val id: Int = 1,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int,
    val airTempC: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val updatedAtMs: Long,
)

@Entity(tableName = "uv_hourly")
data class UvHourlyEntity(
    @PrimaryKey val epochMs: Long,
    val uvIndex: Double,
    val clearSkyUvIndex: Double,
    val cloudCoverPct: Int,
)

@Entity(tableName = "beach_water_quality")
data class BeachWaterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val area: String,
    val latitude: Double,
    val longitude: Double,
    val vchStationCodes: String,
    val vchReportUrl: String,
    val status: String, // SAFE, ADVISORY, CLOSED, OFF_SEASON
    val ecoliGeoMean: Int?,
    val waterTempC: Double?,
    val salinityPsu: Double?,
    val waveHeightM: Double?,
    val sampledDateIso: String?,
    val isSeasonalOff: Boolean,
    val statusNote: String,
    val isFavorite: Boolean,
    val updatedAtMs: Long,
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val streamKey: String,
    val lastSyncedAtMs: Long,
)
