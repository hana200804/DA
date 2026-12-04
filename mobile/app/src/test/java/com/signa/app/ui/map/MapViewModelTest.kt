package com.signa.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.location.LocationProblem
import com.signa.app.domain.model.location.LocationResult
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapCluster
import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.repository.LocationRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.fake.FakeSignCatalogRepository
import com.signa.app.fake.FakeSignRepository
import com.signa.app.ui.navigation.CATALOG_MAP_ARGUMENT
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val location = TestLocationRepository()
    private val categories = MutableStateFlow(emptySet<String>())
    private val hidden = MutableStateFlow(emptySet<String>())
    private lateinit var viewModel: MapViewModel

    @Before fun prepare() {
        Dispatchers.setMain(dispatcher)
        viewModel = MapViewModel(location) { scope ->
            SignViewport(
                scope, SavedStateHandle(), FakeSignRepository(), FakeSignCatalogRepository(), categories,
                { code -> categories.value = categories.value - code }, { categories.value = emptySet() },
                hidden, { codes -> hidden.value = codes }
            )
        }
    }

    @After fun cleanup() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    /** Bắt đầu thu state và đưa camera về vùng có 3 biển mẫu ở Bình Thạnh. */
    private fun TestScope.showSampleArea() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        viewModel.cameraIdle(MapViewport(106.6, 10.7, 106.8, 10.9, 15))
        advanceUntilIdle()
    }

    @Test fun mergesCatalogIntoMarkersAndSearchesWithoutAccents() = runTest(dispatcher) {
        showSampleArea()
        val state = viewModel.state.value
        assertEquals(3, state.positionedSigns.size)
        assertEquals("Giới hạn tốc độ 50", state.signs.first { it.id == "sample-speed-50" }.name)
        assertEquals(listOf(50, 60, 80), state.availableSpeedLimits)
        viewModel.setQuery("gioi han toc do 6")
        advanceUntilIdle()
        assertEquals(listOf("sample-speed-60"), viewModel.state.value.signs.map { it.id })
    }

    @Test fun combinesSearchWithSpeedFilter() = runTest(dispatcher) {
        showSampleArea()
        viewModel.setSpeedFilter(60)
        advanceUntilIdle()
        assertEquals(60, viewModel.state.value.selectedSign?.speedLimitKmh)
        viewModel.setQuery("P.127_50")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.signs.isEmpty())
        assertNull(viewModel.state.value.selectedSign)
        viewModel.setSpeedFilter(null)
        advanceUntilIdle()
        assertEquals("sample-speed-50", viewModel.state.value.selectedSign?.id)
    }

    @Test fun hiddenTypesAreFilteredOut() = runTest(dispatcher) {
        showSampleArea()
        viewModel.applyFilters(setOf("P.127_80"), emptySet())
        advanceUntilIdle()
        assertEquals(setOf("sample-speed-50", "sample-speed-60"), viewModel.state.value.signs.map { it.id }.toSet())
    }

    @Test fun markerSelectionUsesIdAndIgnoresUnknownMarker() = runTest(dispatcher) {
        showSampleArea()
        viewModel.selectSign("sample-speed-80")
        advanceUntilIdle()
        assertEquals("sample-speed-80", viewModel.state.value.selectedSignId)
        viewModel.selectSign("unknown")
        advanceUntilIdle()
        assertEquals("sample-speed-80", viewModel.state.value.selectedSignId)
    }

    @Test fun oneLocationRequestAtATimeAndRepeatedFixCanRecenter() = runTest(dispatcher) {
        showSampleArea()
        assertEquals(MapViewModel.INITIAL_MAP_CAMERA, viewModel.state.value.cameraTarget)
        viewModel.locate()
        viewModel.locate()
        advanceUntilIdle()
        assertEquals(1, location.requests)
        assertFalse(viewModel.state.value.isLocating)
        assertEquals(location.fix.point, viewModel.state.value.cameraTarget?.point)
        assertEquals(location.fix, viewModel.state.value.userLocation)
        val requestId = viewModel.state.value.cameraTarget!!.requestId
        viewModel.locate()
        advanceUntilIdle()
        assertEquals(2, location.requests)
        assertTrue(viewModel.state.value.cameraTarget!!.requestId > requestId)
    }

    @Test fun deniedOrUnavailableLocationNeverAppearsAsASampleUserPosition() = runTest(dispatcher) {
        showSampleArea()
        viewModel.permissionDenied()
        advanceUntilIdle()
        assertEquals(0, location.requests)
        assertEquals(LocationProblem.PermissionDenied, viewModel.state.value.locationProblem)
        location.result = LocationResult.Unavailable(LocationProblem.Disabled)
        viewModel.locate()
        advanceUntilIdle()
        assertNull(viewModel.state.value.userLocation)
        assertEquals(LocationProblem.Disabled, viewModel.state.value.locationProblem)
        assertFalse(viewModel.state.value.isLocating)
    }

    private class TestLocationRepository : LocationRepository {
        val fix = DeviceLocation(GeoPoint(21.0291, 105.8061), 10f, 123L, false)
        var result: LocationResult = LocationResult.Available(fix)
        var requests = 0
        override suspend fun currentLocation(): LocationResult { requests++; delay(100); return result }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SignViewportTest {
    private val dispatcher = StandardTestDispatcher()
    private val categories = MutableStateFlow(setOf("PROHIBITORY", "WARNING"))
    private val repository = ViewportRepository()
    private val scope = CoroutineScope(dispatcher)
    private lateinit var model: SignViewport

    @Before fun prepare() {
        Dispatchers.setMain(dispatcher)
        model = SignViewport(
            scope, SavedStateHandle(mapOf(CATALOG_MAP_ARGUMENT to "P.127_50")),
            repository, FakeSignCatalogRepository(), categories,
            { code -> categories.value = categories.value - code },
            { categories.value = emptySet() }
        )
    }

    @After fun cleanUp() {
        scope.cancel()
        Dispatchers.resetMain()
    }

    @Test fun debounceUsesLatestViewportAndRestoredFilters() = runTest(dispatcher) {
        val first = MapViewport(106.5, 10.6, 106.9, 11.0, 12)
        val second = MapViewport(106.6, 10.7, 106.8, 10.9, 15)
        model.cameraIdle(first)
        advanceTimeBy(200)
        model.cameraIdle(second)
        advanceTimeBy(299)
        assertTrue(repository.requests.isEmpty())
        advanceUntilIdle()
        assertEquals(Request(second, setOf("PROHIBITORY", "WARNING"), setOf("P.127_50")), repository.requests.single())
        // Mở từ danh mục: tìm biển của loại đó trên toàn Việt Nam để đưa camera tới.
        assertEquals(listOf(setOf("P.127_50")), repository.typeSearches)
        assertEquals(listOf(GeoPoint(21.0, 105.8)), model.typeLocations.value)
        assertFalse(model.state.value.loading)

        model.toggleCategory("WARNING")
        model.removeSignTypeFilter()
        advanceUntilIdle()
        assertEquals(Request(second, setOf("PROHIBITORY"), emptySet()), repository.requests.last())
    }

    @Test fun newCameraIdleCancelsStaleRequestAndErrorCanBeRetried() = runTest(dispatcher) {
        val first = MapViewport(106.5, 10.6, 106.9, 11.0, 12)
        val second = first.copy(zoom = 15)
        model.cameraIdle(first)
        advanceTimeBy(301)
        assertEquals(1, repository.requests.size)
        repository.fail = true
        model.cameraIdle(second)
        runCurrent()
        advanceUntilIdle()
        assertEquals(listOf(15), repository.completed)
        assertTrue(model.state.value.hasError)
        repository.fail = false
        model.retry()
        advanceUntilIdle()
        assertEquals(second, repository.requests.last().viewport)
        assertFalse(model.state.value.hasError)
    }

    @Test fun hiddenTypesSendOnlyShownTypesAndSkipRequestWhenNoneLeft() = runTest(dispatcher) {
        val hidden = MutableStateFlow(emptySet<String>())
        val typed = SignViewport(scope, SavedStateHandle(), repository, FakeSignCatalogRepository(), MutableStateFlow(emptySet()),
            {}, {}, hidden, { hidden.value = it })
        val all = FakeSignCatalogRepository().catalog.first().types.map { it.code }.toSet()
        val view = MapViewport(106.5, 10.6, 106.9, 11.0, 15)
        typed.cameraIdle(view); advanceUntilIdle()
        assertEquals(emptySet<String>(), repository.requests.last().typeCodes)
        val first = all.first()
        typed.toggleType(first); advanceUntilIdle()
        assertEquals(setOf(first), hidden.value)
        assertEquals(all - first, repository.requests.last().typeCodes)
        val count = repository.requests.size
        typed.setTypes(all, show = false); advanceUntilIdle()
        assertEquals(count, repository.requests.size)
        assertTrue(typed.state.value.visible.signs.isEmpty())
        typed.setTypes(all, show = true); advanceUntilIdle()
        assertEquals(emptySet<String>(), hidden.value)
        assertEquals(emptySet<String>(), repository.requests.last().typeCodes)
        scope.cancel()
    }

    @Test fun applyFiltersSavesGroupsAndHiddenTypesTogether() = runTest(dispatcher) {
        val hidden = MutableStateFlow(emptySet<String>())
        val groups = MutableStateFlow(setOf("PROHIBITORY", "WARNING"))
        val typed = SignViewport(scope, SavedStateHandle(), repository, FakeSignCatalogRepository(), groups,
            { code -> groups.value = if (code in groups.value) groups.value - code else groups.value + code },
            { groups.value = emptySet() }, hidden, { hidden.value = it })
        advanceUntilIdle()
        typed.applyFilters(setOf("P.127_50"), setOf("WARNING", "MANDATORY")); advanceUntilIdle()
        assertEquals(setOf("WARNING", "MANDATORY"), groups.value)
        assertEquals(setOf("P.127_50"), hidden.value)
        typed.applyFilters(emptySet(), emptySet()); advanceUntilIdle()
        assertEquals(emptySet<String>(), groups.value)
        assertEquals(emptySet<String>(), hidden.value)
        scope.cancel()
    }

    private data class Request(val viewport: MapViewport, val categories: Set<String>, val typeCodes: Set<String>)

    private class ViewportRepository : SignRepository by FakeSignRepository() {
        val requests = mutableListOf<Request>()
        val completed = mutableListOf<Int>()
        var fail = false
        val typeSearches = mutableListOf<Set<String>>()
        override suspend fun visible(viewport: MapViewport, categories: Set<String>, signTypeCodes: Set<String>): VisibleSigns {
            if (viewport.west == 102.1) {
                typeSearches += signTypeCodes
                return VisibleSigns(clusters = listOf(MapCluster(GeoPoint(21.0, 105.8), 3)))
            }
            requests += Request(viewport, categories, signTypeCodes)
            delay(80)
            completed += viewport.zoom
            if (fail) throw java.io.IOException()
            return VisibleSigns()
        }
    }
}
