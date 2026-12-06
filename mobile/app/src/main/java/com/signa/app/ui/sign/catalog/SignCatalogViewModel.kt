package com.signa.app.ui.sign.catalog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.model.sign.SignType
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.ui.components.normalizeSignSearch
import com.signa.app.ui.components.signDataCall
import com.signa.app.ui.navigation.CATALOG_TYPE_PREFIX
import com.signa.app.ui.navigation.SIGN_ID_ARGUMENT
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Tra cứu loại biển; cũng phục vụ trang chi tiết một loại khi mở bằng `catalog:<mã>`. */
@HiltViewModel
class SignCatalogViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: SignCatalogRepository
) : ViewModel() {
    private val code = savedState.get<String>(SIGN_ID_ARGUMENT)?.removePrefix(CATALOG_TYPE_PREFIX)

    private val fetchedType = MutableStateFlow<SignType?>(null)
    private val loading = MutableStateFlow(true)
    private val failed = MutableStateFlow(false)
    private val query = savedState.getStateFlow(QUERY_KEY, "")
    private val group = savedState.getStateFlow<String?>(GROUP_KEY, null)

    private val catalog = repository.catalog
        .catch { failed.value = true }
        .onStart<SignCatalog?> { emit(null) }

    private val status = combine(loading, failed, fetchedType) { isLoading, isFailed, type -> Triple(isLoading, isFailed, type) }

    val state: StateFlow<SignCatalogUiState> = combine(catalog, query, group, status) { snapshot, keyword, selected, (isLoading, isFailed, type) ->
        buildState(snapshot, keyword, selected, isLoading, isFailed, type)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SignCatalogUiState())

    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            loading.value = true
            failed.value = false
            val result = if (code == null) signDataCall { repository.refresh() }
            else signDataCall { repository.type(code) }.onSuccess { fetchedType.value = it }
            failed.value = result.isFailure
            loading.value = false
        }
    }

    fun setQuery(value: String) {
        savedState[QUERY_KEY] = value
    }

    fun setGroup(value: String?) {
        savedState[GROUP_KEY] = value
    }

    private fun buildState(
        snapshot: SignCatalog?,
        keyword: String,
        selected: String?,
        isLoading: Boolean,
        isFailed: Boolean,
        fetched: SignType?
    ): SignCatalogUiState {
        val categories = snapshot?.categories.orEmpty().sortedBy { it.sortOrder }
        val effectiveGroup = selected?.takeIf { group -> categories.any { it.code == group } }
        val normalized = normalizeSignSearch(keyword)
        val types = snapshot?.types.orEmpty().filter { type ->
            (effectiveGroup == null || effectiveGroup == type.categoryCode) &&
                (normalizeSignSearch(type.name).contains(normalized) || normalizeSignSearch(type.code).contains(normalized))
        }
        val detail = code?.let { wanted -> fetched ?: snapshot?.types?.firstOrNull { it.code == wanted } }
        return SignCatalogUiState(
            categories = categories,
            types = types,
            query = keyword,
            group = effectiveGroup,
            hasCatalog = snapshot != null,
            loading = isLoading,
            failed = isFailed,
            detailType = detail,
            detailCategoryName = detail?.let { type -> categories.firstOrNull { it.code == type.categoryCode }?.name }
        )
    }

    private companion object {
        const val QUERY_KEY = "catalogQuery"
        const val GROUP_KEY = "catalogGroup"
    }
}
