package com.example.audio

import android.content.Context
import com.example.data.model.ModelSetupState
import com.example.data.model.SpeechMode
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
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

  private fun modelDir(mode: SpeechMode): File {
    val folder = when (mode) {
      SpeechMode.HINGLISH -> "hi"
      SpeechMode.ENGLISH_IN -> "en_in"
    }
    return File(context.filesDir, "vosk_models/$folder")
  }

  private fun readyMarker(dir: File): File = File(dir, ".ready_v1")

  suspend fun ensureModelsUnpacked() = withContext(Dispatchers.IO) {
    mutex.withLock {
      try {
        val modes = listOf(SpeechMode.HINGLISH, SpeechMode.ENGLISH_IN)
        val pending = modes.filter { !readyMarker(modelDir(it)).exists() }

        if (pending.isEmpty()) {
          _setupState.value = ModelSetupState.Ready
          return@withContext
        }

        pending.forEachIndexed { idx, mode ->
          val basePercent = (idx * 50)
          val label = if (mode == SpeechMode.HINGLISH) {
            "Preparing offline Hinglish voice model..."
          } else {
            "Preparing offline English (IN) voice model..."
          }
          _setupState.value = ModelSetupState.Unpacking(basePercent + 10, label)
          unpackZipAsset(assetZipName(mode), modelDir(mode))
          readyMarker(modelDir(mode)).writeText("ok")
          _setupState.value = ModelSetupState.Unpacking(basePercent + 48, label)
        }

        _setupState.value = ModelSetupState.Ready
      } catch (e: Exception) {
        _setupState.value = ModelSetupState.Error(
          e.localizedMessage ?: "Failed to prepare offline voice models"
        )
      }
    }
  }

  suspend fun getOrLoadModel(mode: SpeechMode): Model = withContext(Dispatchers.IO) {
    ensureModelsUnpacked()
    mutex.withLock {
      loadedModels[mode]?.let { return@withContext it }
      val dir = modelDir(mode)
      val model = Model(dir.absolutePath)
      loadedModels[mode] = model
      model
    }
  }

  fun releaseAll() {
    loadedModels.values.forEach { runCatching { it.close() } }
    loadedModels.clear()
  }

  private fun unpackZipAsset(assetPath: String, targetDir: File) {
    if (targetDir.exists()) {
      targetDir.deleteRecursively()
    }
    targetDir.mkdirs()

    val canonicalTarget = targetDir.canonicalPath + File.separator
    context.assets.open(assetPath).use { rawInput ->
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
}
