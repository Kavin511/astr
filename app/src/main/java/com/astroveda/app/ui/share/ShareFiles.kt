package com.astroveda.app.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/*
 * FileProvider-backed sharing from the cache dirs exposed in
 * res/xml/file_paths.xml (shared_images/, exports/). Call the writers off the
 * main thread.
 */

/** Writes [bitmap] as PNG to cache/shared_images/[fileName] and returns its content:// URI. */
fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): Uri {
    val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
    val file = File(dir, fileName)
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return contentUri(context, file)
}

/**
 * Writes cache/[dir]/[fileName] via [write] and returns its content:// URI.
 * [dir] must be a path listed in res/xml/file_paths.xml.
 */
fun exportFile(
    context: Context,
    fileName: String,
    dir: String = "exports",
    write: (OutputStream) -> Unit,
): Uri {
    val folder = File(context.cacheDir, dir).apply { mkdirs() }
    val file = File(folder, fileName)
    FileOutputStream(file).use(write)
    return contentUri(context, file)
}

/** Deletes every shared image and exported file written by [saveBitmapToCache] and [exportFile]. */
fun clearSharedFiles(context: Context) {
    listOf("shared_images", "exports").forEach { File(context.cacheDir, it).deleteRecursively() }
}

/** Opens the share sheet titled [title] for [uri] of type [mime], with optional message [text]. */
fun shareFile(context: Context, uri: Uri, mime: String, title: String, text: String? = null) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        text?.let { putExtra(Intent.EXTRA_TEXT, it) }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

private fun contentUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
