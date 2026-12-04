package com.signa.app.ui.map.directions.components

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.signa.app.domain.model.map.distanceTo
import com.signa.app.ui.map.directions.DirectionsActions
import com.signa.app.ui.map.directions.DirectionsUiState
import com.signa.app.ui.map.directions.RouteField
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.launch

@Composable
internal fun AddressResults(state: DirectionsUiState, actions: DirectionsActions) {
    if (!state.resultsVisible) return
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

/** Thẻ thông tin địa điểm: tên, địa chỉ, khoảng cách tới bạn, biển quanh đây và nút Đường đi. */
@Composable
internal fun PlaceInfoCard(state: DirectionsUiState, actions: DirectionsActions, userPoint: GeoPoint?, nearbySigns: Int) {
    val place = state.destination ?: return
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val title = place.name.ifBlank { stringResource(R.string.route_pinned_destination) }
    val coordinates = formatPoint(place.point)
    Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DragHandle()
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(place.address.ifBlank { coordinates }, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                userPoint?.let {
                    Text(stringResource(R.string.place_distance_from_you, formatDistance(it.distanceTo(place.point))),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                if (nearbySigns > 0) Text(pluralStringResource(R.plurals.place_nearby_signs, nearbySigns, nearbySigns, NEARBY_SIGN_RADIUS_METERS),
                    style = MaterialTheme.typography.bodyMedium, color = colors.primary)
            }
            IconButton(onClick = actions.onClose) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.route_clear)) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = actions.onOpenRoute) {
                Icon(painterResource(R.drawable.ic_drive), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.place_directions))
            }
            OutlinedButton(onClick = {
                val text = listOf(title, place.address, coordinates).filter { it.isNotBlank() }.distinct().joinToString("\n")
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.startActivity(Intent.createChooser(send, null))
            }) { Text(stringResource(R.string.place_share)) }
            OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(coordinates, coordinates))) } }) { Text(stringResource(R.string.place_copy_coordinates)) }
        }
    }
}

/** Thẻ tuyến: tên điểm đến, điểm đầu, khoảng cách và thời gian. */
@Composable
internal fun RouteSummaryCard(state: DirectionsUiState, actions: DirectionsActions) {
    val destination = state.destination ?: return
    val route = state.route
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DragHandle()
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(destination.name.ifBlank { stringResource(R.string.route_pinned_destination) },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(destination.address.ifBlank { formatPoint(destination.point) },
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = actions.onClose) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.route_close)) }
        }
        Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_my_location), null, Modifier.size(18.dp), tint = colors.primary)
            Text(stringResource(R.string.route_origin) + ":", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text(state.origin?.let { it.name.ifBlank { formatPoint(it.point) } } ?: stringResource(R.string.route_origin_current),
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.fillMaxWidth().padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            RouteFigure(stringResource(R.string.route_distance), route?.let { formatDistance(it.distanceMeters) }, state.isRouting)
            RouteFigure(stringResource(R.string.route_duration), route?.let { formatDuration(it.durationMillis) }, state.isRouting)
        }
        val problem = state.routeProblem?.let { mapServiceMessage(it) } ?: R.string.route_need_origin.takeIf { state.locationProblem != null }
        problem?.let {
            Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(it), Modifier.weight(1f), color = colors.error, style = MaterialTheme.typography.bodySmall)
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

/** Khung hai ô điểm đầu, điểm đến ở chế độ xem tuyến. */
@Composable
internal fun RouteFieldsCard(state: DirectionsUiState, actions: DirectionsActions) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val originLabel = stringResource(R.string.route_origin)
    val destinationLabel = stringResource(R.string.route_destination)
    val swapLabel = stringResource(R.string.route_swap)
    Surface(shape = RoundedCornerShape(20.dp), shadowElevation = 6.dp, color = colors.surface) {
        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = actions.onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                RouteInput(state.originQuery, actions.onOriginQuery, stringResource(R.string.route_origin_current), originLabel,
                    { Icon(painterResource(R.drawable.ic_my_location), null, Modifier.size(20.dp), tint = colors.primary) },
                    placeholderColor = colors.primary,
                    onFocus = { actions.onActiveField(RouteField.ORIGIN) },
                    trailing = if (state.originQuery.isNotEmpty()) actions.onOriginCurrentLocation else null)
                HorizontalDivider(Modifier.padding(start = 40.dp), color = colors.outlineVariant)
                RouteInput(state.query, actions.onQuery, stringResource(R.string.route_destination_hint), destinationLabel,
                    { Icon(painterResource(R.drawable.ic_location), null, Modifier.size(20.dp), tint = colors.error) },
                    placeholderColor = colors.onSurfaceVariant,
                    onFocus = { actions.onActiveField(RouteField.DESTINATION) }, trailing = null)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    val more = stringResource(R.string.route_more)
                    IconButton(onClick = { menu = true }) { Text("⋯", Modifier.semantics { contentDescription = more }, style = MaterialTheme.typography.titleLarge) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.route_origin_on_map)) },
                            onClick = { menu = false; actions.onPickOriginOnMap() })
                        DropdownMenuItem(text = { Text(stringResource(R.string.route_origin_use_current)) },
                            onClick = { menu = false; actions.onOriginCurrentLocation() })
                    }
                }
                IconButton(onClick = actions.onSwap, enabled = state.destination != null && (state.origin != null || state.originFix != null)) {
                    Text("⇅", Modifier.semantics { contentDescription = swapLabel }, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun RouteInput(
    value: String, onValue: (String) -> Unit, placeholder: String, label: String,
    leading: @Composable () -> Unit, placeholderColor: Color, onFocus: () -> Unit, trailing: (() -> Unit)?
) {
    TextField(
        value = value, onValueChange = onValue, singleLine = true,
        placeholder = { Text(placeholder, color = placeholderColor, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = leading,
        trailingIcon = trailing?.let { clear -> { IconButton(onClick = clear) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.route_origin_use_current)) } } },
        colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() }.semantics { contentDescription = label }
    )
}

@Composable
private fun DragHandle() {
    Box(Modifier.fillMaxWidth().padding(end = 8.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(width = 36.dp, height = 4.dp).background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp)))
    }
}

@Composable
internal fun formatDistance(meters: Double): String =
    if (meters < 1000) stringResource(R.string.route_meters, kotlin.math.round(meters).toInt())
    else stringResource(R.string.route_kilometers, NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
        .apply { maximumFractionDigits = 1; minimumFractionDigits = 0 }.format(meters / 1000))

@Composable
internal fun formatDuration(millis: Long): String {
    val minutes = ceil(millis / 60_000.0).toLong().coerceAtLeast(1)
    return if (minutes < 60) stringResource(R.string.route_minutes, minutes)
    else stringResource(R.string.route_hours_minutes, minutes / 60, minutes % 60)
}

/** Bán kính tính "biển quanh đây" trên thẻ địa điểm. */
internal const val NEARBY_SIGN_RADIUS_METERS = 500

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
