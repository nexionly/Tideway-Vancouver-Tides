package com.example.data.repository

import com.example.data.local.MarineContextEntity
import com.example.data.local.SyncMetadataDao
import com.example.data.local.SyncMetadataEntity
import com.example.data.local.TideDao
import com.example.data.local.TideExtremeEntity
import com.example.data.local.TidePointEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.DfoIwlsApi
import com.example.util.VancouverTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class TideSnapshot(
    val currentHeightMeters: Double,
    val isRising: Boolean,
    val nextExtreme: TideExtremeEntity?,
    val nextHigh: TideExtremeEntity?,
    val nextLow: TideExtremeEntity?,
    val todayMinMeters: Double?,
    val todayMaxMeters: Double?,
    val chartPoints: List<TidePointEntity>,
    val chartExtremes: List<TideExtremeEntity>,
)

class TideRepository(
    private val dfoIwlsApi: DfoIwlsApi,
    private val tideDao: TideDao,
    private val syncMetadataDao: SyncMetadataDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    companion object {
        const val POINT_ATKINSON_CODE = "07795"
        const val STREAM_KEY = "tides_07795"
    }

    val tidePointsFlow: Flow<List<TidePointEntity>> = tideDao.observeTidePoints()
    val tideExtremesFlow: Flow<List<TideExtremeEntity>> = tideDao.observeTideExtremes()
    val marineContextFlow: Flow<MarineContextEntity?> = tideDao.observeMarineContext()
    val lastSyncedFlow: Flow<Long?> = syncMetadataDao.observeLastSynced(STREAM_KEY)

    suspend fun refreshTides(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stationUuid = resolveStationUuid()
            val nowMs = VancouverTime.nowMillis()
            val fromWlp = VancouverTime.formatUtcIso(nowMs - 6 * 3_600_000L)
            val toWlp = VancouverTime.formatUtcIso(nowMs + 48 * 3_600_000L)
            val fromHiLo = VancouverTime.formatUtcIso(nowMs - 12 * 3_600_000L)
            val toHiLo = VancouverTime.formatUtcIso(nowMs + 54 * 3_600_000L)

            val (rawWlp, rawHiLo) = coroutineScope {
                val wlpDeferred = async {
                    dfoIwlsApi.getStationData(
                        stationId = stationUuid,
                        timeSeriesCode = "wlp",
                        fromUtcIso = fromWlp,
                        toUtcIso = toWlp,
                    )
                }
                val hiLoDeferred = async {
                    runCatching {
                        dfoIwlsApi.getStationData(
                            stationId = stationUuid,
                            timeSeriesCode = "wlp-hilo",
                            fromUtcIso = fromHiLo,
                            toUtcIso = toHiLo,
                        )
                    }.getOrDefault(emptyList())
                }
                wlpDeferred.await() to hiLoDeferred.await()
            }

            val parsedPoints = rawWlp.mapNotNull { dto ->
                VancouverTime.parseUtcIsoToEpoch(dto.eventDate)?.let { epoch ->
                    TidePointEntity(epochMs = epoch, heightMeters = dto.value)
                }
            }.sortedBy { it.epochMs }

            if (parsedPoints.isEmpty()) {
                throw IllegalStateException("No tide prediction points returned by DFO IWLS.")
            }

            // Downsample to ~15-minute spacing so Canvas chart & Room remain snappy
            val sampledPoints = downsamplePoints(parsedPoints, minGapMs = 15 * 60_000L)

            val parsedHiLoRaw = rawHiLo.mapNotNull { dto ->
                VancouverTime.parseUtcIsoToEpoch(dto.eventDate)?.let { epoch ->
                    epoch to dto.value
                }
            }.sortedBy { it.first }

            val extremes = if (parsedHiLoRaw.size >= 2) {
                classifyExtremes(parsedHiLoRaw)
            } else {
                deriveExtremesFromCurve(sampledPoints)
            }

            tideDao.replaceTideData(points = sampledPoints, extremes = extremes)
            syncMetadataDao.upsertSync(SyncMetadataEntity(STREAM_KEY, nowMs))
        }
    }

    private suspend fun resolveStationUuid(): String {
        prefsRepo.getCachedStationUuid()?.takeIf { it.isNotBlank() }?.let { return it }
        val stations = dfoIwlsApi.findStations(code = POINT_ATKINSON_CODE)
        val match = stations.firstOrNull { it.code == POINT_ATKINSON_CODE }
            ?: stations.firstOrNull()
            ?: throw IllegalStateException("Point Atkinson station 07795 not found on DFO IWLS.")
        prefsRepo.saveStationUuid(match.id)
        return match.id
    }

    private fun downsamplePoints(
        points: List<TidePointEntity>,
        minGapMs: Long,
    ): List<TidePointEntity> {
        if (points.size <= 2) return points
        val out = ArrayList<TidePointEntity>(points.size / 4 + 2)
        var lastKept = Long.MIN_VALUE
        for ((index, p) in points.withIndex()) {
            if (index == 0 || index == points.lastIndex || p.epochMs - lastKept >= minGapMs) {
                out.add(p)
                lastKept = p.epochMs
            }
        }
        return out
    }

    private fun classifyExtremes(raw: List<Pair<Long, Double>>): List<TideExtremeEntity> {
        return raw.mapIndexed { idx, (epoch, height) ->
            val prev = raw.getOrNull(idx - 1)?.second
            val next = raw.getOrNull(idx + 1)?.second
            val isHigh = when {
                prev != null && next != null -> height >= prev && height >= next
                prev != null -> height > prev
                next != null -> height > next
                else -> height >= 2.5
            }
            TideExtremeEntity(epochMs = epoch, heightMeters = height, isHigh = isHigh)
        }
    }

    private fun deriveExtremesFromCurve(points: List<TidePointEntity>): List<TideExtremeEntity> {
        if (points.size < 3) return emptyList()
        val result = mutableListOf<TideExtremeEntity>()
        for (i in 1 until points.lastIndex) {
            val prev = points[i - 1].heightMeters
            val curr = points[i].heightMeters
            val next = points[i + 1].heightMeters
            if (curr >= prev && curr > next) {
                result.add(TideExtremeEntity(points[i].epochMs, curr, isHigh = true))
            } else if (curr <= prev && curr < next) {
                result.add(TideExtremeEntity(points[i].epochMs, curr, isHigh = false))
            }
        }
        return result
    }

    fun computeSnapshot(
        points: List<TidePointEntity>,
        extremes: List<TideExtremeEntity>,
        nowMs: Long = VancouverTime.nowMillis(),
    ): TideSnapshot? {
        if (points.size < 2) return null

        val currentHeight = interpolateHeight(points, nowMs)
        val futureHeight = interpolateHeight(points, nowMs + 15 * 60_000L)
        val pastHeight = interpolateHeight(points, nowMs - 15 * 60_000L)
        val isRising = futureHeight >= pastHeight

        val upcoming = extremes.filter { it.epochMs > nowMs }.sortedBy { it.epochMs }
        val nextExtreme = upcoming.firstOrNull()
        val nextHigh = upcoming.firstOrNull { it.isHigh }
        val nextLow = upcoming.firstOrNull { !it.isHigh }

        val todayPoints = points.filter { VancouverTime.isWithinToday(it.epochMs, nowMs) }
        val todayMin = todayPoints.minOfOrNull { it.heightMeters }
        val todayMax = todayPoints.maxOfOrNull { it.heightMeters }

        // Display window: [now - 4h, now + 44h] = 48-hour continuous tide curve
        val windowStart = nowMs - 4 * 3_600_000L
        val windowEnd = nowMs + 44 * 3_600_000L
        val chartPoints = points.filter { it.epochMs in windowStart..windowEnd }
            .ifEmpty { points }
        val chartExtremes = extremes.filter { it.epochMs in windowStart..windowEnd }

        return TideSnapshot(
            currentHeightMeters = currentHeight,
            isRising = isRising,
            nextExtreme = nextExtreme,
            nextHigh = nextHigh,
            nextLow = nextLow,
            todayMinMeters = todayMin,
            todayMaxMeters = todayMax,
            chartPoints = chartPoints,
            chartExtremes = chartExtremes,
        )
    }

    fun interpolateHeight(points: List<TidePointEntity>, targetEpochMs: Long): Double {
        if (points.isEmpty()) return 0.0
        if (targetEpochMs <= points.first().epochMs) return points.first().heightMeters
        if (targetEpochMs >= points.last().epochMs) return points.last().heightMeters

        var low = 0
        var high = points.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val midTime = points[mid].epochMs
            when {
                midTime < targetEpochMs -> low = mid + 1
                midTime > targetEpochMs -> high = mid - 1
                else -> return points[mid].heightMeters
            }
        }
        val before = points[high.coerceAtLeast(0)]
        val after = points[low.coerceAtMost(points.lastIndex)]
        val span = (after.epochMs - before.epochMs).toDouble()
        if (abs(span) < 1.0) return before.heightMeters
        val fraction = (targetEpochMs - before.epochMs) / span
        return before.heightMeters + (after.heightMeters - before.heightMeters) * fraction
    }
}
