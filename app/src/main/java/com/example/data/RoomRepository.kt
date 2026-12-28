package com.example.data

import com.example.data.local.RoomDao
import com.example.data.local.RoomFurnitureEntity
import com.example.data.local.RoomSessionEntity
import com.example.data.local.RoomSessionWithSnapshots
import com.example.data.local.RoomSnapshotEntity
import com.example.domain.MeasurementMethod
import com.example.domain.PendingSnapshot
import com.example.domain.RoomFurnitureItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRepository(
    private val dao: RoomDao,
    private val snapshotStorage: SnapshotStorage,
) {
    val allSessions: Flow<List<RoomSessionWithSnapshots>> = dao.observeAllSessions()

    fun observeSession(id: Long): Flow<RoomSessionWithSnapshots?> = dao.observeSessionById(id)

    suspend fun getSession(id: Long): RoomSessionWithSnapshots? = dao.getSessionById(id)

    suspend fun saveNewSession(
        name: String,
        category: String,
        lengthMeters: Double,
        widthMeters: Double,
        heightMeters: Double,
        method: MeasurementMethod,
        notes: String,
        pendingSnapshots: List<PendingSnapshot>,
    ): Long {
        val now = System.currentTimeMillis()
        val sessionId = dao.insertSession(
            RoomSessionEntity(
                name = name.trim().ifEmpty { "Untitled Room" },
                category = category,
                lengthMeters = lengthMeters,
                widthMeters = widthMeters,
                heightMeters = heightMeters,
                measurementMethod = method.name,
                notes = notes.trim(),
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
        if (pendingSnapshots.isNotEmpty()) {
            dao.insertSnapshots(
                pendingSnapshots.map { snap ->
                    RoomSnapshotEntity(
                        sessionId = sessionId,
                        filePath = snap.filePath,
                        label = snap.label,
                        capturedAtMillis = snap.capturedAtMillis,
                    )
                },
            )
        }
        return sessionId
    }

    suspend fun updateSession(session: RoomSessionEntity) {
        dao.updateSession(session.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun addSnapshotToSession(sessionId: Long, filePath: String, label: String): Long {
        return dao.insertSnapshot(
            RoomSnapshotEntity(
                sessionId = sessionId,
                filePath = filePath,
                label = label,
            ),
        )
    }

    suspend fun deleteSnapshot(snapshot: RoomSnapshotEntity) {
        dao.deleteSnapshotById(snapshot.id)
        snapshotStorage.deleteFile(snapshot.filePath)
    }

    suspend fun deleteSession(sessionWithSnapshots: RoomSessionWithSnapshots) {
        sessionWithSnapshots.snapshots.forEach { snapshotStorage.deleteFile(it.filePath) }
        dao.deleteSessionById(sessionWithSnapshots.session.id)
    }

    fun observeFurniture(sessionId: Long): Flow<List<RoomFurnitureItem>> =
        dao.observeFurnitureForSession(sessionId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun addFurniture(item: RoomFurnitureItem): Long =
        dao.insertFurniture(item.toEntity())

    suspend fun updateFurniture(item: RoomFurnitureItem) =
        dao.updateFurniture(item.toEntity())

    suspend fun deleteFurniture(id: Long) =
        dao.deleteFurnitureById(id)

    suspend fun clearFurniture(sessionId: Long) =
        dao.clearFurnitureForSession(sessionId)

    private fun RoomFurnitureEntity.toDomain() = RoomFurnitureItem(
        id = id,
        sessionId = sessionId,
        type = type,
        label = label,
        xMeters = xMeters,
        zMeters = zMeters,
        widthMeters = widthMeters,
        depthMeters = depthMeters,
        heightMeters = heightMeters,
        rotationDeg = rotationDeg,
        colorHex = colorHex,
    )

    private fun RoomFurnitureItem.toEntity() = RoomFurnitureEntity(
        id = id,
        sessionId = sessionId,
        type = type,
        label = label,
        xMeters = xMeters,
        zMeters = zMeters,
        widthMeters = widthMeters,
        depthMeters = depthMeters,
        heightMeters = heightMeters,
        rotationDeg = rotationDeg,
        colorHex = colorHex,
    )
}
