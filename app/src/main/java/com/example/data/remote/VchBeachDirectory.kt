package com.example.data.remote

import com.example.util.VancouverTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class CanonicalBeach(
    val id: String,
    val name: String,
    val area: String,
    val latitude: Double,
    val longitude: Double,
    val marineZone: MarineZone,
    val vchStationCodes: String,
    val isFreshwater: Boolean = false,
    val searchKeywords: List<String> = emptyList(),
)

enum class MarineZone(val lat: Double, val lon: Double) {
    ENGLISH_BAY(49.28, -123.17),
    HOWE_SOUND(49.36, -123.26),
}

data class VchBeachLiveResult(
    val status: String, // SAFE, ADVISORY, CLOSED, OFF_SEASON
    val ecoliGeoMean: Int?,
    val sampledDateIso: String?,
    val isSeasonalOff: Boolean,
    val statusNote: String,
)

object VchBeachDirectory {
    const val VCH_OFFICIAL_URL = "https://www.vch.ca/en/service/public-beach-water-quality"

    val beaches: List<CanonicalBeach> = listOf(
        CanonicalBeach(
            id = "kitsilano",
            name = "Kitsilano Beach",
            area = "English Bay · South",
            latitude = 49.2747,
            longitude = -123.1544,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 501 · 502 · 503",
            searchKeywords = listOf("kits", "kitsilano", "kits point"),
        ),
        CanonicalBeach(
            id = "english_bay",
            name = "English Bay Beach",
            area = "West End · Downtown",
            latitude = 49.2863,
            longitude = -123.1435,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 303 · 304 · 305",
            searchKeywords = listOf("first beach", "west end", "denman"),
        ),
        CanonicalBeach(
            id = "jericho",
            name = "Jericho Beach",
            area = "Point Grey",
            latitude = 49.2724,
            longitude = -123.1965,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 505 · 506",
            searchKeywords = listOf("jericho", "point grey"),
        ),
        CanonicalBeach(
            id = "spanish_banks",
            name = "Spanish Banks",
            area = "Point Grey · West",
            latitude = 49.2775,
            longitude = -123.2190,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 507 · 508 · 509",
            searchKeywords = listOf("spanish banks", "ubc", "extension"),
        ),
        CanonicalBeach(
            id = "third_beach",
            name = "Third Beach",
            area = "Stanley Park · West",
            latitude = 49.3027,
            longitude = -123.1574,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 301",
            searchKeywords = listOf("stanley park", "third"),
        ),
        CanonicalBeach(
            id = "sunset_beach",
            name = "Sunset Beach",
            area = "False Creek Mouth",
            latitude = 49.2797,
            longitude = -123.1384,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 306",
            searchKeywords = listOf("sunset", "false creek"),
        ),
        CanonicalBeach(
            id = "locarno",
            name = "Locarno Beach",
            area = "Point Grey",
            latitude = 49.2756,
            longitude = -123.2054,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 507A",
            searchKeywords = listOf("locarno"),
        ),
        CanonicalBeach(
            id = "second_beach",
            name = "Second Beach",
            area = "Stanley Park · South",
            latitude = 49.2952,
            longitude = -123.1508,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 302",
            searchKeywords = listOf("second beach", "stanley park"),
        ),
        CanonicalBeach(
            id = "trout_lake",
            name = "Trout Lake",
            area = "East Vancouver · Freshwater",
            latitude = 49.2557,
            longitude = -123.0630,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 515",
            isFreshwater = true,
            searchKeywords = listOf("john hendry", "trout lake", "freshwater"),
        ),
        CanonicalBeach(
            id = "ambleside",
            name = "Ambleside Beach",
            area = "West Vancouver · North Shore",
            latitude = 49.3267,
            longitude = -123.1505,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 101 · 102",
            searchKeywords = listOf("west van", "north shore", "ambleside"),
        ),
        CanonicalBeach(
            id = "deep_cove",
            name = "Deep Cove",
            area = "North Vancouver · Indian Arm",
            latitude = 49.3282,
            longitude = -122.9488,
            marineZone = MarineZone.ENGLISH_BAY,
            vchStationCodes = "VCH 112",
            searchKeywords = listOf("panorama", "north shore", "deep cove"),
        ),
        CanonicalBeach(
            id = "bowen_sandy",
            name = "Sandy Beach",
            area = "Bowen Island · Howe Sound",
            latitude = 49.3792,
            longitude = -123.3324,
            marineZone = MarineZone.HOWE_SOUND,
            vchStationCodes = "VCH 125",
            searchKeywords = listOf("bowen island", "howe sound", "snug cove"),
        ),
    )
}

class VchPortalFetcher(private val client: OkHttpClient) {

    /**
     * Fetches the official VCH Public Beach Water Quality portal HTML and extracts active
     * advisory/closure mentions per canonical Vancouver beach. Never fabricates E. coli counts.
     */
    suspend fun fetchLiveBeachStatuses(nowMs: Long = VancouverTime.nowMillis()): Map<String, VchBeachLiveResult> =
        withContext(Dispatchers.IO) {
            val inSeason = VancouverTime.isVchMonitoringSeason(nowMs)
            val todayIso = VancouverTime.formatIsoDateVancouver(nowMs)

            val rawText = try {
                val request = Request.Builder()
                    .url(VchBeachDirectory.VCH_OFFICIAL_URL)
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) "" else response.body?.string().orEmpty()
                }
            } catch (_: Exception) {
                ""
            }

            val normalizedPlainText = rawText
                .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .lowercase()

            val pageFetched = normalizedPlainText.length > 500
            val ecoliPattern = Regex("(\\d{1,4})\\s*(?:e\\.?\\s*coli|cfu)")

            VchBeachDirectory.beaches.associate { beach ->
                val searchTerms = listOf(beach.name.lowercase()) + beach.searchKeywords
                var matchedWindow: String? = null
                if (pageFetched) {
                    for (term in searchTerms) {
                        val idx = normalizedPlainText.indexOf(term)
                        if (idx >= 0) {
                            val start = (idx - 80).coerceAtLeast(0)
                            val end = (idx + 220).coerceAtMost(normalizedPlainText.length)
                            matchedWindow = normalizedPlainText.substring(start, end)
                            break
                        }
                    }
                }

                val isClosed = matchedWindow?.let {
                    it.contains("closed") || it.contains("closure") || it.contains("do not swim")
                } == true

                val hasAdvisory = matchedWindow?.let {
                    it.contains("advisory") || it.contains("warning") || it.contains("high bacteria")
                } == true

                val parsedEcoli = matchedWindow?.let { win ->
                    ecoliPattern.find(win)?.groupValues?.getOrNull(1)?.toIntOrNull()
                }

                val result = when {
                    isClosed -> VchBeachLiveResult(
                        status = "CLOSED",
                        ecoliGeoMean = parsedEcoli,
                        sampledDateIso = todayIso,
                        isSeasonalOff = false,
                        statusNote = "Active closure noted on VCH portal. Avoid water contact.",
                    )
                    hasAdvisory -> VchBeachLiveResult(
                        status = "ADVISORY",
                        ecoliGeoMean = parsedEcoli,
                        sampledDateIso = todayIso,
                        isSeasonalOff = false,
                        statusNote = "Water quality advisory listed on VCH portal. Verify before swimming.",
                    )
                    !inSeason -> VchBeachLiveResult(
                        status = "OFF_SEASON",
                        ecoliGeoMean = parsedEcoli,
                        sampledDateIso = null,
                        isSeasonalOff = true,
                        statusNote = "VCH routine E. coli sampling runs May–September. No active advisories found.",
                    )
                    else -> VchBeachLiveResult(
                        status = "SAFE",
                        ecoliGeoMean = parsedEcoli,
                        sampledDateIso = if (pageFetched) todayIso else null,
                        isSeasonalOff = false,
                        statusNote = if (pageFetched) {
                            "No active VCH swimming advisories listed for this beach."
                        } else {
                            "Open official VCH portal to confirm latest lab report."
                        },
                    )
                }

                beach.id to result
            }
        }
}
