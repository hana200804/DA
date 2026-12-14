package com.signa.app.ui.account.report

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.signa.app.R
import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.domain.model.report.ReportReason
import com.signa.app.domain.model.sign.SignException
import com.signa.app.domain.model.sign.SignError
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.domain.vision.PhotoProcessor
import com.signa.app.ui.navigation.SIGN_ID_ARGUMENT
import com.signa.app.domain.model.report.Report
import com.signa.app.domain.model.report.ReportStatus
import com.signa.app.domain.model.report.ReportResolution
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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
    auth: AuthRepository,
    savedState: SavedStateHandle,
    private val signs: SignRepository,
    private val catalog: SignCatalogRepository,
    private val photos: PhotoProcessor
) : ViewModel() {
    private val mutableState = MutableStateFlow(ReportUiState())
    private val group = MutableStateFlow(0)
    val state = combine(mutableState, group) { raw, selected ->
        raw.copy(group = selected, reports = raw.reports.filter { it.contributionGroup == selected })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReportUiState())

    fun selectGroup(index: Int) { group.value = index }

    fun refresh() {
        if (mutableState.value.signedIn == true && !mutableState.value.loading) {
            request.update { it + 1 }
        }
    }
    private val signId = savedState.get<String>(SIGN_ID_ARGUMENT)
    private val mutableDraft = MutableStateFlow(SignReportDraftState())
    internal val draft = mutableDraft.asStateFlow()

    fun loadSign() {
        val id = signId ?: return
        mutableDraft.update { it.copy(loading = true, message = null) }
        viewModelScope.launch {
            signDataCall { signs.detail(id) }.onSuccess { sign ->
                val name = signDataCall { catalog.type(sign.signTypeCode) }.getOrNull()?.name
                mutableDraft.update { it.copy(code = sign.signTypeCode, name = name, loading = false) }
            }.onFailure {
                mutableDraft.update { it.copy(loading = false, message = R.string.data_load_error) }
            }
        }
    }

    fun preparePhoto(uri: String, finished: () -> Unit = {}) {
        if (draft.value.busy || draft.value.preparingPhoto) {
            finished()
            return
        }
        mutableDraft.update { it.copy(preparingPhoto = true, message = null) }
        viewModelScope.launch {
            signDataCall {
                val bytes = photos.prepare(uri).jpeg
                require(bytes.isNotEmpty() && bytes.size <= ReportPhoto.MAX_BYTES)
                ReportPhoto(bytes, "image/jpeg", "sign-report.jpg")
            }.onSuccess { photo ->
                mutableDraft.update { it.copy(photo = photo, preparingPhoto = false) }
            }.onFailure {
                mutableDraft.update { it.copy(preparingPhoto = false, message = R.string.sign_report_bad_photo) }
            }
        }.invokeOnCompletion { finished() }
    }

    fun removePhoto() { mutableDraft.update { it.copy(photo = null, message = null) } }

    fun send(reason: ReportReason, description: String) {
        val id = signId ?: return
        val current = draft.value
        if (mutableState.value.signedIn != true || current.busy || current.loading ||
            current.preparingPhoto || current.code == null || current.sent) return
        val text = description.trim()
        val problem = when {
            reason == ReportReason.OTHER && text.isBlank() -> R.string.sign_report_description_required
            text.codePointCount(0, text.length) > 1000 -> R.string.sign_report_description_limit
            else -> null
        }
        if (problem != null) {
            mutableDraft.update { it.copy(message = problem) }
            return
        }
        mutableDraft.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            signDataCall { repository.report(id, ReportDraft(reason, text.ifBlank { null }), current.photo) }
                .onSuccess { mutableDraft.update { it.copy(busy = false, sent = true, photo = null) } }
                .onFailure { failure ->
                    val message = when ((failure as? SignException)?.error) {
                        SignError.CONFLICT -> R.string.sign_feedback_conflict
                        SignError.FORBIDDEN -> R.string.sign_feedback_forbidden
                        SignError.BAD_PHOTO -> R.string.sign_report_bad_photo
                        else -> R.string.sign_feedback_failed
                    }
                    mutableDraft.update { it.copy(busy = false, message = message) }
                }
        }
    }

    private val request = MutableStateFlow(0)

    init {
        if (signId != null) loadSign()
        viewModelScope.launch {
            auth.session.catch { emit(null) }.collectLatest { session ->
                mutableState.value = ReportUiState(signedIn = session != null)
                group.value = 0
                request.value = 0
                if (session != null && signId == null) request.collectLatest { load() }
            }
        }
    }

    private suspend fun load() {
        mutableState.update { it.copy(loading = true, failed = false) }
        signDataCall {
            buildList {
                var index = 0
                while (true) {
                    val page = repository.myReports(index)
                    addAll(page.items)
                    if (page.items.isEmpty() || (index.toLong() + 1) * page.size >= page.total) break
                    index++
                }
            }
        }.onSuccess { incoming ->
            val reports = incoming.distinctBy(Report::id)
            mutableState.update { it.copy(reports = reports, loading = false) }
        }.onFailure {
            mutableState.update { it.copy(loading = false, failed = true) }
        }
    }

}

internal val Report.contributionGroup: Int
    get() = when (status) {
        ReportStatus.PENDING -> 0
        ReportStatus.DISMISSED -> 3
        ReportStatus.ACCEPTED -> when (resolution) {
            ReportResolution.EDITED -> 1
            ReportResolution.REMOVED -> 2
            null -> 1
        }
    }
