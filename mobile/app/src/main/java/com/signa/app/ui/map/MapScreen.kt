package com.signa.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.location.LocationProblem
import com.signa.app.domain.model.map.distanceTo
import com.signa.app.domain.model.sign.SignType
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.ui.sign.detail.SignDetailUiState
import com.signa.app.ui.sign.detail.SignRatingControls
import com.signa.app.ui.components.SignRemoteImage
import com.signa.app.domain.model.sign.SignSource
import com.signa.app.ui.map.components.MapIllustration
import com.signa.app.ui.components.SignTypeDetailDialog
import com.signa.app.ui.components.SignTypeIcon
import com.signa.app.ui.components.SignaWordmark
import com.signa.app.ui.components.SpeedLimitBadge
import com.signa.app.ui.map.components.SignFilterSheet
import com.signa.app.ui.map.directions.DirectionsActions
import com.signa.app.ui.map.directions.DirectionsUiState
import com.signa.app.ui.map.directions.MapPanel
import com.signa.app.ui.map.directions.MapSearchMode
import com.signa.app.ui.map.directions.MapViewportInsets
import com.signa.app.ui.map.directions.RouteField
import com.signa.app.ui.map.directions.components.AddressResults
import com.signa.app.ui.map.directions.components.NEARBY_SIGN_RADIUS_METERS
import com.signa.app.ui.map.directions.components.PlaceInfoCard
import com.signa.app.ui.map.directions.components.RouteFieldsCard
import com.signa.app.ui.map.directions.components.RouteSummaryCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    state: MapUiState,
    onQueryChange: (String) -> Unit,
    onOpenSign: (String) -> Unit,
    onSelectSign: (String) -> Unit = {},
    onSpeedFilter: (Int?) -> Unit = {},
    onLocate: () -> Unit = {},
    onRetryMap: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onOpenLocationSettings: () -> Unit = {},
    directions: DirectionsUiState = DirectionsUiState(),
    directionActions: DirectionsActions = DirectionsActions(),
    mapContent: @Composable (Modifier, MapViewportInsets) -> Unit = { modifier, _ -> MapIllustration(modifier) },
    onToggleCategory: (String) -> Unit = {},
    onClearCategories: () -> Unit = {},
    onClearSignType: () -> Unit = {},
    onRetrySigns: () -> Unit = {},
    onBackFromType: (() -> Unit)? = null,
    /** Áp dụng bảng lọc: loại biển bị ẩn và nhóm biển đang chọn. */
    onApplyFilters: (Set<String>, Set<String>) -> Unit = { _, _ -> },
    /** Biển đang mở hộp thoại chi tiết; null là đóng. */
    detailSignId: String? = null,
    onShowSignDetail: (String?) -> Unit = {},
    feedbackState: SignDetailUiState? = null,
    onRate: (SignRating) -> Unit = {},
    onRetryDetail: () -> Unit = {}
) {
    var showFilters by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val selected = state.selectedSign
    val density = LocalDensity.current
    val margin = with(density) { 32.dp.roundToPx() }
    var topInset by remember { mutableIntStateOf(0) }
    var bottomInset by remember { mutableIntStateOf(0) }
    val addresses = directions.searchMode == MapSearchMode.ADDRESSES
    val routing = directions.panel == MapPanel.ROUTE_PREVIEW
    val searchLabel = stringResource(if (addresses) R.string.map_search_places else R.string.map_search_signs)
    val nearbySigns = remember(directions.destination, state.signs) {
        val place = directions.destination?.point
        if (place == null) 0 else state.positionedSigns.count { it.position!!.distanceTo(place) <= NEARBY_SIGN_RADIUS_METERS }
    }
    val showCard = when (directions.panel) {
        MapPanel.ROUTE_PREVIEW, MapPanel.PLACE_INFO -> directions.destination != null
        MapPanel.EXPLORE -> !addresses
    }
    LaunchedEffect(showCard) { if (!showCard) bottomInset = 0 }
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.surfaceVariant)) {
        val maximumCardHeight = maxHeight * .52f
        mapContent(Modifier.fillMaxSize(), MapViewportInsets(topInset, bottomInset))
        // Đang nhập (bàn phím mở) hoặc đang có gợi ý: chạm vào bất kỳ chỗ nào ngoài ô nhập để thoát.
        val typing = WindowInsets.isImeVisible || directions.resultsVisible || focused
        if (typing) Box(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures {
                focusManager.clearFocus()
                keyboard?.hide()
                directionActions.onHideResults()
            }
        })
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp).onSizeChanged { topInset = it.height + margin }
            .onFocusChanged { focused = it.hasFocus }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Surface(shape = RoundedCornerShape(12.dp), color = colors.surface.copy(alpha = .96f), shadowElevation = 2.dp) {
                    SignaWordmark(Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
                if (!routing) Surface(shape = RoundedCornerShape(12.dp), color = colors.surface.copy(alpha = .96f), shadowElevation = 2.dp) {
                    val count = when {
                        state.clusters.isNotEmpty() -> stringResource(R.string.live_sign_clusters, state.clusters.size)
                        else -> stringResource(R.string.live_sign_count, state.positionedSigns.size)
                    }
                    Text(count, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
            if (routing) RouteFieldsCard(directions, directionActions)
            else Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), shadowElevation = 6.dp, color = colors.surface) {
                TextField(
                    value = if (addresses) directions.query else state.query,
                    onValueChange = if (addresses) directionActions.onQuery else onQueryChange,
                    placeholder = { Text(searchLabel, style = MaterialTheme.typography.bodyLarge) },
                    leadingIcon = {
                        if (onBackFromType != null) IconButton(onClick = onBackFromType) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                        else Icon(painterResource(R.drawable.ic_search), null, tint = colors.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (addresses && (directions.query.isNotEmpty() || directions.destination != null)) {
                            IconButton(onClick = directionActions.onClose) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.place_clear_search)) }
                        } else if (!addresses && state.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.place_clear_search)) }
                        }
                    },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth()
                        .onFocusChanged { if (it.isFocused && addresses) directionActions.onActiveField(RouteField.DESTINATION) }
                        .semantics { contentDescription = searchLabel }
                )
            }
            // Hàng dưới ô tìm kiếm: nút lọc tròn bên trái, rồi các chip chế độ.
            if (!routing) Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filtered = state.speedFilter != null || state.activeCategories.isNotEmpty() || state.activeSignType != null || state.hiddenTypes.isNotEmpty()
                Surface(onClick = { showFilters = true }, modifier = Modifier.size(44.dp), shape = CircleShape,
                    color = if (filtered) colors.primaryContainer else colors.surface, shadowElevation = 4.dp) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.map_filter), Modifier.size(22.dp),
                            tint = if (filtered) colors.primary else colors.onSurfaceVariant)
                    }
                }
                val chipColors = FilterChipDefaults.filterChipColors(containerColor = colors.surface)
                FilterChip(selected = addresses, onClick = { directionActions.onMode(MapSearchMode.ADDRESSES) }, colors = chipColors,
                    label = { Text(stringResource(R.string.place_search_mode)) })
                FilterChip(selected = !addresses, onClick = { directionActions.onMode(MapSearchMode.SIGNS) }, colors = chipColors,
                    label = { Text(stringResource(R.string.sign_search_mode)) })
                state.activeSignType?.let { code ->
                    FilterChip(true, onClearSignType, label = { Text(stringResource(R.string.sign_catalog_type_filter, code)) },
                        trailingIcon = { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.sign_catalog_clear_type)) })
                }
            }
            if (routing && directions.pickingOrigin) Surface(shape = RoundedCornerShape(12.dp), color = colors.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.route_origin_pick_hint), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = directionActions.onPickOriginOnMap) { Text(stringResource(R.string.cancel)) }
                }
            }
            if (addresses) AddressResults(directions, directionActions)
            if (state.truncated && !routing) Surface(shape = RoundedCornerShape(12.dp), color = colors.surface) {
                Text(stringResource(R.string.map_signs_truncated), Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall)
            }
            if (state.typeNotFound) Surface(shape = RoundedCornerShape(12.dp), color = colors.surface) {
                Text(stringResource(R.string.map_type_not_found, state.activeSignType.orEmpty()), Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall)
            }
            if (state.mapStatus != MapLoadStatus.Ready) Surface(shape = RoundedCornerShape(12.dp), color = colors.surface.copy(alpha = .97f)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.mapStatus == MapLoadStatus.Loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(stringResource(when (state.mapStatus) {
                        MapLoadStatus.Loading -> R.string.map_loading
                        MapLoadStatus.MissingKey -> R.string.map_missing_key
                        else -> R.string.map_load_failed
                    }), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    if (state.mapStatus == MapLoadStatus.Failed) TextButton(onClick = onRetryMap) { Text(stringResource(R.string.retry)) }
                }
            }
            if (state.locationProblem != null) Surface(shape = RoundedCornerShape(12.dp), color = colors.surface) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(when (state.locationProblem) {
                        LocationProblem.PermissionDenied -> R.string.map_location_permission
                        LocationProblem.Disabled -> R.string.map_location_disabled
                        LocationProblem.TimedOut -> R.string.map_location_timeout
                        LocationProblem.Unavailable -> R.string.map_location_unavailable
                    }), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = when (state.locationProblem) {
                        LocationProblem.PermissionDenied -> onOpenAppSettings
                        LocationProblem.Disabled -> onOpenLocationSettings
                        else -> onLocate
                    }) { Text(stringResource(if (state.locationProblem == LocationProblem.PermissionDenied || state.locationProblem == LocationProblem.Disabled) R.string.open_settings else R.string.retry)) }
                }
            }
        }
        Surface(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = with(density) { bottomInset.toDp() } + 52.dp), shape = CircleShape, shadowElevation = 4.dp, color = colors.surface) {
            IconButton(onClick = onLocate, enabled = !state.isLocating, modifier = Modifier.size(52.dp)) {
                if (state.isLocating) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                else Icon(painterResource(R.drawable.ic_my_location), stringResource(R.string.map_my_location), tint = colors.primary)
            }
        }
        if (showCard) Surface(Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().heightIn(max = maximumCardHeight).onSizeChanged { bottomInset = it.height + margin }, shape = RoundedCornerShape(20.dp), shadowElevation = 8.dp) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
            when {
                directions.panel == MapPanel.ROUTE_PREVIEW -> RouteSummaryCard(directions, directionActions)
                directions.panel == MapPanel.PLACE_INFO -> PlaceInfoCard(directions, directionActions, state.userLocation?.point, nearbySigns)
                state.isLoading -> Box(Modifier.padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                state.hasError -> Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.data_load_error))
                    if (state.viewportControls) TextButton(onClick = onRetrySigns) { Text(stringResource(R.string.retry)) }
                }
                selected == null && state.clusters.isNotEmpty() -> Text(stringResource(R.string.live_sign_cluster_hint), Modifier.padding(20.dp))
                selected == null -> Text(stringResource(R.string.no_signs_found), Modifier.padding(20.dp))
                else -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { onShowSignDetail(selected.id) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (selected.iconUrl != null || selected.source == SignSource.OSM_DEMO) {
                            SignTypeIcon(selected.code, selected.iconUrl, selected.speedLimitKmh, 56.dp)
                        } else SpeedLimitBadge(selected.speedLimitKmh, Modifier.size(56.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(selected.name, style = MaterialTheme.typography.titleMedium)
                            Text(selected.locationName, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            val statusLabel = when {
                                selected.source == SignSource.OSM_DEMO -> R.string.live_sign_osm_demo
                                state.signStatuses[selected.id] == "UNDER_REVIEW" -> R.string.live_sign_under_review
                                else -> R.string.live_sign_approved
                            }
                            Text(stringResource(statusLabel), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        Icon(painterResource(R.drawable.ic_chevron), null)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { onShowSignDetail(selected.id) }) { Text(stringResource(R.string.view_detail), fontWeight = FontWeight.SemiBold) }
                        val index = state.signs.indexOfFirst { it.id == selected.id }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onSelectSign(state.signs[index - 1].id) }, enabled = index > 0) {
                                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.map_previous_sign))
                            }
                            Text("${index + 1}/${state.signs.size}", style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { onSelectSign(state.signs[index + 1].id) }, enabled = index >= 0 && index < state.signs.lastIndex) {
                                Icon(painterResource(R.drawable.ic_chevron), stringResource(R.string.map_next_sign))
                            }
                        }
                    }
                }
            }
            }
        }
    }
    if (showFilters) {
        if (state.viewportControls) SignFilterSheet(state, onApplyFilters) { showFilters = false }
        else AlertDialog(
            onDismissRequest = { showFilters = false }, title = { Text(stringResource(R.string.map_filter)) },
            text = {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = state.speedFilter == null, onClick = { onSpeedFilter(null) }, label = { Text(stringResource(R.string.map_all_signs)) })
                    state.availableSpeedLimits.forEach { speed ->
                        FilterChip(selected = state.speedFilter == speed, onClick = { onSpeedFilter(speed) }, label = { Text(stringResource(R.string.map_speed_filter, speed)) })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFilters = false }) { Text(stringResource(R.string.close)) } }
        )
    }
    detailSignId?.let { id ->
        val sign = state.signs.firstOrNull { it.id == id } ?: return@let
        val type = state.signTypes.firstOrNull { it.code == sign.code }
        SignDetailDialog(sign, type, state.categories.firstOrNull { it.code == type?.categoryCode }?.name,
            onDismiss = { onShowSignDetail(null) }, onReport = { onShowSignDetail(null); onOpenSign(id) }) {
            val state = feedbackState ?: return@SignDetailDialog
            when {
                state.loading -> CircularProgressIndicator()
                state.loadFailed -> {
                    Text(stringResource(R.string.data_load_error))
                    TextButton(onClick = onRetryDetail) { Text(stringResource(R.string.retry)) }
                }
                else -> {
                    SignRatingControls(state, onRate)
                    state.detail?.coverCropUrl?.takeUnless { sign.source == SignSource.OSM_DEMO }?.let { url ->
                        SignRemoteImage(url, stringResource(R.string.live_sign_cover), Modifier.fillMaxWidth().height(140.dp)) {
                            Text(stringResource(R.string.live_sign_image_unavailable))
                        }
                    }
                }
            }
        }
    }
}

/** Chi tiết một biển trên bản đồ: dữ liệu loại biển lấy từ danh mục, đánh giá tại chỗ và mở hộp báo cáo riêng. */
@Composable
private fun SignDetailDialog(
    sign: SignMarkerUiState,
    type: SignType?,
    categoryName: String?,
    onDismiss: () -> Unit,
    onReport: () -> Unit,
    feedback: @Composable ColumnScope.() -> Unit
) {
    SignTypeDetailDialog(
        code = sign.code,
        name = type?.name ?: sign.name,
        description = type?.description ?: sign.meaning,
        iconUrl = type?.iconUrl ?: sign.iconUrl,
        speedKmh = type?.speedKmh ?: sign.speedLimitKmh,
        categoryName = categoryName,
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.report_sign),
        onAction = onReport,
        feedback = feedback,
        sourceLabel = if (sign.source == SignSource.OSM_DEMO) stringResource(R.string.live_sign_osm_demo) else null
    )
}
