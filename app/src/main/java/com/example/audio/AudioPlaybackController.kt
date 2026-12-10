package com.example.audio

import android.media.MediaPlayer
import android.media.PlaybackParams
import com.example.data.model.TranscriptSegment
import java.io.File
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

data class AudioPlaybackState(
  val loadedFilePath: String? = null,
  val isPlaying: Boolean = false,
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val skipSilence: Boolean = false,
  val activeSegmentIndex: Int = -1,
)

class AudioPlaybackController {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var mediaPlayer: MediaPlayer? = null
  private var tickerJob: Job? = null
  private var activeSegments: List<TranscriptSegment> = emptyList()

  private val _state = MutableStateFlow(AudioPlaybackState())
  val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

  fun loadRecording(audioFilePath: String, segments: List<TranscriptSegment>, fallbackDurationMs: Long) {
    activeSegments = segments
    if (_state.value.loadedFilePath == audioFilePath && mediaPlayer != null) {
      updateActiveSegment(_state.value.currentPositionMs)
      return
    }
    stopAndRelease()

    val file = File(audioFilePath)
    if (!file.exists()) {
      _state.value = AudioPlaybackState(loadedFilePath = audioFilePath, durationMs = fallbackDurationMs)
      return
    }

    runCatching {
      val mp = MediaPlayer().apply {
        setDataSource(file.absolutePath)
        prepare()
        setOnCompletionListener {
          tickerJob?.cancel()
          _state.update {
            it.copy(isPlaying = false, currentPositionMs = it.durationMs, activeSegmentIndex = -1)
          }
        }
      }
      mediaPlayer = mp
      val dur = mp.duration.toLong().coerceAtLeast(fallbackDurationMs)
      _state.value = AudioPlaybackState(
        loadedFilePath = audioFilePath,
        durationMs = dur,
        playbackSpeed = _state.value.playbackSpeed,
        skipSilence = _state.value.skipSilence,
      )
    }
  }

  fun togglePlayPause() {
    val mp = mediaPlayer ?: return
    if (mp.isPlaying) {
      mp.pause()
      tickerJob?.cancel()
      _state.update { it.copy(isPlaying = false) }
    } else {
      applyPlaybackSpeed(mp, _state.value.playbackSpeed)
      mp.start()
      _state.update { it.copy(isPlaying = true) }
      startTicker()
    }
  }

  fun seekToMs(ms: Long, autoPlay: Boolean = false) {
    val mp = mediaPlayer ?: return
    val clamped = ms.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
    mp.seekTo(clamped.toInt())
    _state.update { it.copy(currentPositionMs = clamped) }
    updateActiveSegment(clamped)
    if (autoPlay && !mp.isPlaying) {
      applyPlaybackSpeed(mp, _state.value.playbackSpeed)
      mp.start()
      _state.update { it.copy(isPlaying = true) }
      startTicker()
    }
  }

  fun setPlaybackSpeed(speed: Float) {
    _state.update { it.copy(playbackSpeed = speed) }
    val mp = mediaPlayer ?: return
    if (mp.isPlaying) {
      applyPlaybackSpeed(mp, speed)
    }
  }

  fun toggleSkipSilence() {
    _state.update { it.copy(skipSilence = !it.skipSilence) }
  }

  private fun applyPlaybackSpeed(mp: MediaPlayer, speed: Float) {
    runCatching {
      val params = mp.playbackParams ?: PlaybackParams()
      params.speed = speed
      mp.playbackParams = params
    }
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob = scope.launch {
      while (isActive) {
        val mp = mediaPlayer ?: break
        if (!mp.isPlaying) break
        val pos = mp.currentPosition.toLong()

        // Skip Silence across gaps > 1100ms when enabled
        if (_state.value.skipSilence && activeSegments.isNotEmpty()) {
          val jumpTarget = findSkipSilenceTarget(pos)
          if (jumpTarget != null) {
            mp.seekTo(jumpTarget.toInt())
            _state.update { it.copy(currentPositionMs = jumpTarget) }
            updateActiveSegment(jumpTarget)
            delay(70L)
            continue
          }
        }

        _state.update { it.copy(currentPositionMs = pos) }
        updateActiveSegment(pos)
        delay(65L)
      }
    }
  }

  private fun findSkipSilenceTarget(posMs: Long): Long? {
    val first = activeSegments.firstOrNull() ?: return null
    if (first.startMs > 1200L && posMs < first.startMs - 300L) {
      return (first.startMs - 150L).coerceAtLeast(0L)
    }
    for (i in 0 until activeSegments.size - 1) {
      val curr = activeSegments[i]
      val next = activeSegments[i + 1]
      val gap = next.startMs - curr.endMs
      if (gap > 1150L && posMs in (curr.endMs + 250L)..(next.startMs - 250L)) {
        return (next.startMs - 150L).coerceAtLeast(curr.endMs)
      }
    }
    return null
  }

  private fun updateActiveSegment(posMs: Long) {
    val idx = activeSegments.indexOfFirst { posMs in it.startMs..(it.endMs + 350L) }
    _state.update { it.copy(activeSegmentIndex = idx) }
  }

  fun stopAndRelease() {
    tickerJob?.cancel()
    runCatching {
      if (mediaPlayer?.isPlaying == true) mediaPlayer?.stop()
      mediaPlayer?.release()
    }
    mediaPlayer = null
    _state.update { it.copy(isPlaying = false, currentPositionMs = 0L, activeSegmentIndex = -1) }
  }
}
