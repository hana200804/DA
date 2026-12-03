package com.signa.app.ui.directions.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.map.MapServiceProblem
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.ui.directions.DirectionsActions
import com.signa.app.ui.directions.DirectionsUiState
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil

@Composable
internal fun AddressResults(state: DirectionsUiState, actions: DirectionsActions) {
    if (state.destination != null || (state.query.length < 3 && !state.isResolving && state.placeProblem == null)) return
    Surface(shape = RoundedCornerShape(14.dp), shadowElevation = 4.dp) {
        Column(Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()).padding(12.dp)) {
            when {
                state.isSearching || state.isResolving -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(if (state.isResolving) R.string.place_resolving else R.string.place_searching), style = MaterialTheme.typography.bodyMedium)
                }
                state.placeProblem != null -> {
                    Text(stringResource(mapServiceMessage(state.placeProblem)), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = actions.onRetryPlace) { Text(stringResource(R.string.retry)) }
                }
                state.suggestions.isEmpty() -> Text(stringResource(R.string.place_no_results), style = MaterialTheme.typography.bodyMedium)
                else -> state.suggestions.forEach { suggestion ->
                    Row(Modifier.fillMaxWidth().clickable { actions.onSelectPlace(suggestion) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(painterResource(R.drawable.ic_location), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(suggestion.label, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
internal fun DestinationCard(state: DirectionsUiState, actions: DirectionsActions) {
    val destination = state.destination ?: return
    val route = state.route
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(destination.name.ifBlank { stringResource(R.string.route_pinned_destination) },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(destination.address.ifBlank { formatPoint(destination.point) },
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = actions.onClear) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.route_clear)) }
        }
        Column(Modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_my_location), null, Modifier.size(18.dp), tint = colors.primary)
                Text(stringResource(R.string.route_origin) + ": ", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Text(when {
                    state.pickingOrigin -> stringResource(R.string.route_origin_pick_hint)
                    state.origin != null -> formatPoint(state.origin)
                    else -> stringResource(R.string.route_origin_current)
                }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                    color = if (state.pickingOrigin) colors.primary else colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.origin == null && !state.pickingOrigin, onClick = actions.onOriginCurrentLocation,
                    label = { Text(stringResource(R.string.route_origin_current)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_my_location), null, Modifier.size(16.dp)) })
                FilterChip(selected = state.pickingOrigin || state.origin != null, onClick = actions.onPickOriginOnMap,
                    label = { Text(stringResource(R.string.route_origin_on_map)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_location), null, Modifier.size(16.dp)) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            RouteFigure(stringResource(R.string.route_distance), route?.let {
                if (it.distanceMeters < 1000) stringResource(R.string.route_meters, kotlin.math.round(it.distanceMeters).toInt())
                else stringResource(R.string.route_kilometers, NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                    .apply { maximumFractionDigits = 1 }.format(it.distanceMeters / 1000))
            }, state.isRouting)
            RouteFigure(stringResource(R.string.route_duration), route?.let {
                val minutes = ceil(it.durationMillis / 60_000.0).toLong().coerceAtLeast(1)
                if (minutes < 60) stringResource(R.string.route_minutes, minutes)
                else stringResource(R.string.route_hours_minutes, minutes / 60, minutes % 60)
            }, state.isRouting)
        }
        state.routeProblem?.let { problem ->
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(mapServiceMessage(problem)), Modifier.weight(1f), color = colors.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = actions.onPlanRoute) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

@Composable
private fun RouteFigure(label: String, value: String?, loading: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Text(value ?: "—", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

private fun formatPoint(point: GeoPoint) = String.format(Locale.ROOT, "%.5f, %.5f", point.latitude, point.longitude)

internal fun mapServiceMessage(problem: MapServiceProblem): Int = when (problem) {
    MapServiceProblem.MissingKey -> R.string.directions_missing_key
    MapServiceProblem.Network -> R.string.directions_network
    MapServiceProblem.AccessDenied -> R.string.directions_access_denied
    MapServiceProblem.QuotaUnavailable -> R.string.directions_quota
    MapServiceProblem.RateLimited -> R.string.directions_rate_limited
    MapServiceProblem.InvalidRequest -> R.string.directions_invalid_request
    MapServiceProblem.InvalidResponse -> R.string.directions_invalid_response
    MapServiceProblem.Server -> R.string.directions_server
    MapServiceProblem.NoRoute -> R.string.directions_no_route
    MapServiceProblem.UnsupportedVehicle, MapServiceProblem.WeightRequired -> R.string.directions_invalid_request
}
