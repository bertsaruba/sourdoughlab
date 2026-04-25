package com.sourdoughlab.data.photo

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Create a writable file URI in app-private storage that the system camera
 * can capture into via [androidx.activity.result.contract.ActivityResultContracts.TakePicture].
 *
 * The returned URI is a content:// FileProvider URI (works for the camera
 * intent). The file lives under filesDir/captures/ — survives cache cleanup,
 * removed only when the app is uninstalled.
 */
fun createCaptureUri(ctx: Context): Uri {
    val dir = File(ctx.filesDir, "captures").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        ctx,
        "${ctx.packageName}.fileprovider",
        file,
    )
}
