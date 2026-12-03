package com.signa.app.ui.map.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.signa.app.R
import com.signa.app.ui.map.MapUiState

@Composable
internal fun CategoryFilter(
    state: MapUiState,
    onToggleCategory: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        FilterChip(state.activeCategories.isEmpty(), onClear, label = { Text(stringResource(R.string.map_all_signs)) })
        state.categories.forEach { category ->
            FilterChip(category.code in state.activeCategories, { onToggleCategory(category.code) },
                label = { Text(category.name) })
        }
    }
}
