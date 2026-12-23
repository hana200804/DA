package com.signa.app.ui.account.report

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle

@Composable
internal fun ReportRoute(
    onBack: (() -> Unit)? = null,
    viewModel: ReportViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    ReportScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::refresh,
        onRefresh = viewModel::refresh,
        onGroup = viewModel::selectGroup
    )
}
