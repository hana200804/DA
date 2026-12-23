
package com.signa.app.ui.account.submission

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.submission.SubmissionFailure
import com.signa.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubmissionScreen(
    state: SubmissionUiState,
    onBack: (() -> Unit)?,
    onRefresh: () -> Unit,
    onGroup: (Int) -> Unit = {}
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val scroll = key(state.group) { rememberLazyListState() }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        onBack?.let { SignaBackHeader(stringResource(R.string.submission_title), it) }
        if (state.signedIn) {
            ContributionFilters(
                listOf(R.string.submission_group_pending, R.string.submission_status_accepted, R.string.submission_group_rejected),
                state.group, onGroup
            )
        }
        PullToRefreshBox(state.loading, onRefresh, Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(state.items, key = { "server:" + it.id }) { item ->
                    ContributionCard(item.name ?: item.code, item.code, item.receivedAt ?: item.date,
                        stringResource(statusLabel(item.status)), onClick = { selected = "server:" + item.id },
                        reason = item.reason?.takeIf(String::isNotBlank))
                }
                items(state.local, key = { "local:" + it.clientId }) { item ->
                    ContributionCard(item.signTypeCode, item.signTypeCode, item.capturedAt,
                        stringResource(statusLabel(item.state)), onClick = { selected = "local:" + item.clientId })
                }
                item {
                    when {
                        state.loading -> Unit
                        !state.signedIn -> Text(stringResource(R.string.submission_sign_in_required))
                        state.failed -> TextButton(onClick = onRefresh) { Text(stringResource(R.string.retry)) }
                        state.items.isEmpty() && state.local.isEmpty() -> Text(stringResource(R.string.contribution_empty))
                    }
                }
            }
        }
    }
    val item = state.items.firstOrNull { selected == "server:" + it.id }
    val local = state.local.firstOrNull { selected == "local:" + it.clientId }
    val code = item?.code ?: local?.signTypeCode
    if (code != null) {
        SignTypeDetailDialog(
            code, item?.name ?: code, null, null, null, null,
            onDismiss = { selected = null },
            title = stringResource(R.string.submission_detail_title)
        ) {
            Text(stringResource(statusLabel(item?.status ?: requireNotNull(local).state)))
            Text(stringResource(R.string.contribution_captured, signDate(item?.date ?: requireNotNull(local).capturedAt)))
            item?.receivedAt?.let { Text(stringResource(R.string.contribution_sent, signDate(it))) }
            item?.position?.let { Text(stringResource(R.string.contribution_position, it.latitude, it.longitude)) }
            item?.reason?.takeIf(String::isNotBlank)?.let { Text(it) }
            local?.failure?.let {
                Text(stringResource(when (it) {
                    SubmissionFailure.REJECTED -> R.string.submission_failure_rejected
                    SubmissionFailure.INVALID -> R.string.submission_failure_invalid
                }))
            }
        }
    }
}

private fun statusLabel(status: String) = when (status) {
    "QUEUED" -> R.string.submission_status_queued
    "FAILED" -> R.string.submission_status_failed
    "ACCEPTED" -> R.string.submission_status_accepted
    "REJECTED" -> R.string.submission_status_rejected
    else -> R.string.submission_status_pending_review
}
