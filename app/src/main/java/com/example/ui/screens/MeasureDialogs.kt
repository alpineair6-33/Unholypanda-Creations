package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.MeasurementAxis
import com.example.domain.PendingSnapshot
import com.example.domain.RoomCalculations
import com.example.domain.RoomCategory
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.example.ui.components.LcarsDividerBar
import com.example.ui.components.LcarsPillButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsCoral
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsInkDark
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsMint
import com.example.ui.theme.LcarsPanelElevated
import com.example.ui.theme.LcarsPeach
import com.example.ui.theme.LcarsTextSecondary
import com.example.ui.theme.SpaceGroteskFamily
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrateAxisSheet(
    axis: MeasurementAxis,
    currentMeters: Double,
    unitSystem: UnitSystem,
    onApply: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember(currentMeters, unitSystem) {
        mutableStateOf(String.format("%.2f", UnitFormatter.toEditableValue(currentMeters, unitSystem)))
    }
    val unitSuffix = UnitFormatter.linearUnitSuffix(unitSystem)
    val accent = axisColor(axis)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "CALIBRATE ${axis.label.uppercase()}",
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = 1.2.sp,
                color = accent,
            )
            LcarsDividerBar(colors = listOf(accent, LcarsPeach, LcarsBlue))
            Text(
                text = "Enter a known reference measurement to lock ${axis.label.lowercase()} and automatically calibrate the camera draw scale.",
                style = MaterialTheme.typography.bodyMedium,
                color = LcarsTextSecondary,
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("${axis.label} ($unitSuffix)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                leadingIcon = { Icon(Icons.Default.Straighten, contentDescription = null, tint = accent) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calibrate_input"),
            )

            // Quick presets
            val presets = if (unitSystem == UnitSystem.IMPERIAL) {
                listOf(8.0, 10.0, 12.0, 14.0, 16.0, 20.0)
            } else {
                listOf(2.4, 3.0, 3.6, 4.2, 5.0, 6.0)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.take(5).forEach { value ->
                    Surface(
                        onClick = { inputText = String.format("%.1f", value) },
                        color = LcarsPanelElevated,
                        shape = RoundedCornerShape(percent = 50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${if (value % 1.0 == 0.0) value.toInt() else value}$unitSuffix",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = accent,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LcarsPillButton(
                    text = "Cancel",
                    color = LcarsLavender,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                LcarsPillButton(
                    text = "Apply",
                    code = "CAL",
                    color = accent,
                    onClick = {
                        val parsed = inputText.toDoubleOrNull()
                        if (parsed != null && parsed > 0.05) {
                            onApply(UnitFormatter.fromEditableValue(parsed, unitSystem))
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1.3f),
                    testTag = "calibrate_apply_button",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SaveSessionSheet(
    calculations: RoomCalculations,
    unitSystem: UnitSystem,
    snapshots: List<PendingSnapshot>,
    onRemoveSnapshot: (PendingSnapshot) -> Unit,
    onSave: (name: String, category: RoomCategory, notes: String, open3D: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var roomName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(RoomCategory.LIVING_ROOM) }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "SAVE MEASUREMENT SESSION",
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = 1.2.sp,
                color = LcarsGold,
            )
            LcarsDividerBar()

            // Summary strip
            Surface(
                color = LcarsPanelElevated,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("FLOOR AREA", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = LcarsBlue)
                        Text(
                            UnitFormatter.formatArea(calculations.floorAreaSqM, unitSystem),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = LcarsPeach,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("VOLUME", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = LcarsGold)
                        Text(
                            UnitFormatter.formatVolume(calculations.volumeCuM, unitSystem),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = LcarsPeach,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = roomName,
                onValueChange = { roomName = it },
                label = { Text("Room / Space Name") },
                placeholder = { Text("e.g., Main Living Room") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_room_name_input"),
            )

            Text(
                "SPACE CATEGORY",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = LcarsLavender,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RoomCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LcarsGold,
                            selectedLabelColor = LcarsInkDark,
                        ),
                    )
                }
            }

            if (snapshots.isNotEmpty()) {
                Text(
                    "ATTACHED SNAPSHOTS (${snapshots.size})",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = LcarsMint,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(snapshots, key = { it.filePath }) { snap ->
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, LcarsBlue, RoundedCornerShape(12.dp)),
                        ) {
                            AsyncImage(
                                model = File(snap.filePath),
                                contentDescription = snap.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                            IconButton(
                                onClick = { onRemoveSnapshot(snap) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .background(LcarsInkDark.copy(alpha = 0.65f), CircleShape),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remove snapshot",
                                    tint = LcarsCoral,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (Optional)") },
                placeholder = { Text("Ceiling vents, window alcoves, flooring notes...") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LcarsPillButton(
                    text = "Save + 3D",
                    code = "3D",
                    color = LcarsLavender,
                    onClick = {
                        onSave(
                            roomName.ifBlank { selectedCategory.label },
                            selectedCategory,
                            notes,
                            true,
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "save_and_open_3d_button",
                )
                LcarsPillButton(
                    text = "Save Room",
                    code = "OK",
                    color = LcarsGold,
                    onClick = {
                        onSave(
                            roomName.ifBlank { selectedCategory.label },
                            selectedCategory,
                            notes,
                            false,
                        )
                    },
                    modifier = Modifier.weight(1.2f),
                    testTag = "confirm_save_room_button",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualDimensionsSheet(
    lengthMeters: Double,
    widthMeters: Double,
    heightMeters: Double,
    unitSystem: UnitSystem,
    onApply: (l: Double, w: Double, h: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val suffix = UnitFormatter.linearUnitSuffix(unitSystem)
    var lText by remember { mutableStateOf(String.format("%.2f", UnitFormatter.toEditableValue(lengthMeters, unitSystem))) }
    var wText by remember { mutableStateOf(String.format("%.2f", UnitFormatter.toEditableValue(widthMeters, unitSystem))) }
    var hText by remember { mutableStateOf(String.format("%.2f", UnitFormatter.toEditableValue(heightMeters, unitSystem))) }

    val previewCalc = RoomCalculations(
        lText.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) } ?: 0.0,
        wText.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) } ?: 0.0,
        hText.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) } ?: 0.0,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "MANUAL DIMENSIONS",
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = 1.2.sp,
                color = LcarsBlue,
            )
            LcarsDividerBar()

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = lText,
                    onValueChange = { lText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Length ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = wText,
                    onValueChange = { wText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Width ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = hText,
                    onValueChange = { hText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Height ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Surface(
                color = LcarsPanelElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Area: ${UnitFormatter.formatArea(previewCalc.floorAreaSqM, unitSystem)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = LcarsBlue,
                    )
                    Text(
                        "Vol: ${UnitFormatter.formatVolume(previewCalc.volumeCuM, unitSystem)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = LcarsGold,
                    )
                }
            }

            LcarsPillButton(
                text = "Set Room Dimensions",
                code = "SET",
                color = LcarsGold,
                onClick = {
                    val l = lText.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) }
                    val w = wText.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) }
                    val h = hText.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) }
                    if (l != null && w != null && h != null) {
                        onApply(l, w, h)
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

fun axisColor(axis: MeasurementAxis) = when (axis) {
    MeasurementAxis.LENGTH -> LcarsBlue
    MeasurementAxis.WIDTH -> LcarsMint
    MeasurementAxis.HEIGHT -> LcarsGold
}
