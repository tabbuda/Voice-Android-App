package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AudioFilterSettings
import com.example.data.model.SpeechMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.filterDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "bolscript_filter_prefs"
)

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val SPEECH_MODE = stringPreferencesKey("speech_mode")
    val NOISE_GATE_DB = floatPreferencesKey("noise_gate_db")
    val ROAD_FILTER = booleanPreferencesKey("road_rumble_filter")
    val HARDWARE_NS = booleanPreferencesKey("hardware_noise_suppressor")
    val SILENCE_THRESHOLD_MS = longPreferencesKey("silence_pause_ms")
    val AUTO_BREATH = booleanPreferencesKey("auto_breath_tag")
  }

  val filterSettings: Flow<AudioFilterSettings> = context.filterDataStore.data.map { prefs ->
    val modeName = prefs[Keys.SPEECH_MODE] ?: SpeechMode.HINGLISH.name
    val mode = runCatching { SpeechMode.valueOf(modeName) }.getOrDefault(SpeechMode.HINGLISH)
    AudioFilterSettings(
      speechMode = mode,
      noiseGateDb = prefs[Keys.NOISE_GATE_DB] ?: -42f,
      roadRumbleFilterEnabled = prefs[Keys.ROAD_FILTER] ?: true,
      hardwareNoiseSuppressorEnabled = prefs[Keys.HARDWARE_NS] ?: true,
      silencePauseThresholdMs = prefs[Keys.SILENCE_THRESHOLD_MS] ?: 1300L,
      autoBreathTagEnabled = prefs[Keys.AUTO_BREATH] ?: true,
    )
  }

  suspend fun updateSpeechMode(mode: SpeechMode) {
    context.filterDataStore.edit { it[Keys.SPEECH_MODE] = mode.name }
  }

  suspend fun updateNoiseGateDb(db: Float) {
    context.filterDataStore.edit { it[Keys.NOISE_GATE_DB] = db.coerceIn(-60f, -15f) }
  }

  suspend fun updateRoadFilter(enabled: Boolean) {
    context.filterDataStore.edit { it[Keys.ROAD_FILTER] = enabled }
  }

  suspend fun updateHardwareNoiseSuppressor(enabled: Boolean) {
    context.filterDataStore.edit { it[Keys.HARDWARE_NS] = enabled }
  }

  suspend fun updateSilenceThresholdMs(ms: Long) {
    context.filterDataStore.edit { it[Keys.SILENCE_THRESHOLD_MS] = ms.coerceIn(700L, 3500L) }
  }

  suspend fun updateAutoBreath(enabled: Boolean) {
    context.filterDataStore.edit { it[Keys.AUTO_BREATH] = enabled }
  }
}
