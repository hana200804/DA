package com.signa.app.ui.sign.catalog

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.ui.components.SignaPrimaryButton
import com.signa.app.ui.components.SpeedLimitBadge
import com.signa.app.ui.sign.recognition.RecognitionRoute

@Composable
fun SignCatalogRoute(
    onAction: () -> Unit,
    onShowOnMap: (String) -> Unit,
    viewModel: SignCatalogViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RecognitionRoute(onSignIn = onAction) { takePhoto, choosePhoto ->
        SignCatalogScreen(
            state = state,
            onQueryChange = viewModel::setQuery,
            onGroupChange = viewModel::setGroup,
            onRetry = viewModel::refresh,
            onShowOnMap = onShowOnMap,
            header = { SignCatalogHeader(takePhoto, choosePhoto) }
        )
    }
}

/** Trang chi tiết một loại biển, mở bằng `catalog:<mã>` từ điều hướng. */
@Composable
internal fun SignCatalogTypeRoute(
    code: String,
    onBack: () -> Unit,
    onShowOnMap: (String) -> Unit,
    viewModel: SignCatalogViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SignCatalogTypeDetailScreen(code, state, onBack, viewModel::refresh, onShowOnMap)
}

@Composable
private fun SignCatalogHeader(onTakePhoto: () -> Unit, onChoosePhoto: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        SpeedLimitBadge(50, Modifier.size(100.dp))
        Icon(painterResource(R.drawable.ic_camera), null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.lookup_hero), style = MaterialTheme.typography.bodyLarge)
    }
    SignaPrimaryButton(stringResource(R.string.take_photo), onTakePhoto, Modifier.fillMaxWidth())
    OutlinedButton(onClick = onChoosePhoto, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.choose_photo)) }
}
