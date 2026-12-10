package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.model.TranscriptSegment
import com.example.nlp.ExpressiveScriptFormatter
import com.example.nlp.TtsSpeechChunk
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TtsPreviewState(
  val isReady: Boolean = false,
  val isPlaying: Boolean = false,
  val speechRate: Float = 1.0f,
  val currentChunkIndex: Int = -1,
  val totalChunks: Int = 0,
  val statusMessage: String = "",
)

class ScriptTtsPreviewer(context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val _state = MutableStateFlow(TtsPreviewState())
  val state: StateFlow<TtsPreviewState> = _state.asStateFlow()

  private var tts: TextToSpeech? = null
  private var useHindiLocale = false
  private var playJob: Job? = null
  private var activeDeferred: CompletableDeferred<Unit>? = null

  init {
    tts = TextToSpeech(context.applicationContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        val engine = tts ?: return@TextToSpeech
        val hiIn = Locale("hi", "IN")
        val enIn = Locale("en", "IN")
        val hiRes = engine.isLanguageAvailable(hiIn)
        when {
          hiRes >= TextToSpeech.LANG_AVAILABLE -> {
            engine.language = hiIn
            useHindiLocale = true
          }
          engine.isLanguageAvailable(enIn) >= TextToSpeech.LANG_AVAILABLE -> {
            engine.language = enIn
            useHindiLocale = false
          }
          else -> {
            engine.language = Locale.US
            useHindiLocale = false
          }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
          override fun onStart(utteranceId: String?) = Unit
          override fun onDone(utteranceId: String?) {
            activeDeferred?.complete(Unit)
          }

          @Deprecated("Deprecated in Java")
          override fun onError(utteranceId: String?) {
            activeDeferred?.complete(Unit)
          }

          override fun onError(utteranceId: String?, errorCode: Int) {
            activeDeferred?.complete(Unit)
          }
        })
        _state.update { it.copy(isReady = true) }
      } else {
        _state.update { it.copy(isReady = false, statusMessage = "Offline TTS unavailable") }
      }
    }
  }

  fun setSpeechRate(rate: Float) {
    _state.update { it.copy(speechRate = rate) }
    tts?.setSpeechRate(rate)
  }

  fun previewScript(parawiseScript: String, segments: List<TranscriptSegment>) {
    if (!_state.value.isReady) return
    if (_state.value.isPlaying) {
      stop()
      return
    }

    val chunks: List<TtsSpeechChunk> = ExpressiveScriptFormatter.buildTtsChunks(parawiseScript, segments)
    if (chunks.isEmpty()) return

    playJob?.cancel()
    playJob = scope.launch {
      _state.update {
        it.copy(isPlaying = true, totalChunks = chunks.size, currentChunkIndex = 0, statusMessage = "Previewing...")
      }
      val engine = tts ?: return@launch
      engine.setSpeechRate(_state.value.speechRate)

      chunks.forEachIndexed { idx, chunk ->
        if (!isActive) return@launch
        _state.update { it.copy(currentChunkIndex = idx) }
        val spokenText = if (useHindiLocale && !chunk.nativeHintText.isNullOrBlank()) {
          chunk.nativeHintText
        } else {
          chunk.text
        }

        val deferred = CompletableDeferred<Unit>()
        activeDeferred = deferred
        val params = Bundle()
        engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, "bol_chunk_$idx")
        deferred.await()

        if (chunk.pauseAfterMs > 0L && isActive) {
          _state.update { it.copy(statusMessage = "Pause ${chunk.pauseAfterMs / 1000f}s...") }
          delay(chunk.pauseAfterMs)
          _state.update { it.copy(statusMessage = "Previewing...") }
        }
      }

      _state.update {
        it.copy(isPlaying = false, currentChunkIndex = -1, statusMessage = "")
      }
    }
  }

  fun stop() {
    playJob?.cancel()
    activeDeferred?.complete(Unit)
    activeDeferred = null
    runCatching { tts?.stop() }
    _state.update { it.copy(isPlaying = false, currentChunkIndex = -1, statusMessage = "") }
  }

  fun shutdown() {
    stop()
    runCatching { tts?.shutdown() }
    tts = null
  }
}
