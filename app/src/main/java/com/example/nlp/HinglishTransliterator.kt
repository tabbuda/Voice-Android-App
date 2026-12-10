package com.example.nlp

/**
 * Offline deterministic Devanagari-to-Roman-Hinglish transliterator with a creator/YouTube
 * English loanword dictionary so spoken Hindi + common English tech/daily words become natural
 * Hinglish like "Kal main office gaya tha".
 */
object HinglishTransliterator {

  private val loanwordDictionary = mapOf(
    // Pronouns, particles & natural Hinglish words
    "मैं" to "main",
    "में" to "mein",
    "मे" to "me",
    "हूँ" to "hoon",
    "हूं" to "hoon",
    "है" to "hai",
    "हैं" to "hain",
    "था" to "tha",
    "थी" to "thi",
    "थे" to "the",
    "थीं" to "theen",
    "कल" to "kal",
    "आज" to "aaj",
    "अब" to "ab",
    "अभी" to "abhi",
    "यहाँ" to "yahan",
    "वहाँ" to "wahan",
    "कहाँ" to "kahan",
    "जहाँ" to "jahan",
    "नहीं" to "nahi",
    "नही" to "nahi",
    "हाँ" to "haan",
    "हां" to "haan",
    "क्या" to "kya",
    "क्यों" to "kyun",
    "क्योंकि" to "kyunki",
    "कैसे" to "kaise",
    "कैसा" to "kaisa",
    "कैसी" to "kaisi",
    "कब" to "kab",
    "जब" to "jab",
    "तब" to "tab",
    "अगर" to "agar",
    "मगर" to "magar",
    "लेकिन" to "lekin",
    "सिर्फ" to "sirf",
    "बस" to "bas",
    "बहुत" to "bahut",
    "ज्यादा" to "zyada",
    "ज़्यादा" to "zyada",
    "कम" to "kam",
    "अच्छा" to "accha",
    "अच्छे" to "acche",
    "अच्छी" to "acchi",
    "बुरा" to "bura",
    "सही" to "sahi",
    "गलत" to "galat",
    "गया" to "gaya",
    "गयी" to "gayi",
    "गई" to "gayi",
    "गये" to "gaye",
    "गए" to "gaye",
    "आया" to "aaya",
    "आयी" to "aayi",
    "आये" to "aaye",
    "करना" to "karna",
    "करते" to "karte",
    "करता" to "karta",
    "करती" to "karti",
    "किया" to "kiya",
    "करो" to "karo",
    "रहा" to "raha",
    "रही" to "rahi",
    "रहे" to "rahe",
    "होता" to "hota",
    "होती" to "hoti",
    "होते" to "hote",
    "होगा" to "hoga",
    "होगी" to "hogi",
    "हुआ" to "hua",
    "हुई" to "hui",
    "हुए" to "hue",
    "हम" to "hum",
    "हमारा" to "hamara",
    "हमारी" to "hamari",
    "तुम" to "tum",
    "तुम्हारा" to "tumhara",
    "आप" to "aap",
    "आपका" to "aapka",
    "आपकी" to "aapki",
    "वो" to "wo",
    "वह" to "wo",
    "यह" to "ye",
    "ये" to "ye",
    "इस" to "is",
    "उस" to "us",
    "इन" to "in",
    "उन" to "un",
    "कोई" to "koi",
    "कुछ" to "kuch",
    "सब" to "sab",
    "सभी" to "sabhi",
    "और" to "aur",
    "या" to "ya",
    "तो" to "toh",
    "भी" to "bhi",
    "ही" to "hi",
    "तक" to "tak",
    "पर" to "par",
    "से" to "se",
    "को" to "ko",
    "का" to "ka",
    "की" to "ki",
    "के" to "ke",
    "लिए" to "liye",
    "साथ" to "saath",
    "बाद" to "baad",
    "पहले" to "pehle",
    "दिल" to "dil",
    "दोस्त" to "dost",
    "दोस्तों" to "doston",
    "भाई" to "bhai",
    "यार" to "yaar",
    "ज़िंदगी" to "zindagi",
    "जिंदगी" to "zindagi",
    "दुनिया" to "duniya",
    "वक़्त" to "waqt",
    "वक्त" to "waqt",
    "समय" to "samay",
    "बात" to "baat",
    "बातें" to "baatein",
    "सोच" to "soch",
    "सपना" to "sapna",
    "मेहनत" to "mehnat",
    "ज़रूरी" to "zaroori",
    "जरूरी" to "zaroori",
    "शायद" to "shayad",
    "सच" to "sach",
    "झूठ" to "jhooth",
    "खुशी" to "khushi",
    "दर्द" to "dard",
    "अकेला" to "akela",
    "परेशान" to "pareshan",
    "हिम्मत" to "himmat",
    "भरोसा" to "bharosa",
    "प्यार" to "pyaar",
    "नमस्ते" to "namaste",
    "शुक्रिया" to "shukriya",
    "धन्यवाद" to "dhanyawad",

    // English daily & YouTube creator / tech words often written phonetically in Hindi ASR
    "ऑफिस" to "office",
    "ऑफ़िस" to "office",
    "वीडियो" to "video",
    "वीडियोज" to "videos",
    "यूट्यूब" to "YouTube",
    "चैनल" to "channel",
    "सब्सक्राइब" to "subscribe",
    "लाइक" to "like",
    "शेयर" to "share",
    "कमेंट" to "comment",
    "कमेंट्स" to "comments",
    "टॉपिक" to "topic",
    "ट्यूटोरियल" to "tutorial",
    "टुटोरियल" to "tutorial",
    "स्क्रिप्ट" to "script",
    "वॉइस" to "voice",
    "वॉयस" to "voice",
    "ऑडियो" to "audio",
    "माइक" to "mic",
    "माइक्रोफोन" to "microphone",
    "रिकॉर्ड" to "record",
    "रिकॉर्डिंग" to "recording",
    "स्क्रीन" to "screen",
    "मोबाइल" to "mobile",
    "फोन" to "phone",
    "फ़ोन" to "phone",
    "लैपटॉप" to "laptop",
    "कंप्यूटर" to "computer",
    "ऐप" to "app",
    "एप्प" to "app",
    "ऐप्स" to "apps",
    "वेबसाइट" to "website",
    "इंटरनेट" to "internet",
    "ऑफलाइन" to "offline",
    "ऑनलाइन" to "online",
    "डाउनलोड" to "download",
    "अपलोड" to "upload",
    "इंस्टॉल" to "install",
    "अपडेट" to "update",
    "सेटिंग" to "setting",
    "सेटिंग्स" to "settings",
    "बटन" to "button",
    "क्लिक" to "click",
    "टैप" to "tap",
    "ओपन" to "open",
    "फाइल" to "file",
    "फ़ाइल" to "file",
    "फोल्डर" to "folder",
    "एडिट" to "edit",
    "एक्सपोर्ट" to "export",
    "सेव" to "save",
    "डिलीट" to "delete",
    "कॉपी" to "copy",
    "पेस्ट" to "paste",
    "प्रोजेक्ट" to "project",
    "प्रॉब्लम" to "problem",
    "सलूशन" to "solution",
    "सॉल्यूशन" to "solution",
    "आइडिया" to "idea",
    "टिप्स" to "tips",
    "ट्रिक" to "trick",
    "ट्रिक्स" to "tricks",
    "स्टेप" to "step",
    "स्टेप्स" to "steps",
    "फीचर" to "feature",
    "फ़ीचर" to "feature",
    "फीचर्स" to "features",
    "इम्पोर्टेन्ट" to "important",
    "इंपोर्टेंट" to "important",
    "सिंपल" to "simple",
    "ईज़ी" to "easy",
    "इजी" to "easy",
    "फास्ट" to "fast",
    "स्लो" to "slow",
    "स्टार्ट" to "start",
    "स्टॉप" to "stop",
    "कंटिन्यू" to "continue",
    "पॉज़" to "pause",
    "प्ले" to "play",
    "रिज़ल्ट" to "result",
    "रिजल्ट" to "result",
    "एक्सपीरियंस" to "experience",
    "फोकस" to "focus",
    "मोटिवेशन" to "motivation",
    "करियर" to "career",
    "बिजनेस" to "business",
    "मार्केट" to "market",
    "ट्रैफिक" to "traffic",
    "रोड" to "road",
    "कंट्रोल" to "control",
    "क्वालिटी" to "quality",
    "फ्री" to "free",
    "मनी" to "money",
    "टाइम" to "time",
    "लाइफ" to "life",
    "फील" to "feel",
    "इमोशनल" to "emotional",
    "थैंक्यू" to "thank you",
    "थैंक्स" to "thanks",
    "सॉरी" to "sorry",
    "ओके" to "okay",
    "हेलो" to "hello",
    "हाय" to "hi",
    "फ्रेंड्स" to "friends",
    "गाइज़" to "guys",
    "गाइस" to "guys",
    "वेलकम" to "welcome",
    "नेक्स्ट" to "next",
    "लास्ट" to "last",
    "फर्स्ट" to "first",
    "सेकंड" to "second",
    "मिनट" to "minute",
    "घंटा" to "ghanta",
    "प्रैक्टिस" to "practice",
    "क्रिएटर" to "creator",
    "कैमरा" to "camera",
    "बैकग्राउंड" to "background",
    "साउंड" to "sound",
    "नॉइस" to "noise",
    "नॉइज़" to "noise",
    "साइलेंस" to "silence",
    "स्पीड" to "speed",
    "टूल" to "tool",
    "टेक्स्ट" to "text",
  )

  private val independentVowels = mapOf(
    'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee",
    'उ' to "u", 'ऊ' to "oo", 'ऋ' to "ri", 'ए' to "e",
    'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o",
  )

  private val consonants = mapOf(
    'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
    'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
    'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
    'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
    'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
    'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "w",
    'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
    '\u0958' to "q", '\u0959' to "kh", '\u095A' to "gh", '\u095B' to "z",
    '\u095C' to "d", '\u095D' to "dh", '\u095E' to "f",
  )

  private val matras = mapOf(
    'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
    'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
    'ॉ' to "o", 'ॅ' to "e"
  )

  private val digits = mapOf(
    '०' to "0", '१' to "1", '२' to "2", '३' to "3", '४' to "4",
    '५' to "5", '६' to "6", '७' to "7", '८' to "8", '९' to "9"
  )

  private const val VIRAMA = '्'
  private const val ANUSVARA = 'ं'
  private const val CHANDRABINDU = 'ँ'
  private const val VISARGA = 'ः'
  private const val NUKTA = '़'

  fun toHinglish(input: String, capitalizeFirst: Boolean = true): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""

    val tokens = trimmed.split(Regex("\\s+"))
    val converted = tokens.map { rawToken ->
      if (rawToken.any { it in '\u0900'..'\u097F' }) {
        transliterateWord(rawToken)
      } else {
        rawToken
      }
    }

    val joined = converted.joinToString(" ").replace(Regex("\\s+"), " ").trim()
    return if (capitalizeFirst && joined.isNotEmpty()) {
      joined.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    } else {
      joined
    }
  }

  private fun transliterateWord(word: String): String {
    // Strip leading/trailing punctuation while preserving dictionary match
    val leadingPunct = word.takeWhile { !it.isLetterOrDigit() && it !in '\u0900'..'\u097F' }
    val trailingPunct = word.takeLastWhile { !it.isLetterOrDigit() && it !in '\u0900'..'\u097F' }
    val core = word.substring(leadingPunct.length, word.length - trailingPunct.length)
    if (core.isEmpty()) return word

    loanwordDictionary[core]?.let { mapped ->
      return leadingPunct + mapped + trailingPunct
    }

    val sb = StringBuilder()
    var i = 0
    val len = core.length
    while (i < len) {
      val ch = core[i]

      if (digits.containsKey(ch)) {
        sb.append(digits[ch])
        i++
        continue
      }

      if (independentVowels.containsKey(ch)) {
        sb.append(independentVowels[ch])
        // Check anusvara / chandrabindu after vowel
        if (i + 1 < len && (core[i + 1] == ANUSVARA || core[i + 1] == CHANDRABINDU)) {
          sb.append("n")
          i++
        }
        i++
        continue
      }

      // Check consonant + optional nukta
      val baseConsonant: String?
      var consumed = 1
      if (i + 1 < len && core[i + 1] == NUKTA) {
        val nuktaKey = when (ch) {
          'क' -> "q"
          'ख' -> "kh"
          'ग' -> "gh"
          'ज' -> "z"
          'ड' -> "d"
          'ढ' -> "dh"
          'फ' -> "f"
          else -> consonants[ch]
        }
        baseConsonant = nuktaKey
        if (baseConsonant != null) consumed = 2
      } else {
        baseConsonant = consonants[ch]
      }

      if (baseConsonant != null) {
        sb.append(baseConsonant)
        i += consumed

        if (i < len) {
          val next = core[i]
          when {
            next == VIRAMA -> {
              // Suppress inherent 'a'
              i++
            }
            matras.containsKey(next) -> {
              val isWordFinalAa = next == 'ा' && i == len - 1 && sb.length >= 2
              sb.append(if (isWordFinalAa) "a" else matras[next])
              i++
            }
            next == ANUSVARA || next == CHANDRABINDU -> {
              sb.append("an")
              i++
            }
            next == VISARGA -> {
              sb.append("ah")
              i++
            }
            else -> {
              // Hindi medial schwa deletion: drop inherent 'a' before a consonant+matra when not word-initial
              val nextAfterConsonant = if (i + 1 < len && core[i + 1] == NUKTA) i + 2 else i + 1
              val nextConsonantHasMatra = consonants.containsKey(next) &&
                nextAfterConsonant < len &&
                matras.containsKey(core[nextAfterConsonant])
              val isInitialConsonant = sb.length == baseConsonant.length
              if (isInitialConsonant || !nextConsonantHasMatra) {
                sb.append("a")
              }
            }
          }
        }
        // Note: if i == len (word-final consonant with no matra), inherent schwa is dropped in Hindi!
        continue
      }

      when (ch) {
        ANUSVARA, CHANDRABINDU -> sb.append("n")
        VISARGA -> sb.append("h")
        '।' -> sb.append(".")
        else -> sb.append(ch)
      }
      i++
    }

    val result = sb.toString()
      .replace("aa", "aa")
      .replace("w", if (sb.startsWith("w")) "v" else "w")
    return leadingPunct + result + trailingPunct
  }
}
