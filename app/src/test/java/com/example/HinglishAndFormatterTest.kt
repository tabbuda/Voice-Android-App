package com.example

import com.example.data.model.TranscriptSegment
import com.example.nlp.ExpressiveScriptFormatter
import com.example.nlp.HinglishTransliterator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HinglishAndFormatterTest {

  @Test
  fun transliteratesNaturalHinglishSentence() {
    val result = HinglishTransliterator.toHinglish("कल मैं ऑफिस गया था")
    assertEquals("Kal main office gaya tha", result)
  }

  @Test
  fun transliteratesCreatorTechLoanwordsAndSchwaDeletion() {
    val result = HinglishTransliterator.toHinglish("दोस्तों आज यूट्यूब वीडियो बनाना और एडिट करना सीखते हैं")
    assertTrue("Expected loanwords in: $result", result.contains("Doston aaj YouTube video", ignoreCase = true))
    assertTrue("Expected banaana in: $result", result.contains("banaana"))
    assertTrue("Expected karna in: $result", result.contains("karna"))
  }

  @Test
  fun formatsParawiseExpressiveWithSilenceDotsAndEmotionTags() {
    val segments = listOf(
      TranscriptSegment(
        id = 1L,
        startMs = 0L,
        endMs = 2000L,
        hinglishText = "Yaar",
        nativeText = "यार",
        silenceBeforeMs = 0L,
        detectedBreathBefore = true,
        wordCount = 1,
      ),
      TranscriptSegment(
        id = 2L,
        startMs = 2900L,
        endMs = 5200L,
        hinglishText = "kal main office gaya tha",
        nativeText = "कल मैं ऑफिस गया था",
        silenceBeforeMs = 900L,
        wordCount = 5,
      ),
      TranscriptSegment(
        id = 3L,
        startMs = 9000L,
        endMs = 11500L,
        hinglishText = "par dil bilkul nahi laga",
        nativeText = "पर दिल बिल्कुल नहीं लगा",
        silenceBeforeMs = 3800L,
        detectedBreathBefore = true,
        wordCount = 5,
      ),
    )

    val parawise = ExpressiveScriptFormatter.formatParawiseExpressive(segments)
    assertTrue(parawise.startsWith("<breath> Yaar... kal main office gaya tha ............."))
    assertTrue(parawise.contains("<breath> par dil bilkul nahi laga"))

    val ttsChunks = ExpressiveScriptFormatter.buildTtsChunks(parawise, segments)
    assertTrue(ttsChunks.isNotEmpty())
    assertFalse(ttsChunks.any { it.text.contains("<breath>") })
    assertTrue(ttsChunks.any { it.pauseAfterMs >= 1500L })
  }
}
