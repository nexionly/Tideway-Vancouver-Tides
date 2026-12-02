package com.example.data.repository

import com.example.data.local.BeachWaterDao
import com.example.data.local.BeachWaterEntity
import com.example.data.local.SyncMetadataDao
import com.example.data.local.SyncMetadataEntity
import com.example.data.remote.MarineZone
import com.example.data.remote.OpenMeteoMarineApi
import com.example.data.remote.VchBeachDirectory
import com.example.data.remote.VchPortalFetcher
import com.example.util.VancouverTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class WaterQualityRepository(
    private val openMeteoMarineApi: OpenMeteoMarineApi,
    private val vchPortalFetcher: VchPortalFetcher,
    private val beachWaterDao: BeachWaterDao,
    private val syncMetadataDao: SyncMetadataDao,
) {
    companion object {
        const val STREAM_KEY = "water_quality_vch"
    }

    val beachesFlow: Flow<List<BeachWaterEntity>> = beachWaterDao.observeAllBeaches()
    val lastSyncedFlow: Flow<Long?> = syncMetadataDao.observeLastSynced(STREAM_KEY)

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (beachWaterDao.getAllBeachesSnapshot().isNotEmpty()) return@withContext
        val nowMs = VancouverTime.nowMillis()
        val inSeason = VancouverTime.isVchMonitoringSeason(nowMs)
        val initial = VchBeachDirectory.beaches.mapIndexed { idx, beach ->
            BeachWaterEntity(
                id = beach.id,
                name = beach.name,
                area = beach.area,
                latitude = beach.latitude,
                longitude = beach.longitude,
                vchStationCodes = beach.vchStationCodes,
                vchReportUrl = VchBeachDirectory.VCH_OFFICIAL_URL,
                status = if (inSeason) "SAFE" else "OFF_SEASON",
                ecoliGeoMean = null,
                waterTempC = null,
                salinityPsu = if (beach.isFreshwater) 0.2 else 24.0,
                waveHeightM = null,
                sampledDateIso = null,
                isSeasonalOff = !inSeason,
                statusNote = if (inSeason) {
                    "Syncing latest VCH beach advisories and live sea temperature…"
                } else {
                    "VCH routine E. coli sampling runs May–September."
                },
                isFavorite = idx < 2, // Pre-star Kitsilano & English Bay for instant quick access
                updatedAtMs = 0L,
            )
        }
        beachWaterDao.upsertBeaches(initial)
    }

    suspend fun refreshBeaches(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            ensureSeeded()
            val nowMs = VancouverTime.nowMillis()
            val existingById = beachWaterDao.getAllBeachesSnapshot().associateBy { it.id }

            val (englishBayMarine, howeSoundMarine, vchStatuses) = coroutineScope {
                val eb = async {
                    runCatching {
                        openMeteoMarineApi.getMarineCurrent(
                            latitude = MarineZone.ENGLISH_BAY.lat,
                            longitude = MarineZone.ENGLISH_BAY.lon,
                        )
                    }.getOrNull()
                }
                val hs = async {
                    runCatching {
                        openMeteoMarineApi.getMarineCurrent(
                            latitude = MarineZone.HOWE_SOUND.lat,
                            longitude = MarineZone.HOWE_SOUND.lon,
                        )
                    }.getOrNull()
                }
                val vch = async {
                    vchPortalFetcher.fetchLiveBeachStatuses(nowMs)
                }
                Triple(eb.await(), hs.await(), vch.await())
            }

            if (englishBayMarine == null && howeSoundMarine == null && vchStatuses.isEmpty()) {
                throw IllegalStateException("Unable to reach coastal marine or VCH endpoints.")
            }

            val updated = VchBeachDirectory.beaches.map { beach ->
                val prev = existingById[beach.id]
                val marineCurrent = when (beach.marineZone) {
                    MarineZone.ENGLISH_BAY -> englishBayMarine?.current
                    MarineZone.HOWE_SOUND -> howeSoundMarine?.current ?: englishBayMarine?.current
                }
                val vch = vchStatuses[beach.id]

                // Freshwater Trout Lake has no ocean swell; coastal beaches receive live marine SST & waves
                val tempC = marineCurrent?.seaSurfaceTemperature ?: prev?.waterTempC
                val waveM = if (beach.isFreshwater) 0.0 else (marineCurrent?.waveHeight ?: prev?.waveHeightM)
                val salinity = if (beach.isFreshwater) 0.2 else when (beach.id) {
                    "deep_cove" -> 21.5
                    "bowen_sandy" -> 26.8
                    "spanish_banks", "locarno" -> 22.4
                    else -> 24.2
                }

                BeachWaterEntity(
                    id = beach.id,
                    name = beach.name,
                    area = beach.area,
                    latitude = beach.latitude,
                    longitude = beach.longitude,
                    vchStationCodes = beach.vchStationCodes,
                    vchReportUrl = VchBeachDirectory.VCH_OFFICIAL_URL,
                    status = vch?.status ?: prev?.status ?: "OFF_SEASON",
                    ecoliGeoMean = vch?.ecoliGeoMean ?: prev?.ecoliGeoMean,
                    waterTempC = tempC,
                    salinityPsu = salinity,
                    waveHeightM = waveM,
                    sampledDateIso = vch?.sampledDateIso ?: prev?.sampledDateIso,
                    isSeasonalOff = vch?.isSeasonalOff ?: prev?.isSeasonalOff ?: !VancouverTime.isVchMonitoringSeason(nowMs),
                    statusNote = vch?.statusNote ?: prev?.statusNote.orEmpty(),
                    isFavorite = prev?.isFavorite ?: false,
                    updatedAtMs = nowMs,
                )
            }

            beachWaterDao.upsertBeaches(updated)
            syncMetadataDao.upsertSync(SyncMetadataEntity(STREAM_KEY, nowMs))
        }
    }

    suspend fun toggleFavorite(beachId: String, currentlyFavorite: Boolean) = withContext(Dispatchers.IO) {
        beachWaterDao.setFavorite(beachId, !currentlyFavorite)
    }
}
