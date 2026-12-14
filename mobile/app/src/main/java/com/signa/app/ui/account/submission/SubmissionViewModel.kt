package com.signa.app.ui.account.submission

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.submission.SubmissionStatus
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.SubmissionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SubmissionViewModel @Inject constructor(
    auth: AuthRepository,
    private val submissions: SubmissionRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(SubmissionUiState())
    val state = mutableState.asStateFlow()
    private var active: Session? = null
    private var loadJob: Job? = null
    private var nextPage = 0

    init {
        viewModelScope.launch {
            auth.session.collectLatest { session ->
                loadJob?.cancel()
                active = session
                nextPage = 0
                mutableState.value = SubmissionUiState(signedIn = session != null, loading = false)
                if (session == null) return@collectLatest
                load()
                submissions.observeQueue(session).collect { local ->
                    mutableState.update { it.copy(local = local) }
                }
            }
        }
    }

    fun refresh() {
        if (state.value.loading) return
        nextPage = 0
        load()
    }

    fun load() {
        val session = active ?: return
        if (state.value.loading) return
        mutableState.update { it.copy(loading = true, failed = false) }
        val pageNumber = nextPage
        loadJob = viewModelScope.launch {
            try {
                val page = submissions.submitted(session.user.id, pageNumber, PAGE_SIZE)
                nextPage = page.page + 1
                mutableState.update {
                    val items = if (pageNumber == 0) page.items.map(SubmissionStatus::toItem)
                    else (it.items + page.items.map(SubmissionStatus::toItem)).distinctBy(SubmissionItemUiState::id)
                    it.copy(items = items, loading = false, hasMore = page.items.isNotEmpty() && nextPage.toLong() * page.size < page.total)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableState.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}

private fun SubmissionStatus.toItem() = SubmissionItemUiState(id, signTypeCode, status, capturedAt, rejectReason, signId)
