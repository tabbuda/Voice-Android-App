package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlaybackController
import com.example.audio.AudioPlaybackState
import com.example.audio.LiveRecorderState
import com.example.audio.OfflineSpeechRecorder
import com.example.audio.ScriptTtsPreviewer
import com.example.audio.TtsPreviewState
import com.example.audio.VoskModelManager
import com.example.data.RecordingRepository
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AudioFilterSettings
import com.example.data.model.EmotionTag
import com.example.data.model.ModelSetupState
import com.example.data.model.RecordingSummary
import com.example.data.model.SpeechMode
import com.example.data.model.TranscriptSegment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BolScriptViewModel(application: Application) : AndroidViewModel(application) {

  private val db = AppDatabase.getInstance(application)
  private val repository = RecordingRepository(db.recordingDao())
  private val prefs = UserPreferencesRepository(application)
  private val modelManager = VoskModelManager(application)
  private val speechRecorder = OfflineSpeechRecorder(application, modelManager)
  private val playbackController = AudioPlaybackController()
  private val ttsPreviewer = ScriptTtsPreviewer(application)

  val modelSetupState: StateFlow<ModelSetupState> = modelManager.setupState

  val filterSettings: StateFlow<AudioFilterSettings> = prefs.filterSettings.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = AudioFilterSettings(),
  )

  val recorderState: StateFlow<LiveRecorderState> = speechRecorder.state

  val recordings: StateFlow<List<RecordingSummary>> = repository.recordings.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val playbackState: StateFlow<AudioPlaybackState> = playbackController.state
  val ttsState: StateFlow<TtsPreviewState> = ttsPreviewer.state

  init {
    viewModelScope.launch {
      modelManager.ensureModelsUnpacked()
    }
    viewModelScope.launch {
      prefs.filterSettings.collect { settings ->
        speechRecorder.updateFilterSettings(settings)
      }
    }
  }

  fun retryModelSetup() {
    viewModelScope.launch {
      modelManager.ensureModelsUnpacked()
    }
  }

  fun observeRecording(id: Long): Flow<RecordingSummary?> = repository.observeRecording(id)

  fun startRecording() {
    playbackController.stopAndRelease()
    ttsPreviewer.stop()
    speechRecorder.startRecording(filterSettings.value)
  }

  fun togglePauseRecording() {
    speechRecorder.togglePause()
  }

  fun queueLiveEmotionTag(tag: EmotionTag) {
    speechRecorder.queueEmotionTag(tag)
  }

  fun stopAndSaveRecording(onSaved: (Long) -> Unit) {
    viewModelScope.launch {
      val result = speechRecorder.stopAndSave()
      if (result != null) {
        val id = repository.saveNewRecording(
          audioFilePath = result.audioFile.absolutePath,
          durationMs = result.durationMs,
          segments = result.segments,
          averageWpm = result.averageWpm,
          speechMode = result.speechMode,
        )
        onSaved(id)
      }
    }
  }

  // Filter settings updates
  fun setSpeechMode(mode: SpeechMode) {
    viewModelScope.launch { prefs.updateSpeechMode(mode) }
  }

  fun setNoiseGateDb(db: Float) {
    viewModelScope.launch { prefs.updateNoiseGateDb(db) }
  }

  fun setRoadFilterEnabled(enabled: Boolean) {
    viewModelScope.launch { prefs.updateRoadFilter(enabled) }
  }

  fun setHardwareNoiseSuppressor(enabled: Boolean) {
    viewModelScope.launch { prefs.updateHardwareNoiseSuppressor(enabled) }
  }

  fun setSilenceThresholdMs(ms: Long) {
    viewModelScope.launch { prefs.updateSilenceThresholdMs(ms) }
  }

  fun setAutoBreathEnabled(enabled: Boolean) {
    viewModelScope.launch { prefs.updateAutoBreath(enabled) }
  }

  // Playback & TTS Preview
  fun loadAudioForDetail(summary: RecordingSummary) {
    playbackController.loadRecording(
      audioFilePath = summary.audioFilePath,
      segments = summary.segments,
      fallbackDurationMs = summary.durationMs,
    )
  }

  fun togglePlayPause() = playbackController.togglePlayPause()

  fun seekAudioTo(ms: Long, autoPlay: Boolean = false) = playbackController.seekToMs(ms, autoPlay)

  fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)

  fun toggleSkipSilence() = playbackController.toggleSkipSilence()

  fun stopPlayback() = playbackController.stopAndRelease()

  fun toggleTtsPreview(parawiseScript: String, segments: List<TranscriptSegment>) {
    playbackController.stopAndRelease()
    ttsPreviewer.previewScript(parawiseScript, segments)
  }

  fun setTtsRate(rate: Float) = ttsPreviewer.setSpeechRate(rate)

  fun stopTts() = ttsPreviewer.stop()

  // Script editing
  fun updateTitle(id: Long, newTitle: String) {
    viewModelScope.launch { repository.updateTitle(id, newTitle) }
  }

  fun updateParawiseScript(id: Long, script: String) {
    viewModelScope.launch { repository.updateParawiseScript(id, script) }
  }

  fun updateSingleSegmentText(id: Long, segmentId: Long, newHinglishText: String, currentSegments: List<TranscriptSegment>) {
    viewModelScope.launch {
      val updated = currentSegments.map { seg ->
        if (seg.id == segmentId) seg.copy(hinglishText = newHinglishText.trim()) else seg
      }
      repository.updateSegments(id, updated)
    }
  }

  fun regenerateParawiseFromSegments(id: Long) {
    viewModelScope.launch { repository.regenerateParawiseFromSegments(id) }
  }

  fun deleteRecording(id: Long) {
    viewModelScope.launch {
      playbackController.stopAndRelease()
      ttsPreviewer.stop()
      repository.deleteRecording(id)
    }
  }

  override fun onCleared() {
    super.onCleared()
    speechRecorder.release()
    playbackController.stopAndRelease()
    ttsPreviewer.shutdown()
    modelManager.releaseAll()
  }

  class Factory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return BolScriptViewModel(application) as T
    }
  }
}
