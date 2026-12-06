package com.signa.app.ui.sign.detail

import com.signa.app.ui.navigation.SIGN_ID_ARGUMENT
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.R
import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.domain.model.report.ReportReason
import com.signa.app.domain.model.sign.SignDetail
import com.signa.app.domain.model.sign.SignError
import com.signa.app.domain.model.sign.SignException
import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.ReportRepository
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.ui.components.signDataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SignDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: SignRepository,
    private val reports: ReportRepository,
    private val catalog: SignCatalogRepository,
    private val auth: AuthRepository
) : ViewModel() {
    private val id = requireNotNull(savedState.get<String>(SIGN_ID_ARGUMENT))
    private val mutableState = MutableStateFlow(SignDetailUiState())
    private val session = auth.session.catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val categories = catalog.catalog.catch { }.onStart<SignCatalog?> { emit(null) }
    val state: StateFlow<SignDetailUiState> = combine(mutableState, session, categories) { current, owner, snapshot ->
        current.copy(
            signedIn = owner != null,
            categoryName = current.detail?.let { detail -> snapshot?.categories?.firstOrNull { it.code == detail.categoryCode }?.name }
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SignDetailUiState())

    init {
        load()
    }

    fun load() {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(loading = true, loadFailed = false) }
        viewModelScope.launch {
            signDataCall { repository.detail(id) }
                .onSuccess { detail ->
                    val cached = signDataCall { catalog.catalog.first() }.getOrNull()
                        ?.types?.firstOrNull { it.code == detail.signTypeCode }
                    mutableState.update { it.copy(detail = detail, type = cached, loading = false) }
                    signDataCall { catalog.type(detail.signTypeCode) }.getOrNull()?.let { type ->
                        mutableState.update { it.copy(type = type) }
                    }
                }
                .onFailure { mutableState.update { it.copy(loadFailed = true, loading = false) } }
        }
    }

    fun rate(rating: SignRating) = submit {
        repository.rate(id, rating)
        mutableState.update { state ->
            state.copy(detail = state.detail?.withRating(rating), actionMessage = R.string.live_sign_rating_saved)
        }
        signDataCall { repository.detail(id) }.getOrNull()?.let { updated ->
            mutableState.update { it.copy(detail = updated) }
        }
    }

    fun report(reason: ReportReason, description: String, photo: suspend () -> ReportPhoto?) {
        if (mutableState.value.busy) return
        val text = description.trim()
        val validationError = when {
            reason == ReportReason.OTHER && text.isBlank() -> R.string.sign_report_description_required
            text.codePointCount(0, text.length) > 1000 -> R.string.sign_report_description_limit
            else -> null
        }
        if (validationError != null) {
            mutableState.update { it.copy(actionMessage = validationError) }
            return
        }
        submit {
            reports.report(id, ReportDraft(reason, text.ifBlank { null }), photo())
            mutableState.update { it.copy(reportSubmitted = true, actionMessage = R.string.sign_report_sent) }
        }
    }

    fun clearMessage() {
        mutableState.update { it.copy(actionMessage = null, reportSubmitted = false) }
    }

    private fun submit(action: suspend () -> Unit) {
        if (mutableState.value.busy || mutableState.value.loading) return
        if (session.value == null) return
        mutableState.update { it.copy(busy = true, actionMessage = null) }
        viewModelScope.launch {
            signDataCall { action() }.onFailure { failure ->
                val message = when {
                    failure is SignReportPhotoException -> R.string.sign_report_bad_photo
                    failure is SignException -> when (failure.error) {
                        SignError.CONFLICT -> R.string.sign_feedback_conflict
                        SignError.FORBIDDEN -> R.string.sign_feedback_forbidden
                        SignError.OWN_SUBMISSION -> R.string.sign_own_submission_rating
                        SignError.BAD_PHOTO -> R.string.sign_report_bad_photo
                    }
                    else -> R.string.sign_feedback_failed
                }
                mutableState.update { it.copy(actionMessage = message) }
            }
            mutableState.update { it.copy(busy = false) }
        }
    }

    private fun SignDetail.withRating(rating: SignRating): SignDetail {
        if (myRating == rating) return this
        return copy(
            confirmCount = (confirmCount + delta(SignRating.CONFIRM, myRating, rating)).coerceAtLeast(0),
            denyCount = (denyCount + delta(SignRating.DENY, myRating, rating)).coerceAtLeast(0),
            myRating = rating
        )
    }

    private fun delta(value: SignRating, old: SignRating?, new: SignRating): Int = when (value) {
        new -> 1
        old -> -1
        else -> 0
    }
}

internal class SignReportPhotoException : IllegalArgumentException()
