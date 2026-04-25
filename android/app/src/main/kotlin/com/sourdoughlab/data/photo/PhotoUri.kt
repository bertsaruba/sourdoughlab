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
