package com.example

import android.app.Application
import com.example.data.RoomRepository
import com.example.data.SnapshotStorage
import com.example.data.local.SettingsRepository
import com.example.data.local.SpaceMeasureDatabase
import com.example.pdf.PdfReportGenerator

class AppContainer(application: Application) {
    val database: SpaceMeasureDatabase = SpaceMeasureDatabase.getInstance(application)
    val snapshotStorage: SnapshotStorage = SnapshotStorage(application)
    val roomRepository: RoomRepository = RoomRepository(database.roomDao(), snapshotStorage)
    val settingsRepository: SettingsRepository = SettingsRepository(application)
    val pdfReportGenerator: PdfReportGenerator = PdfReportGenerator(application)
}

class SpaceMeasureApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
