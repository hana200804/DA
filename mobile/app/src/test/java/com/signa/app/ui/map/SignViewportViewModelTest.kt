package com.signa.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapCluster
import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.repository.SignRepository
import com.signa.app.fake.FakeSignCatalogRepository
import com.signa.app.fake.FakeSignRepository
import com.signa.app.ui.signcatalog.CATALOG_MAP_ARGUMENT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
class SignViewportViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val categories = MutableStateFlow(setOf("PROHIBITORY", "WARNING"))
    private val repository = ViewportRepository()
    private lateinit var model: SignViewportViewModel

    @Before fun prepare() {
        Dispatchers.setMain(dispatcher)
        model = SignViewportViewModel(
            SavedStateHandle(mapOf(CATALOG_MAP_ARGUMENT to "P.127_50")),
            repository, FakeSignCatalogRepository(), categories,
            { code -> categories.value = categories.value - code },
            { categories.value = emptySet() }
        )
    }

    @After fun cleanUp() {
        model.viewModelScope.cancel()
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
        val typed = SignViewportViewModel(SavedStateHandle(), repository, FakeSignCatalogRepository(), MutableStateFlow(emptySet()),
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
        typed.viewModelScope.cancel()
    }

    @Test fun applyFiltersSavesGroupsAndHiddenTypesTogether() = runTest(dispatcher) {
        val hidden = MutableStateFlow(emptySet<String>())
        val groups = MutableStateFlow(setOf("PROHIBITORY", "WARNING"))
        val typed = SignViewportViewModel(SavedStateHandle(), repository, FakeSignCatalogRepository(), groups,
            { code -> groups.value = if (code in groups.value) groups.value - code else groups.value + code },
            { groups.value = emptySet() }, hidden, { hidden.value = it })
        advanceUntilIdle()
        typed.applyFilters(setOf("P.127_50"), setOf("WARNING", "MANDATORY")); advanceUntilIdle()
        assertEquals(setOf("WARNING", "MANDATORY"), groups.value)
        assertEquals(setOf("P.127_50"), hidden.value)
        typed.applyFilters(emptySet(), emptySet()); advanceUntilIdle()
        assertEquals(emptySet<String>(), groups.value)
        assertEquals(emptySet<String>(), hidden.value)
        typed.viewModelScope.cancel()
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
