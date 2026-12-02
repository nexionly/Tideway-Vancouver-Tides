package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TideExtremeEntity
import com.example.ui.components.BentoMetricTile
import com.example.ui.components.HeroCoastalCard
import com.example.ui.components.InteractiveTideChart
import com.example.ui.components.StatusPill
import com.example.ui.components.TideMiniCurve
import com.example.ui.components.VancouverFooter
import com.example.ui.theme.TidewayThemeTokens
import com.example.ui.viewmodel.TidewayUiState
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.VancouverTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TidesScreen(
    uiState: TidewayUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.tideSnapshot
    val unitSystem = uiState.preferences.unitSystem
    val tokens = TidewayThemeTokens.colors

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshingTides,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .testTag("tides_screen"),
    ) {
        if (snapshot == null) {
            TidesEmptyState(
                isLoading = uiState.isRefreshingTides,
                error = uiState.tideError,
                onRetry = onRefresh,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Primary Hero Tile
                item(key = "tide_hero") {
                    HeroCoastalCard(
                        backgroundImageRes = R.drawable.img_hero_ocean_1796170213447,
                        imageContentDescription = stringResource(R.string.cd_tide_hero_bg),
                        accentTint = tokens.chartAccent,
                        modifier = Modifier.testTag("tide_hero_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.station_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.heroTextSecondary,
                            )
                            StatusPill(
                                text = if (snapshot.isRising) {
                                    stringResource(R.string.tide_status_rising)
                                } else {
                                    stringResource(R.string.tide_status_falling)
                                },
                                accentColor = if (snapshot.isRising) tokens.chartAccent else tokens.chartSecondary,
                                icon = if (snapshot.isRising) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                onHeroDark = true,
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = UnitFormatters.formatHeightValue(snapshot.currentHeightMeters, unitSystem),
                                style = MaterialTheme.typography.displayLarge,
                                color = tokens.heroTextPrimary,
                                modifier = Modifier.testTag("current_tide_height"),
                            )
                            Text(
                                text = UnitFormatters.heightUnit(unitSystem),
                                style = MaterialTheme.typography.headlineMedium,
                                color = tokens.chartAccent,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val nextExtreme = snapshot.nextExtreme
                        if (nextExtreme != null) {
                            val label = if (nextExtreme.isHigh) "High" else "Low"
                            val countdown = VancouverTime.formatCountdown(nextExtreme.epochMs - uiState.nowEpochMs)
                            val targetTime = VancouverTime.formatTime12h(nextExtreme.epochMs)
                            val targetHeight = UnitFormatters.formatHeight(nextExtreme.heightMeters, unitSystem)
                            Text(
                                text = "$label in $countdown · $targetTime ($targetHeight)",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.heroTextPrimary.copy(alpha = 0.92f),
                                modifier = Modifier.testTag("next_tide_countdown"),
                            )
                        }
                    }
                }

                // 2. Next High & Next Low Bento Sparkline Cards
                item(key = "tide_extremes_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TideExtremeBentoCard(
                            title = stringResource(R.string.tide_next_high),
                            extreme = snapshot.nextHigh,
                            isHigh = true,
                            unitSystem = unitSystem,
                            nowEpochMs = uiState.nowEpochMs,
                            accentColor = tokens.chartAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("next_high_card"),
                        )
                        TideExtremeBentoCard(
                            title = stringResource(R.string.tide_next_low),
                            extreme = snapshot.nextLow,
                            isHigh = false,
                            unitSystem = unitSystem,
                            nowEpochMs = uiState.nowEpochMs,
                            accentColor = tokens.chartSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("next_low_card"),
                        )
                    }
                }

                // 3. Interactive 48-Hour Tide Chart
                item(key = "tide_chart") {
                    BentoMetricTile {
                        InteractiveTideChart(
                            points = snapshot.chartPoints,
                            extremes = snapshot.chartExtremes,
                            nowEpochMs = uiState.nowEpochMs,
                            unitSystem = unitSystem,
                        )
                    }
                }

                // 4. Today's Range + Wind & Daylight Marine Context Bento Row
                item(key = "tide_context_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Today's Tidal Range
                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Height,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.tide_today_range),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val minM = snapshot.todayMinMeters
                            val maxM = snapshot.todayMaxMeters
                            if (minM != null && maxM != null) {
                                val swing = (maxM - minM).coerceAtLeast(0.0)
                                Text(
                                    text = UnitFormatters.formatHeight(swing, unitSystem),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${UnitFormatters.formatHeight(minM, unitSystem)} → ${UnitFormatters.formatHeight(maxM, unitSystem)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = "—",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        // Coastal Wind & Sunrise/Sunset Context
                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            val marineCtx = uiState.marineContext
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Air,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.tide_wind_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (marineCtx != null) {
                                val dir = UnitFormatters.formatCompassDirection(marineCtx.windDirectionDeg)
                                val spd = UnitFormatters.formatWindSpeed(marineCtx.windSpeedKmh, unitSystem)
                                Text(
                                    text = "$dir $spd",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val sunriseMs = VancouverTime.parseVancouverLocalIsoToEpoch(marineCtx.sunriseIso)
                                val sunsetMs = VancouverTime.parseVancouverLocalIsoToEpoch(marineCtx.sunsetIso)
                                val sunText = if (sunriseMs != null && sunsetMs != null) {
                                    "${VancouverTime.formatTime12h(sunriseMs)} – ${VancouverTime.formatTime12h(sunsetMs)}"
                                } else {
                                    "Air ${UnitFormatters.formatTemperature(marineCtx.airTempC, unitSystem)}"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WbTwilight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = sunText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            } else {
                                Text(
                                    text = "Syncing…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // 5. Minimal Vancouver Local Clock Footer
                item(key = "tide_footer") {
                    VancouverFooter(
                        nowEpochMs = uiState.nowEpochMs,
                        lastSyncedMs = uiState.tideLastSyncedMs,
                        errorMessage = uiState.tideError,
                        onRetry = onRefresh,
                    )
                }
            }
        }
    }
}

@Composable
private fun TideExtremeBentoCard(
    title: String,
    extreme: TideExtremeEntity?,
    isHigh: Boolean,
    unitSystem: UnitSystem,
    nowEpochMs: Long,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    BentoMetricTile(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TideMiniCurve(
                isHigh = isHigh,
                accentColor = accentColor,
                modifier = Modifier
                    .width(46.dp)
                    .height(22.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (extreme != null) {
            Text(
                text = UnitFormatters.formatHeight(extreme.heightMeters, unitSystem),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${VancouverTime.formatTime12h(extreme.epochMs)} · ${VancouverTime.formatDayShort(extreme.epochMs, nowEpochMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
            )
        } else {
            Text(
                text = "—",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TidesEmptyState(
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Loading Point Atkinson tides…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Water,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = error ?: stringResource(R.string.tide_empty_message),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("tides_empty_retry"),
                ) {
                    Text(text = stringResource(R.string.error_retry))
                }
            }
        }
    }
}
