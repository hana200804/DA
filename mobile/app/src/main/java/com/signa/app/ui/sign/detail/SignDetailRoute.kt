package com.signa.app.ui.sign.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signa.app.ui.navigation.CATALOG_TYPE_PREFIX
import com.signa.app.ui.sign.catalog.SignCatalogTypeRoute
import com.signa.app.ui.sign.detail.components.loadReportPhoto

@Composable
fun SignDetailRoute(
    onBack: () -> Unit,
    signId: String,
    onSignInRequired: () -> Unit = {},
    onShowOnMap: (String) -> Unit = {}
) {
    if (signId.startsWith(CATALOG_TYPE_PREFIX)) {
        SignCatalogTypeRoute(signId.removePrefix(CATALOG_TYPE_PREFIX), onBack, onShowOnMap)
    } else {
        LiveSignDetailRoute(onBack, onSignInRequired)
    }
}

@Composable
private fun LiveSignDetailRoute(
    onBack: () -> Unit,
    onSignInRequired: () -> Unit,
    viewModel: SignDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    SignDetailScreen(
        state = state,
        onBack = onBack,
        onSignInRequired = onSignInRequired,
        onRetry = viewModel::load,
        onRate = viewModel::rate,
        onClearMessage = viewModel::clearMessage,
        onReport = { reason, description, uri ->
            viewModel.report(reason, description) { loadReportPhoto(resolver, uri) }
        }
    )
}
