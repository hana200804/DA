package com.signa.app.ui.sign.catalog

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.sign.SignType
import com.signa.app.ui.components.SignaPage
import com.signa.app.ui.components.SignaWordmark
import com.signa.app.ui.components.SpeedLimitBadge
import com.signa.app.ui.components.SignTypeDetailDialog
import com.signa.app.ui.components.SignTypeIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.signa.app.ui.components.SignRemoteImage

@Composable
internal fun SignCatalogScreen(
    state: SignCatalogUiState,
    onQueryChange: (String) -> Unit,
    onGroupChange: (String?) -> Unit,
    onRetry: () -> Unit,
    onShowOnMap: (String) -> Unit,
    header: @Composable () -> Unit = {}
) {
    // Loại biển đang mở hộp thoại chi tiết (thay cho trang chi tiết riêng).
    var openCode by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "lookup-header") {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                SignaWordmark()
                Text(stringResource(R.string.lookup_title), style = MaterialTheme.typography.headlineMedium)
                header()
            }
        }
        item(key = "catalog-controls") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.sign_catalog_title), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(state.query, onQueryChange, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.sign_catalog_search)) })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(state.group == null, { onGroupChange(null) }, label = { Text(stringResource(R.string.map_all_signs)) })
                    state.categories.forEach { category ->
                        FilterChip(state.group == category.code, { onGroupChange(category.code) }, label = { Text(category.name) })
                    }
                }
            }
        }
        if (state.loading && !state.hasCatalog) item(key = "loading") { CircularProgressIndicator() }
        if (state.failed) item(key = "error") {
            Column {
                Text(stringResource(if (state.hasCatalog) R.string.sign_catalog_cached else R.string.data_load_error))
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
        if (!state.loading && state.types.isEmpty()) item(key = "empty") { Text(stringResource(R.string.no_signs_found)) }
        items(state.types, key = { "type:${it.code}" }, contentType = { "sign-type" }) { type ->
            Surface(onClick = { openCode = type.code }, modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    SignTypeIcon(type.code, type.iconUrl, type.speedKmh, 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(type.code, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(type.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    val opened = openCode?.let { code -> state.types.firstOrNull { it.code == code } }
    if (opened != null) SignTypeDetailDialog(
        code = opened.code, name = opened.name, description = opened.description, iconUrl = opened.iconUrl,
        speedKmh = opened.speedKmh, categoryName = state.categoryName(opened.categoryCode),
        onDismiss = { openCode = null },
        actionLabel = stringResource(R.string.sign_catalog_open_map),
        onAction = { openCode = null; onShowOnMap(opened.code) }
    )
}

@Composable
internal fun SignCatalogTypeDetailScreen(
    code: String,
    state: SignCatalogUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onShowOnMap: (String) -> Unit
) {
    val type = state.detailType
    SignaPage(stringResource(R.string.sign_catalog_title), onBack = onBack) {
        when {
            type != null -> {
                SignTypeDescription(type, state.detailCategoryName)
                TextButton(onClick = { onShowOnMap(code) }) { Text(stringResource(R.string.sign_catalog_open_map)) }
            }
            state.loading -> CircularProgressIndicator()
            state.failed -> {
                Text(stringResource(R.string.data_load_error))
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
            else -> Text(stringResource(R.string.sign_not_found))
        }
    }
}

@Composable
internal fun SignTypeDescription(type: SignType, category: String?) {
    if (type.iconUrl != null) {
        SignRemoteImage(type.iconUrl, stringResource(R.string.sign_catalog_illustration), Modifier.size(112.dp)) {
            SpeedLimitBadge(type.speedKmh, Modifier.size(88.dp))
        }
    } else {
        SpeedLimitBadge(type.speedKmh, Modifier.size(88.dp))
    }
    Text("${type.code} · ${type.name}", style = MaterialTheme.typography.titleLarge)
    Text(category ?: type.categoryCode, style = MaterialTheme.typography.labelLarge)
    Text(stringResource(R.string.sign_meaning_title), style = MaterialTheme.typography.titleMedium)
    Text(type.description ?: stringResource(R.string.sign_catalog_no_description))
}
