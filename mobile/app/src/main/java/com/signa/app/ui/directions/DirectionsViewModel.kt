package com.signa.app.ui.directions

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

    fun setMode(mode: MapSearchMode) {
        if (state.value.searchMode == mode) return
        if (mode == MapSearchMode.SIGNS) clearDestination()
        mutableState.update { it.copy(searchMode = mode) }
    }

    fun search(query: String, focus: GeoPoint? = null) {
        invalidateRoute()
        val version = ++searchVersion
        searchJob?.cancel()
        ++placeVersion
        placeJob?.cancel()
        val text = query.trim()
        mutableState.update { it.copy(query = query, destination = null, cameraTarget = null, suggestions = emptyList(),
            lastRequestedPlace = null, placeProblem = null, isResolving = false, isSearching = text.length >= 3) }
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
        ++searchVersion
        searchJob?.cancel()
        val version = ++placeVersion
        placeJob?.cancel()
        mutableState.update { it.copy(query = suggestion.label, suggestions = emptyList(), isSearching = false,
            destination = null, cameraTarget = null, lastRequestedPlace = suggestion, placeProblem = null, isResolving = true) }
        placeJob = viewModelScope.launch {
            try {
                val place = directions.resolve(suggestion)
                if (version == placeVersion) mutableState.update {
                    it.copy(destination = place, cameraTarget = MapCameraTarget(place.point, version), routeRequest = ++routeRequests)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: MapServiceException) {
                if (version == placeVersion) mutableState.update { it.copy(placeProblem = failure.problem) }
            } finally {
                if (version == placeVersion) mutableState.update { it.copy(isResolving = false) }
            }
        }
    }

    /** Điểm người dùng chọn trên bản đồ: thành điểm đầu khi đang chọn điểm đầu, ngược lại là điểm đến. */
    fun selectMapPoint(point: GeoPoint) {
        if (state.value.pickingOrigin && state.value.destination != null) {
            invalidateRoute()
            mutableState.update { it.copy(origin = point, pickingOrigin = false, locationProblem = null, routeRequest = ++routeRequests) }
            return
        }
        resetDestination()
        val version = ++placeVersion
        mutableState.update { it.copy(searchMode = MapSearchMode.ADDRESSES, pickingOrigin = false,
            destination = MapDestination(null, "", "", point), cameraTarget = MapCameraTarget(point, version),
            routeRequest = ++routeRequests) }
    }

    fun useCurrentLocationAsOrigin() {
        val snapshot = state.value
        if (snapshot.origin == null && !snapshot.pickingOrigin && (snapshot.route != null || snapshot.isRouting)) return
        invalidateRoute()
        mutableState.update { it.copy(origin = null, pickingOrigin = false, routeRequest = ++routeRequests) }
    }

    /** Bật/tắt chế độ chạm bản đồ để chọn điểm đầu. */
    fun pickOriginOnMap() = mutableState.update { it.copy(pickingOrigin = !it.pickingOrigin) }

    fun retryPlace() {
        val last = state.value.lastRequestedPlace
        if (last != null) selectPlace(last) else search(state.value.query, state.value.originFix?.point)
    }

    fun clearDestination() {
        resetDestination()
        mutableState.update { it.copy(origin = null, pickingOrigin = false) }
    }

    private fun resetDestination() {
        ++searchVersion; ++placeVersion
        searchJob?.cancel(); placeJob?.cancel()
        invalidateRoute()
        mutableState.update { it.copy(query = "", destination = null, suggestions = emptyList(), cameraTarget = null,
            isSearching = false, isResolving = false, placeProblem = null, lastRequestedPlace = null, locationProblem = null) }
    }

    fun permissionDenied() {
        invalidateRoute()
        mutableState.update { it.copy(originFix = null, locationProblem = LocationProblem.PermissionDenied) }
    }
    fun clearLocationProblem() = mutableState.update { it.copy(locationProblem = null) }

    fun planRoute() {
        val snapshot = state.value
        val destination = snapshot.destination ?: return
        val pickedOrigin = snapshot.origin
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
                if (version == routeVersion) mutableState.update { it.copy(route = road, cameraTarget = null, fitRouteRequest = version) }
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
