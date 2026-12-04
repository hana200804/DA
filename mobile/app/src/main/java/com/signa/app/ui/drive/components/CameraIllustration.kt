package com.signa.app.ui.drive.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Hình minh hoạ góc nhìn camera trên trang chuẩn bị lái xe (không phải hình camera thật). */
@Composable
fun CameraIllustration(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(24.dp))) {
        val w = maxWidth; val h = maxHeight
        Canvas(Modifier.matchParentSize()) {
            val sw = size.width; val sh = size.height; val horizon = sh * .5f
            drawRect(Brush.verticalGradient(listOf(Color(0xFF93C5FD), Color(0xFFE0F2FE)), endY = horizon), size = Size(sw, horizon))
            drawRect(Color(0xFF86B78A), Offset(0f, horizon), Size(sw, sh - horizon))
            for (i in 0..14) drawCircle(Color(0xFF5E9B63), radius = sw * .045f, center = Offset(sw * i / 14f, horizon - sw * .008f))
            val road = Path().apply {
                moveTo(sw * .46f, horizon); lineTo(sw * .54f, horizon); lineTo(sw * 1.05f, sh); lineTo(sw * -.05f, sh); close()
            }
            drawPath(road, Color(0xFF6B7280))
            drawLine(Color.White.copy(alpha = .85f), Offset(sw * .5f, horizon + 6f), Offset(sw * .5f, sh), 4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(36f, 30f)))
            drawLine(Color.White.copy(alpha = .6f), Offset(sw * .465f, horizon), Offset(sw * .02f, sh), 2.dp.toPx())
            drawLine(Color.White.copy(alpha = .6f), Offset(sw * .535f, horizon), Offset(sw * .98f, sh), 2.dp.toPx())
            val poleX = sw * .8f; val r = sw * .06f; val signY = sh * .3f
            drawLine(Color(0xFF9CA3AF), Offset(poleX, signY), Offset(poleX, sh * .66f), 4.dp.toPx())
            drawCircle(Color.White, radius = r, center = Offset(poleX, signY))
            drawCircle(Color(0xFFDC2626), radius = r * .85f, center = Offset(poleX, signY), style = Stroke(r * .28f))
            drawRoundRect(Color(0xFF111827), Offset(sw * .43f, sh * .6f), Size(sw * .14f, sh * .08f), CornerRadius(10f))
            drawRect(Color(0xFFDC2626), Offset(sw * .44f, sh * .645f), Size(sw * .025f, sh * .012f))
            drawRect(Color(0xFFDC2626), Offset(sw * .535f, sh * .645f), Size(sw * .025f, sh * .012f))
        }
        val r = w * .06f
        Box(Modifier.offset(x = w * .8f - r, y = h * .3f - r).size(r * 2), contentAlignment = Alignment.Center) {
            Text("50", color = Color(0xFF0F1B2D), fontWeight = FontWeight.Black, fontSize = (r.value * .8f).sp)
        }
    }
}
