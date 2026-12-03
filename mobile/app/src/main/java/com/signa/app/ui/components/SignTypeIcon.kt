package com.signa.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.signa.app.ui.signdetail.components.SignRemoteImage

/**
 * Icon loại biển: ảnh từ danh mục (MinIO) nếu có; chưa có ảnh thì vẽ biển tốc độ hoặc mã biển.
 * Ảnh đổi theo danh mục nên loại biển hay ảnh mới tự hiện.
 */
@Composable
fun SignTypeIcon(
    code: String,
    iconUrl: String?,
    speedKmh: Int?,
    size: Dp,
    modifier: Modifier = Modifier,
    elevation: Dp = 1.dp
) {
    Surface(modifier.size(size), shape = RoundedCornerShape(size / 5), color = Color.White, shadowElevation = elevation) {
        val fallback: @Composable () -> Unit = {
            if (speedKmh != null) SpeedLimitBadge(speedKmh, Modifier.fillMaxSize().padding(size / 9))
            else Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                Text(code, style = if (size > 64.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold, color = Color(0xFF10233F), maxLines = 2, textAlign = TextAlign.Center)
            }
        }
        if (iconUrl != null) SignRemoteImage(iconUrl, code, Modifier.fillMaxSize().padding(size / 12), fallback)
        else fallback()
    }
}
