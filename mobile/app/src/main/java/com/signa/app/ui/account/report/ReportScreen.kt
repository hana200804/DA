
package com.signa.app.ui.account.report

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
import com.signa.app.ui.components.*

private val reportGroups = listOf(R.string.sign_report_pending, R.string.sign_report_edited,
    R.string.sign_report_removed, R.string.sign_report_dismissed)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportScreen(
    state: ReportUiState,
    onBack: (() -> Unit)?,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onGroup: (Int) -> Unit
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val scroll = key(state.group) { rememberLazyListState() }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        onBack?.let { SignaBackHeader(stringResource(R.string.my_sign_reports), it) }
        if (state.signedIn == true) ContributionFilters(reportGroups, state.group, onGroup)
        PullToRefreshBox(state.loading, onRefresh, Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(state.reports, key = { it.id }) { item ->
                    val code = item.signTypeCode ?: item.signId.take(8)
                    ContributionCard(item.signName ?: code, code, item.createdAt,
                        stringResource(reportGroups[item.contributionGroup]), onClick = { selected = item.id },
                        reason = stringResource(item.reason.title()))
                }
                item {
                    when {
                        state.loading || state.signedIn == null -> Unit
                        state.signedIn == false -> Text(stringResource(R.string.contribution_sign_in))
                        state.failed -> TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                        state.reports.isEmpty() -> Text(stringResource(R.string.contribution_empty))
                    }
                }
            }
        }
    }
    state.reports.firstOrNull { it.id == selected }?.let { item ->
        val code = item.signTypeCode ?: item.signId.take(8)
        SignTypeDetailDialog(
            code, item.signName ?: code, null, null, null, null,
            onDismiss = { selected = null },
            title = stringResource(R.string.report_detail_title)
        ) {
            Text(stringResource(reportGroups[item.contributionGroup]))
            Text(stringResource(item.reason.title()))
            Text(stringResource(R.string.contribution_sent, signDate(item.createdAt)))
            item.description?.takeIf(String::isNotBlank)?.let { Text(it) }
            item.photoUrl?.let {
                SignRemoteImage(it, stringResource(R.string.report_attachment_label), Modifier.fillMaxWidth().height(160.dp)) {
                    Text(stringResource(R.string.live_sign_image_unavailable))
                }
            }
            item.resolvedAt?.let { Text(stringResource(R.string.report_resolved_at, signDate(it))) }
            item.resolutionNote?.takeIf(String::isNotBlank)?.let { Text(it) }
        }
    }
}
