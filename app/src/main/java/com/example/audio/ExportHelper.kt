package com.example.audio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object ExportHelper {

  fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun shareTextScript(context: Context, title: String, content: String, fileSuffix: String) {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(30).ifEmpty { "bolscript" }
    val txtFile = File(exportDir, "${safeName}_$fileSuffix.txt")
    txtFile.writeText(content)

    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      txtFile,
    )

    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "$title ($fileSuffix)")
      putExtra(Intent.EXTRA_TEXT, content)
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Hinglish Script"))
  }

  fun shareOriginalWav(context: Context, title: String, wavPath: String): Boolean {
    val file = File(wavPath)
    if (!file.exists()) return false

    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "audio/wav"
      putExtra(Intent.EXTRA_SUBJECT, "$title - Original Voice")
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Export Original Voice (.wav)"))
    return true
  }
}
