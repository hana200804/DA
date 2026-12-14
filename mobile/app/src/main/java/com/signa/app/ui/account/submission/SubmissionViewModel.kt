package com.signa.app.ui.account.submission

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.submission.SubmissionStatus
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.SubmissionRepository
import com.signa.app.domain.repository.SignCatalogRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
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
    private val submissions: SubmissionRepository,
    catalog: SignCatalogRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(SubmissionUiState())
    private val group = MutableStateFlow(0)
    val state = combine(mutableState, group, catalog.catalog.onStart<com.signa.app.domain.model.sign.SignCatalog?> { emit(null) }.catch { }) { raw, selected, snapshot ->
        val names = snapshot?.types?.associateBy({ it.code }, { it.name }).orEmpty()
        raw.copy(
            group = selected,
            local = raw.local.takeIf { selected == 0 }.orEmpty(),
            items = raw.items.filter { item ->
                when (item.status) {
                    "ACCEPTED" -> selected == 1
                    "REJECTED" -> selected == 2
                    else -> selected == 0
                }
            }.map { it.copy(name = names[it.code]) }
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SubmissionUiState())

    fun selectGroup(index: Int) { group.value = index }
    private var active: Session? = null
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            auth.session.collectLatest { session ->
                loadJob?.cancel()
                active = session
                group.value = 0
                mutableState.value = SubmissionUiState(signedIn = session != null, loading = false)
                if (session == null) return@collectLatest
                refresh()
                submissions.observeQueue(session).collect { local ->
                    mutableState.update { it.copy(local = local) }
                }
            }
        }
    }

    fun refresh() {
        val session = active ?: return
        if (mutableState.value.loading) return
        mutableState.update { it.copy(loading = true, failed = false) }
        loadJob = viewModelScope.launch {
            try {
                val incoming = buildList {
                    var index = 0
                    while (true) {
                        val page = submissions.submitted(session.user.id, index, PAGE_SIZE)
                        addAll(page.items.map(SubmissionStatus::toItem))
                        if (page.items.isEmpty() || (index.toLong() + 1) * page.size >= page.total) break
                        index++
                    }
                }
                val items = incoming.distinctBy(SubmissionItemUiState::id)
                mutableState.update { it.copy(items = items, loading = false) }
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

private fun SubmissionStatus.toItem() = SubmissionItemUiState(id, signTypeCode, status, capturedAt, rejectReason, signId, position, receivedAt)
