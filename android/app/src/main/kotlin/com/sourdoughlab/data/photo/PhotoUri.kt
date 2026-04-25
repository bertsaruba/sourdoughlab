package com.sourdoughlab.data.photo

import android.content.Context
import android.content.Intent
import android.net.Uri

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

/** Read all bytes for a URI we have read access to. Returns null on failure. */
fun Context.readUriBytes(uri: Uri): ByteArray? = runCatching {
    contentResolver.openInputStream(uri)?.use { it.readBytes() }
}.getOrNull()

/** Best-guess media type for an image URI. Falls back to image/jpeg. */
fun Context.imageMediaType(uri: Uri): String =
    contentResolver.getType(uri).takeIf { it?.startsWith("image/") == true }
        ?: "image/jpeg"
