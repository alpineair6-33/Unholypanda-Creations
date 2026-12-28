package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "room_sessions")
data class RoomSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: String,
    val lengthMeters: Double,
    val widthMeters: Double,
    val heightMeters: Double,
    val measurementMethod: String,
    val notes: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "room_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = RoomSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class RoomSnapshotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sessionId: Long,
    val filePath: String,
    val label: String,
    val capturedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "room_furniture",
    foreignKeys = [
        ForeignKey(
            entity = RoomSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class RoomFurnitureEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sessionId: Long,
    val type: String,
    val label: String,
    val xMeters: Double,
    val zMeters: Double,
    val widthMeters: Double,
    val depthMeters: Double,
    val heightMeters: Double,
    val rotationDeg: Float,
    val colorHex: Long,
)

data class RoomSessionWithSnapshots(
    @Embedded val session: RoomSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId",
    )
    val snapshots: List<RoomSnapshotEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId",
    )
    val furniture: List<RoomFurnitureEntity> = emptyList(),
)
