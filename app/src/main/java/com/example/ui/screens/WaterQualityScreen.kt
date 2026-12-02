package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BeachWaterEntity
import com.example.ui.components.BentoMetricTile
import com.example.ui.components.HeroCoastalCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VancouverFooter
import com.example.ui.theme.TidewayExtendedColors
import com.example.ui.theme.TidewayThemeTokens
import com.example.ui.viewmodel.TidewayUiState
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.VancouverTime
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterQualityScreen(
    uiState: TidewayUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectBeach: (String) -> Unit,
    onToggleFavorite: (BeachWaterEntity) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tokens = TidewayThemeTokens.colors
    val unitSystem = uiState.preferences.unitSystem
    val selected = uiState.selectedBeach
    val filtered = uiState.filteredBeaches
    val favorites = filtered.filter { it.isFavorite }
    val others = filtered.filter { !it.isFavorite }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshingWater,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .testTag("water_quality_screen"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Selected Beach Safety Hero Card
            if (selected != null) {
                item(key = "water_hero_${selected.id}") {
                    val statusColor = statusColorFor(selected.status, tokens)
                    HeroCoastalCard(
                        backgroundImageRes = R.drawable.img_hero_shore_1796170215410,
                        imageContentDescription = stringResource(R.string.cd_shore_hero_bg),
                        accentTint = statusColor,
                        modifier = Modifier.testTag("water_hero_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(
                                text = statusLabelFor(selected.status),
                                accentColor = statusColor,
                                onHeroDark = true,
                            )
                            IconButton(
                                onClick = { onToggleFavorite(selected) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("hero_favorite_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (selected.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = stringResource(R.string.cd_toggle_favorite),
                                    tint = if (selected.isFavorite) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = selected.name,
                            style = MaterialTheme.typography.headlineLarge,
                            color = tokens.heroTextPrimary,
                            modifier = Modifier.testTag("selected_beach_name"),
                        )
                        Text(
                            text = "${selected.area} · ${selected.vchStationCodes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.heroTextSecondary,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // E. coli Geometric Mean Metric + Official VCH Link
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.water_ecoli_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.heroTextSecondary,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                if (selected.ecoliGeoMean != null) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "${selected.ecoliGeoMean}",
                                            style = MaterialTheme.typography.displaySmall,
                                            color = tokens.heroTextPrimary,
                                        )
                                        Text(
                                            text = "CFU / 100 mL",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = statusColor,
                                            modifier = Modifier.padding(bottom = 5.dp),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (selected.isSeasonalOff) "Off-Season" else "No Advisory",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = tokens.heroTextPrimary,
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .testTag("verify_vch_button")
                                    .clickable(role = Role.Button) {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(selected.vchReportUrl))
                                        runCatching { context.startActivity(intent) }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.water_verify_vch),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = selected.statusNote.ifBlank { stringResource(R.string.water_ecoli_threshold) },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.heroTextSecondary,
                        )
                    }
                }

                // 2. Water Temp / Swell & Salinity / Recency Bento Tiles
                item(key = "water_metrics_row_${selected.id}") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Thermostat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.water_temp_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = selected.waterTempC?.let { UnitFormatters.formatTemperature(it, unitSystem) } ?: "—",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val waveText = selected.waveHeightM?.let {
                                if (it <= 0.01) "Sheltered / flat" else "Swell ${UnitFormatters.formatWaveHeight(it, unitSystem)}"
                            } ?: "Live marine SST"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Waves,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = waveText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }

                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.water_salinity_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val salText = selected.salinityPsu?.let {
                                if (it < 1.0) "Fresh" else String.format(Locale.US, "%.1f PSU", it)
                            } ?: "—"
                            Text(
                                text = salText,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = VancouverTime.formatDaysSinceDate(selected.sampledDateIso, uiState.nowEpochMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Fast Beach Search Bar
            item(key = "beach_search") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.water_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("beach_search_clear"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = tokens.cardBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("beach_search_input"),
                )
            }

            // 4. Favorites Section
            if (favorites.isNotEmpty()) {
                item(key = "favorites_header") {
                    Text(
                        text = stringResource(R.string.water_favorites_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                    )
                }
                items(favorites, key = { "fav_${it.id}" }) { beach ->
                    BeachDirectoryRow(
                        beach = beach,
                        isSelected = beach.id == selected?.id,
                        unitSystem = unitSystem,
                        tokens = tokens,
                        onSelect = { onSelectBeach(beach.id) },
                        onToggleFavorite = { onToggleFavorite(beach) },
                    )
                }
            }

            // 5. All Vancouver & North Shore Beaches Section
            if (others.isNotEmpty()) {
                item(key = "all_beaches_header") {
                    Text(
                        text = stringResource(R.string.water_all_beaches_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                }
                items(others, key = { "all_${it.id}" }) { beach ->
                    BeachDirectoryRow(
                        beach = beach,
                        isSelected = beach.id == selected?.id,
                        unitSystem = unitSystem,
                        tokens = tokens,
                        onSelect = { onSelectBeach(beach.id) },
                        onToggleFavorite = { onToggleFavorite(beach) },
                    )
                }
            }

            if (filtered.isEmpty()) {
                item(key = "no_matches") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No matching beaches found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 6. Minimal Vancouver Footer
            item(key = "water_footer") {
                VancouverFooter(
                    nowEpochMs = uiState.nowEpochMs,
                    lastSyncedMs = uiState.waterLastSyncedMs,
                    errorMessage = uiState.waterError,
                    onRetry = onRefresh,
                )
            }
        }
    }
}

@Composable
private fun BeachDirectoryRow(
    beach: BeachWaterEntity,
    isSelected: Boolean,
    unitSystem: UnitSystem,
    tokens: TidewayExtendedColors,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val statusColor = statusColorFor(beach.status, tokens)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .testTag("beach_row_${beach.id}")
            .clickable(role = Role.Button, onClick = onSelect),
        shape = shape,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.cardBorder,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = beach.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = compactStatusLabel(beach.status),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = beach.area,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                beach.waterTempC?.let { temp ->
                    Text(
                        text = UnitFormatters.formatTemperature(temp, unitSystem),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fav_btn_${beach.id}"),
                ) {
                    Icon(
                        imageVector = if (beach.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = stringResource(R.string.cd_toggle_favorite),
                        tint = if (beach.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun statusLabelFor(status: String): String {
    return when (status) {
        "SAFE" -> stringResource(R.string.water_status_safe)
        "ADVISORY" -> stringResource(R.string.water_status_advisory)
        "CLOSED" -> stringResource(R.string.water_status_closed)
        else -> stringResource(R.string.water_status_off_season)
    }
}

private fun compactStatusLabel(status: String): String {
    return when (status) {
        "SAFE" -> "Safe"
        "ADVISORY" -> "Advisory"
        "CLOSED" -> "Closed"
        else -> "Off-Season"
    }
}

private fun statusColorFor(status: String, tokens: TidewayExtendedColors): Color {
    return when (status) {
        "SAFE" -> tokens.waterSafe
        "ADVISORY" -> tokens.waterAdvisory
        "CLOSED" -> tokens.waterClosed
        else -> tokens.waterOffSeason
    }
}
