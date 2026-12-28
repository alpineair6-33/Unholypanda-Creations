package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.AiInsightState
import com.example.data.local.RoomSessionEntity
import com.example.data.local.RoomSessionWithSnapshots
import com.example.data.local.RoomSnapshotEntity
import com.example.domain.RoomCalculations
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.example.ui.components.FloorPlanDiagram
import com.example.ui.components.IsometricRoomBox
import com.example.ui.components.LcarsDeckCard
import com.example.ui.components.LcarsDividerBar
import com.example.ui.components.LcarsHeaderBand
import com.example.ui.components.LcarsPillButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsCoral
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsInkDark
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsMint
import com.example.ui.theme.LcarsPanel
import com.example.ui.theme.LcarsPanelElevated
import com.example.ui.theme.LcarsPeach
import com.example.ui.theme.LcarsTextSecondary
import com.example.ui.theme.LcarsVoid
import com.example.ui.theme.SpaceGroteskFamily
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RoomDetailScreen(
    record: RoomSessionWithSnapshots?,
    unitSystem: UnitSystem,
    insightState: AiInsightState,
    onAskAi: (RoomSessionWithSnapshots, String, Boolean) -> Unit,
    onResetAi: () -> Unit,
    onBack: () -> Unit,
    onOpen3D: (Long) -> Unit,
    onSharePdf: (RoomSessionWithSnapshots) -> Unit,
    onSavePdfToDevice: (RoomSessionWithSnapshots) -> Unit,
    onUpdateSession: (RoomSessionEntity) -> Unit,
    onDeleteSnapshot: (RoomSnapshotEntity) -> Unit,
    onImportPhotoBytes: (Long, ByteArray) -> Unit,
    onDeleteSession: (RoomSessionWithSnapshots) -> Unit,
) {
    BackHandler(onBack = onBack)

    if (record == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LcarsVoid),
            contentAlignment = Alignment.Center,
        ) {
            Text("Session not found", color = LcarsPeach)
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session = record.session
    val calc = remember(session) {
        RoomCalculations(session.lengthMeters, session.widthMeters, session.heightMeters)
    }

    var viewerSnapshot by remember { mutableStateOf<RoomSnapshotEntity?>(null) }
    var showEditDimsSheet by remember { mutableStateOf(false) }
    var showEditInfoDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAiAdvisorSheet by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker to attach extra room snapshots
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()?.let { bytes ->
                    onImportPhotoBytes(session.id, bytes)
                    Toast.makeText(context, "Photo attached to report", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val dateText = remember(session.updatedAtMillis) {
        SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(session.updatedAtMillis))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LcarsVoid)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.background(LcarsGold, CircleShape),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LcarsInkDark)
            }
            LcarsHeaderBand(
                title = session.name,
                codeLabel = session.category.take(8),
                accentColor = LcarsGold,
                secondaryBarColor = LcarsBlue,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.background(LcarsCoral.copy(alpha = 0.22f), CircleShape),
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete room", tint = LcarsCoral)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero PDF + 3D Actions Deck
            LcarsDeckCard(
                accentColor = LcarsGold,
                headerTitle = "Report & Simulation Controls",
                sectionCode = "EXP-04",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LcarsPillButton(
                            text = "Share PDF",
                            code = "PDF",
                            color = LcarsGold,
                            onClick = { onSharePdf(record) },
                            modifier = Modifier.weight(1f),
                            testTag = "detail_share_pdf_button",
                            leadingContent = {
                                Icon(Icons.Default.Share, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                            },
                        )
                        LcarsPillButton(
                            text = "Save PDF",
                            code = "DL",
                            color = LcarsBlue,
                            onClick = { onSavePdfToDevice(record) },
                            modifier = Modifier.weight(1f),
                            testTag = "detail_save_pdf_button",
                            leadingContent = {
                                Icon(Icons.Default.Download, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                    LcarsPillButton(
                        text = "Open in 3D Holodeck (${record.furniture.size} Objects)",
                        code = "3D",
                        color = LcarsLavender,
                        onClick = { onOpen3D(session.id) },
                        modifier = Modifier.fillMaxWidth(),
                        height = 50.dp,
                        testTag = "detail_open_3d_button",
                        leadingContent = {
                            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(20.dp))
                        },
                    )
                    LcarsPillButton(
                        text = "Ask Computer (Gemini Analysis)",
                        code = "AI",
                        color = LcarsMint,
                        onClick = { showAiAdvisorSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        height = 50.dp,
                        testTag = "detail_ask_ai_button",
                        leadingContent = {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(20.dp))
                        },
                    )
                }
            }

            // KPI Readouts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KpiMiniCard("FLOOR AREA", UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem), LcarsBlue, Modifier.weight(1f))
                KpiMiniCard("VOLUME", UnitFormatter.formatVolume(calc.volumeCuM, unitSystem), LcarsGold, Modifier.weight(1f))
            }

            // Diagrams Side-by-Side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LcarsDeckCard(
                    accentColor = LcarsBlue,
                    headerTitle = "2D Floor Plan",
                    modifier = Modifier.weight(1f),
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                        FloorPlanDiagram(calculations = calc, unitSystem = unitSystem)
                    }
                }
                LcarsDeckCard(
                    accentColor = LcarsLavender,
                    headerTitle = "3D Volume",
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clickable { onOpen3D(session.id) },
                    ) {
                        IsometricRoomBox(calculations = calc, unitSystem = unitSystem)
                    }
                }
            }

            // Detailed Specifications Table
            LcarsDeckCard(
                accentColor = LcarsMint,
                headerTitle = "Calculated Telemetry",
                sectionCode = "SPEC",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpecRow("Length", UnitFormatter.formatLinear(calc.lengthMeters, unitSystem), UnitFormatter.formatLinear(calc.lengthMeters, if (unitSystem == UnitSystem.IMPERIAL) UnitSystem.METRIC else UnitSystem.IMPERIAL))
                    SpecRow("Width", UnitFormatter.formatLinear(calc.widthMeters, unitSystem), UnitFormatter.formatLinear(calc.widthMeters, if (unitSystem == UnitSystem.IMPERIAL) UnitSystem.METRIC else UnitSystem.IMPERIAL))
                    SpecRow("Ceiling Height", UnitFormatter.formatLinear(calc.heightMeters, unitSystem), UnitFormatter.formatLinear(calc.heightMeters, if (unitSystem == UnitSystem.IMPERIAL) UnitSystem.METRIC else UnitSystem.IMPERIAL))
                    SpecRow("Perimeter", UnitFormatter.formatLinearDecimal(calc.perimeterM, unitSystem), "${String.format("%.2f m", calc.perimeterM)}")
                    SpecRow("Wall Area", UnitFormatter.formatArea(calc.wallAreaSqM, unitSystem), "${String.format("%.2f m²", calc.wallAreaSqM)}")
                    SpecRow("Cubic Yards", "${String.format("%.2f yd³", calc.volumeCuYd)}", "${String.format("%,.0f gal", calc.volumeGallons)}")
                    LcarsDividerBar(colors = listOf(LcarsMint, LcarsBlue, LcarsGold))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(dateText, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = LcarsTextSecondary)
                        TextButton(onClick = { showEditDimsSheet = true }) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = LcarsGold)
                            Spacer(Modifier.width(4.dp))
                            Text("ADJUST L/W/H", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = LcarsGold)
                        }
                    }
                }
            }

            // Snapshots Gallery
            LcarsDeckCard(
                accentColor = LcarsPeach,
                headerTitle = "Camera & 3D Snapshots (${record.snapshots.size})",
                sectionCode = "IMG",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (record.snapshots.isEmpty()) {
                        Text(
                            "No snapshots attached yet. Attach a photo or capture a 3D Holodeck view to include it in the PDF report.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LcarsTextSecondary,
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(record.snapshots, key = { it.id }) { snap ->
                                Column(
                                    modifier = Modifier.width(120.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(3f / 4f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.5.dp, LcarsBlue, RoundedCornerShape(12.dp))
                                            .clickable { viewerSnapshot = snap },
                                    ) {
                                        AsyncImage(
                                            model = File(snap.filePath),
                                            contentDescription = snap.label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.matchParentSize(),
                                        )
                                        IconButton(
                                            onClick = { onDeleteSnapshot(snap) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .background(LcarsInkDark.copy(alpha = 0.7f), CircleShape),
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Delete snapshot", tint = LcarsCoral, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        snap.label,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = LcarsPeach,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    LcarsPillButton(
                        text = "Attach Room Photo",
                        color = LcarsPeach,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        leadingContent = {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                        },
                    )
                }
            }

            // Notes Card
            LcarsDeckCard(
                accentColor = LcarsBlue,
                headerTitle = "Notes",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = session.notes.ifBlank { "Tap edit to add ceiling, outlet, or renovation notes for the PDF report." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (session.notes.isBlank()) LcarsTextSecondary else LcarsPeach,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showEditInfoDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit room notes", tint = LcarsBlue)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    viewerSnapshot?.let { snap ->
        Dialog(onDismissRequest = { viewerSnapshot = null }) {
            Surface(
                color = LcarsVoid,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, LcarsGold),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsyncImage(
                        model = File(snap.filePath),
                        contentDescription = snap.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(snap.label, fontFamily = JetBrainsMonoFamily, color = LcarsPeach, fontWeight = FontWeight.Bold)
                        LcarsPillButton(text = "Close", color = LcarsGold, onClick = { viewerSnapshot = null }, height = 48.dp)
                    }
                }
            }
        }
    }

    if (showEditDimsSheet) {
        ManualDimensionsSheet(
            lengthMeters = session.lengthMeters,
            widthMeters = session.widthMeters,
            heightMeters = session.heightMeters,
            unitSystem = unitSystem,
            onApply = { l, w, h ->
                onUpdateSession(session.copy(lengthMeters = l, widthMeters = w, heightMeters = h))
            },
            onDismiss = { showEditDimsSheet = false },
        )
    }

    if (showEditInfoDialog) {
        var nameInput by remember { mutableStateOf(session.name) }
        var notesInput by remember { mutableStateOf(session.notes) }
        AlertDialog(
            onDismissRequest = { showEditInfoDialog = false },
            containerColor = LcarsPanel,
            title = { Text("Edit Session Info", color = LcarsPeach) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Room Name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Notes") },
                        minLines = 3,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateSession(
                            session.copy(
                                name = nameInput.trim().ifEmpty { session.name },
                                notes = notesInput.trim(),
                            ),
                        )
                        showEditInfoDialog = false
                    },
                ) { Text("SAVE", color = LcarsGold, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditInfoDialog = false }) { Text("CANCEL", color = LcarsBlue) }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = LcarsPanel,
            title = { Text("Delete Session?", color = LcarsPeach) },
            text = { Text("Delete \"${session.name}\" and all associated snapshots and 3D furniture items?", color = LcarsTextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteSession(record)
                        onBack()
                    },
                ) { Text("DELETE", color = LcarsCoral, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("CANCEL", color = LcarsBlue) }
            },
        )
    }

    if (showAiAdvisorSheet) {
        LcarsRoomAdvisorSheet(
            roomName = session.name,
            hasSnapshot = record.snapshots.isNotEmpty(),
            insightState = insightState,
            onAsk = { q, incPhoto -> onAskAi(record, q, incPhoto) },
            onDismiss = {
                showAiAdvisorSheet = false
                onResetAi()
            },
        )
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = LcarsPanelElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
            Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = LcarsPeach)
        }
    }
}

@Composable
private fun SpecRow(label: String, primary: String, secondary: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LcarsTextSecondary, modifier = Modifier.weight(1.2f))
        Text(primary, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = LcarsPeach, modifier = Modifier.weight(1f))
        Text(secondary, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = LcarsBlue, modifier = Modifier.weight(0.9f))
    }
}
