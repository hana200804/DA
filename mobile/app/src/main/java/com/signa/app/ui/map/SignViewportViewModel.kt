package com.signa.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.repository.MapFilterRepository
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.ui.signcatalog.CATALOG_MAP_ARGUMENT
import com.signa.app.ui.signcatalog.signDataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class ViewportQuery(
    val viewport: MapViewport?,
    val categories: Set<String>,
    val signType: String?,
    val retry: Int,
    val hiddenTypes: Set<String>,
    val catalog: SignCatalog?
)

@HiltViewModel
class SignViewportViewModel(
    private val savedState: SavedStateHandle,
    private val repository: SignRepository,
    catalogRepository: SignCatalogRepository,
    categories: Flow<Set<String>>,
    private val toggle: suspend (String) -> Unit,
    private val clear: suspend () -> Unit,
    hiddenTypes: Flow<Set<String>> = flowOf(emptySet()),
    private val saveHidden: suspend (Set<String>) -> Unit = {}
) : ViewModel() {
    @Inject constructor(
        savedState: SavedStateHandle,
        repository: SignRepository,
        catalogRepository: SignCatalogRepository,
        filters: MapFilterRepository
    ) : this(savedState, repository, catalogRepository, filters.categories, filters::toggle, filters::clear,
        filters.hiddenTypes, filters::setHiddenTypes)

    val activeCategories = categories.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val signType = savedState.getStateFlow<String?>(CATALOG_MAP_ARGUMENT, null)
    val catalog = catalogRepository.catalog.catch { }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null as SignCatalog?)
    val hiddenTypes = hiddenTypes.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val viewport = MutableStateFlow<MapViewport?>(null)
    private val retryCount = MutableStateFlow(0)
    private val mutableState = MutableStateFlow(SignViewportUiState())
    val state = mutableState.asStateFlow()

    private val mutableTypeLocations = MutableStateFlow<List<GeoPoint>?>(null)
    val typeLocations = mutableTypeLocations.asStateFlow()

    init {
        viewModelScope.launch { signDataCall { catalogRepository.refresh() } }
        savedState.get<String>(CATALOG_MAP_ARGUMENT)?.let(::locateType)
        viewModelScope.launch {
            val typeFilter = combine(this@SignViewportViewModel.hiddenTypes, catalog) { hidden, types -> hidden to types }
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
        viewModelScope.launch {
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
        viewModelScope.launch {
            signDataCall { block() }.onFailure { mutableState.update { it.copy(hasError = true) } }
        }
    }
}
