package com.signa.app.ui.map.directions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.location.LocationProblem
import com.signa.app.domain.model.location.LocationResult
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapDestination
import com.signa.app.domain.model.map.MapServiceException
import com.signa.app.domain.model.map.PlaceSuggestion
import com.signa.app.domain.model.map.RoutingOptions
import com.signa.app.domain.model.map.RoutingVehicle
import com.signa.app.domain.repository.DirectionsRepository
import com.signa.app.domain.repository.LocationRepository
import com.signa.app.ui.map.MapCameraTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Tìm địa chỉ, chọn điểm đầu/điểm đến và xem tuyến (chỉ khoảng cách, thời gian).
 * Mỗi thao tác là một tác vụ huỷ được, độc lập với tra cứu biển báo.
 */
@HiltViewModel
class DirectionsViewModel @Inject constructor(
    private val directions: DirectionsRepository,
    private val locations: LocationRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(DirectionsUiState())
    val state = mutableState.asStateFlow()
    private var searchJob: Job? = null
    private var placeJob: Job? = null
    private var routeJob: Job? = null
    private var searchVersion = 0L
    private var placeVersion = 0L
    private var routeVersion = 0L
    private var routeRequests = 0L
    private var fitRequests = 0L

    fun setMode(mode: MapSearchMode) {
        if (state.value.searchMode == mode) return
        if (mode == MapSearchMode.SIGNS) clearTrip()
        mutableState.update { it.copy(searchMode = mode) }
    }

    fun setActiveField(field: RouteField) {
        if (state.value.activeField == field) return
        cancelLookups()
        mutableState.update { it.copy(activeField = field, suggestions = emptyList(), resultsVisible = false,
            isSearching = false, isResolving = false, placeProblem = null) }
    }

    /** Nhập ô điểm đến. */
    fun search(query: String, focus: GeoPoint? = null) {
        invalidateRoute()
        mutableState.update { it.copy(activeField = RouteField.DESTINATION, query = query, destination = null, cameraTarget = null,
            panel = if (it.panel == MapPanel.ROUTE_PREVIEW) MapPanel.ROUTE_PREVIEW else MapPanel.EXPLORE) }
        lookup(query, focus)
    }

    /** Nhập ô điểm đầu; xoá hết chữ thì quay về vị trí của bạn. */
    fun searchOrigin(query: String, focus: GeoPoint? = null) {
        invalidateRoute()
        val backToDevice = query.isBlank()
        mutableState.update { it.copy(activeField = RouteField.ORIGIN, originQuery = query, origin = null, pickingOrigin = false,
            routeRequest = if (backToDevice) ++routeRequests else it.routeRequest) }
        lookup(query, focus)
    }

    private fun lookup(query: String, focus: GeoPoint?) {
        cancelLookups()
        val version = searchVersion
        val text = query.trim()
        mutableState.update { it.copy(suggestions = emptyList(), lastRequestedPlace = null, placeProblem = null,
            isResolving = false, isSearching = text.length >= 3, resultsVisible = text.length >= 3) }
        if (text.length < 3) return
        searchJob = viewModelScope.launch {
            try {
                delay(450)
                val found = directions.search(text, focus)
                if (version == searchVersion) mutableState.update { it.copy(suggestions = found) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: MapServiceException) {
                if (version == searchVersion) mutableState.update { it.copy(placeProblem = failure.problem) }
            } finally {
                if (version == searchVersion) mutableState.update { it.copy(isSearching = false) }
            }
        }
    }

    fun selectPlace(suggestion: PlaceSuggestion) {
        invalidateRoute()
        cancelLookups()
        val version = placeVersion
        val target = state.value.activeField
        mutableState.update {
            val base = it.copy(suggestions = emptyList(), isSearching = false, cameraTarget = null, lastRequestedPlace = suggestion,
                placeProblem = null, isResolving = true, resultsVisible = true)
            if (target == RouteField.ORIGIN) base.copy(originQuery = suggestion.label, origin = null)
            else base.copy(query = suggestion.label, destination = null)
        }
        placeJob = viewModelScope.launch {
            try {
                val place = directions.resolve(suggestion)
                if (version == placeVersion) mutableState.update {
                    val camera = MapCameraTarget(place.point, version)
                    val chosen = if (target == RouteField.ORIGIN) it.copy(origin = place) else it.copy(destination = place)
                    // Ngoài chế độ xem tuyến, chọn điểm đến chỉ mở thẻ thông tin; bấm "Đường đi" mới tính tuyến.
                    if (it.panel == MapPanel.ROUTE_PREVIEW) chosen.copy(cameraTarget = camera, resultsVisible = false, routeRequest = ++routeRequests)
                    else chosen.copy(cameraTarget = camera, resultsVisible = false, panel = MapPanel.PLACE_INFO)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: MapServiceException) {
                if (version == placeVersion) mutableState.update { it.copy(placeProblem = failure.problem) }
            } finally {
                if (version == placeVersion) mutableState.update { it.copy(isResolving = false) }
            }
        }
    }

    /**
     * Điểm người dùng chọn trên bản đồ (chạm địa danh hoặc nhấn giữ): thành điểm đầu khi đang chọn điểm đầu,
     * ngược lại là điểm đến. [name] là tên địa danh, rỗng khi chọn một điểm bất kỳ.
     */
    fun selectMapPoint(point: GeoPoint, name: String = "") {
        invalidateRoute()
        cancelLookups()
        val place = MapDestination(null, name, "", point)
        val label = name.ifBlank { point.label() }
        mutableState.update {
            val base = it.copy(searchMode = MapSearchMode.ADDRESSES, suggestions = emptyList(), resultsVisible = false,
                isSearching = false, isResolving = false, placeProblem = null, lastRequestedPlace = null, locationProblem = null,
                routeRequest = if (it.panel == MapPanel.ROUTE_PREVIEW) ++routeRequests else it.routeRequest,
                panel = if (it.panel == MapPanel.ROUTE_PREVIEW) MapPanel.ROUTE_PREVIEW else MapPanel.PLACE_INFO)
            if (it.pickingOrigin) base.copy(origin = place, originQuery = label, pickingOrigin = false, activeField = RouteField.DESTINATION)
            else base.copy(destination = place, query = label, activeField = RouteField.DESTINATION,
                cameraTarget = MapCameraTarget(point, placeVersion))
        }
    }

    fun useCurrentLocationAsOrigin() {
        val snapshot = state.value
        if (snapshot.origin == null && snapshot.originQuery.isEmpty() && !snapshot.pickingOrigin) return
        invalidateRoute()
        if (snapshot.activeField == RouteField.ORIGIN) cancelLookups()
        mutableState.update { it.copy(origin = null, originQuery = "", pickingOrigin = false, routeRequest = ++routeRequests,
            resultsVisible = if (it.activeField == RouteField.ORIGIN) false else it.resultsVisible) }
    }

    /** Bật/tắt chế độ chạm bản đồ để chọn điểm đầu. */
    /** Đóng danh sách gợi ý đang mở (chạm ra ngoài ô nhập); giữ nguyên chữ đã gõ. */
    fun hideResults() {
        if (!state.value.resultsVisible && !state.value.isSearching) return
        cancelLookups()
        mutableState.update { it.copy(resultsVisible = false, isSearching = false, isResolving = false, suggestions = emptyList(), placeProblem = null) }
    }

    fun pickOriginOnMap() = mutableState.update { it.copy(pickingOrigin = !it.pickingOrigin) }

    fun retryPlace() {
        val snapshot = state.value
        val last = snapshot.lastRequestedPlace
        when {
            last != null -> selectPlace(last)
            snapshot.activeField == RouteField.ORIGIN -> searchOrigin(snapshot.originQuery, snapshot.originFix?.point)
            else -> search(snapshot.query, snapshot.originFix?.point)
        }
    }

    /** Bỏ điểm đến, giữ điểm đầu người dùng đã chọn. */
    fun clearDestination() {
        cancelLookups()
        invalidateRoute()
        mutableState.update { it.copy(query = "", destination = null, suggestions = emptyList(), cameraTarget = null,
            isSearching = false, isResolving = false, placeProblem = null, lastRequestedPlace = null, locationProblem = null,
            resultsVisible = false, activeField = RouteField.DESTINATION, panel = MapPanel.EXPLORE) }
    }

    /** Bỏ cả điểm đầu và điểm đến, về Khám phá. */
    fun clearTrip() {
        clearDestination()
        mutableState.update { it.copy(origin = null, originQuery = "", pickingOrigin = false) }
    }

    /** Nút "Đường đi": điểm đầu mặc định là vị trí của bạn; giao diện xin quyền vị trí rồi tính tuyến. */
    fun openRoute() {
        if (state.value.destination == null) return
        cancelLookups()
        invalidateRoute()
        mutableState.update { it.copy(panel = MapPanel.ROUTE_PREVIEW, origin = null, originQuery = "", pickingOrigin = false,
            activeField = RouteField.DESTINATION, suggestions = emptyList(), resultsVisible = false, isSearching = false,
            isResolving = false, placeProblem = null, routeRequest = ++routeRequests) }
    }

    /** Quay lại một bước. Trả về false khi đang ở Khám phá để hệ thống xử lý Back. */
    fun back(): Boolean = when (state.value.panel) {
        MapPanel.ROUTE_PREVIEW -> {
            cancelLookups()
            invalidateRoute()
            mutableState.update { it.copy(panel = MapPanel.PLACE_INFO, origin = null, originQuery = "", pickingOrigin = false,
                query = it.destination?.let { place -> place.name.ifBlank { place.point.label() } } ?: it.query,
                suggestions = emptyList(), resultsVisible = false, isSearching = false, isResolving = false,
                placeProblem = null, locationProblem = null, activeField = RouteField.DESTINATION,
                cameraTarget = it.destination?.let { place -> MapCameraTarget(place.point, ++placeVersion) }) }
            true
        }
        MapPanel.PLACE_INFO -> { clearTrip(); true }
        MapPanel.EXPLORE -> false
    }

    /**
     * Đảo điểm đầu và điểm đến. Khi điểm đầu là vị trí của bạn thì dùng lần định vị gần nhất;
     * chưa có lần định vị nào thì không đảo. [currentLocationLabel] là chữ hiển thị cho vị trí của bạn.
     */
    fun swap(currentLocationLabel: String) {
        val snapshot = state.value
        val destination = snapshot.destination ?: return
        val newDestination = snapshot.origin ?: snapshot.originFix?.let { MapDestination(null, currentLocationLabel, "", it.point) } ?: return
        cancelLookups()
        invalidateRoute()
        mutableState.update { it.copy(origin = destination, originQuery = it.query.ifBlank { destination.name.ifBlank { destination.point.label() } },
            destination = newDestination, query = it.originQuery.ifBlank { newDestination.name.ifBlank { newDestination.point.label() } },
            pickingOrigin = false, suggestions = emptyList(), resultsVisible = false, isSearching = false, isResolving = false,
            placeProblem = null, routeRequest = ++routeRequests) }
    }

    /** Căn lại camera vừa cả tuyến. */
    fun fitRoute() {
        if (state.value.route == null) return
        mutableState.update { it.copy(cameraTarget = null, fitRouteRequest = ++fitRequests) }
    }

    private fun cancelLookups() {
        ++searchVersion; ++placeVersion
        searchJob?.cancel(); placeJob?.cancel()
    }

    fun permissionDenied() {
        invalidateRoute()
        mutableState.update { it.copy(originFix = null, locationProblem = LocationProblem.PermissionDenied) }
    }
    fun clearLocationProblem() = mutableState.update { it.copy(locationProblem = null) }

    fun planRoute() {
        val snapshot = state.value
        val destination = snapshot.destination ?: return
        val pickedOrigin = snapshot.origin?.point
        val version = ++routeVersion
        routeJob?.cancel()
        mutableState.update { it.copy(route = null, fitRouteRequest = 0, isRouting = true, routeProblem = null, locationProblem = null) }
        routeJob = viewModelScope.launch {
            try {
                val start = pickedOrigin ?: when (val fix = locations.currentLocation()) {
                    is LocationResult.Unavailable -> {
                        if (version == routeVersion) mutableState.update { it.copy(locationProblem = fix.problem, originFix = null) }
                        return@launch
                    }
                    is LocationResult.Available -> {
                        if (version != routeVersion) return@launch
                        mutableState.update { it.copy(originFix = fix.location) }
                        fix.location.point
                    }
                }
                val road = directions.route(start, destination.point, ROUTE_OPTIONS)
                if (version == routeVersion) mutableState.update { it.copy(route = road, cameraTarget = null, fitRouteRequest = ++fitRequests) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: MapServiceException) {
                if (version == routeVersion) mutableState.update { it.copy(routeProblem = failure.problem) }
            } finally {
                if (version == routeVersion) mutableState.update { it.copy(isRouting = false) }
            }
        }
    }

    private fun invalidateRoute() {
        ++routeVersion
        routeJob?.cancel()
        mutableState.update { it.copy(route = null, isRouting = false, routeProblem = null, fitRouteRequest = 0) }
    }

    private companion object {
        /** Thẻ tuyến chỉ hiển thị khoảng cách và thời gian nên dùng một hồ sơ ô tô cố định. */
        val ROUTE_OPTIONS = RoutingOptions(RoutingVehicle.CAR)
    }
}
