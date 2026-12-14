package com.signa.app.ui.map

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signa.app.ui.sign.detail.SignDetailViewModel
import com.signa.app.BuildConfig
import com.signa.app.R
import com.signa.app.domain.model.map.distanceTo
import com.signa.app.ui.map.directions.DirectionsActions
import com.signa.app.ui.map.directions.DirectionsViewModel
import com.signa.app.ui.map.directions.MapPanel
import com.signa.app.ui.map.directions.MapSearchMode
import com.signa.app.ui.map.components.VietMapConfiguration
import com.signa.app.ui.map.components.VietMapSession
import com.signa.app.ui.map.components.VietMapView

@Composable
internal fun MapRoute(
    onOpenSign: (String) -> Unit,
    mapSession: VietMapSession? = null,
    viewModel: MapViewModel = hiltViewModel(),
    directionsViewModel: DirectionsViewModel = hiltViewModel(),
    onBackFromType: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trip by directionsViewModel.state.collectAsStateWithLifecycle()
    val feedback: SignDetailViewModel = hiltViewModel()
    val feedbackState by feedback.state.collectAsStateWithLifecycle()
    var detailSignId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(detailSignId) { detailSignId?.let(feedback::open) }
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
    val displayed = remember(state, trip) { state.withTrip(trip) }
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
        viewModel.selectSign(id)
    }
    MapScreen(
        displayed, viewModel::setQuery, onOpenSign, selectSign, viewModel::setSpeedFilter,
        onLocate = locate, onRetryMap = viewModel::retryMap,
        onOpenAppSettings = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) },
        onOpenLocationSettings = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
        directions = trip, directionActions = actions,
        mapContent = { modifier, insets ->
            Box(modifier) {
                VietMapView(displayed, configuration, { id -> viewModel.selectSign(id); detailSignId = id },
                    viewModel::setMapStatus, Modifier.fillMaxSize(), directions = trip, viewportInsets = insets,
                    onChoosePoint = { point, name -> keyboard?.hide(); focus.clearFocus(); directionsViewModel.selectMapPoint(point, name) },
                    onCameraIdle = viewModel::cameraIdle, session = mapSession)
                val bottom = with(LocalDensity.current) { insets.bottom.toDp() }
                Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 8.dp),
                    shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface.copy(alpha = .92f)) {
                    Text(stringResource(R.string.map_osm_attribution), Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        onToggleCategory = viewModel::toggleCategory,
        onClearCategories = viewModel::clearCategories,
        onClearSignType = viewModel::removeSignTypeFilter,
        onRetrySigns = viewModel::retrySigns,
        onBackFromType = onBackFromType,
        onApplyFilters = viewModel::applyFilters,
        detailSignId = detailSignId,
        feedbackState = feedbackState.takeIf { it.detail == null || it.detail.id == detailSignId },
        onRate = feedback::rate,
        onRetryDetail = feedback::load,
        onShowSignDetail = { detailSignId = it }
    )
}
