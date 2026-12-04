package com.signa.app.ui.map.directions

import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.location.LocationProblem
import com.signa.app.domain.model.location.LocationResult
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapDestination
import com.signa.app.domain.model.map.MapServiceException
import com.signa.app.domain.model.map.MapServiceProblem
import com.signa.app.domain.model.map.PlaceSuggestion
import com.signa.app.domain.model.map.RoadRoute
import com.signa.app.domain.model.map.RoutingOptions
import com.signa.app.domain.model.map.RoutingVehicle
import com.signa.app.domain.repository.DirectionsRepository
import com.signa.app.domain.repository.LocationRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DirectionsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = TestDirections()
    private val location = TestLocation()
    private lateinit var viewModel: DirectionsViewModel
    private val first = PlaceSuggestion("first", "First place")
    private val second = PlaceSuggestion("second", "Second place")

    @Before fun prepare() { Dispatchers.setMain(dispatcher); viewModel = DirectionsViewModel(repository,location) }
    @After fun cleanup() { viewModel.viewModelScope.cancel(); Dispatchers.resetMain() }

    @Test fun debouncesAndOnlyQueriesLatestText() = runTest(dispatcher) {
        viewModel.search("la")
        advanceUntilIdle()
        assertEquals(0,repository.searches.size)
        viewModel.search("land")
        advanceTimeBy(449); runCurrent()
        assertEquals(0,repository.searches.size)
        viewModel.search("landmark")
        advanceUntilIdle()
        assertEquals(listOf("landmark"),repository.searches)
    }

    @Test fun lateAutocompleteCannotReplaceNewResults() = runTest(dispatcher) {
        repository.searchAction = { text ->
            if (text == "older") withContext(NonCancellable) { delay(1200) }
            listOf(PlaceSuggestion(text,text))
        }
        viewModel.search("older"); advanceTimeBy(450); runCurrent()
        viewModel.search("newer"); advanceUntilIdle()
        assertEquals("newer",viewModel.state.value.suggestions.single().refId)
        assertFalse(viewModel.state.value.isSearching)
    }

    @Test fun latePlaceCannotRestoreAnOldDestination() = runTest(dispatcher) {
        repository.resolveAction = { selected ->
            if (selected.refId == "first") withContext(NonCancellable) { delay(500) }
            MapDestination(selected.refId,selected.label,selected.label,GeoPoint(10.79,106.72))
        }
        viewModel.selectPlace(first); runCurrent()
        viewModel.selectPlace(second); advanceUntilIdle()
        assertEquals("second",viewModel.state.value.destination?.refId)
        assertFalse(viewModel.state.value.isResolving)
    }

    @Test fun selectingAnotherDestinationCancelsLateRoute() = runTest(dispatcher) {
        advanceUntilIdle()
        repository.routeDelay = true
        viewModel.selectMapPoint(GeoPoint(10.79,106.72)); viewModel.planRoute()
        advanceTimeBy(30); runCurrent()
        viewModel.selectMapPoint(GeoPoint(10.78,106.70))
        advanceUntilIdle()
        assertEquals(GeoPoint(10.78,106.70),viewModel.state.value.destination?.point)
        assertNull(viewModel.state.value.route)
        assertFalse(viewModel.state.value.isRouting)
    }

    @Test fun routeUsesFreshGpsAndFailureClearsOldGeometry() = runTest(dispatcher) {
        advanceUntilIdle()
        viewModel.selectPlace(first); advanceUntilIdle()
        viewModel.planRoute(); advanceUntilIdle()
        assertEquals(location.fix.point,repository.lastOrigin)
        assertEquals(location.fix,viewModel.state.value.originFix)
        assertNotNull(viewModel.state.value.route)
        repository.routeFailure = MapServiceProblem.NoRoute
        viewModel.planRoute(); advanceUntilIdle()
        assertNull(viewModel.state.value.route)
        assertEquals(MapServiceProblem.NoRoute,viewModel.state.value.routeProblem)
    }

    @Test fun unavailableGpsPreventsRoutingFromSampleCoordinates() = runTest(dispatcher) {
        advanceUntilIdle()
        location.problem = LocationProblem.Disabled
        viewModel.selectMapPoint(GeoPoint(10.79,106.72));viewModel.planRoute();advanceUntilIdle()
        assertEquals(0,repository.routes)
        assertNull(viewModel.state.value.route)
        assertEquals(LocationProblem.Disabled,viewModel.state.value.locationProblem)
    }

    @Test fun pickedOriginRoutesWithoutGpsAndUsesCarProfile() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72))
        viewModel.openRoute()
        viewModel.pickOriginOnMap()
        assertTrue(viewModel.state.value.pickingOrigin)
        val before = viewModel.state.value.routeRequest
        viewModel.selectMapPoint(GeoPoint(10.70,106.60))
        assertEquals(GeoPoint(10.70,106.60),viewModel.state.value.origin?.point)
        assertEquals(GeoPoint(10.79,106.72),viewModel.state.value.destination?.point)
        assertFalse(viewModel.state.value.pickingOrigin)
        assertTrue(viewModel.state.value.routeRequest > before)
        viewModel.planRoute(); advanceUntilIdle()
        assertEquals(0,location.calls)
        assertEquals(GeoPoint(10.70,106.60),repository.lastOrigin)
        assertEquals(RoutingOptions(RoutingVehicle.CAR),repository.lastOptions)
        assertNotNull(viewModel.state.value.route)
    }

    @Test fun currentLocationOriginReplacesPickedPoint() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72))
        viewModel.pickOriginOnMap(); viewModel.selectMapPoint(GeoPoint(10.70,106.60))
        viewModel.useCurrentLocationAsOrigin()
        assertNull(viewModel.state.value.origin)
        viewModel.planRoute(); advanceUntilIdle()
        assertEquals(location.fix.point,repository.lastOrigin)
    }

    @Test fun clearingDestinationKeepsOriginButSignModeResetsIt() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72))
        viewModel.pickOriginOnMap(); viewModel.selectMapPoint(GeoPoint(10.70,106.60),"Chợ Bến Thành")
        assertEquals("Chợ Bến Thành",viewModel.state.value.originQuery)
        viewModel.clearDestination()
        assertNull(viewModel.state.value.destination)
        assertEquals(GeoPoint(10.70,106.60),viewModel.state.value.origin?.point)
        viewModel.setMode(MapSearchMode.SIGNS)
        assertNull(viewModel.state.value.origin)
        assertEquals("",viewModel.state.value.originQuery)
    }

    @Test fun originSuggestionBecomesOriginNotDestination() = runTest(dispatcher) {
        viewModel.searchOrigin("first"); advanceUntilIdle()
        assertEquals(RouteField.ORIGIN,viewModel.state.value.activeField)
        viewModel.selectPlace(first); advanceUntilIdle()
        assertEquals("first",viewModel.state.value.origin?.refId)
        assertNull(viewModel.state.value.destination)
        assertFalse(viewModel.state.value.resultsVisible)
        viewModel.searchOrigin(""); advanceUntilIdle()
        assertNull(viewModel.state.value.origin)
    }

    @Test fun tappedPlaceNameFillsDestination() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72),"Đại học Phenikaa")
        assertEquals("Đại học Phenikaa",viewModel.state.value.destination?.name)
        assertEquals("Đại học Phenikaa",viewModel.state.value.query)
    }

    @Test fun choosingPlaceOpensInfoCardWithoutRequestingRoute() = runTest(dispatcher) {
        val before = viewModel.state.value.routeRequest
        viewModel.selectPlace(first); advanceUntilIdle()
        assertEquals(MapPanel.PLACE_INFO,viewModel.state.value.panel)
        assertEquals(before,viewModel.state.value.routeRequest)
        viewModel.selectMapPoint(GeoPoint(10.78,106.70),"Bệnh viện")
        assertEquals(MapPanel.PLACE_INFO,viewModel.state.value.panel)
        assertEquals(before,viewModel.state.value.routeRequest)
        assertEquals(0,repository.routes)
    }

    @Test fun directionsButtonAndBackWalkThroughPanels() = runTest(dispatcher) {
        viewModel.selectPlace(first); advanceUntilIdle()
        val before = viewModel.state.value.routeRequest
        viewModel.openRoute()
        assertEquals(MapPanel.ROUTE_PREVIEW,viewModel.state.value.panel)
        assertTrue(viewModel.state.value.routeRequest > before)
        viewModel.planRoute(); advanceUntilIdle()
        assertNotNull(viewModel.state.value.route)
        assertTrue(viewModel.back())
        assertEquals(MapPanel.PLACE_INFO,viewModel.state.value.panel)
        assertNull(viewModel.state.value.route)
        assertEquals("first",viewModel.state.value.destination?.refId)
        assertTrue(viewModel.back())
        assertEquals(MapPanel.EXPLORE,viewModel.state.value.panel)
        assertNull(viewModel.state.value.destination)
        assertFalse(viewModel.back())
    }

    @Test fun typingInExploreSearchLeavesInfoCard() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72))
        viewModel.search("new place")
        assertEquals(MapPanel.EXPLORE,viewModel.state.value.panel)
        assertNull(viewModel.state.value.destination)
    }

    @Test fun swapUsesLastGpsFixAndRequestsNewRoute() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72),"Đích")
        viewModel.openRoute(); viewModel.planRoute(); advanceUntilIdle()
        val before = viewModel.state.value.routeRequest
        viewModel.swap("Vị trí của bạn")
        assertEquals(GeoPoint(10.79,106.72),viewModel.state.value.origin?.point)
        assertEquals(location.fix.point,viewModel.state.value.destination?.point)
        assertEquals("Vị trí của bạn",viewModel.state.value.query)
        assertEquals("Đích",viewModel.state.value.originQuery)
        assertNull(viewModel.state.value.route)
        assertTrue(viewModel.state.value.routeRequest > before)
        viewModel.planRoute(); advanceUntilIdle()
        assertEquals(GeoPoint(10.79,106.72),repository.lastOrigin)
    }

    @Test fun swapWithoutAnyFixDoesNothing() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72))
        viewModel.openRoute()
        viewModel.swap("Vị trí của bạn")
        assertNull(viewModel.state.value.origin)
        assertEquals(GeoPoint(10.79,106.72),viewModel.state.value.destination?.point)
    }

    @Test fun fitRouteIssuesNewCameraRequest() = runTest(dispatcher) {
        viewModel.selectMapPoint(GeoPoint(10.79,106.72))
        viewModel.openRoute(); viewModel.planRoute(); advanceUntilIdle()
        val before = viewModel.state.value.fitRouteRequest
        viewModel.fitRoute()
        assertNotEquals(before,viewModel.state.value.fitRouteRequest)
    }

    private class TestLocation : LocationRepository {
        val fix=DeviceLocation(GeoPoint(10.80318,106.71430),10f,123,false)
        var problem: LocationProblem?=null
        var calls=0
        override suspend fun currentLocation(): LocationResult { calls++;delay(20);return problem?.let { LocationResult.Unavailable(it) } ?: LocationResult.Available(fix) }
    }
    private class TestDirections : DirectionsRepository {
        val searches=mutableListOf<String>()
        var searchAction: suspend (String)->List<PlaceSuggestion> = { listOf(PlaceSuggestion(it,it)) }
        var resolveAction: suspend (PlaceSuggestion)->MapDestination = { MapDestination(it.refId,it.label,it.label,GeoPoint(10.79,106.72)) }
        var routeDelay=false
        var routeFailure: MapServiceProblem?=null
        var routes=0
        var lastOrigin: GeoPoint?=null
        var lastOptions: RoutingOptions?=null
        override suspend fun search(text: String,focus: GeoPoint?): List<PlaceSuggestion> { searches.add(text);return searchAction(text) }
        override suspend fun resolve(suggestion: PlaceSuggestion)=resolveAction(suggestion)
        override suspend fun route(origin: GeoPoint,destination: GeoPoint,options: RoutingOptions): RoadRoute {
            routes++;lastOrigin=origin;lastOptions=options
            if(routeDelay) withContext(NonCancellable) { delay(500) }
            routeFailure?.let { throw MapServiceException(it) }
            return RoadRoute(origin,destination,listOf(origin,destination),1500.0,300000,options)
        }
    }
}
