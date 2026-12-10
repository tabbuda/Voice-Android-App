package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import com.example.data.model.AudioFilterSettings
import com.example.data.model.EmotionTag
import com.example.data.model.SpeechMode
import com.example.data.model.TranscriptSegment
import com.example.nlp.HinglishTransliterator
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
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
import org.json.JSONObject
import org.vosk.Recognizer

data class LiveRecorderState(
  val isRecording: Boolean = false,
  val isPaused: Boolean = false,
  val isInitializingRecognizer: Boolean = false,
  val elapsedMs: Long = 0L,
  val silenceDurationMs: Long = 0L,
  val currentDb: Float = -65f,
  val normalizedLevel: Float = 0f,
  val isVoiceDetected: Boolean = false,
  val currentWpm: Int = 0,
  val hardwareNoiseSuppressorActive: Boolean = false,
  val partialText: String = "",
  val segments: List<TranscriptSegment> = emptyList(),
  val waveformBars: List<Float> = List(42) { 0.08f },
  val pendingEmotionTag: String = "",
  val errorMessage: String? = null,
)

data class FinishedRecordingResult(
  val audioFile: File,
  val durationMs: Long,
  val segments: List<TranscriptSegment>,
  val averageWpm: Int,
  val speechMode: SpeechMode,
)

class OfflineSpeechRecorder(
  private val context: Context,
  private val modelManager: VoskModelManager,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val dspProcessor = AudioDspProcessor()

  private val _state = MutableStateFlow(LiveRecorderState())
  val state: StateFlow<LiveRecorderState> = _state.asStateFlow()

  private val activeSettings = AtomicReference(AudioFilterSettings())
  private val isRunning = AtomicBoolean(false)
  private val isPaused = AtomicBoolean(false)
  private val pendingManualTag = AtomicReference("")

  private var audioJob: Job? = null
  private var timerJob: Job? = null
  private var audioRecord: AudioRecord? = null
  private var noiseSuppressor: NoiseSuppressor? = null
  private var echoCanceler: AcousticEchoCanceler? = null
  private var wavWriter: WavFileWriter? = null
  private var recognizer: Recognizer? = null
  private var currentOutputFile: File? = null

  private var lastSpeechActiveClockMs: Long = 0L
  private var lastSegmentEndAudioMs: Long = 0L
  private var totalRecordedAudioMs: Long = 0L
  private var softBreathFramesBeforeSpeech: Int = 0
  private var currentSpeechMode: SpeechMode = SpeechMode.HINGLISH

  fun updateFilterSettings(settings: AudioFilterSettings) {
    activeSettings.set(settings)
  }

  fun queueEmotionTag(tag: EmotionTag) {
    val currentSegments = _state.value.segments
    if (!_state.value.isRecording) return

    // If user is currently in silence, attach to the upcoming phrase; otherwise also reflect in pending chip
    pendingManualTag.set(tag.token)
    _state.update { it.copy(pendingEmotionTag = tag.token) }

    // If they just finished speaking < 1.8s ago and no speech is happening right now, allow immediate visual feedback
    if (currentSegments.isNotEmpty() && _state.value.silenceDurationMs in 150L..1200L && tag == EmotionTag.HESITATION) {
      val updated = currentSegments.toMutableList()
      val last = updated.last()
      updated[updated.lastIndex] = last.copy(detectedHesitation = true)
      _state.update { it.copy(segments = updated, pendingEmotionTag = "") }
      pendingManualTag.set("")
    }
  }

  @SuppressLint("MissingPermission")
  fun startRecording(settings: AudioFilterSettings) {
    if (isRunning.get()) return
    activeSettings.set(settings)
    currentSpeechMode = settings.speechMode

    _state.value = LiveRecorderState(
      isRecording = true,
      isInitializingRecognizer = true,
    )

    RecordingForegroundService.start(context)

    scope.launch {
      try {
        val rec = runCatching {
          val model = modelManager.getOrLoadModel(settings.speechMode)
          Recognizer(model, SAMPLE_RATE.toFloat()).apply {
            setWords(true)
          }
        }.getOrNull()
        recognizer = rec

        val outDir = File(context.filesDir, "recordings").apply { mkdirs() }
        val outFile = File(outDir, "rec_${System.currentTimeMillis()}.wav")
        currentOutputFile = outFile
        wavWriter = WavFileWriter(outFile, SAMPLE_RATE, 1, 16).also { it.open() }

        val minBuf = AudioRecord.getMinBufferSize(
          SAMPLE_RATE,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val bufferSize = (minBuf * 2).coerceAtLeast(8192)
        val recorder = createAudioRecord(bufferSize)
        audioRecord = recorder

        var nsActive = false
        if (settings.hardwareNoiseSuppressorEnabled && NoiseSuppressor.isAvailable()) {
          runCatching {
            noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply {
              enabled = true
              nsActive = enabled
            }
          }
        }
        if (AcousticEchoCanceler.isAvailable()) {
          runCatching {
            echoCanceler = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
              enabled = true
            }
          }
        }

        dspProcessor.reset()
        totalRecordedAudioMs = 0L
        lastSegmentEndAudioMs = 0L
        lastSpeechActiveClockMs = System.currentTimeMillis()
        softBreathFramesBeforeSpeech = 0
        isPaused.set(false)
        isRunning.set(true)

        recorder.startRecording()

        _state.update {
          it.copy(
            isInitializingRecognizer = false,
            hardwareNoiseSuppressorActive = nsActive,
            errorMessage = if (rec == null) "Audio-only mode (offline voice model unavailable)" else null,
          )
        }

        startTimerLoop()
        startAudioCaptureLoop(recorder, rec)
      } catch (e: Exception) {
        cleanupAudioResources()
        RecordingForegroundService.stop(context)
        isRunning.set(false)
        _state.update {
          it.copy(
            isRecording = false,
            isInitializingRecognizer = false,
            errorMessage = e.localizedMessage ?: "Microphone capture failed",
          )
        }
      }
    }
  }

  @SuppressLint("MissingPermission")
  private fun createAudioRecord(bufferSize: Int): AudioRecord {
    val primary = AudioRecord(
      MediaRecorder.AudioSource.VOICE_RECOGNITION,
      SAMPLE_RATE,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
      bufferSize,
    )
    if (primary.state == AudioRecord.STATE_INITIALIZED) return primary
    primary.release()

    val fallback = AudioRecord(
      MediaRecorder.AudioSource.MIC,
      SAMPLE_RATE,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
      bufferSize,
    )
    if (fallback.state == AudioRecord.STATE_INITIALIZED) return fallback
    fallback.release()
    throw IllegalStateException("Unable to initialize microphone AudioRecord")
  }

  private fun startTimerLoop() {
    timerJob?.cancel()
    timerJob = scope.launch {
      var lastTick = System.currentTimeMillis()
      while (isActive && isRunning.get()) {
        delay(150L)
        val now = System.currentTimeMillis()
        val delta = now - lastTick
        lastTick = now
        if (!isPaused.get()) {
          val newElapsed = _state.value.elapsedMs + delta
          val silenceMs = if (_state.value.isVoiceDetected) 0L else (now - lastSpeechActiveClockMs).coerceAtLeast(0L)
          val totalWords = _state.value.segments.sumOf { it.wordCount }
          val minutes = (newElapsed / 60000.0).coerceAtLeast(0.08)
          val wpm = if (totalWords > 0) (totalWords / minutes).toInt().coerceIn(0, 260) else 0
          _state.update {
            it.copy(
              elapsedMs = newElapsed,
              silenceDurationMs = silenceMs,
              currentWpm = wpm,
            )
          }
        }
      }
    }
  }

  private fun startAudioCaptureLoop(recorder: AudioRecord, rec: Recognizer?) {
    audioJob?.cancel()
    audioJob = scope.launch(Dispatchers.IO) {
      val chunkSamples = 512 // 32ms @ 16kHz
      val shortBuf = ShortArray(chunkSamples)

      while (isActive && isRunning.get()) {
        val readCount = recorder.read(shortBuf, 0, chunkSamples)
        if (readCount <= 0) continue

        if (isPaused.get()) {
          continue
        }

        val settings = activeSettings.get()
        val metrics = dspProcessor.processFrame(
          samples = shortBuf,
          length = readCount,
          highPassEnabled = settings.roadRumbleFilterEnabled,
          noiseGateDb = settings.noiseGateDb,
        )

        val frameMs = (readCount * 1000L) / SAMPLE_RATE
        totalRecordedAudioMs += frameMs

        // Track subtle intake breath energy right above noise floor during silence
        if (!metrics.isAboveGate) {
          if (metrics.dbLevel in (settings.noiseGateDb - 6f)..settings.noiseGateDb) {
            softBreathFramesBeforeSpeech++
          }
        } else {
          lastSpeechActiveClockMs = System.currentTimeMillis()
        }

        // Write filtered clean PCM into original voice WAV
        wavWriter?.writeShorts(shortBuf, readCount)

        // Feed Vosk offline recognizer if available
        if (rec != null) {
          val isFinal = rec.acceptWaveForm(shortBuf, readCount)
          if (isFinal) {
            val json = rec.result
            handleVoskFinalResult(json, settings)
          } else {
            val partialJson = rec.partialResult
            handleVoskPartialResult(partialJson, settings.speechMode)
          }
        }

        // Update waveform & dB level
        _state.update { curr ->
          val nextBars = (curr.waveformBars.drop(1) + metrics.normalizedLevel.coerceIn(0.05f, 1f))
          curr.copy(
            currentDb = metrics.dbLevel,
            normalizedLevel = metrics.normalizedLevel,
            isVoiceDetected = metrics.isAboveGate,
            waveformBars = nextBars,
          )
        }
      }
    }
  }

  private fun handleVoskPartialResult(jsonStr: String, mode: SpeechMode) {
    val rawPartial = runCatching {
      JSONObject(jsonStr).optString("partial", "").trim()
    }.getOrDefault("")

    if (rawPartial.isEmpty()) return
    val displayPartial = when (mode) {
      SpeechMode.HINGLISH -> HinglishTransliterator.toHinglish(rawPartial, capitalizeFirst = false)
      SpeechMode.ENGLISH_IN -> rawPartial
    }
    _state.update { it.copy(partialText = displayPartial) }
  }

  private fun handleVoskFinalResult(jsonStr: String, settings: AudioFilterSettings) {
    val obj = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return
    val rawText = obj.optString("text", "").trim()
    if (rawText.isEmpty()) {
      _state.update { it.copy(partialText = "") }
      return
    }

    // Extract accurate word timestamps from Vosk result array
    val resultArray = obj.optJSONArray("result")
    var segStartMs = lastSegmentEndAudioMs
    var segEndMs = totalRecordedAudioMs

    if (resultArray != null && resultArray.length() > 0) {
      val firstWord = resultArray.optJSONObject(0)
      val lastWord = resultArray.optJSONObject(resultArray.length() - 1)
      if (firstWord != null) {
        segStartMs = (firstWord.optDouble("start", 0.0) * 1000.0).toLong()
      }
      if (lastWord != null) {
        segEndMs = (lastWord.optDouble("end", totalRecordedAudioMs / 1000.0) * 1000.0).toLong()
      }
    }

    val silenceBeforeMs = (segStartMs - lastSegmentEndAudioMs).coerceAtLeast(0L)
    lastSegmentEndAudioMs = segEndMs.coerceAtLeast(segStartMs)

    val hinglish = when (settings.speechMode) {
      SpeechMode.HINGLISH -> HinglishTransliterator.toHinglish(rawText, capitalizeFirst = true)
      SpeechMode.ENGLISH_IN -> rawText.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    val manualTag = pendingManualTag.getAndSet("")
    val detectedBreath = settings.autoBreathTagEnabled &&
      silenceBeforeMs >= settings.silencePauseThresholdMs &&
      softBreathFramesBeforeSpeech >= 5

    val detectedHesitation = silenceBeforeMs in 350L..649L && _state.value.segments.isNotEmpty()
    softBreathFramesBeforeSpeech = 0

    val wordsCount = hinglish.split(Regex("\\s+")).count { it.isNotBlank() }

    val segment = TranscriptSegment(
      startMs = segStartMs,
      endMs = segEndMs,
      hinglishText = hinglish,
      nativeText = rawText,
      silenceBeforeMs = silenceBeforeMs,
      detectedBreathBefore = detectedBreath,
      detectedHesitation = detectedHesitation,
      emotionPrefix = manualTag,
      wordCount = wordsCount,
    )

    _state.update { curr ->
      curr.copy(
        partialText = "",
        pendingEmotionTag = "",
        segments = curr.segments + segment,
      )
    }
  }

  fun togglePause() {
    if (!isRunning.get()) return
    val next = !isPaused.get()
    isPaused.set(next)
    _state.update { it.copy(isPaused = next, isVoiceDetected = false) }
  }

  suspend fun stopAndSave(): FinishedRecordingResult? {
    if (!isRunning.getAndSet(false)) return null
    isPaused.set(false)

    timerJob?.cancel()
    audioJob?.cancel()
    audioJob?.join()

    val rec = recognizer
    if (rec != null) {
      runCatching {
        handleVoskFinalResult(rec.finalResult, activeSettings.get())
      }
    }

    val snapshot = _state.value
    val outFile = currentOutputFile
    cleanupAudioResources()
    RecordingForegroundService.stop(context)

    _state.value = LiveRecorderState()

    if (outFile == null || !outFile.exists()) return null

    return FinishedRecordingResult(
      audioFile = outFile,
      durationMs = totalRecordedAudioMs.coerceAtLeast(snapshot.elapsedMs),
      segments = snapshot.segments,
      averageWpm = snapshot.currentWpm,
      speechMode = currentSpeechMode,
    )
  }

  private fun cleanupAudioResources() {
    runCatching { audioRecord?.stop() }
    runCatching { audioRecord?.release() }
    audioRecord = null

    runCatching { noiseSuppressor?.release() }
    noiseSuppressor = null

    runCatching { echoCanceler?.release() }
    echoCanceler = null

    runCatching { wavWriter?.close() }
    wavWriter = null

    runCatching { recognizer?.close() }
    recognizer = null
  }

  fun release() {
    isRunning.set(false)
    timerJob?.cancel()
    audioJob?.cancel()
    cleanupAudioResources()
    RecordingForegroundService.stop(context)
  }

  companion object {
    const val SAMPLE_RATE = 16000
  }
}
