package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CommissionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses user-selected job photos off the main thread into bounded Base64 JPEGs
 * (<= 640px max dimension, <= 150,000 Base64 chars) so up to 2 photos safely fit inside
 * a single Firestore document well under the 1 MiB document size cap.
 */
object JobPhotoUtils {
    private const val MAX_DIM_PX = 640
    private const val MAX_BASE64_LEN = 150_000
    private val bitmapCache = object : LruCache<String, ImageBitmap>(24) {}

    suspend fun encodeUriToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_DIM_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotated = applyExifRotation(context, uri, decoded)
            val scaled = scaleDownIfNeeded(rotated, MAX_DIM_PX)

            val output = ByteArrayOutputStream()
            var quality = 72
            var encoded: String
            do {
                output.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
                encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                quality -= 10
            } while (encoded.length > MAX_BASE64_LEN && quality >= 28)

            if (scaled !== rotated) scaled.recycle()
            if (rotated !== decoded) rotated.recycle()
            decoded.recycle()

            encoded.takeIf { it.isNotBlank() && it.length <= CommissionRepository.MAX_PHOTO_BASE64_LEN }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? = withContext(Dispatchers.Default) {
        if (base64.isBlank()) return@withContext null
        val key = "${base64.length}:${base64.hashCode()}"
        bitmapCache.get(key)?.let { return@withContext it }
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            val imageBitmap = bmp.asImageBitmap()
            bitmapCache.put(key, imageBitmap)
            imageBitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) {
                bitmap
            } else {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
        } catch (_: Exception) {
            bitmap
        }
    }
}

@Composable
fun JobPhotoThumbnailsRow(
    photosBase64: List<String>,
    modifier: Modifier = Modifier,
    thumbSize: Dp = 68.dp,
    onRemoveIndex: ((Int) -> Unit)? = null,
) {
    if (photosBase64.isEmpty()) return
    var previewPhoto by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        photosBase64.take(CommissionRepository.MAX_JOB_PHOTOS).forEachIndexed { index, b64 ->
            val imageBitmap by produceState<ImageBitmap?>(initialValue = null, b64) {
                value = JobPhotoUtils.decodeBase64ToImageBitmap(b64)
            }
            Box(
                modifier = Modifier.size(if (onRemoveIndex != null) thumbSize + 10.dp else thumbSize),
                contentAlignment = Alignment.BottomStart,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(thumbSize)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { previewPhoto = b64 }
                        .testTag("job_photo_thumb_$index"),
                ) {
                    val bmp = imageBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Foto del trabajo ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Outlined.BrokenImage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (onRemoveIndex != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .clickable { onRemoveIndex(index) }
                            .testTag("job_photo_remove_$index"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Quitar foto ${index + 1}",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }

    previewPhoto?.let { selectedB64 ->
        val fullBitmap by produceState<ImageBitmap?>(initialValue = null, selectedB64) {
            value = JobPhotoUtils.decodeBase64ToImageBitmap(selectedB64)
        }
        Dialog(
            onDismissRequest = { previewPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewPhoto = null }
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                fullBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = "Vista ampliada de la foto",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }
                IconButton(
                    onClick = { previewPhoto = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Cerrar vista",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}
