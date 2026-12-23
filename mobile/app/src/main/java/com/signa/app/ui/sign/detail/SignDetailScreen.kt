package com.signa.app.ui.sign.detail

import com.signa.app.ui.components.title
import com.signa.app.ui.components.signDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.sign.SignSource
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.ui.components.SignaPage
import com.signa.app.ui.sign.detail.components.SignaStatusLabel
import com.signa.app.ui.sign.catalog.SignTypeDescription
import com.signa.app.ui.components.SignRemoteImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
internal fun SignDetailScreen(
    state: SignDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRate: (SignRating) -> Unit,
    onReport: () -> Unit
) {
    SignaPage(stringResource(R.string.sign_detail), onBack = onBack) {
        val detail = state.detail
        if (state.loading) CircularProgressIndicator()
        if (state.loadFailed) {
            Text(stringResource(R.string.data_load_error))
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
        if (detail == null) return@SignaPage
        val isOsmDemo = detail.source == SignSource.OSM_DEMO
        detail.coverCropUrl?.takeUnless { isOsmDemo }?.let { url ->
            SignRemoteImage(url, stringResource(R.string.live_sign_cover), Modifier.fillMaxWidth().height(200.dp)) {
                Text(stringResource(R.string.live_sign_image_unavailable))
            }
        }
        val type = state.type
        val category = state.categoryName
        if (type == null) {
            Text(detail.signTypeCode, style = MaterialTheme.typography.titleLarge)
            Text(category ?: detail.categoryCode)
        } else {
            SignTypeDescription(type, category)
        }
        SignaStatusLabel(stringResource(when {
            isOsmDemo -> R.string.live_sign_osm_demo
            detail.status == "UNDER_REVIEW" -> R.string.live_sign_under_review
            else -> R.string.live_sign_approved
        }))
        SignRatingControls(state, onRate)
        OutlinedButton(
            enabled = state.signedIn && !state.busy && !state.loading,
            onClick = onReport,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.report_sign)) }
    }
}

@Composable
internal fun SignRatingControls(state: SignDetailUiState, onRate: (SignRating) -> Unit) {
    val detail = state.detail ?: return
    Text(stringResource(R.string.live_sign_confidence, (detail.confidence * 100).roundToInt()))
    Text(stringResource(R.string.live_sign_votes, detail.confirmCount, detail.denyCount))
    Text(stringResource(R.string.live_sign_updated, signDate(detail.updatedAt)))
    if (state.actionMessage != null) Text(stringResource(requireNotNull(state.actionMessage)))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SignRating.entries.forEach { rating ->
            val title = if (rating == SignRating.CONFIRM) R.string.live_sign_confirm else R.string.live_sign_deny
            FilterChip(
                selected = detail.myRating == rating,
                onClick = { onRate(rating) },
                enabled = state.signedIn && !state.busy && !state.loading,
                label = { Text(stringResource(title)) }
            )
        }
    }
}
