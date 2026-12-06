package com.signa.app.ui.map.components

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.mapbox.geojson.Feature
import com.mapbox.geojson.FeatureCollection
import com.mapbox.geojson.Point
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.sign.SignSource
import com.signa.app.ui.components.readBundledSignIcon
import com.signa.app.ui.components.readSignImage
import com.signa.app.ui.components.signDataCall
import com.signa.app.ui.map.MapUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.vietmap.vietmapsdk.maps.Style

internal class SignMapMarkers(private val density: Float, private val assets: AssetManager) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val imageDispatcher = Dispatchers.IO.limitedParallelism(4)
    private val imageLoads = mutableMapOf<String, Job>()
    private var displayedImages = emptySet<String>()

    fun features(state: MapUiState, style: Style): FeatureCollection {
        val icons = linkedMapOf<String, MarkerIcon>()
        val features = state.positionedSigns.sortedBy { it.source == SignSource.OSM_DEMO }.map { sign ->
            val label = sign.speedLimitKmh?.toString() ?: sign.code
            val reviewing = state.signStatuses[sign.id] == "UNDER_REVIEW"
            val icon = "signa-sign-${sign.code}-${sign.source}-$reviewing-${sign.iconUrl.hashCode()}"
            icons[icon] = MarkerIcon(label, sign.code, sign.iconUrl, reviewing, sign.source == SignSource.OSM_DEMO)
            marker(requireNotNull(sign.position), icon).apply { addStringProperty("signId", sign.id) }
        } + state.clusters.mapNotNull { cluster ->
            val point = cluster.position ?: return@mapNotNull null
            val label = cluster.count.toString()
            val icon = "signa-cluster-$label"
            icons[icon] = MarkerIcon(label)
            marker(point, icon).apply { addBooleanProperty("cluster", true) }
        }
        val added = icons.keys - displayedImages
        (displayedImages - icons.keys).forEach { id ->
            imageLoads.remove(id)?.cancel()
            style.removeImage(id)
        }
        displayedImages = icons.keys.toSet()
        added.forEach { id ->
            val icon = icons.getValue(id)
            style.addImage(id, badge(icon))
            val code = icon.code ?: return@forEach
            imageLoads[id] = scope.launch {
                val bundled = withContext(imageDispatcher) { readBundledSignIcon(assets, code) }
                if (bundled != null) style.addImage(id, badge(icon, bundled))
                icon.url?.let { url ->
                    val remote = signDataCall { withContext(imageDispatcher) { readSignImage(url) } }.getOrNull()
                    if (remote != null) style.addImage(id, badge(icon, remote))
                }
            }
        }
        return FeatureCollection.fromFeatures(features)
    }

    fun close() = scope.cancel()

    private fun marker(point: GeoPoint, icon: String): Feature =
        Feature.fromGeometry(Point.fromLngLat(point.longitude, point.latitude)).apply {
            addStringProperty("icon", icon)
        }

    private fun badge(icon: MarkerIcon, image: Bitmap? = null): Bitmap {
        val isCluster = icon.code == null
        val size = (48 * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        canvas.drawCircle(center, center, center - density, paint)
        paint.color = when {
            isCluster -> Color.rgb(7, 86, 214)
            icon.osmDemo -> Color.rgb(11, 116, 114)
            icon.reviewing -> Color.rgb(180, 97, 0)
            else -> Color.rgb(204, 30, 40)
        }
        if (!isCluster) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3 * density
        }
        canvas.drawCircle(center, center, center - 3 * density, paint)
        if (image != null) {
            paint.style = Paint.Style.FILL
            paint.isFilterBitmap = true
            val scale = (size - 14 * density) / maxOf(image.width, image.height)
            val halfWidth = image.width * scale / 2
            val halfHeight = image.height * scale / 2
            canvas.drawBitmap(image, null, RectF(center - halfWidth, center - halfHeight, center + halfWidth, center + halfHeight), paint)
            bitmap.density = (density * 160).toInt()
            return bitmap
        }
        paint.style = Paint.Style.FILL
        paint.color = if (isCluster) Color.WHITE else Color.rgb(16, 35, 63)
        paint.textSize = 18 * density
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        val maxWidth = size - 12 * density
        val textWidth = paint.measureText(icon.label)
        if (textWidth > maxWidth) paint.textSize *= maxWidth / textWidth
        canvas.drawText(icon.label, center, center - (paint.ascent() + paint.descent()) / 2, paint)
        bitmap.density = (density * 160).toInt()
        return bitmap
    }

    private data class MarkerIcon(
        val label: String,
        val code: String? = null,
        val url: String? = null,
        val reviewing: Boolean = false,
        val osmDemo: Boolean = false
    )
}
