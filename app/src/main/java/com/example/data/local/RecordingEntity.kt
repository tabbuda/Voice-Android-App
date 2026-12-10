package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val createdAtMs: Long,
  val durationMs: Long,
  val wordCount: Int,
  val averageWpm: Int,
  val speechMode: String,
  val audioFilePath: String,
  val segmentsJson: String,
  val parawiseScript: String,
)
