package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.RoomSessionWithSnapshots
import com.example.domain.RoomCalculations
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.example.ui.components.LcarsDeckCard
import com.example.ui.components.LcarsHeaderBand
import com.example.ui.components.LcarsPillButton
import com.example.ui.components.LcarsSideRailStripe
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
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SpacesFilter(val label: String) {
    ALL("All"),
    WITH_PHOTOS("With Photos"),
    WITH_3D("With 3D Objects"),
}

@Composable
fun SpacesScreen(
    sessions: List<RoomSessionWithSnapshots>,
    unitSystem: UnitSystem,
    onOpenDetail: (Long) -> Unit,
    onOpen3D: (Long) -> Unit,
    onExportPdf: (RoomSessionWithSnapshots) -> Unit,
    onDeleteSession: (RoomSessionWithSnapshots) -> Unit,
    onStartMeasuring: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SpacesFilter.ALL) }
    var pendingDelete by remember { mutableStateOf<RoomSessionWithSnapshots?>(null) }

    val filtered = remember(sessions, searchQuery, filter) {
        sessions.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.session.name.contains(searchQuery, ignoreCase = true) ||
                item.session.category.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filter) {
                SpacesFilter.ALL -> true
                SpacesFilter.WITH_PHOTOS -> item.snapshots.isNotEmpty()
                SpacesFilter.WITH_3D -> item.furniture.isNotEmpty()
            }
            matchesQuery && matchesFilter
        }
    }

    val totalAreaSqM = remember(sessions) {
        sessions.sumOf { RoomCalculations(it.session.lengthMeters, it.session.widthMeters, it.session.heightMeters).floorAreaSqM }
    }
    val totalVolCuM = remember(sessions) {
        sessions.sumOf { RoomCalculations(it.session.lengthMeters, it.session.widthMeters, it.session.heightMeters).volumeCuM }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LcarsVoid)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LcarsHeaderBand(
            title = "Space Logs",
            codeLabel = "${sessions.size} REC",
            accentColor = LcarsBlue,
            secondaryBarColor = LcarsGold,
            trailingBarColor = LcarsLavender,
        )

        if (sessions.isEmpty()) {
            EmptySpacesState(
                onStartMeasuring = onStartMeasuring,
                modifier = Modifier.weight(1f),
            )
        } else {
            // Aggregate Totals Telemetry Deck
            LcarsDeckCard(
                accentColor = LcarsGold,
                headerTitle = "Facility Totals",
                sectionCode = "SUM-01",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("TOTAL AREA", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = LcarsBlue)
                        Text(
                            UnitFormatter.formatArea(totalAreaSqM, unitSystem),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = LcarsPeach,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TOTAL VOLUME", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = LcarsGold)
                        Text(
                            UnitFormatter.formatVolume(totalVolCuM, unitSystem),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = LcarsPeach,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("SPACES", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = LcarsLavender)
                        Text(
                            "${sessions.size}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = LcarsMint,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search room name or category") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LcarsBlue) },
                singleLine = true,
                shape = RoundedCornerShape(percent = 50),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpacesFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LcarsBlue,
                            selectedLabelColor = LcarsInkDark,
                        ),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.session.id }) { record ->
                    SpaceSessionCard(
                        record = record,
                        unitSystem = unitSystem,
                        onClick = { onOpenDetail(record.session.id) },
                        onOpen3D = { onOpen3D(record.session.id) },
                        onExportPdf = { onExportPdf(record) },
                        onDelete = { pendingDelete = record },
                    )
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = LcarsPanel,
            title = { Text("Delete \"${target.session.name}\"?", color = LcarsPeach) },
            text = { Text("This removes the saved measurements, 3D furniture layout, and attached snapshots from this device.", color = LcarsTextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSession(target)
                        pendingDelete = null
                    },
                ) { Text("DELETE", color = LcarsCoral, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("CANCEL", color = LcarsBlue) }
            },
        )
    }
}

@Composable
private fun EmptySpacesState(
    onStartMeasuring: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_spaces_1798494656162)
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = LcarsPanel,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, LcarsGold.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AsyncImage(
                    model = R.drawable.img_empty_spaces_1798494656162,
                    contentDescription = "Blueprint room wireframe",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp)),
                )
                Text(
                    text = stringResource(R.string.empty_spaces_title).uppercase(),
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = 1.2.sp,
                    color = LcarsPeach,
                )
                Text(
                    text = stringResource(R.string.empty_spaces_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LcarsTextSecondary,
                )
                LcarsPillButton(
                    text = stringResource(R.string.start_measuring),
                    code = "CAM",
                    color = LcarsGold,
                    onClick = onStartMeasuring,
                    modifier = Modifier.fillMaxWidth(),
                    height = 52.dp,
                    testTag = "empty_start_measuring_button",
                )
            }
        }
    }
}

@Composable
private fun SpaceSessionCard(
    record: RoomSessionWithSnapshots,
    unitSystem: UnitSystem,
    onClick: () -> Unit,
    onOpen3D: () -> Unit,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit,
) {
    val session = record.session
    val calc = remember(session) {
        RoomCalculations(session.lengthMeters, session.widthMeters, session.heightMeters)
    }
    val dateLabel = remember(session.updatedAtMillis) {
        SimpleDateFormat("MMM d • HH:mm", Locale.US).format(Date(session.updatedAtMillis))
    }
    val stripeColor = when (session.id % 3L) {
        0L -> LcarsGold
        1L -> LcarsBlue
        else -> LcarsLavender
    }

    Surface(
        onClick = onClick,
        color = LcarsPanel,
        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 14.dp, bottomEnd = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("space_card_${session.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LcarsSideRailStripe(
                color = stripeColor,
                height = 136.dp,
                code = "#${session.id}",
            )
            Spacer(Modifier.width(10.dp))

            // Thumbnail if snapshot exists
            val firstSnap = record.snapshots.firstOrNull()
            if (firstSnap != null) {
                AsyncImage(
                    model = File(firstSnap.filePath),
                    contentDescription = firstSnap.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 68.dp, height = 96.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Spacer(Modifier.width(10.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = session.name,
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = LcarsPeach,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = dateLabel,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = LcarsTextSecondary,
                    )
                }

                Text(
                    text = "${session.category.uppercase()}  •  ${UnitFormatter.formatDimensionsSummary(calc.lengthMeters, calc.widthMeters, calc.heightMeters, unitSystem)}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = LcarsBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = LcarsGold,
                    )
                    Text(
                        text = UnitFormatter.formatVolume(calc.volumeCuM, unitSystem),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = LcarsMint,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        onClick = onOpen3D,
                        color = LcarsLavender,
                        shape = RoundedCornerShape(percent = 50),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.ViewInAr, contentDescription = "Open in 3D", tint = LcarsInkDark, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (record.furniture.isEmpty()) "3D" else "3D (${record.furniture.size})",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = LcarsInkDark,
                            )
                        }
                    }

                    Surface(
                        onClick = onExportPdf,
                        color = LcarsGold,
                        shape = RoundedCornerShape(percent = 50),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = LcarsInkDark, modifier = Modifier.size(16.dp))
                            Text("PDF", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = LcarsInkDark)
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete room", tint = LcarsCoral, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
