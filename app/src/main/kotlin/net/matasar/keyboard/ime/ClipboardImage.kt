package net.matasar.keyboard.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Size
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo

internal data class ClipboardImage(val uri: Uri, val mime: String, val thumbnail: Bitmap? = null)

internal fun ClipboardManager.image(preview: Boolean): ClipboardImage? {
    val description = primaryClipDescription ?: return null
    if (!description.hasMimeType("image/*")) return null
    if (preview && description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return null
    val clip = primaryClip ?: return null
    if (clip.itemCount == 0 || !clip.description.hasMimeType("image/*")) return null
    if (preview && clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return null
    val uri = clip.getItemAt(0).uri ?: return null
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
    val mime = clip.description.filterMimeTypes("image/*")?.firstOrNull() ?: return null
    return ClipboardImage(uri, mime)
}

internal fun ClipboardImage.load(resolver: ContentResolver): ClipboardImage {
    val bitmap = runCatching {
        if (Build.VERSION.SDK_INT >= 29) resolver.loadThumbnail(uri, Size(144, 144), null) else null
    }.getOrNull() ?: runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        val side = maxOf(opts.outHeight, opts.outWidth)
        if (side !in 1..65536) return@runCatching null
        opts.inJustDecodeBounds = false
        opts.inSampleSize = 1
        while (side / opts.inSampleSize > 256) opts.inSampleSize *= 2
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
    return copy(thumbnail = bitmap)
}

internal fun ClipboardImage.paste(editor: InputConnection, info: EditorInfo): Boolean {
    if (info.contentMimeTypes.orEmpty().any { ClipDescription.compareMimeTypes(mime, it) }) {
        val content = InputContentInfo(uri, ClipDescription("Image", arrayOf(mime)), null)
        if (editor.commitContent(content, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)) return true
    }
    // Some editors only implement their own clipboard paste command.
    return editor.performContextMenuAction(android.R.id.paste)
}
