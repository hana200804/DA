package com.signa.app.ui.drive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.signa.app.R
import com.signa.app.ui.components.SignaWordmark
import com.signa.app.ui.theme.SignaTheme
import org.junit.Rule
import org.junit.Test

/**
 * Bản thiết kế màn Lái xe (chỉ để xem, chưa nối với DriveScreen thật).
 * Nền camera là hình vẽ minh hoạ. Ghi ảnh: `recordPaparazziDebug --tests "*DriveDesignSnapshotTest"`.
 */
class DriveDesignSnapshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, theme = "android:Theme.Material.Light.NoActionBar")

    private val passed = listOf(
        Passed("P.127", "Tốc độ tối đa 50 km/h", "Vừa xong", SignKind.Speed, 50),
        Passed("W.207a", "Giao nhau với đường không ưu tiên", "1 phút trước", SignKind.Warning),
        Passed("P.123a", "Cấm rẽ trái", "3 phút trước", SignKind.Prohibit),
        Passed("R.302a", "Hướng phải đi vòng sang phải", "5 phút trước", SignKind.Mandatory)
    )

    private fun shot(name: String, content: @Composable () -> Unit) = paparazzi.snapshot(name) {
        SignaTheme(darkTheme = false) { content() }
    }

    @Test fun chuanBiThat() = shot("0-chuan-bi-that") { DriveIntroScreen(onStart = {}, onReplay = {}) }
    @Test fun chuanBiThatTablet() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.NEXUS_10.copy(screenHeight = 2560, screenWidth = 1600, orientation = com.android.resources.ScreenOrientation.PORTRAIT))
        shot("0-chuan-bi-that-tablet") { DriveIntroScreen(onStart = {}, onReplay = {}) }
    }
    @Test fun chuanBi() = shot("1-chuan-bi") { DriveIntroDesign() }
    @Test fun dangLai() = shot("2-dang-lai") { ActiveDriveDesign(speed = 42, limit = 50, passed = passed) }
    @Test fun vuotTocDo() = shot("3-vuot-toc-do") { ActiveDriveDesign(speed = 58, limit = 50, passed = passed) }
    @Test fun tamDung() = shot("4-tam-dung") { ActiveDriveDesign(speed = 0, limit = 50, passed = passed, paused = true) }
}

private enum class SignKind { Speed, Prohibit, Warning, Mandatory }
private data class Passed(val code: String, val name: String, val ago: String, val kind: SignKind, val speed: Int? = null)

private val Ink = Color(0xFF0F1B2D)
private val Ok = Color(0xFF16A34A)
private val Danger = Color(0xFFDC2626)

// ---------- Trang chuẩn bị ----------

@Composable
private fun DriveIntroDesign() {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SignaWordmark()
                Spacer(Modifier.weight(1f))
                StatusPill("Ngoại tuyến sẵn sàng", Ok, light = true)
            }
            Column {
                Text("Sẵn sàng lái xe", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Signa nhận diện biển qua camera ngay trên máy, không cần mạng.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(24.dp))) {
                RoadScene(Modifier.matchParentSize(), dusk = false)
                PoleNumber(Modifier.matchParentSize())
                Surface(Modifier.align(Alignment.BottomStart).padding(12.dp), shape = RoundedCornerShape(12.dp), color = Color.Black.copy(alpha = .55f)) {
                    Text("Gắn máy cố định, camera hướng về phía trước", Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
            Surface(shape = RoundedCornerShape(20.dp), color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    CheckRow("Camera sau", "Sẽ xin quyền khi bắt đầu", done = null)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                    CheckRow("Mô hình YOLOv8n", "Đã nạp · chạy không cần mạng", done = true)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                    CheckRow("Vị trí GPS", "Đã bắt tín hiệu · ±6 m", done = true)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                    CheckRow("Đóng góp dữ liệu", "Bật · gửi khi có Wi-Fi", done = true)
                }
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = {}, Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(18.dp)) {
                Icon(painterResource(R.drawable.ic_drive), null, Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Bắt đầu lái xe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CheckRow(title: String, detail: String, done: Boolean?) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).background(if (done == true) Ok.copy(alpha = .14f) else colors.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center) {
            Text(if (done == true) "✓" else "•", color = if (done == true) Ok else colors.onSurfaceVariant, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

// ---------- Màn đang lái ----------

@Composable
private fun ActiveDriveDesign(speed: Int, limit: Int?, passed: List<Passed>, paused: Boolean = false) {
    val over = limit != null && speed > limit + 3
    Box(Modifier.fillMaxSize().background(Ink)) {
        // Camera toàn màn hình
        Box(Modifier.fillMaxWidth().fillMaxHeight(.6f)) {
            RoadScene(Modifier.matchParentSize(), dusk = true)
            PoleNumber(Modifier.matchParentSize())
            if (!paused) DetectionBox(Modifier.matchParentSize(), "P.127 · 92%")
            if (paused) Box(Modifier.matchParentSize().background(Ink.copy(alpha = .78f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(64.dp).background(Color.White.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
                        Text("❚❚", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("Đã tạm dừng", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Camera đã được nhả để tiết kiệm pin", color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodySmall)
                }
            }
            // Thanh trạng thái trên
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(if (paused) "Tạm dừng" else "Đang nhận diện", if (paused) Color(0xFFF59E0B) else Ok)
                StatusPill("GPS ±5 m", Color(0xFF38BDF8))
                if (!paused) StatusPill("24 FPS", Color.White)
                Spacer(Modifier.weight(1f))
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = .45f)) {
                    Icon(painterResource(R.drawable.ic_close), "Kết thúc", Modifier.padding(10.dp).size(20.dp), tint = Color.White)
                }
            }
            if (over) Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = 130.dp), shape = RoundedCornerShape(16.dp), color = Danger,
                shadowElevation = 8.dp) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔊", fontSize = 18.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("Vượt tốc độ, giới hạn $limit", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
        // Bảng dưới
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().wrapContentHeight(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 16.dp) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                SpeedRow(speed, limit, over)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Biển vừa đi qua", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("3 đề xuất chờ Wi-Fi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    passed.take(3).forEach { PassedCard(it, Modifier.weight(1f)) }
                }
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(onClick = {}, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp)) {
                        Text(if (paused) "Tiếp tục" else "Tạm dừng", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(onClick = {}, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, Danger), colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)) {
                        Text("Kết thúc", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedRow(speed: Int, limit: Int?, over: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Tốc độ hiện tại", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$speed", fontSize = 56.sp, lineHeight = 56.sp, fontWeight = FontWeight.Black, color = if (over) Danger else colors.onSurface)
                Text("km/h", Modifier.padding(start = 6.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
            }
            if (limit != null) {
                val progress = (speed / (limit * 1.3f)).coerceIn(0f, 1f)
                Box(Modifier.padding(top = 4.dp).fillMaxWidth(.85f).height(6.dp).background(colors.surfaceVariant, CircleShape)) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(if (over) Danger else Ok, CircleShape))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SignGlyph(SignKind.Speed, "P.127", limit, 76.dp)
            Text("Giới hạn", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun PassedCard(item: Passed, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = colors.surfaceVariant.copy(alpha = .55f)) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SignGlyph(item.kind, item.code, item.speed, 44.dp)
            Text(item.code, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(item.ago, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusPill(text: String, dot: Color, light: Boolean = false) {
    Surface(shape = CircleShape, color = if (light) dot.copy(alpha = .12f) else Color.Black.copy(alpha = .45f)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(text, color = if (light) dot else Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------- Hình vẽ ----------

/** Biển vẽ tay cho bản thiết kế; app thật dùng ảnh loại biển từ danh mục. */
@Composable
private fun SignGlyph(kind: SignKind, code: String, speed: Int?, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val s = this.size.minDimension
            when (kind) {
                SignKind.Speed, SignKind.Prohibit -> {
                    drawCircle(Color.White)
                    drawCircle(Danger, radius = s / 2 - s * .07f, style = Stroke(s * .14f))
                    if (kind == SignKind.Prohibit) {
                        // Mũi tên rẽ trái bị gạch
                        val p = Path().apply { moveTo(s * .58f, s * .72f); lineTo(s * .58f, s * .42f); lineTo(s * .36f, s * .42f) }
                        drawPath(p, Ink, style = Stroke(s * .08f))
                        val head = Path().apply { moveTo(s * .3f, s * .42f); lineTo(s * .4f, s * .33f); lineTo(s * .4f, s * .51f); close() }
                        drawPath(head, Ink)
                        drawLine(Danger, Offset(s * .26f, s * .26f), Offset(s * .74f, s * .74f), s * .1f)
                    }
                }
                SignKind.Warning -> {
                    val t = Path().apply { moveTo(s / 2, s * .06f); lineTo(s * .96f, s * .9f); lineTo(s * .04f, s * .9f); close() }
                    drawPath(t, Color(0xFFFACC15))
                    drawPath(t, Danger, style = Stroke(s * .08f))
                    drawLine(Ink, Offset(s / 2, s * .38f), Offset(s / 2, s * .8f), s * .07f)
                    drawLine(Ink, Offset(s * .32f, s * .56f), Offset(s * .68f, s * .56f), s * .05f)
                }
                SignKind.Mandatory -> {
                    drawCircle(Color(0xFF1D4ED8))
                    val p = Path().apply { moveTo(s * .38f, s * .3f); lineTo(s * .62f, s * .62f) }
                    drawPath(p, Color.White, style = Stroke(s * .09f))
                    val head = Path().apply { moveTo(s * .7f, s * .72f); lineTo(s * .52f, s * .68f); lineTo(s * .68f, s * .54f); close() }
                    drawPath(head, Color.White)
                }
            }
        }
        if (kind == SignKind.Speed) Text(speed?.toString() ?: "--", color = Ink, fontWeight = FontWeight.Black,
            fontSize = (size.value * .36f).sp)
    }
}

@Composable
private fun RoadScene(modifier: Modifier, dusk: Boolean) {
    Canvas(modifier) {
        val w = size.width; val h = size.height; val horizon = h * .46f
        val sky = if (dusk) listOf(Color(0xFF1E3A5F), Color(0xFFF59E0B).copy(alpha = .55f)) else listOf(Color(0xFF93C5FD), Color(0xFFE0F2FE))
        drawRect(Brush.verticalGradient(sky, endY = horizon), size = Size(w, horizon))
        drawRect(if (dusk) Color(0xFF29452F) else Color(0xFF86B78A), Offset(0f, horizon), Size(w, h - horizon))
        // Hàng cây xa
        for (i in 0..12) {
            val x = w * i / 12f
            drawCircle(if (dusk) Color(0xFF1C3324) else Color(0xFF5E9B63), radius = w * .05f, center = Offset(x, horizon - w * .01f))
        }
        val road = Path().apply {
            moveTo(w * .46f, horizon); lineTo(w * .54f, horizon); lineTo(w * 1.05f, h); lineTo(w * -.05f, h); close()
        }
        drawPath(road, if (dusk) Color(0xFF3B4451) else Color(0xFF6B7280))
        drawLine(Color.White.copy(alpha = .85f), Offset(w * .5f, horizon + 6f), Offset(w * .5f, h), 4.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(36f, 30f)))
        drawLine(Color.White.copy(alpha = .6f), Offset(w * .465f, horizon), Offset(w * .02f, h), 2.dp.toPx())
        drawLine(Color.White.copy(alpha = .6f), Offset(w * .535f, horizon), Offset(w * .98f, h), 2.dp.toPx())
        // Cột biển bên phải
        val poleX = w * .8f
        drawLine(Color(0xFF9CA3AF), Offset(poleX, h * .34f), Offset(poleX, h * .66f), 4.dp.toPx())
        drawCircle(Color.White, radius = w * .065f, center = Offset(poleX, h * .32f))
        drawCircle(Danger, radius = w * .055f, center = Offset(poleX, h * .32f), style = Stroke(w * .018f))
        // Xe phía trước
        drawRoundRect(Color(0xFF111827), Offset(w * .43f, h * .6f), Size(w * .14f, h * .08f), CornerRadius(10f))
        drawRect(Danger.copy(alpha = .9f), Offset(w * .44f, h * .645f), Size(w * .025f, h * .012f))
        drawRect(Danger.copy(alpha = .9f), Offset(w * .535f, h * .645f), Size(w * .025f, h * .012f))
    }
}

/** Số trên biển tốc độ ở cột (cùng toạ độ với RoadScene). */
@Composable
private fun PoleNumber(modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val w = maxWidth; val h = maxHeight; val r = w * .065f
        Box(Modifier.offset(x = w * .8f - r, y = h * .32f - r).size(r * 2), contentAlignment = Alignment.Center) {
            Text("50", color = Ink, fontWeight = FontWeight.Black, fontSize = (r.value * .8f).sp)
        }
    }
}

/** Khung phát hiện quanh biển trên cột (cùng toạ độ với RoadScene). */
@Composable
private fun DetectionBox(modifier: Modifier, label: String) {
    BoxWithConstraints(modifier) {
        val w = maxWidth; val h = maxHeight
        val r = w * .085f
        Box(Modifier.offset(x = w * .8f - r, y = h * .32f - r).size(r * 2)
            .border(2.5.dp, Ok, RoundedCornerShape(10.dp)))
        Surface(Modifier.offset(x = w * .8f - r - 52.dp, y = h * .32f - r - 34.dp), shape = RoundedCornerShape(8.dp), color = Ok) {
            Text(label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = Color.White,
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}
