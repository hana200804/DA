package com.signa.app.ui.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.sign.SignType
import com.signa.app.ui.components.SignTypeIcon
import com.signa.app.ui.map.MapUiState
import com.signa.app.ui.signcatalog.normalizeSignSearch

/**
 * Bảng "Lọc Biển Báo". Chọn/bỏ chọn chỉ là bản nháp; bấm Áp dụng mới lọc bản đồ, đóng bảng là bỏ nháp.
 * Danh sách lấy từ danh mục (làm mới từ backend), nên loại biển hay ảnh mới tự xuất hiện.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignFilterSheet(
    state: MapUiState,
    onApply: (hiddenTypes: Set<String>, categories: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surface) {
        SignFilterContent(state, onApply = { hidden, groups -> onApply(hidden, groups); onDismiss() }, onDismiss,
            Modifier.fillMaxHeight(.92f))
    }
}

@Composable
internal fun SignFilterContent(
    state: MapUiState,
    onApply: (hiddenTypes: Set<String>, categories: Set<String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var hidden by remember(state.hiddenTypes) { mutableStateOf(state.hiddenTypes) }
    var groups by remember(state.activeCategories) { mutableStateOf(state.activeCategories) }
    val order = remember(state.categories) { state.categories.associate { it.code to it.sortOrder } }
    val inGroups = remember(state.signTypes, groups) {
        state.signTypes.filter { groups.isEmpty() || it.categoryCode in groups }
    }
    val types = remember(inGroups, query, order) {
        val keyword = normalizeSignSearch(query)
        inGroups.filter { keyword.isEmpty() || normalizeSignSearch(it.code).contains(keyword) || normalizeSignSearch(it.name).contains(keyword) }
            .sortedWith(compareBy({ order[it.categoryCode] ?: Int.MAX_VALUE }, { it.code }))
    }
    val shownTotal = inGroups.count { it.code !in hidden }

    Column(modifier) {
        // Tiêu đề
        Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.map_filter_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.map_filter_subtitle), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            IconButton(onClick = onDismiss) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
        }
        Spacer(Modifier.height(14.dp))
        // Tìm kiếm
        TextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            placeholder = { Text(stringResource(R.string.map_filter_search), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, tint = colors.onSurfaceVariant) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.place_clear_search)) } },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(focusedContainerColor = colors.surfaceVariant, unfocusedContainerColor = colors.surfaceVariant,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
        )
        // Nhóm biển
        if (state.categories.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(groups.isEmpty(), { groups = emptySet() }, label = { Text(stringResource(R.string.map_filter_all_groups)) })
                state.categories.forEach { category ->
                    FilterChip(category.code in groups, { groups = if (category.code in groups) groups - category.code else groups + category.code },
                        label = { Text(category.name) })
                }
            }
        }
        // Đếm + chọn nhanh
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.map_filter_count, types.count { it.code !in hidden }, types.size), Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            TextButton(onClick = { hidden = hidden - types.map { it.code }.toSet() }, enabled = types.isNotEmpty()) {
                Text(stringResource(R.string.map_filter_select_all))
            }
            TextButton(onClick = { hidden = hidden + types.map { it.code } }, enabled = types.isNotEmpty()) {
                Text(stringResource(R.string.map_filter_select_none))
            }
        }
        // Lưới loại biển
        if (types.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.map_filter_empty), textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
        } else LazyVerticalGrid(GridCells.Fixed(2), Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(types, key = { it.code }) { type ->
                val checked = type.code !in hidden
                SignFilterTile(type, checked) { hidden = if (checked) hidden + type.code else hidden - type.code }
            }
        }
        // Thanh nút cố định
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Button(onClick = { onApply(hidden, groups) }, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(R.string.map_filter_apply, shownTotal), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SignFilterTile(type: SignType, checked: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onToggle, shape = RoundedCornerShape(14.dp),
        color = if (checked) colors.primaryContainer.copy(alpha = .45f) else colors.surface,
        border = BorderStroke(if (checked) 1.5.dp else 1.dp, if (checked) colors.primary else colors.outlineVariant)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SignTypeIcon(type.code, type.iconUrl, type.speedKmh, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(type.code, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(type.name, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(22.dp).background(if (checked) colors.primary else Color.Transparent, CircleShape)
                .then(if (checked) Modifier else Modifier.background(Color.Transparent)), contentAlignment = Alignment.Center) {
                if (checked) Text("✓", color = colors.onPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                else Surface(Modifier.size(20.dp), shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.5.dp, colors.outline)) {}
            }
        }
    }
}
