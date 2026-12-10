package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
  @Query("SELECT * FROM recordings ORDER BY createdAtMs DESC")
  fun observeAll(): Flow<List<RecordingEntity>>

  @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
  fun observeById(id: Long): Flow<RecordingEntity?>

  @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): RecordingEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: RecordingEntity): Long

  @Update
  suspend fun update(entity: RecordingEntity)

  @Query("DELETE FROM recordings WHERE id = :id")
  suspend fun deleteById(id: Long)
}
