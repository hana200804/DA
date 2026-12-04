package com.signa.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.location.LocationProblem
import com.signa.app.domain.model.location.LocationResult
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.model.map.distanceTo
import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.repository.LocationRepository
import com.signa.app.domain.repository.MapFilterRepository
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.ui.components.normalizeSignSearch
import com.signa.app.ui.components.signDataCall
import com.signa.app.ui.navigation.CATALOG_MAP_ARGUMENT
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Màn bản đồ: vị trí người dùng, biển trong vùng đang xem, tìm kiếm và bộ lọc.
 * Toàn bộ việc ghép danh mục với biển và lọc nằm ở đây; MapRoute chỉ nối sự kiện.
 */
@HiltViewModel
class MapViewModel internal constructor(
    private val locations: LocationRepository,
    viewportFactory: (CoroutineScope) -> SignViewport
) : ViewModel() {
    @Inject constructor(
        savedState: SavedStateHandle,
        locations: LocationRepository,
        signs: SignRepository,
        catalog: SignCatalogRepository,
        filters: MapFilterRepository
    ) : this(locations, { scope -> SignViewport(scope, savedState, signs, catalog, filters) })

    private val viewport = viewportFactory(viewModelScope)
    private val interaction = MutableStateFlow(MapUiState())
    private var cameraSequence = 0L

    val state: StateFlow<MapUiState> = combine(interaction, viewport.snapshot.onStart { emit(ViewportSnapshot()) }) { ui, view ->
        buildState(ui, view)
    }.catch {
        emit(interaction.value.copy(hasError = true, isLoading = false))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState(isLoading = true))

    fun setQuery(value: String) = interaction.update { it.copy(query = value) }
    fun setSpeedFilter(value: Int?) = interaction.update { it.copy(speedFilter = value) }
    fun setMapStatus(status: MapLoadStatus) = interaction.update { it.copy(mapStatus = status) }
    fun retryMap() = interaction.update { it.copy(mapStatus = MapLoadStatus.Loading, retryMapId = it.retryMapId + 1) }
    fun clearLocationProblem() = interaction.update { it.copy(locationProblem = null) }
    fun permissionDenied() = interaction.update { it.copy(locationProblem = LocationProblem.PermissionDenied, isLocating = false, userLocation = null) }

    fun locate() {
        if (interaction.value.isLocating) return
        interaction.update { it.copy(isLocating = true, locationProblem = null) }
        viewModelScope.launch {
            try {
                when (val result = locations.currentLocation()) {
                    is LocationResult.Available -> interaction.update { it.copy(
                        userLocation = result.location, locationProblem = null,
                        cameraTarget = MapCameraTarget(result.location.point, ++cameraSequence)
                    ) }
                    is LocationResult.Unavailable -> interaction.update { it.copy(locationProblem = result.problem, userLocation = null) }
                }
            } finally {
                interaction.update { it.copy(isLocating = false) }
            }
        }
    }

    fun cameraIdle(value: MapViewport) = viewport.cameraIdle(value)
    /** Chỉ chọn biển đang hiển thị; mã lạ (marker cũ, cụm) bị bỏ qua. */
    fun selectSign(id: String) {
        if (state.value.signs.any { it.id == id }) viewport.select(id)
    }
    fun toggleCategory(code: String) = viewport.toggleCategory(code)
    fun clearCategories() = viewport.clearCategories()
    fun removeSignTypeFilter() = viewport.removeSignTypeFilter()
    fun retrySigns() = viewport.retry()
    fun applyFilters(hidden: Set<String>, categories: Set<String>) = viewport.applyFilters(hidden, categories)

    private fun buildState(ui: MapUiState, view: ViewportSnapshot): MapUiState {
        val types = view.catalog?.types.orEmpty()
        val typesByCode = types.associateBy { it.code }
        val visible = view.result.visible.signs
        val markers = visible.mapNotNull { sign ->
            val point = sign.position ?: return@mapNotNull null
            val type = typesByCode[sign.signTypeCode]
            SignMarkerUiState(
                sign.id, sign.signTypeCode, type?.name ?: sign.signTypeCode, type?.description.orEmpty(),
                String.format(Locale.ROOT, "%.5f, %.5f", point.latitude, point.longitude), type?.speedKmh, point, type?.iconUrl
            )
        }
        val keyword = normalizeSignSearch(ui.query)
        val matching = markers.filter { sign ->
            sign.code !in view.hiddenTypes &&
                (ui.speedFilter == null || ui.speedFilter == sign.speedLimitKmh) &&
                (normalizeSignSearch(sign.name).contains(keyword) || normalizeSignSearch(sign.code).contains(keyword))
        }
        // Mở từ danh mục: đưa camera tới biển (hoặc cụm biển) của loại đó gần người dùng nhất.
        val here = ui.userLocation?.point
        val typeFocus = view.typeLocations
            ?.minByOrNull { point -> here?.let { point.distanceTo(it) } ?: 0.0 }
            ?.let { MapCameraTarget(it, TYPE_FOCUS_REQUEST) }
        return ui.copy(
            signs = matching,
            selectedSignId = view.result.selectedId,
            isLoading = view.result.loading,
            hasError = view.result.hasError,
            availableSpeedLimits = markers.mapNotNull { it.speedLimitKmh }.distinct().sorted(),
            cameraTarget = ui.cameraTarget ?: typeFocus ?: INITIAL_MAP_CAMERA,
            typeNotFound = view.signType != null && view.typeLocations?.isEmpty() == true,
            clusters = view.result.visible.clusters,
            signStatuses = visible.associate { it.id to it.status },
            categories = view.catalog?.categories.orEmpty().sortedBy { it.sortOrder },
            activeCategories = view.activeCategories,
            activeSignType = view.signType,
            signTypes = types,
            hiddenTypes = view.hiddenTypes,
            viewportControls = true
        )
    }

    internal companion object {
        val INITIAL_MAP_CAMERA = MapCameraTarget(GeoPoint(10.80318, 106.71430), 0)
        const val TYPE_FOCUS_REQUEST = -1L
    }
}

private data class ViewportQuery(
    val viewport: MapViewport?,
    val categories: Set<String>,
    val signType: String?,
    val retry: Int,
    val hiddenTypes: Set<String>,
    val catalog: SignCatalog?
)

/**
 * Biển trong vùng bản đồ đang xem: debounce camera, bộ lọc nhóm/loại, mở từ danh mục.
 * Lớp logic thường do [MapViewModel] sở hữu (chạy trong scope của nó), không phải ViewModel riêng.
 */
internal class SignViewport(
    private val scope: CoroutineScope,
    private val savedState: SavedStateHandle,
    private val repository: SignRepository,
    catalogRepository: SignCatalogRepository,
    categories: Flow<Set<String>>,
    private val toggle: suspend (String) -> Unit,
    private val clear: suspend () -> Unit,
    hiddenTypes: Flow<Set<String>> = flowOf(emptySet()),
    private val saveHidden: suspend (Set<String>) -> Unit = {}
) {
    constructor(
        scope: CoroutineScope,
        savedState: SavedStateHandle,
        repository: SignRepository,
        catalogRepository: SignCatalogRepository,
        filters: MapFilterRepository
    ) : this(scope, savedState, repository, catalogRepository, filters.categories, filters::toggle, filters::clear,
        filters.hiddenTypes, filters::setHiddenTypes)

    val activeCategories = categories.stateIn(scope, SharingStarted.Eagerly, null)
    val signType = savedState.getStateFlow<String?>(CATALOG_MAP_ARGUMENT, null)
    val catalog = catalogRepository.catalog.catch { }
        .stateIn(scope, SharingStarted.Eagerly, null as SignCatalog?)
    val hiddenTypes = hiddenTypes.stateIn(scope, SharingStarted.Eagerly, emptySet())

    private val viewport = MutableStateFlow<MapViewport?>(null)
    private val retryCount = MutableStateFlow(0)
    private val mutableState = MutableStateFlow(SignViewportUiState())
    val state = mutableState.asStateFlow()

    private val mutableTypeLocations = MutableStateFlow<List<GeoPoint>?>(null)
    val typeLocations = mutableTypeLocations.asStateFlow()

    /** Mọi dữ liệu bản đồ cần từ lớp này, gộp thành một luồng cho [MapViewModel]. */
    val snapshot: Flow<ViewportSnapshot> = combine(
        state, catalog, this.hiddenTypes, activeCategories, combine(signType, typeLocations) { type, points -> type to points }
    ) { result, types, hidden, groups, (type, points) ->
        ViewportSnapshot(result, types, hidden, groups.orEmpty(), type, points)
    }

    init {
        scope.launch { signDataCall { catalogRepository.refresh() } }
        savedState.get<String>(CATALOG_MAP_ARGUMENT)?.let(::locateType)
        scope.launch {
            val typeFilter = combine(this@SignViewport.hiddenTypes, catalog) { hidden, types -> hidden to types }
            combine(viewport, categories, signType, retryCount, typeFilter) { view, groups, type, retry, (hidden, types) ->
                ViewportQuery(view, groups, type, retry, hidden, types)
            }.collectLatest { query ->
                val currentViewport = query.viewport ?: return@collectLatest
                val typeCodes = requestedTypes(query)
                if (typeCodes == null) {
                    // Người dùng bỏ chọn mọi loại biển: không cần gọi backend.
                    mutableState.update { it.copy(visible = VisibleSigns(), loading = false, hasError = false) }
                    return@collectLatest
                }
                mutableState.update { it.copy(loading = true, hasError = false) }
                delay(300)
                signDataCall { repository.visible(currentViewport, query.categories, typeCodes) }
                    .onSuccess { result -> mutableState.update { it.copy(visible = result, loading = false) } }
                    .onFailure { mutableState.update { it.copy(visible = VisibleSigns(), loading = false, hasError = true) } }
            }
        }
    }

    /** Mã loại biển gửi lên backend; rỗng là không lọc theo loại, null là không còn loại nào để hiện. */
    private fun requestedTypes(query: ViewportQuery): Set<String>? {
        val pinned = setOfNotNull(query.signType)
        val all = query.catalog?.types?.map { it.code }?.toSet()
        if (query.hiddenTypes.isEmpty() || all == null) return pinned
        val shown = (all - query.hiddenTypes).let { if (query.signType != null) it intersect pinned else it }
        if (shown.isEmpty()) return null
        // Backend nhận tối đa 50 mã; nhiều hơn thì không lọc theo loại ở server, màn hình tự ẩn biển bị bỏ chọn.
        return if (shown.size <= MAX_TYPE_FILTER) shown else pinned
    }

    /**
     * Mở bản đồ từ danh mục: tìm biển thuộc loại đó trên toàn Việt Nam để đưa camera tới.
     * Null khi chưa tìm xong; rỗng khi chưa có biển nào của loại này.
     */

    private fun locateType(code: String) {
        scope.launch {
            signDataCall { repository.visible(VIETNAM, emptySet(), setOf(code)) }
                .onSuccess { found ->
                    mutableTypeLocations.value = found.signs.mapNotNull { it.position } + found.clusters.mapNotNull { it.position }
                }
                .onFailure { mutableTypeLocations.value = emptyList() }
        }
    }

    /** Bật/tắt một loại biển trong bảng lọc. */
    fun toggleType(code: String) {
        val hidden = hiddenTypes.value
        editFilters { saveHidden(if (code in hidden) hidden - code else hidden + code) }
    }

    /** Hiện tất cả ([show] = true) hoặc ẩn tất cả các loại trong [codes]. */
    fun setTypes(codes: Collection<String>, show: Boolean) {
        val hidden = hiddenTypes.value
        editFilters { saveHidden(if (show) hidden - codes.toSet() else hidden + codes) }
    }

    /** Lưu cùng lúc bảng lọc: loại biển bị ẩn và nhóm biển đang chọn (nút Áp dụng). */
    fun applyFilters(hidden: Set<String>, categories: Set<String>) {
        val current = activeCategories.value.orEmpty()
        editFilters {
            if (categories.isEmpty()) { if (current.isNotEmpty()) clear() }
            else ((current - categories) + (categories - current)).forEach { toggle(it) }
            saveHidden(hidden)
        }
    }

    private companion object {
        const val MAX_TYPE_FILTER = 50
        /** Khung bao lãnh thổ Việt Nam, zoom thấp để backend trả điểm gộp nếu nhiều biển. */
        val VIETNAM = MapViewport(102.1, 8.2, 109.5, 23.4, 6)
    }

    fun cameraIdle(value: MapViewport) {
        viewport.value = value
    }

    fun select(id: String) {
        mutableState.update { it.copy(selectedId = id) }
    }

    fun removeSignTypeFilter() {
        savedState[CATALOG_MAP_ARGUMENT] = null as String?
    }

    fun toggleCategory(code: String) {
        editFilters { toggle(code) }
    }

    fun clearCategories() {
        editFilters { clear() }
    }

    fun retry() {
        retryCount.update { it + 1 }
    }

    private fun editFilters(block: suspend () -> Unit) {
        scope.launch {
            signDataCall { block() }.onFailure { mutableState.update { it.copy(hasError = true) } }
        }
    }
}

/** Trạng thái tải biển của vùng đang xem; chỉ dùng bên trong [MapViewModel]. */
internal data class SignViewportUiState(
    val visible: VisibleSigns = VisibleSigns(),
    val selectedId: String? = null,
    val loading: Boolean = true,
    val hasError: Boolean = false
)

internal data class ViewportSnapshot(
    val result: SignViewportUiState = SignViewportUiState(),
    val catalog: SignCatalog? = null,
    val hiddenTypes: Set<String> = emptySet(),
    val activeCategories: Set<String> = emptySet(),
    val signType: String? = null,
    /** Vị trí biển của loại đang mở từ danh mục; null khi chưa tìm xong. */
    val typeLocations: List<GeoPoint>? = null
)
