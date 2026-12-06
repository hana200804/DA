package com.signa.app.ui.components

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val assetCode = Regex("[A-Za-z0-9_.]+")

@Composable
internal fun BundledSignIcon(
    code: String,
    description: String,
    modifier: Modifier,
    fallback: @Composable () -> Unit
) {
    val assets = LocalContext.current.assets
    val bitmap by produceState<Bitmap?>(null, assets, code) {
        value = null
        value = withContext(Dispatchers.IO) { readBundledSignIcon(assets, code) }
    }
    val icon = bitmap
    if (icon == null) fallback()
    else Image(icon.asImageBitmap(), description, modifier, contentScale = ContentScale.Fit)
}

internal fun readBundledSignIcon(assets: AssetManager, code: String): Bitmap? {
    if (!assetCode.matches(code)) return null
    return try {
        assets.open("sign-icons/$code.png").use { BitmapFactory.decodeStream(it) }
    } catch (_: IOException) {
        null
    }
}
