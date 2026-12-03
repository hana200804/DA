package com.signa.app.ui.map

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signa.app.BuildConfig
import com.signa.app.R
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.distanceTo
import com.signa.app.ui.directions.DirectionsActions
import com.signa.app.ui.directions.DirectionsViewModel
import com.signa.app.ui.directions.MapPanel
import com.signa.app.ui.directions.MapSearchMode
import com.signa.app.ui.map.components.VietMapConfiguration
import com.signa.app.ui.map.components.VietMapSession
import com.signa.app.ui.map.components.VietMapView
import com.signa.app.ui.signcatalog.normalizeSignSearch
import java.util.Locale

@Composable
internal fun MapRoute(
    onOpenSign: (String) -> Unit,
    mapSession: VietMapSession? = null,
    viewModel: MapViewModel = hiltViewModel(),
    directionsViewModel: DirectionsViewModel = hiltViewModel(),
    viewportViewModel: SignViewportViewModel = hiltViewModel(),
    onBackFromType: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trip by directionsViewModel.state.collectAsStateWithLifecycle()
    val viewport by viewportViewModel.state.collectAsStateWithLifecycle()
    val activeCategories by viewportViewModel.activeCategories.collectAsStateWithLifecycle()
    val activeSignType by viewportViewModel.signType.collectAsStateWithLifecycle()
    val catalog by viewportViewModel.catalog.collectAsStateWithLifecycle()
    val hiddenTypes by viewportViewModel.hiddenTypes.collectAsStateWithLifecycle()
    val typeLocations by viewportViewModel.typeLocations.collectAsStateWithLifecycle()
    // Mở từ danh mục: đưa camera tới biển (hoặc cụm biển) của loại đó gần bạn nhất.
    val typeFocus = remember(typeLocations) {
        val here = state.userLocation?.point
        typeLocations?.minByOrNull { point -> here?.let { point.distanceTo(it) } ?: 0.0 }?.let { MapCameraTarget(it, TYPE_FOCUS_REQUEST) }
    }
    var detailSignId by rememberSaveable { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var routeAfterPermission by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val configuration = remember { VietMapConfiguration(BuildConfig.VIETMAP_API_KEY) }
    fun hasPermission() = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it } || hasPermission()) {
            if (routeAfterPermission) directionsViewModel.planRoute() else viewModel.locate()
        } else {
            viewModel.permissionDenied()
            directionsViewModel.permissionDenied()
        }
        routeAfterPermission = false
    }
    val locate = {
        directionsViewModel.clearLocationProblem()
        routeAfterPermission = false
        if (hasPermission()) viewModel.locate()
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    // Mở bản đồ là lấy ngay vị trí hiện tại (xin quyền nếu chưa có), không đứng ở vị trí mặc định.
    // Bỏ qua khi mở từ danh mục biển để giữ vùng đang xem theo loại biển.
    var autoLocated by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!autoLocated && onBackFromType == null && viewModel.state.value.userLocation == null) {
            autoLocated = true
            locate()
        }
    }
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !hasPermission()) {
                if (viewModel.state.value.userLocation != null) viewModel.permissionDenied()
                if (directionsViewModel.state.value.originFix != null) directionsViewModel.permissionDenied()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val catalogTypes = remember(catalog) { catalog?.types.orEmpty().associateBy { it.code } }
    val signs = remember(viewport.visible.signs, catalogTypes) {
        viewport.visible.signs.mapNotNull { item ->
            val point = item.position ?: return@mapNotNull null
            val type = catalogTypes[item.signTypeCode]
            SignMarkerUiState(item.id, item.signTypeCode, type?.name ?: item.signTypeCode, type?.description.orEmpty(),
                String.format(Locale.ROOT, "%.5f, %.5f", point.latitude, point.longitude), type?.speedKmh, point, type?.iconUrl)
        }
    }
    val matching = remember(signs, state.query, state.speedFilter, hiddenTypes) {
        val query = normalizeSignSearch(state.query)
        signs.filter { sign ->
            sign.code !in hiddenTypes &&
            (state.speedFilter == null || state.speedFilter == sign.speedLimitKmh) &&
                (normalizeSignSearch(sign.name).contains(query) || normalizeSignSearch(sign.code).contains(query))
        }
    }
    val signStatuses = remember(viewport.visible.signs) { viewport.visible.signs.associate { it.id to it.status } }
    val displayed = state.copy(
        userLocation = listOfNotNull(state.userLocation, trip.originFix).maxByOrNull { it.capturedAtEpochMillis },
        locationProblem = trip.locationProblem ?: state.locationProblem,
        isLocating = state.isLocating || trip.isRouting,
        cameraTarget = state.cameraTarget ?: typeFocus ?: INITIAL_MAP_CAMERA,
        typeNotFound = activeSignType != null && typeLocations?.isEmpty() == true,
        signs = matching,
        selectedSignId = viewport.selectedId,
        isLoading = viewport.loading,
        hasError = viewport.hasError,
        availableSpeedLimits = signs.mapNotNull { it.speedLimitKmh }.distinct().sorted(),
        clusters = viewport.visible.clusters,
        signStatuses = signStatuses,
        categories = catalog?.categories.orEmpty().sortedBy { it.sortOrder },
        activeCategories = activeCategories.orEmpty(),
        activeSignType = activeSignType,
        signTypes = catalog?.types.orEmpty(),
        hiddenTypes = hiddenTypes,
        viewportControls = true
    )
    val currentLocationLabel = stringResource(R.string.route_origin_current)
    val actions = DirectionsActions(
        onMode = directionsViewModel::setMode,
        onQuery = { directionsViewModel.search(it, displayed.userLocation?.point) },
        onOriginQuery = { directionsViewModel.searchOrigin(it, displayed.userLocation?.point) },
        onActiveField = directionsViewModel::setActiveField,
        onSelectPlace = { keyboard?.hide(); focus.clearFocus(); directionsViewModel.selectPlace(it) },
        onRetryPlace = directionsViewModel::retryPlace,
        onClear = directionsViewModel::clearDestination,
        onPlanRoute = {
            keyboard?.hide()
            viewModel.clearLocationProblem()
            if (trip.origin != null || hasPermission()) directionsViewModel.planRoute()
            else {
                routeAfterPermission = true
                permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        },
        onOriginCurrentLocation = directionsViewModel::useCurrentLocationAsOrigin,
        onPickOriginOnMap = { keyboard?.hide(); directionsViewModel.pickOriginOnMap() },
        onOpenRoute = { keyboard?.hide(); focus.clearFocus(); directionsViewModel.openRoute() },
        onBack = { keyboard?.hide(); focus.clearFocus(); directionsViewModel.back() },
        onClose = { keyboard?.hide(); focus.clearFocus(); directionsViewModel.clearTrip() },
        onSwap = { directionsViewModel.swap(currentLocationLabel) },
        onFitRoute = directionsViewModel::fitRoute,
        onHideResults = directionsViewModel::hideResults
    )
    BackHandler(enabled = trip.panel != MapPanel.EXPLORE) { keyboard?.hide(); focus.clearFocus(); directionsViewModel.back() }
    // Tự tính tuyến mỗi khi điểm đầu hoặc điểm đến đổi; giữ số yêu cầu đã xử lý qua xoay màn hình.
    var handledRouteRequest by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(trip.routeRequest) {
        if (trip.routeRequest > handledRouteRequest && trip.destination != null && trip.panel == MapPanel.ROUTE_PREVIEW) {
            handledRouteRequest = trip.routeRequest
            actions.onPlanRoute()
        }
    }
    val selectSign: (String) -> Unit = { id ->
        directionsViewModel.setMode(MapSearchMode.SIGNS)
        directionsViewModel.clearDestination()
        viewportViewModel.select(id)
    }
    MapScreen(
        displayed, viewModel::setQuery, onOpenSign, selectSign, viewModel::setSpeedFilter,
        onLocate = locate, onRetryMap = viewModel::retryMap,
        onOpenAppSettings = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) },
        onOpenLocationSettings = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
        directions = trip, directionActions = actions,
        mapContent = { modifier, insets -> VietMapView(displayed, configuration,
            { id -> viewportViewModel.select(id); detailSignId = id }, viewModel::setMapStatus, modifier,
            directions = trip, viewportInsets = insets, onChoosePoint = { point, name -> keyboard?.hide(); focus.clearFocus(); directionsViewModel.selectMapPoint(point, name) },
            onCameraIdle = viewportViewModel::cameraIdle, session = mapSession) },
        onToggleCategory = viewportViewModel::toggleCategory,
        onClearCategories = viewportViewModel::clearCategories,
        onClearSignType = viewportViewModel::removeSignTypeFilter,
        onRetrySigns = viewportViewModel::retry,
        onBackFromType = onBackFromType,
        onApplyFilters = viewportViewModel::applyFilters,
        detailSignId = detailSignId,
        onShowSignDetail = { detailSignId = it }
    )
}

private val INITIAL_MAP_CAMERA = MapCameraTarget(GeoPoint(10.80318, 106.71430), 0)
private const val TYPE_FOCUS_REQUEST = -1L
