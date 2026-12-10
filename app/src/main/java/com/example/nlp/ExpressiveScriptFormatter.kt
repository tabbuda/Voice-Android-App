package com.example.nlp

import com.example.data.model.TranscriptSegment
import java.util.Locale

data class TtsSpeechChunk(
  val text: String,
  val nativeHintText: String?,
  val pauseAfterMs: Long,
)

object ExpressiveScriptFormatter {

  fun formatTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
  }

  /**
   * Builds View 1: Timestamped Script lines with exact [MM:SS] markers and silence annotations.
   */
  fun formatTimestampedText(segments: List<TranscriptSegment>): String {
    if (segments.isEmpty()) return ""
    return buildString {
      segments.forEachIndexed { index, seg ->
        if (seg.silenceBeforeMs >= 1500L && index > 0) {
          val sec = String.format(Locale.US, "%.1f", seg.silenceBeforeMs / 1000.0)
          appendLine("... [Silence ${sec}s]")
        }
        val tag = if (seg.emotionPrefix.isNotBlank()) "${seg.emotionPrefix} " else ""
        appendLine("[${formatTimestamp(seg.startMs)}] $tag${seg.hinglishText}")
      }
    }.trim()
  }

  /**
   * Builds View 2: Parawise Expressive Script in natural Hinglish with:
   * - `...` for short natural pause (600ms - 1499ms)
   * - Proportional dots up to `.............` for longer silence (1500ms+)
   * - `<breath>` before deep/new paragraphs after breath or long pause
   * - `—` for emotional hesitation
   * - `<laugh>` / `<gasp>` where marked
   */
  fun formatParawiseExpressive(segments: List<TranscriptSegment>): String {
    if (segments.isEmpty()) return ""

    val paragraphs = mutableListOf<String>()
    val currentPara = StringBuilder()

    segments.forEachIndexed { index, seg ->
      val text = seg.hinglishText.trim()
      if (text.isEmpty()) return@forEachIndexed

      val silenceMs = seg.silenceBeforeMs
      val startsNewParagraph = index == 0 || silenceMs >= 2400L || seg.emotionPrefix == "<breath>"

      if (index > 0 && startsNewParagraph && currentPara.isNotEmpty()) {
        // Append trailing silence dots at end of previous paragraph if long silence happened
        if (silenceMs >= 2400L) {
          currentPara.append(" ").append(silenceToDots(silenceMs))
        }
        paragraphs.add(currentPara.toString().trim())
        currentPara.clear()
      }

      if (currentPara.isEmpty()) {
        if (seg.emotionPrefix.isNotBlank()) {
          currentPara.append(seg.emotionPrefix).append(" ")
        } else if (seg.detectedBreathBefore) {
          currentPara.append("<breath> ")
        }
        currentPara.append(text)
      } else {
        when {
          seg.emotionPrefix.isNotBlank() -> {
            currentPara.append(" ").append(seg.emotionPrefix).append(" ").append(text)
          }
          seg.detectedHesitation -> {
            currentPara.append(" — ").append(text.replaceFirstChar { it.lowercase() })
          }
          silenceMs >= 650L -> {
            val dots = silenceToDots(silenceMs)
            currentPara.append(dots).append(" ").append(text)
          }
          else -> {
            currentPara.append(" ").append(text)
          }
        }
      }
    }

    if (currentPara.isNotEmpty()) {
      paragraphs.add(currentPara.toString().trim())
    }

    return paragraphs.joinToString("\n\n")
  }

  fun silenceToDots(silenceMs: Long): String {
    return when {
      silenceMs < 650L -> ""
      silenceMs < 1400L -> "..."
      silenceMs < 2200L -> "......"
      silenceMs < 3200L -> "........."
      else -> "............."
    }
  }

  /**
   * Parses Parawise Expressive Script for TTS Preview:
   * - Strips `<breath>`, `<laugh>`, `<gasp>` so TTS doesn't pronounce tags literally
   * - Converts `...` / `.............` / `—` into real timed silence gaps
   */
  fun buildTtsChunks(
    parawiseScript: String,
    segments: List<TranscriptSegment>,
  ): List<TtsSpeechChunk> {
    val cleaned = parawiseScript
      .replace("<breath>", " ")
      .replace("<laugh>", " ")
      .replace("<gasp>", " ")
      .trim()

    if (cleaned.isEmpty()) return emptyList()

    // Tokenize around dot runs (3+ dots), em-dash, or newlines
    val delimiterRegex = Regex("(\\.{3,}|—|\\n+)")
    val chunks = mutableListOf<TtsSpeechChunk>()
    var lastIndex = 0

    for (match in delimiterRegex.findAll(cleaned)) {
      val part = cleaned.substring(lastIndex, match.range.first).trim()
      val delim = match.value
      val pauseMs = when {
        delim.contains('\n') -> 850L
        delim == "—" -> 300L
        delim.length >= 10 -> 1500L
        delim.length >= 6 -> 900L
        else -> 450L
      }
      if (part.isNotEmpty()) {
        val nativeHint = findMatchingNativeHint(part, segments)
        chunks.add(TtsSpeechChunk(text = part, nativeHintText = nativeHint, pauseAfterMs = pauseMs))
      } else if (chunks.isNotEmpty()) {
        val prev = chunks.removeAt(chunks.lastIndex)
        chunks.add(prev.copy(pauseAfterMs = (prev.pauseAfterMs + pauseMs).coerceAtMost(2500L)))
      }
      lastIndex = match.range.last + 1
    }

    val tail = cleaned.substring(lastIndex).trim()
    if (tail.isNotEmpty()) {
      val nativeHint = findMatchingNativeHint(tail, segments)
      chunks.add(TtsSpeechChunk(text = tail, nativeHintText = nativeHint, pauseAfterMs = 0L))
    }

    return chunks
  }

  private fun findMatchingNativeHint(
    hinglishSnippet: String,
    segments: List<TranscriptSegment>,
  ): String? {
    val normalizedSnippet = hinglishSnippet.lowercase().trim()
    val exact = segments.firstOrNull {
      it.hinglishText.lowercase().trim() == normalizedSnippet && it.nativeText.isNotBlank()
    }
    return exact?.nativeText
  }
}
