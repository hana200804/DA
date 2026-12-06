package com.signa.app.ui.account.submission

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SubmissionRoute(
    onBack: () -> Unit,
    onOpenSign: (String) -> Unit,
    viewModel: SubmissionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SubmissionScreen(
        state = state,
        onBack = onBack,
        onOpenSign = onOpenSign,
        onRefresh = viewModel::refresh,
        onLoad = viewModel::load
    )
}
