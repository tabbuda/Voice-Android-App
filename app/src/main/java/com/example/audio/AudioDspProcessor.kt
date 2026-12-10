package com.example.audio

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Lightweight real-time DSP processor for noisy roadside environments:
 * 1) 1st-order High-Pass Filter (~100 Hz @ 16kHz) to attenuate traffic/engine rumble.
 * 2) Smooth Noise Gate with hangover and attack/release to suppress road hiss during pauses.
 * 3) RMS dB metering for visual calibration and breath/silence detection.
 */
class AudioDspProcessor {
  private var prevInput = 0f
  private var prevOutput = 0f
  private var gateGain = 1f
  private var hangoverFrames = 0

  // 16kHz, ~100Hz cutoff -> RC = 1 / (2 * pi * 100) = 0.00159, dt = 1/16000 -> alpha ~= 0.962
  private val hpAlpha = 0.962f

  fun reset() {
    prevInput = 0f
    prevOutput = 0f
    gateGain = 1f
    hangoverFrames = 0
  }

  data class FrameMetrics(
    val dbLevel: Float,
    val normalizedLevel: Float,
    val isAboveGate: Boolean,
  )

  fun processFrame(
    samples: ShortArray,
    length: Int,
    highPassEnabled: Boolean,
    noiseGateDb: Float,
  ): FrameMetrics {
    if (length <= 0) return FrameMetrics(-80f, 0f, false)

    // Step 1: High-Pass Filter to reduce low-frequency road/vehicle rumble
    val filtered = FloatArray(length)
    var sumSquares = 0.0

    for (i in 0 until length) {
      val raw = samples[i].toFloat()
      val y = if (highPassEnabled) {
        val out = hpAlpha * (prevOutput + raw - prevInput)
        prevInput = raw
        prevOutput = out
        out
      } else {
        raw
      }
      filtered[i] = y
      sumSquares += (y * y).toDouble()
    }

    val rms = sqrt(sumSquares / length.toDouble()).toFloat().coerceAtLeast(1f)
    val db = (20f * log10(rms / 32768f)).coerceIn(-80f, 0f)
    val normalized = ((db + 65f) / 60f).coerceIn(0f, 1f)

    // Step 2: Smooth Noise Gate
    val isVoice = db >= noiseGateDb
    if (isVoice) {
      hangoverFrames = 5 // ~160ms hangover at ~32ms frames so trailing syllables aren't clipped
    } else if (hangoverFrames > 0) {
      hangoverFrames--
    }

    val targetGain = if (isVoice || hangoverFrames > 0) 1f else 0.07f
    val smoothing = if (targetGain > gateGain) 0.45f else 0.14f
    gateGain += (targetGain - gateGain) * smoothing

    for (i in 0 until length) {
      val scaled = (filtered[i] * gateGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
      samples[i] = scaled.toShort()
    }

    return FrameMetrics(
      dbLevel = db,
      normalizedLevel = normalized,
      isAboveGate = isVoice || abs(db - noiseGateDb) < 1.5f && hangoverFrames > 0,
    )
  }
}
