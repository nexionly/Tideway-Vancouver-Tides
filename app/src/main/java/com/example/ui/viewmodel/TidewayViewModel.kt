package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BeachWaterEntity
import com.example.data.local.MarineContextEntity
import com.example.data.local.TidewayDatabase
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.MarineNetworkModule
import com.example.data.remote.VchPortalFetcher
import com.example.data.repository.TideRepository
import com.example.data.repository.TideSnapshot
import com.example.data.repository.UvRepository
import com.example.data.repository.UvSnapshot
import com.example.data.repository.WaterQualityRepository
import com.example.util.FitzpatrickSkinType
import com.example.util.ThemePreference
import com.example.util.UnitSystem
import com.example.util.VancouverTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: TidewayDatabase = TidewayDatabase.getInstance(appContext)
    val prefsRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)

    val tideRepository: TideRepository = TideRepository(
        dfoIwlsApi = MarineNetworkModule.dfoIwlsApi,
        tideDao = database.tideDao(),
        syncMetadataDao = database.syncMetadataDao(),
        prefsRepo = prefsRepository,
    )

    val uvRepository: UvRepository = UvRepository(
        openMeteoForecastApi = MarineNetworkModule.openMeteoForecastApi,
        uvDao = database.uvDao(),
        tideDao = database.tideDao(),
        syncMetadataDao = database.syncMetadataDao(),
    )

    val waterQualityRepository: WaterQualityRepository = WaterQualityRepository(
        openMeteoMarineApi = MarineNetworkModule.openMeteoMarineApi,
        vchPortalFetcher = VchPortalFetcher(MarineNetworkModule.okHttpClient),
        beachWaterDao = database.beachWaterDao(),
        syncMetadataDao = database.syncMetadataDao(),
    )
}

data class TidewayUiState(
    val preferences: UserPreferences = UserPreferences(),
    val nowEpochMs: Long = VancouverTime.nowMillis(),
    val tideSnapshot: TideSnapshot? = null,
    val marineContext: MarineContextEntity? = null,
    val uvSnapshot: UvSnapshot? = null,
    val beaches: List<BeachWaterEntity> = emptyList(),
    val selectedBeach: BeachWaterEntity? = null,
    val searchQuery: String = "",
    val isRefreshingTides: Boolean = false,
    val isRefreshingUv: Boolean = false,
    val isRefreshingWater: Boolean = false,
    val tideLastSyncedMs: Long? = null,
    val uvLastSyncedMs: Long? = null,
    val waterLastSyncedMs: Long? = null,
    val tideError: String? = null,
    val uvError: String? = null,
    val waterError: String? = null,
) {
    val isAnyRefreshing: Boolean
        get() = isRefreshingTides || isRefreshingUv || isRefreshingWater

    val filteredBeaches: List<BeachWaterEntity>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return beaches
            return beaches.filter {
                it.name.lowercase().contains(q) ||
                    it.area.lowercase().contains(q) ||
                    it.vchStationCodes.lowercase().contains(q)
            }
        }
}

class TidewayViewModel(
    private val prefsRepo: UserPreferencesRepository,
    private val tideRepo: TideRepository,
    private val uvRepo: UvRepository,
    private val waterRepo: WaterQualityRepository,
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val refreshingTides = MutableStateFlow(false)
    private val refreshingUv = MutableStateFlow(false)
    private val refreshingWater = MutableStateFlow(false)
    private val tideError = MutableStateFlow<String?>(null)
    private val uvError = MutableStateFlow<String?>(null)
    private val waterError = MutableStateFlow<String?>(null)

    // Ticks every 30 seconds so countdowns, "Now" marker, and Vancouver footer clock stay live
    private val vancouverClockFlow = flow {
        while (true) {
            emit(VancouverTime.nowMillis())
            delay(30_000L)
        }
    }

    private data class TideBundle(
        val snapshot: TideSnapshot?,
        val context: MarineContextEntity?,
        val lastSynced: Long?,
        val isRefreshing: Boolean,
        val error: String?,
    )

    private data class UvBundle(
        val snapshot: UvSnapshot?,
        val lastSynced: Long?,
        val isRefreshing: Boolean,
        val error: String?,
    )

    private data class WaterBundle(
        val beaches: List<BeachWaterEntity>,
        val lastSynced: Long?,
        val isRefreshing: Boolean,
        val error: String?,
        val query: String,
    )

    private val tideBundleFlow = combine(
        tideRepo.tidePointsFlow,
        tideRepo.tideExtremesFlow,
        tideRepo.marineContextFlow,
        tideRepo.lastSyncedFlow,
        vancouverClockFlow,
    ) { points, extremes, context, synced, nowMs ->
        Triple(tideRepo.computeSnapshot(points, extremes, nowMs), context, synced)
    }.combine(refreshingTides) { triple, loading ->
        Pair(triple, loading)
    }.combine(tideError) { (triple, loading), err ->
        TideBundle(
            snapshot = triple.first,
            context = triple.second,
            lastSynced = triple.third,
            isRefreshing = loading,
            error = err,
        )
    }

    private val uvBundleFlow = combine(
        uvRepo.uvHourlyFlow,
        uvRepo.marineContextFlow,
        uvRepo.lastSyncedFlow,
        vancouverClockFlow,
    ) { hourly, context, synced, nowMs ->
        uvRepo.computeSnapshot(hourly, context, nowMs) to synced
    }.combine(refreshingUv) { pair, loading ->
        Triple(pair.first, pair.second, loading)
    }.combine(uvError) { (snap, synced, loading), err ->
        UvBundle(
            snapshot = snap,
            lastSynced = synced,
            isRefreshing = loading,
            error = err,
        )
    }

    private val waterBundleFlow = combine(
        waterRepo.beachesFlow,
        waterRepo.lastSyncedFlow,
        refreshingWater,
        waterError,
        searchQueryFlow,
    ) { beaches, synced, loading, err, query ->
        WaterBundle(
            beaches = beaches,
            lastSynced = synced,
            isRefreshing = loading,
            error = err,
            query = query,
        )
    }

    val uiState: StateFlow<TidewayUiState> = combine(
        prefsRepo.preferencesFlow,
        vancouverClockFlow,
        tideBundleFlow,
        uvBundleFlow,
        waterBundleFlow,
    ) { prefs, nowMs, tides, uv, water ->
        val selected = water.beaches.firstOrNull { it.id == prefs.selectedBeachId }
            ?: water.beaches.firstOrNull { it.isFavorite }
            ?: water.beaches.firstOrNull()

        TidewayUiState(
            preferences = prefs,
            nowEpochMs = nowMs,
            tideSnapshot = tides.snapshot,
            marineContext = tides.context,
            uvSnapshot = uv.snapshot,
            beaches = water.beaches,
            selectedBeach = selected,
            searchQuery = water.query,
            isRefreshingTides = tides.isRefreshing,
            isRefreshingUv = uv.isRefreshing,
            isRefreshingWater = water.isRefreshing,
            tideLastSyncedMs = tides.lastSynced,
            uvLastSyncedMs = uv.lastSynced,
            waterLastSyncedMs = water.lastSynced,
            tideError = tides.error,
            uvError = uv.error,
            waterError = water.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TidewayUiState(),
    )

    init {
        viewModelScope.launch {
            waterRepo.ensureSeeded()
        }
        refreshAll()
    }

    fun refreshAll() {
        refreshTides()
        refreshUv()
        refreshWaterQuality()
    }

    fun refreshTides() {
        if (refreshingTides.value) return
        viewModelScope.launch {
            refreshingTides.value = true
            tideError.value = null
            tideRepo.refreshTides().onFailure { e ->
                tideError.value = e.localizedMessage ?: "Unable to sync DFO tide predictions."
            }
            refreshingTides.value = false
        }
    }

    fun refreshUv() {
        if (refreshingUv.value) return
        viewModelScope.launch {
            refreshingUv.value = true
            uvError.value = null
            uvRepo.refreshUvAndMarineWeather().onFailure { e ->
                uvError.value = e.localizedMessage ?: "Unable to sync UV and weather forecast."
            }
            refreshingUv.value = false
        }
    }

    fun refreshWaterQuality() {
        if (refreshingWater.value) return
        viewModelScope.launch {
            refreshingWater.value = true
            waterError.value = null
            waterRepo.refreshBeaches().onFailure { e ->
                waterError.value = e.localizedMessage ?: "Unable to sync beach water quality."
            }
            refreshingWater.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectBeach(beachId: String) {
        viewModelScope.launch {
            prefsRepo.setSelectedBeachId(beachId)
        }
    }

    fun toggleFavoriteBeach(beach: BeachWaterEntity) {
        viewModelScope.launch {
            waterRepo.toggleFavorite(beach.id, beach.isFavorite)
        }
    }

    fun setUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch {
            prefsRepo.setUnitSystem(unitSystem)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            prefsRepo.setThemePreference(theme)
        }
    }

    fun setSkinType(skinType: FitzpatrickSkinType) {
        viewModelScope.launch {
            prefsRepo.setSkinType(skinType)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TidewayViewModel(
                prefsRepo = container.prefsRepository,
                tideRepo = container.tideRepository,
                uvRepo = container.uvRepository,
                waterRepo = container.waterQualityRepository,
            ) as T
        }
    }
}
