package com.example.audio

import android.content.Context
import com.example.data.model.ModelSetupState
import com.example.data.model.SpeechMode
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.vosk.Model

class VoskModelManager(private val context: Context) {

  private val mutex = Mutex()
  private val loadedModels = mutableMapOf<SpeechMode, Model>()

  private val _setupState = MutableStateFlow<ModelSetupState>(ModelSetupState.Checking)
  val setupState: StateFlow<ModelSetupState> = _setupState.asStateFlow()

  private fun assetZipName(mode: SpeechMode): String = when (mode) {
    SpeechMode.HINGLISH -> "models/vosk-model-small-hi.zip"
    SpeechMode.ENGLISH_IN -> "models/vosk-model-small-en-in.zip"
  }

  private fun downloadUrl(mode: SpeechMode): String = when (mode) {
    SpeechMode.HINGLISH -> "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip"
    SpeechMode.ENGLISH_IN -> "https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip"
  }

  private fun modelDir(mode: SpeechMode): File {
    val folder = when (mode) {
      SpeechMode.HINGLISH -> "hi"
      SpeechMode.ENGLISH_IN -> "en_in"
    }
    return File(context.filesDir, "vosk_models/$folder")
  }

  private fun readyMarker(dir: File): File = File(dir, ".ready_v1")

  suspend fun ensureModelsUnpacked(primaryMode: SpeechMode = SpeechMode.HINGLISH) = withContext(Dispatchers.IO) {
    mutex.withLock {
      try {
        ensureModeReadyLocked(primaryMode)
        _setupState.value = ModelSetupState.Ready
      } catch (e: Exception) {
        _setupState.value = ModelSetupState.Error(
          "Voice model download failed. Check internet & tap Retry."
        )
      }
    }
  }

  suspend fun getOrLoadModel(mode: SpeechMode): Model = withContext(Dispatchers.IO) {
    mutex.withLock {
      loadedModels[mode]?.let { return@withContext it }
      if (!readyMarker(modelDir(mode)).exists()) {
        try {
          ensureModeReadyLocked(mode)
          _setupState.value = ModelSetupState.Ready
        } catch (e: Exception) {
          _setupState.value = ModelSetupState.Error(
            "Voice model download failed. Check internet & tap Retry."
          )
          throw e
        }
      }
      val dir = modelDir(mode)
      val model = Model(dir.absolutePath)
      loadedModels[mode] = model
      model
    }
  }

  private fun ensureModeReadyLocked(mode: SpeechMode) {
    val targetDir = modelDir(mode)
    if (readyMarker(targetDir).exists()) return

    val label = if (mode == SpeechMode.HINGLISH) {
      "Preparing Hinglish voice model..."
    } else {
      "Preparing English (IN) voice model..."
    }
    _setupState.value = ModelSetupState.Unpacking(5, label)

    val assetPath = assetZipName(mode)
    val openedAsset: InputStream? = try {
      context.assets.open(assetPath)
    } catch (_: FileNotFoundException) {
      null
    }

    if (openedAsset != null) {
      _setupState.value = ModelSetupState.Unpacking(35, label)
      openedAsset.use { unpackZipStream(it, targetDir) }
    } else {
      val cacheZip = File(context.cacheDir, "vosk_${mode.name.lowercase()}.zip")
      try {
        downloadZipWithProgress(downloadUrl(mode), cacheZip, label)
        _setupState.value = ModelSetupState.Unpacking(92, "Extracting offline voice model...")
        FileInputStream(cacheZip).use { unpackZipStream(it, targetDir) }
      } finally {
        runCatching { cacheZip.delete() }
      }
    }

    readyMarker(targetDir).writeText("ok")
    _setupState.value = ModelSetupState.Unpacking(100, label)
  }

  private fun downloadZipWithProgress(urlString: String, destFile: File, label: String) {
    var currentUrl = urlString
    var conn: HttpURLConnection? = null
    try {
      // Follow HTTP/HTTPS redirects manually if needed
      for (redirect in 0 until 5) {
        val opened = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
          instanceFollowRedirects = true
          connectTimeout = 15000
          readTimeout = 30000
          setRequestProperty("User-Agent", "BolScript-Android/1.0")
        }
        val code = opened.responseCode
        if (code in 300..399) {
          val next = opened.getHeaderField("Location")
          opened.disconnect()
          if (next.isNullOrBlank()) throw IllegalStateException("Redirect missing location")
          currentUrl = next
        } else {
          conn = opened
          break
        }
      }

      val activeConn = conn ?: throw IllegalStateException("Too many redirects")
      if (activeConn.responseCode !in 200..299) {
        throw IllegalStateException("HTTP ${activeConn.responseCode} downloading voice model")
      }

      val totalBytes = activeConn.contentLengthLong
      destFile.parentFile?.mkdirs()
      BufferedInputStream(activeConn.inputStream, 32768).use { input ->
        FileOutputStream(destFile).use { output ->
          val buffer = ByteArray(16384)
          var downloaded = 0L
          var lastPercent = -1
          while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            downloaded += read
            val percent = if (totalBytes > 0) {
              ((downloaded * 85L) / totalBytes).toInt().coerceIn(5, 90)
            } else {
              45
            }
            if (percent != lastPercent) {
              lastPercent = percent
              val mb = downloaded / (1024f * 1024f)
              val progressLabel = if (totalBytes > 0) {
                val totalMb = totalBytes / (1024f * 1024f)
                String.format("%s (%.1f / %.1f MB)", label, mb, totalMb)
              } else {
                String.format("%s (%.1f MB)", label, mb)
              }
              _setupState.value = ModelSetupState.Unpacking(percent, progressLabel)
            }
          }
        }
      }
    } finally {
      conn?.disconnect()
    }
  }

  fun releaseAll() {
    loadedModels.values.forEach { runCatching { it.close() } }
    loadedModels.clear()
  }

  private fun unpackZipStream(rawInput: InputStream, targetDir: File) {
    if (targetDir.exists()) {
      targetDir.deleteRecursively()
    }
    targetDir.mkdirs()

    val canonicalTarget = targetDir.canonicalPath + File.separator
    ZipInputStream(BufferedInputStream(rawInput, 32768)).use { zis ->
      val buffer = ByteArray(16384)
      var entry = zis.nextEntry
      while (entry != null) {
        val entryName = entry.name
        // Strip top-level folder like "vosk-model-small-hi-0.22/"
        val relativePath = entryName.substringAfter('/', missingDelimiterValue = entryName)
        if (relativePath.isNotEmpty()) {
          val outFile = File(targetDir, relativePath)
          if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
            throw SecurityException("Invalid zip entry path: $entryName")
          }
          if (entry.isDirectory) {
            outFile.mkdirs()
          } else {
            outFile.parentFile?.mkdirs()
            FileOutputStream(outFile).use { fos ->
              var count: Int
              while (zis.read(buffer).also { count = it } != -1) {
                fos.write(buffer, 0, count)
              }
            }
          }
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }
  }
}
