package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.SpaceAiViewModel
import com.example.ai.configureAppCheck
import com.example.data.local.AppSettings
import com.example.data.local.RoomSessionWithSnapshots
import com.example.ui.components.LcarsTabPill
import com.example.ui.screens.MeasureScreen
import com.example.ui.screens.Room3DScreen
import com.example.ui.screens.RoomDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpacesScreen
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsVoid
import com.example.ui.theme.SpaceMeasureTheme
import com.example.ui.viewmodel.MeasureViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val MEASURE = "measure"
    const val SPACES = "spaces"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{sessionId}"
    const val ROOM_3D = "room3d/{sessionId}"
    const val ROOM_3D_QUICK = "room3d_quick/{length}/{width}/{height}"

    fun detail(id: Long) = "detail/$id"
    fun room3d(id: Long) = "room3d/$id"
    fun room3dQuick(l: Double, w: Double, h: Double) = "room3d_quick/$l/$w/$h"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            SpaceMeasureTheme {
                SpaceMeasureRoot()
            }
        }
    }
}

@Composable
private fun SpaceMeasureRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as SpaceMeasureApp
    val container = app.container
    val scope = rememberCoroutineScope()

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val measureViewModel: MeasureViewModel = viewModel()
    val aiViewModel: SpaceAiViewModel = viewModel()
    val insightState by aiViewModel.insightState.collectAsStateWithLifecycle()
    val autoLayoutState by aiViewModel.autoLayoutState.collectAsStateWithLifecycle()
    val allSessions by container.roomRepository.allSessions
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by container.settingsRepository.settingsFlow
        .collectAsStateWithLifecycle(initialValue = AppSettings())

    // Pending SAF PDF save target
    var pendingPdfExportSession by remember { mutableStateOf<RoomSessionWithSnapshots?>(null) }
    val createPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val record = pendingPdfExportSession
        pendingPdfExportSession = null
        if (uri != null && record != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        container.pdfReportGenerator.writeToOutputStream(
                            sessionWithSnapshots = record,
                            unitSystem = settings.unitSystem,
                            headerSubtitle = settings.reportHeaderSubtitle,
                            outputStream = stream,
                        )
                    } ?: error("Output stream unavailable")
                }.onSuccess {
                    Toast.makeText(context, R.string.pdf_saved_success, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, R.string.pdf_export_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun sharePdf(record: RoomSessionWithSnapshots) {
        scope.launch {
            runCatching {
                val file = container.pdfReportGenerator.generateToCacheFile(
                    sessionWithSnapshots = record,
                    unitSystem = settings.unitSystem,
                    headerSubtitle = settings.reportHeaderSubtitle,
                )
                val shareUri = container.pdfReportGenerator.getShareUri(file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, "SpaceMeasure Report — ${record.session.name}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share PDF Report"))
            }.onFailure {
                Toast.makeText(context, R.string.pdf_export_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun savePdfToDevice(record: RoomSessionWithSnapshots) {
        pendingPdfExportSession = record
        val safeName = record.session.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifEmpty { "room" }
        createPdfLauncher.launch("SpaceMeasure_${safeName}.pdf")
    }

    val showBottomBar = currentRoute == Routes.MEASURE ||
        currentRoute == Routes.SPACES ||
        currentRoute == Routes.SETTINGS

    Scaffold(
        containerColor = LcarsVoid,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                LcarsBottomNavigationBar(
                    currentRoute = currentRoute ?: Routes.MEASURE,
                    spacesCount = allSessions.size,
                    onNavigate = { target ->
                        navController.navigate(target) {
                            popUpTo(Routes.MEASURE) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(LcarsVoid),
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.MEASURE,
            ) {
                composable(Routes.MEASURE) {
                    MeasureScreen(
                        viewModel = measureViewModel,
                        onSavedAndNavigateDetail = { id ->
                            navController.navigate(Routes.detail(id))
                        },
                        onSavedAndOpen3D = { id ->
                            navController.navigate(Routes.room3d(id))
                        },
                        onOpenQuick3D = { l, w, h ->
                            navController.navigate(Routes.room3dQuick(l, w, h))
                        },
                    )
                }

                composable(Routes.SPACES) {
                    SpacesScreen(
                        sessions = allSessions,
                        unitSystem = settings.unitSystem,
                        onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                        onOpen3D = { id -> navController.navigate(Routes.room3d(id)) },
                        onExportPdf = { record -> sharePdf(record) },
                        onDeleteSession = { record ->
                            scope.launch { container.roomRepository.deleteSession(record) }
                        },
                        onStartMeasuring = {
                            navController.navigate(Routes.MEASURE) {
                                popUpTo(Routes.MEASURE) { inclusive = true }
                            }
                        },
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        onSetUnitSystem = { u -> scope.launch { container.settingsRepository.setUnitSystem(u) } },
                        onSetCameraHeight = { h -> scope.launch { container.settingsRepository.setCameraHeightMeters(h) } },
                        onSetDefaultCeiling = { c -> scope.launch { container.settingsRepository.setDefaultCeilingMeters(c) } },
                        onSetShowGrid = { g -> scope.launch { container.settingsRepository.setShowGridOverlay(g) } },
                        onSetShowLevel = { l -> scope.launch { container.settingsRepository.setShowLevelIndicator(l) } },
                        onSetAnnotateSnapshots = { a -> scope.launch { container.settingsRepository.setAnnotateSnapshots(a) } },
                        onSetReportSubtitle = { s -> scope.launch { container.settingsRepository.setReportHeaderSubtitle(s) } },
                    )
                }

                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                ) { entry ->
                    val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
                    val record by container.roomRepository.observeSession(sessionId)
                        .collectAsStateWithLifecycle(initialValue = allSessions.firstOrNull { it.session.id == sessionId })
                    RoomDetailScreen(
                        record = record,
                        unitSystem = settings.unitSystem,
                        insightState = insightState,
                        onAskAi = { rec, q, incPhoto ->
                            aiViewModel.analyzeRoom(rec, settings.unitSystem, q, incPhoto)
                        },
                        onResetAi = { aiViewModel.resetInsight() },
                        onBack = { navController.popBackStack() },
                        onOpen3D = { id -> navController.navigate(Routes.room3d(id)) },
                        onSharePdf = ::sharePdf,
                        onSavePdfToDevice = ::savePdfToDevice,
                        onUpdateSession = { updated ->
                            scope.launch { container.roomRepository.updateSession(updated) }
                        },
                        onDeleteSnapshot = { snap ->
                            scope.launch { container.roomRepository.deleteSnapshot(snap) }
                        },
                        onImportPhotoBytes = { id, bytes ->
                            scope.launch {
                                runCatching {
                                    val path = container.snapshotStorage.copyImportedImage(bytes)
                                    container.roomRepository.addSnapshotToSession(id, path, "Attached Photo")
                                }
                            }
                        },
                        onDeleteSession = { rec ->
                            scope.launch { container.roomRepository.deleteSession(rec) }
                        },
                    )
                }

                composable(
                    route = Routes.ROOM_3D,
                    arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                ) { entry ->
                    val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
                    val record by container.roomRepository.observeSession(sessionId)
                        .collectAsStateWithLifecycle(initialValue = allSessions.firstOrNull { it.session.id == sessionId })
                    val s = record?.session
                    if (s != null) {
                        Room3DScreen(
                            sessionId = s.id,
                            roomName = s.name,
                            lengthMeters = s.lengthMeters,
                            widthMeters = s.widthMeters,
                            heightMeters = s.heightMeters,
                            unitSystem = settings.unitSystem,
                            repository = container.roomRepository,
                            snapshotStorage = container.snapshotStorage,
                            autoLayoutState = autoLayoutState,
                            onGenerateAiLayout = { stylePrompt ->
                                aiViewModel.generate3DFurnitureLayout(
                                    sessionId = s.id,
                                    roomName = s.name,
                                    lengthMeters = s.lengthMeters,
                                    widthMeters = s.widthMeters,
                                    heightMeters = s.heightMeters,
                                    stylePrompt = stylePrompt,
                                )
                            },
                            onResetAiLayout = { aiViewModel.resetAutoLayout() },
                            onBack = { navController.popBackStack() },
                        )
                    }
                }

                composable(
                    route = Routes.ROOM_3D_QUICK,
                    arguments = listOf(
                        navArgument("length") { type = NavType.StringType },
                        navArgument("width") { type = NavType.StringType },
                        navArgument("height") { type = NavType.StringType },
                    ),
                ) { entry ->
                    val l = entry.arguments?.getString("length")?.toDoubleOrNull() ?: 3.66
                    val w = entry.arguments?.getString("width")?.toDoubleOrNull() ?: 3.05
                    val h = entry.arguments?.getString("height")?.toDoubleOrNull() ?: 2.44
                    Room3DScreen(
                        sessionId = null,
                        roomName = "Live Scan Space",
                        lengthMeters = l,
                        widthMeters = w,
                        heightMeters = h,
                        unitSystem = settings.unitSystem,
                        repository = container.roomRepository,
                        snapshotStorage = container.snapshotStorage,
                        autoLayoutState = autoLayoutState,
                        onGenerateAiLayout = { stylePrompt ->
                            aiViewModel.generate3DFurnitureLayout(
                                sessionId = null,
                                roomName = "Live Scan Space",
                                lengthMeters = l,
                                widthMeters = w,
                                heightMeters = h,
                                stylePrompt = stylePrompt,
                            )
                        },
                        onResetAiLayout = { aiViewModel.resetAutoLayout() },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

@Composable
private fun LcarsBottomNavigationBar(
    currentRoute: String,
    spacesCount: Int,
    onNavigate: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LcarsVoid)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LcarsTabPill(
            label = "Measure",
            code = "CAM-01",
            selected = currentRoute == Routes.MEASURE,
            accentColor = LcarsGold,
            onClick = { onNavigate(Routes.MEASURE) },
            modifier = Modifier.weight(1f),
            testTag = "nav_measure_tab",
        )
        LcarsTabPill(
            label = if (spacesCount > 0) "Spaces ($spacesCount)" else "Spaces",
            code = "LOG-02",
            selected = currentRoute == Routes.SPACES,
            accentColor = LcarsBlue,
            onClick = { onNavigate(Routes.SPACES) },
            modifier = Modifier.weight(1f),
            testTag = "nav_spaces_tab",
        )
        LcarsTabPill(
            label = "Config",
            code = "SYS-03",
            selected = currentRoute == Routes.SETTINGS,
            accentColor = LcarsLavender,
            onClick = { onNavigate(Routes.SETTINGS) },
            modifier = Modifier.weight(1f),
            testTag = "nav_settings_tab",
        )
    }
}
