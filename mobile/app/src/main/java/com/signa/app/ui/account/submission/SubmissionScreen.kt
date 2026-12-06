package com.signa.app.ui.account.submission

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.submission.SubmissionFailure
import com.signa.app.ui.components.SignaBackHeader
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun SubmissionScreen(
    state: SubmissionUiState,
    onBack: () -> Unit,
    onOpenSign: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoad: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { SignaBackHeader(stringResource(R.string.submission_title), onBack) }
        if (!state.signedIn && !state.loading) {
            item { Text(stringResource(R.string.submission_sign_in_required)) }
        } else {
            if (state.signedIn) {
                item { TextButton(onClick = onRefresh, enabled = !state.loading) { Text(stringResource(R.string.submission_refresh)) } }
            }
            items(state.local, key = { "local:${it.clientId}" }) {
                PhotoContributionCard(it.signTypeCode, it.state, it.capturedAt, it.failure?.let { failure -> stringResource(failure.messageRes) })
            }
            items(state.items, key = { "server:${it.id}" }) { item ->
                PhotoContributionCard(item.code, item.status, item.date, item.reason, item.signId?.let { { onOpenSign(it) } })
            }
            item {
                when {
                    state.loading -> CircularProgressIndicator()
                    state.failed -> {
                        Text(stringResource(R.string.submission_load_failed))
                        TextButton(onClick = onLoad) { Text(stringResource(R.string.retry)) }
                    }
                    state.items.isEmpty() && state.local.isEmpty() -> Text(stringResource(R.string.submission_empty))
                    state.hasMore -> TextButton(onClick = onLoad) { Text(stringResource(R.string.submission_load_more)) }
                }
            }
        }
    }
}

@Composable
private fun PhotoContributionCard(
    code: String,
    status: String,
    date: String,
    reason: String?,
    onOpenSign: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(code, style = MaterialTheme.typography.titleMedium)
            Text(statusLabel(status)?.let { stringResource(it) } ?: status)
            val localDate = runCatching {
                Instant.parse(date).atZone(ZoneId.systemDefault()).format(DATE_FORMAT)
            }.getOrDefault(date)
            Text(localDate, style = MaterialTheme.typography.bodySmall)
            reason?.takeIf(String::isNotBlank)?.let { Text(it) }
            onOpenSign?.let { TextButton(onClick = it) { Text(stringResource(R.string.submission_open_on_map)) } }
        }
    }
}

@StringRes
private fun statusLabel(status: String): Int? = when (status) {
    "QUEUED" -> R.string.submission_status_queued
    "FAILED" -> R.string.submission_status_failed
    "RECEIVED", "GROUPED" -> R.string.submission_status_pending_review
    "ACCEPTED" -> R.string.submission_status_accepted
    "REJECTED" -> R.string.submission_status_rejected
    else -> null
}

private val SubmissionFailure.messageRes: Int
    @StringRes get() = when (this) {
        SubmissionFailure.REJECTED -> R.string.submission_failure_rejected
        SubmissionFailure.INVALID -> R.string.submission_failure_invalid
    }

private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
