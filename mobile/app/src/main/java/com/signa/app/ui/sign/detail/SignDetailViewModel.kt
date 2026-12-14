package com.signa.app.ui.sign.detail

import com.signa.app.ui.navigation.SIGN_ID_ARGUMENT
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.R
import com.signa.app.domain.model.sign.SignDetail
import com.signa.app.domain.model.sign.SignError
import com.signa.app.domain.model.sign.SignException
import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.domain.repository.AuthRepository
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@HiltViewModel
class SignDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: SignRepository,
    private val catalog: SignCatalogRepository,
    private val auth: AuthRepository
) : ViewModel() {
    private var id = savedState.get<String>(SIGN_ID_ARGUMENT)
    private var request: Job? = null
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

    fun open(signId: String) {
        if (id == signId && mutableState.value.busy) return
        id = signId
        mutableState.value = SignDetailUiState()
        load()
    }

    fun load() {
        val id = id ?: return
        if (mutableState.value.busy) return
        request?.cancel()
        mutableState.update { it.copy(loading = true, loadFailed = false) }
        request = viewModelScope.launch {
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

    fun rate(rating: SignRating) = submit { id ->
        repository.rate(id, rating)
        mutableState.update { state ->
            state.copy(detail = state.detail?.withRating(rating), actionMessage = R.string.live_sign_rating_saved)
        }
        signDataCall { repository.detail(id) }.getOrNull()?.let { updated ->
            mutableState.update { it.copy(detail = updated) }
        }
    }

    private fun submit(action: suspend (String) -> Unit) {
        val id = id ?: return
        if (mutableState.value.busy || mutableState.value.loading) return
        if (session.value == null) return
        mutableState.update { it.copy(busy = true, actionMessage = null) }
        request?.cancel()
        request = viewModelScope.launch {
            signDataCall { action(id) }.onFailure { failure ->
                val message = when {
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
