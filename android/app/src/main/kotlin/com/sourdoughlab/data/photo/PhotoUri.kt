package com.sourdoughlab.data.photo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import java.io.ByteArrayOutputStream

/**
 * Take a persistable read grant on a content URI returned by PickVisualMedia.
 * Without this, Coil will throw SecurityException loading the photo after
 * the next process death. Safe to call on URIs that don't need it.
 */
fun Context.persistReadAccess(uri: Uri) {
    runCatching {
        contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }
}

/**
 * Image bytes prepared for the Claude Vision API. Always re-encoded to JPEG
 * because we downscale and rotate, so the original media type no longer
 * matches what's in [bytes].
 */
data class UploadImage(val bytes: ByteArray, val mediaType: String = "image/jpeg")

/**
 * Decode a content URI, downscale to fit within [maxDimensionPx] on the
 * longest edge, apply EXIF rotation, and re-encode as JPEG.
 *
 * On API 28+ this uses [ImageDecoder] because the system Photo Picker URI
 * (`content://media/picker/...`) only implements `openTypedAssetFile` —
 * `contentResolver.openInputStream(uri)` returns null on it, which made the
 * BitmapFactory path silently fail. ImageDecoder also handles EXIF
 * rotation natively. BitmapFactory is kept as a fallback for API 26-27 and
 * for devices/URIs where ImageDecoder can't read the source.
 *
 * The Claude Messages API rejects images > 5 MB; modern phone cameras
 * produce 6–10 MB JPEGs, so callers MUST go through this when sending to
 * Claude. 1568px matches Anthropic's recommended max — the API rescales
 * larger images server-side anyway.
 */
fun Context.readImageForUpload(
    uri: Uri,
    maxDimensionPx: Int = 1568,
    jpegQuality: Int = 85,
): UploadImage? = runCatching {
    val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        decodeViaImageDecoder(uri, maxDimensionPx)
            ?: decodeViaBitmapFactory(uri, maxDimensionPx)
    } else {
        decodeViaBitmapFactory(uri, maxDimensionPx)
    } ?: run {
        Log.e("PhotoUri", "all decoders returned null for $uri")
        return@runCatching null
    }

    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
    bitmap.recycle()
    UploadImage(out.toByteArray())
}.onFailure {
    Log.e("PhotoUri", "readImageForUpload failed for $uri", it)
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.P)
private fun Context.decodeViaImageDecoder(uri: Uri, maxDimensionPx: Int): Bitmap? =
    runCatching {
        val source = ImageDecoder.createSource(contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > maxDimensionPx) {
                val ratio = maxDimensionPx.toFloat() / longest
                decoder.setTargetSize(
                    (info.size.width * ratio).toInt().coerceAtLeast(1),
                    (info.size.height * ratio).toInt().coerceAtLeast(1),
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
        }
    }.onFailure {
        Log.w("PhotoUri", "ImageDecoder failed for $uri, falling back", it)
    }.getOrNull()

private fun Context.decodeViaBitmapFactory(uri: Uri, maxDimensionPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    } ?: run {
        Log.e("PhotoUri", "BitmapFactory: openInputStream null for $uri")
        return null
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        Log.e("PhotoUri", "BitmapFactory: invalid bounds w=${bounds.outWidth} h=${bounds.outHeight} for $uri")
        return null
    }

    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (longest / (sample * 2) >= maxDimensionPx) sample *= 2

    val decoded = contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
            inSampleSize = sample
        })
    } ?: run {
        Log.e("PhotoUri", "BitmapFactory: decode null sample=$sample for $uri")
        return null
    }

    val rotation = contentResolver.openInputStream(uri)?.use {
        runCatching { ExifInterface(it).rotationDegrees() }.getOrDefault(0)
    } ?: 0

    val rotated = if (rotation != 0) {
        val m = Matrix().apply { postRotate(rotation.toFloat()) }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
            .also { if (it !== decoded) decoded.recycle() }
    } else decoded

    return if (maxOf(rotated.width, rotated.height) > maxDimensionPx) {
        val ratio = maxDimensionPx.toFloat() / maxOf(rotated.width, rotated.height)
        Bitmap.createScaledBitmap(
            rotated,
            (rotated.width * ratio).toInt().coerceAtLeast(1),
            (rotated.height * ratio).toInt().coerceAtLeast(1),
            true,
        ).also { if (it !== rotated) rotated.recycle() }
    } else rotated
}

private fun ExifInterface.rotationDegrees(): Int =
    when (getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }
