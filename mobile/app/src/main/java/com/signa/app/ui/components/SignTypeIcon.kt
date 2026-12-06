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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Icon loại biển lấy từ danh mục, ảnh đóng gói hoặc mã biển.
 */
@Composable
fun SignTypeIcon(
    code: String,
    iconUrl: String?,
    speedKmh: Int?,
    size: Dp,
    modifier: Modifier = Modifier,
    elevation: Dp = 1.dp,
    description: String = code
) {
    Surface(modifier.size(size), shape = RoundedCornerShape(size / 5), color = Color.White, shadowElevation = elevation) {
        val fallback: @Composable () -> Unit = {
            if (speedKmh != null) SpeedLimitBadge(speedKmh, Modifier.fillMaxSize().padding(size / 9))
            else Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                Text(code, style = if (size > 64.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold, color = Color(0xFF10233F), maxLines = 2, textAlign = TextAlign.Center)
            }
        }
        val iconModifier = Modifier.fillMaxSize().padding(size / 12)
        val bundled: @Composable () -> Unit = {
            key(code) { BundledSignIcon(code, description, iconModifier, fallback) }
        }
        if (iconUrl.isNullOrBlank()) bundled()
        else SignRemoteImage(iconUrl, description, iconModifier, showFallbackWhileLoading = true, fallback = bundled)
    }
}
