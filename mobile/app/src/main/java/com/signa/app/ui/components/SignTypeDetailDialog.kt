package com.signa.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.signa.app.R

/**
 * Hộp thoại "Chi tiết biển báo" dùng chung cho bản đồ và trang tra cứu.
 * Nội dung lấy từ danh mục hiện tại nên tự cập nhật khi danh mục đổi.
 */
@Composable
fun SignTypeDetailDialog(
    code: String,
    name: String,
    description: String?,
    iconUrl: String?,
    speedKmh: Int?,
    categoryName: String?,
    onDismiss: () -> Unit,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    sourceLabel: String? = null,
    title: String = stringResource(R.string.sign_detail_title),
    feedback: (@Composable ColumnScope.() -> Unit)? = null,
    detailContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.9f).widthIn(max = 420.dp), shape = RoundedCornerShape(28.dp),
            color = colors.surface, shadowElevation = 12.dp) {
            Column {
                // Phần đầu: nền nhạt, ảnh biển ở giữa
                Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(colors.primaryContainer, colors.surface)))) {
                    IconButton(onClick = onDismiss, Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge,
                            color = colors.primary, fontWeight = FontWeight.SemiBold)
                        SignTypeIcon(code, iconUrl, speedKmh, 128.dp, elevation = 6.dp)
                    }
                }
                // Nội dung
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tag(stringResource(R.string.sign_detail_code_tag, code), colors.primary, colors.onPrimary)
                        categoryName?.let { Tag(it, colors.secondaryContainer, colors.onSecondaryContainer) }
                    }
                    Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (sourceLabel != null) {
                        Tag(sourceLabel, colors.tertiaryContainer, colors.onTertiaryContainer)
                    }
                    speedKmh?.let {
                        Text(stringResource(R.string.sign_detail_speed, it), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    feedback?.invoke(this)
                    if (detailContent != null) detailContent() else Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceVariant.copy(alpha = .6f)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.sign_detail_description), style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                            Text(description?.takeIf { it.isNotBlank() } ?: stringResource(R.string.sign_detail_no_description),
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                // Nút
                Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (actionLabel != null && onAction != null) OutlinedButton(onClick = onAction, Modifier.weight(1.2f).height(48.dp),
                        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Text(actionLabel, maxLines = 1, softWrap = false)
                    }
                    Button(onClick = onDismiss, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.close), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = container) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = content,
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}
