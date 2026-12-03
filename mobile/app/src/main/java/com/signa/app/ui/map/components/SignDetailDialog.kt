package com.signa.app.ui.map.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.signa.app.R
import com.signa.app.domain.model.sign.SignType
import com.signa.app.ui.components.SignTypeDetailDialog
import com.signa.app.ui.map.SignMarkerUiState

/** Chi tiết một biển trên bản đồ: dữ liệu loại biển lấy từ danh mục, nút phụ mở trang đánh giá/báo cáo. */
@Composable
internal fun SignDetailDialog(sign: SignMarkerUiState, type: SignType?, categoryName: String?, onDismiss: () -> Unit, onOpenFull: () -> Unit) {
    SignTypeDetailDialog(
        code = sign.code,
        name = type?.name ?: sign.name,
        description = type?.description ?: sign.meaning,
        iconUrl = type?.iconUrl ?: sign.iconUrl,
        speedKmh = type?.speedKmh ?: sign.speedLimitKmh,
        categoryName = categoryName,
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.sign_detail_more),
        onAction = onOpenFull
    )
}
