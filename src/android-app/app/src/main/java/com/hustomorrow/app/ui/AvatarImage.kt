package com.hustomorrow.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.hustomorrow.app.ui.theme.Brown
import com.hustomorrow.app.ui.theme.PaleGold
import java.io.ByteArrayOutputStream
import kotlin.math.max

@Composable
fun UserAvatar(
    avatarData: String?,
    fallbackText: String,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    fontSize: TextUnit = 18.sp,
) {
    val image = remember(avatarData) { decodeAvatar(avatarData) }
    Box(
        modifier.clip(shape).background(PaleGold),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "头像",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                fallbackText,
                color = Brown,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun decodeAvatar(raw: String?): ImageBitmap? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val payload = raw.substringAfter(',', raw)
        val bytes = Base64.decode(payload, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

internal fun avatarDataFromUri(context: Context, uri: Uri): String? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > 960) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    } ?: return@runCatching null

    val side = minOf(decoded.width, decoded.height)
    val square = Bitmap.createBitmap(
        decoded,
        (decoded.width - side) / 2,
        (decoded.height - side) / 2,
        side,
        side,
    )
    val scaled = Bitmap.createScaledBitmap(square, 320, 320, true)
    val output = ByteArrayOutputStream()
    var quality = 88
    do {
        output.reset()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        quality -= 8
    } while (output.size() > 180_000 && quality >= 40)
    if (square !== decoded) square.recycle()
    if (scaled !== square) scaled.recycle()
    decoded.recycle()
    "data:image/jpeg;base64," +
        Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
}.getOrNull()
