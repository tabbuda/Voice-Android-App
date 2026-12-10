package com.example.data

import com.example.data.local.RecordingDao
import com.example.data.local.RecordingEntity
import com.example.data.model.RecordingSummary
import com.example.data.model.SpeechMode
import com.example.data.model.TranscriptSegment
import com.example.nlp.ExpressiveScriptFormatter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RecordingRepository(private val dao: RecordingDao) {

  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val segmentListType = Types.newParameterizedType(
    List::class.java,
    TranscriptSegment::class.java,
  )
  private val segmentsAdapter = moshi.adapter<List<TranscriptSegment>>(segmentListType)

  val recordings: Flow<List<RecordingSummary>> = dao.observeAll().map { entities ->
    entities.map { it.toSummary() }
  }

  fun observeRecording(id: Long): Flow<RecordingSummary?> {
    return dao.observeById(id).map { it?.toSummary() }
  }

  suspend fun saveNewRecording(
    audioFilePath: String,
    durationMs: Long,
    segments: List<TranscriptSegment>,
    averageWpm: Int,
    speechMode: SpeechMode,
  ): Long = withContext(Dispatchers.IO) {
    val now = System.currentTimeMillis()
    val defaultTitle = buildDefaultTitle(segments, now)
    val parawise = ExpressiveScriptFormatter.formatParawiseExpressive(segments)
    val totalWords = segments.sumOf { it.wordCount }
    val json = segmentsAdapter.toJson(segments)

    val entity = RecordingEntity(
      title = defaultTitle,
      createdAtMs = now,
      durationMs = durationMs,
      wordCount = totalWords,
      averageWpm = averageWpm,
      speechMode = speechMode.name,
      audioFilePath = audioFilePath,
      segmentsJson = json,
      parawiseScript = parawise,
    )
    dao.insert(entity)
  }

  suspend fun updateTitle(id: Long, newTitle: String) = withContext(Dispatchers.IO) {
    val existing = dao.getById(id) ?: return@withContext
    dao.update(existing.copy(title = newTitle.trim().ifEmpty { existing.title }))
  }

  suspend fun updateParawiseScript(id: Long, newScript: String) = withContext(Dispatchers.IO) {
    val existing = dao.getById(id) ?: return@withContext
    dao.update(existing.copy(parawiseScript = newScript))
  }

  suspend fun updateSegments(id: Long, segments: List<TranscriptSegment>) = withContext(Dispatchers.IO) {
    val existing = dao.getById(id) ?: return@withContext
    val json = segmentsAdapter.toJson(segments)
    val wordCount = segments.sumOf { seg ->
      seg.hinglishText.split(Regex("\\s+")).count { it.isNotBlank() }
    }
    dao.update(
      existing.copy(
        segmentsJson = json,
        wordCount = wordCount,
      )
    )
  }

  suspend fun regenerateParawiseFromSegments(id: Long) = withContext(Dispatchers.IO) {
    val existing = dao.getById(id) ?: return@withContext
    val segments = parseSegments(existing.segmentsJson)
    val parawise = ExpressiveScriptFormatter.formatParawiseExpressive(segments)
    dao.update(existing.copy(parawiseScript = parawise))
  }

  suspend fun deleteRecording(id: Long) = withContext(Dispatchers.IO) {
    val existing = dao.getById(id)
    if (existing != null) {
      runCatching { File(existing.audioFilePath).delete() }
    }
    dao.deleteById(id)
  }

  private fun buildDefaultTitle(segments: List<TranscriptSegment>, createdAtMs: Long): String {
    val firstWords = segments.firstOrNull()?.hinglishText
      ?.split(Regex("\\s+"))
      ?.take(5)
      ?.joinToString(" ")
      ?.trim()
    if (!firstWords.isNullOrBlank()) {
      return if (firstWords.length > 34) firstWords.take(34) + "..." else firstWords
    }
    val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    return "Studio Take ${fmt.format(Date(createdAtMs))}"
  }

  private fun parseSegments(json: String): List<TranscriptSegment> {
    if (json.isBlank()) return emptyList()
    return runCatching { segmentsAdapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
  }

  private fun RecordingEntity.toSummary(): RecordingSummary {
    val segments = parseSegments(segmentsJson)
    val mode = runCatching { SpeechMode.valueOf(speechMode) }.getOrDefault(SpeechMode.HINGLISH)
    val preview = ExpressiveScriptFormatter.formatTimestampedText(segments)
    return RecordingSummary(
      id = id,
      title = title,
      createdAtMs = createdAtMs,
      durationMs = durationMs,
      wordCount = wordCount,
      averageWpm = averageWpm,
      speechMode = mode,
      audioFilePath = audioFilePath,
      timestampedPreview = preview,
      parawiseScript = parawiseScript,
      segments = segments,
    )
  }
}
