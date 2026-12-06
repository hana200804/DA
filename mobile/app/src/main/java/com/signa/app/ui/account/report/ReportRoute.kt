package com.signa.app.ui.account.report

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun ReportRoute(
    onBack: () -> Unit,
    onSignInRequired: () -> Unit,
    onOpenSign: (String) -> Unit,
    viewModel: ReportViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReportScreen(
        state = state,
        onBack = onBack,
        onSignInRequired = onSignInRequired,
        onOpenSign = onOpenSign,
        onRetry = viewModel::retry,
        onMore = viewModel::more
    )
}
