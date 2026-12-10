package com.example.audio

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile

/**
 * Streams 16kHz, 16-bit, Mono PCM audio to disk and finalizes the RIFF/WAVE header on close.
 */
class WavFileWriter(
  private val outputFile: File,
  private val sampleRate: Int = 16000,
  private val channels: Int = 1,
  private val bitsPerSample: Int = 16,
) {
  private var stream: BufferedOutputStream? = null
  private var totalAudioBytes: Long = 0L

  fun open() {
    outputFile.parentFile?.mkdirs()
    val fos = FileOutputStream(outputFile)
    stream = BufferedOutputStream(fos, 16384)
    totalAudioBytes = 0L
    // Write 44-byte placeholder WAV header
    stream?.write(ByteArray(44))
    stream?.flush()
  }

  fun writeShorts(samples: ShortArray, length: Int) {
    val out = stream ?: return
    val byteBuffer = ByteArray(length * 2)
    var bi = 0
    for (i in 0 until length) {
      val s = samples[i].toInt()
      byteBuffer[bi++] = (s and 0xFF).toByte()
      byteBuffer[bi++] = ((s shr 8) and 0xFF).toByte()
    }
    out.write(byteBuffer)
    totalAudioBytes += byteBuffer.size
  }

  fun close() {
    runCatching {
      stream?.flush()
      stream?.close()
    }
    stream = null
    patchWavHeader()
  }

  private fun patchWavHeader() {
    if (!outputFile.exists()) return
    val byteRate = sampleRate * channels * bitsPerSample / 8
    val blockAlign = (channels * bitsPerSample / 8).toShort()
    val totalDataLen = totalAudioBytes + 36

    RandomAccessFile(outputFile, "rw").use { raf ->
      raf.seek(0)
      val header = ByteArray(44)
      // RIFF chunk descriptor
      header[0] = 'R'.code.toByte()
      header[1] = 'I'.code.toByte()
      header[2] = 'F'.code.toByte()
      header[3] = 'F'.code.toByte()
      writeIntLE(header, 4, totalDataLen.toInt())
      header[8] = 'W'.code.toByte()
      header[9] = 'A'.code.toByte()
      header[10] = 'V'.code.toByte()
      header[11] = 'E'.code.toByte()

      // fmt sub-chunk
      header[12] = 'f'.code.toByte()
      header[13] = 'm'.code.toByte()
      header[14] = 't'.code.toByte()
      header[15] = ' '.code.toByte()
      writeIntLE(header, 16, 16) // Subchunk1Size for PCM
      writeShortLE(header, 20, 1) // AudioFormat = 1 (PCM)
      writeShortLE(header, 22, channels.toShort())
      writeIntLE(header, 24, sampleRate)
      writeIntLE(header, 28, byteRate)
      writeShortLE(header, 32, blockAlign)
      writeShortLE(header, 34, bitsPerSample.toShort())

      // data sub-chunk
      header[36] = 'd'.code.toByte()
      header[37] = 'a'.code.toByte()
      header[38] = 't'.code.toByte()
      header[39] = 'a'.code.toByte()
      writeIntLE(header, 40, totalAudioBytes.toInt())

      raf.write(header)
    }
  }

  private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
    buf[offset] = (value and 0xFF).toByte()
    buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
    buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
    buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
  }

  private fun writeShortLE(buf: ByteArray, offset: Int, value: Short) {
    val v = value.toInt()
    buf[offset] = (v and 0xFF).toByte()
    buf[offset + 1] = ((v shr 8) and 0xFF).toByte()
  }
}
