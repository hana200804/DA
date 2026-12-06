package com.signa.app.ui.account.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.ReportRepository
import com.signa.app.ui.components.signDataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val repository: ReportRepository,
    auth: AuthRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(ReportUiState())
    val state = mutableState.asStateFlow()
    private val request = MutableStateFlow(PageRequest())

    init {
        viewModelScope.launch {
            auth.session.catch { emit(null) }.collectLatest { session ->
                mutableState.value = ReportUiState(signedIn = session != null)
                request.value = PageRequest()
                if (session != null) request.collectLatest { load(it.page) }
            }
        }
    }

    fun more() {
        if (state.value.hasMore && !state.value.loading) request.value = PageRequest(state.value.page + 1)
    }

    fun retry() {
        if (state.value.signedIn == true && !state.value.loading) {
            request.update { it.copy(attempt = it.attempt + 1) }
        }
    }

    private suspend fun load(page: Int) {
        mutableState.update { it.copy(loading = true, failed = false) }
        signDataCall { repository.myReports(page) }.onSuccess { result ->
            mutableState.update {
                val reports = if (page == 0) result.items else (it.reports + result.items).distinctBy { report -> report.id }
                it.copy(reports = reports, page = result.page, loading = false,
                    hasMore = result.items.isNotEmpty() && (result.page.toLong() + 1) * result.size < result.total)
            }
        }.onFailure {
            mutableState.update { it.copy(loading = false, failed = true) }
        }
    }

    private data class PageRequest(val page: Int = 0, val attempt: Int = 0)
}
