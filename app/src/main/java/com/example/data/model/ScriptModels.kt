package com.example.data.model

import com.squareup.moshi.JsonClass

enum class SpeechMode(val label: String, val subtitle: String) {
  HINGLISH("Hinglish", "Hindi + English Roman script"),
  ENGLISH_IN("English (IN)", "Indian English tech terms"),
}

enum class EmotionTag(val token: String, val label: String) {
  PAUSE_SHORT("...", "Thahraav (...)"),
  PAUSE_LONG(".............", "Silence (.............)"),
  BREATH("<breath>", "Breath"),
  LAUGH("<laugh>", "Laugh"),
  GASP("<gasp>", "Gasp"),
  HESITATION("—", "Hesitation (—)"),
}

@JsonClass(generateAdapter = true)
data class TranscriptSegment(
  val id: Long = System.nanoTime(),
  val startMs: Long,
  val endMs: Long,
  val hinglishText: String,
  val nativeText: String,
  val silenceBeforeMs: Long = 0L,
  val detectedBreathBefore: Boolean = false,
  val detectedHesitation: Boolean = false,
  val emotionPrefix: String = "",
  val wordCount: Int = 0,
)

data class AudioFilterSettings(
  val speechMode: SpeechMode = SpeechMode.HINGLISH,
  val noiseGateDb: Float = -42f,
  val roadRumbleFilterEnabled: Boolean = true,
  val hardwareNoiseSuppressorEnabled: Boolean = true,
  val silencePauseThresholdMs: Long = 1300L,
  val autoBreathTagEnabled: Boolean = true,
)

data class RecordingSummary(
  val id: Long,
  val title: String,
  val createdAtMs: Long,
  val durationMs: Long,
  val wordCount: Int,
  val averageWpm: Int,
  val speechMode: SpeechMode,
  val audioFilePath: String,
  val timestampedPreview: String,
  val parawiseScript: String,
  val segments: List<TranscriptSegment>,
)

sealed interface ModelSetupState {
  data object Checking : ModelSetupState
  data class Unpacking(val progressPercent: Int, val label: String) : ModelSetupState
  data object Ready : ModelSetupState
  data class Error(val message: String) : ModelSetupState
}
