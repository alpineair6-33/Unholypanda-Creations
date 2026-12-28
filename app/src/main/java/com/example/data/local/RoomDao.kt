package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Transaction
    @Query("SELECT * FROM room_sessions ORDER BY updatedAtMillis DESC")
    fun observeAllSessions(): Flow<List<RoomSessionWithSnapshots>>

    @Transaction
    @Query("SELECT * FROM room_sessions WHERE id = :sessionId")
    fun observeSessionById(sessionId: Long): Flow<RoomSessionWithSnapshots?>

    @Transaction
    @Query("SELECT * FROM room_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): RoomSessionWithSnapshots?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: RoomSessionEntity): Long

    @Update
    suspend fun updateSession(session: RoomSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshots(snapshots: List<RoomSnapshotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: RoomSnapshotEntity): Long

    @Query("DELETE FROM room_snapshots WHERE id = :snapshotId")
    suspend fun deleteSnapshotById(snapshotId: Long)

    @Query("DELETE FROM room_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    // Furniture layout persistence
    @Query("SELECT * FROM room_furniture WHERE sessionId = :sessionId ORDER BY id ASC")
    fun observeFurnitureForSession(sessionId: Long): Flow<List<RoomFurnitureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFurniture(item: RoomFurnitureEntity): Long

    @Update
    suspend fun updateFurniture(item: RoomFurnitureEntity)

    @Query("DELETE FROM room_furniture WHERE id = :id")
    suspend fun deleteFurnitureById(id: Long)

    @Query("DELETE FROM room_furniture WHERE sessionId = :sessionId")
    suspend fun clearFurnitureForSession(sessionId: Long)
}
