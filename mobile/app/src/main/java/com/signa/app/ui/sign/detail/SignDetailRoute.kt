package com.signa.app.ui.sign.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signa.app.ui.navigation.CATALOG_TYPE_PREFIX
import com.signa.app.ui.sign.catalog.SignCatalogTypeRoute

@Composable
fun SignDetailRoute(
    onBack: () -> Unit,
    signId: String,
    onShowOnMap: (String) -> Unit = {},
    onReport: () -> Unit
) {
    if (signId.startsWith(CATALOG_TYPE_PREFIX)) {
        SignCatalogTypeRoute(signId.removePrefix(CATALOG_TYPE_PREFIX), onBack, onShowOnMap)
    } else {
        LiveSignDetailRoute(onBack, onReport)
    }
}

@Composable
private fun LiveSignDetailRoute(
    onBack: () -> Unit,
    onReport: () -> Unit,
    viewModel: SignDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SignDetailScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onRate = viewModel::rate,
        onReport = onReport
    )
}
