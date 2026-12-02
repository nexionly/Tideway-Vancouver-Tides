package com.example.data.repository

import com.example.data.local.MarineContextEntity
import com.example.data.local.SyncMetadataDao
import com.example.data.local.SyncMetadataEntity
import com.example.data.local.TideDao
import com.example.data.local.UvDao
import com.example.data.local.UvHourlyEntity
import com.example.data.remote.OpenMeteoForecastApi
import com.example.util.UnitFormatters
import com.example.util.UvCategory
import com.example.util.VancouverTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

data class UvSnapshot(
    val currentUv: Double,
    val currentClearSkyUv: Double,
    val cloudCoverPct: Int,
    val attenuationPct: Int,
    val category: UvCategory,
    val peakUvToday: Double,
    val peakTimeEpochMs: Long?,
    val sunriseEpochMs: Long?,
    val sunsetEpochMs: Long?,
    val daylightCurve: List<UvHourlyEntity>,
)

class UvRepository(
    private val openMeteoForecastApi: OpenMeteoForecastApi,
    private val uvDao: UvDao,
    private val tideDao: TideDao,
    private val syncMetadataDao: SyncMetadataDao,
) {
    companion object {
        const val STREAM_KEY = "uv_weather_vancouver"
    }

    val uvHourlyFlow: Flow<List<UvHourlyEntity>> = uvDao.observeUvHourly()
    val marineContextFlow: Flow<MarineContextEntity?> = tideDao.observeMarineContext()
    val lastSyncedFlow: Flow<Long?> = syncMetadataDao.observeLastSynced(STREAM_KEY)

    suspend fun refreshUvAndMarineWeather(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val response = openMeteoForecastApi.getVancouverForecast()
            val hourly = response.hourly ?: throw IllegalStateException("Missing hourly forecast payload")
            val nowMs = VancouverTime.nowMillis()

            val rows = mutableListOf<UvHourlyEntity>()
            var closestIdx = 0
            var closestDiff = Long.MAX_VALUE

            for (i in hourly.time.indices) {
                val epochMs = VancouverTime.parseVancouverLocalIsoToEpoch(hourly.time[i]) ?: continue
                val uv = (hourly.uvIndex.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                val clearUv = (hourly.uvIndexClearSky.getOrNull(i) ?: uv).coerceAtLeast(uv)
                val cloud = (hourly.cloudCover.getOrNull(i) ?: 0).coerceIn(0, 100)
                rows.add(
                    UvHourlyEntity(
                        epochMs = epochMs,
                        uvIndex = uv,
                        clearSkyUvIndex = clearUv,
                        cloudCoverPct = cloud,
                    ),
                )
                val diff = abs(epochMs - nowMs)
                if (diff < closestDiff) {
                    closestDiff = diff
                    closestIdx = i
                }
            }

            if (rows.isEmpty()) {
                throw IllegalStateException("No hourly UV data returned by Open-Meteo.")
            }

            uvDao.replaceUvHourly(rows)

            val windSpeed = hourly.windSpeed10m.getOrNull(closestIdx) ?: 0.0
            val windDir = hourly.windDirection10m.getOrNull(closestIdx) ?: 0
            val airTemp = hourly.temperature2m.getOrNull(closestIdx) ?: 10.0
            val sunriseIso = response.daily?.sunrise?.firstOrNull().orEmpty()
            val sunsetIso = response.daily?.sunset?.firstOrNull().orEmpty()

            tideDao.upsertMarineContext(
                MarineContextEntity(
                    id = 1,
                    windSpeedKmh = windSpeed,
                    windDirectionDeg = windDir,
                    airTempC = airTemp,
                    sunriseIso = sunriseIso,
                    sunsetIso = sunsetIso,
                    updatedAtMs = nowMs,
                ),
            )
            syncMetadataDao.upsertSync(SyncMetadataEntity(STREAM_KEY, nowMs))
        }
    }

    fun computeSnapshot(
        hourly: List<UvHourlyEntity>,
        marineContext: MarineContextEntity?,
        nowMs: Long = VancouverTime.nowMillis(),
    ): UvSnapshot? {
        if (hourly.isEmpty()) return null

        val currentPoint = hourly.minByOrNull { abs(it.epochMs - nowMs) } ?: hourly.first()
        val todayPoints = hourly.filter { VancouverTime.isWithinToday(it.epochMs, nowMs) }
            .ifEmpty { hourly.take(24) }

        val peakEntry = todayPoints.maxByOrNull { it.uvIndex }
        val peakUv = peakEntry?.uvIndex ?: 0.0

        val sunriseMs = marineContext?.sunriseIso?.takeIf { it.isNotBlank() }
            ?.let { VancouverTime.parseVancouverLocalIsoToEpoch(it) }
        val sunsetMs = marineContext?.sunsetIso?.takeIf { it.isNotBlank() }
            ?.let { VancouverTime.parseVancouverLocalIsoToEpoch(it) }

        val daylightPoints = if (sunriseMs != null && sunsetMs != null) {
            val padStart = sunriseMs - 3_600_000L
            val padEnd = sunsetMs + 3_600_000L
            todayPoints.filter { it.epochMs in padStart..padEnd }.ifEmpty { todayPoints }
        } else {
            todayPoints.filter { it.uvIndex > 0.0 || it.clearSkyUvIndex > 0.0 }.ifEmpty { todayPoints }
        }

        val attenuationPct = if (currentPoint.clearSkyUvIndex > 0.3) {
            (((currentPoint.clearSkyUvIndex - currentPoint.uvIndex) / currentPoint.clearSkyUvIndex) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            (currentPoint.cloudCoverPct * 0.65).roundToInt().coerceIn(0, 100)
        }

        return UvSnapshot(
            currentUv = currentPoint.uvIndex,
            currentClearSkyUv = currentPoint.clearSkyUvIndex,
            cloudCoverPct = currentPoint.cloudCoverPct,
            attenuationPct = attenuationPct,
            category = UnitFormatters.classifyUv(currentPoint.uvIndex),
            peakUvToday = peakUv,
            peakTimeEpochMs = peakEntry?.epochMs,
            sunriseEpochMs = sunriseMs,
            sunsetEpochMs = sunsetMs,
            daylightCurve = daylightPoints,
        )
    }
}
