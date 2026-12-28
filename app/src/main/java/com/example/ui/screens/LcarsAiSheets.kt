package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiInsightState
import com.example.ai.AutoLayoutState
import com.example.domain.RoomFurnitureItem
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LcarsRoomAdvisorSheet(
    roomName: String,
    hasSnapshot: Boolean,
    insightState: AiInsightState,
    onAsk: (question: String, includeSnapshot: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var question by remember {
        mutableStateOf("Estimate paint gallons (2 coats), flooring sq ft (+10% waste), HVAC BTU sizing, and layout tips for this space.")
    }
    var includePhoto by remember { mutableStateOf(hasSnapshot) }

    val quickPrompts = listOf(
        "Materials" to "Estimate paint gallons (2 coats) and flooring area with 10% waste allowance.",
        "HVAC Sizing" to "Recommend heating & cooling BTU capacity and airflow tips based on volume.",
        "Lighting" to "Calculate recommended total lumens and lighting placement for this room.",
        "Storage & Flow" to "Suggest smart storage solutions and traffic-flow improvements for these dimensions.",
    )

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LcarsGold)
                Text(
                    text = "LCARS COMPUTER • $roomName".uppercase(),
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 1.0.sp,
                    color = LcarsGold,
                )
            }
            LcarsDividerBar(colors = listOf(LcarsGold, LcarsBlue, LcarsLavender))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                quickPrompts.forEach { (label, prompt) ->
                    FilterChip(
                        selected = question == prompt,
                        onClick = { question = prompt },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LcarsBlue,
                            selectedLabelColor = LcarsInkDark,
                        ),
                    )
                }
                if (hasSnapshot) {
                    FilterChip(
                        selected = includePhoto,
                        onClick = { includePhoto = !includePhoto },
                        label = { Text(if (includePhoto) "Snapshot: ON" else "Snapshot: OFF", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LcarsMint,
                            selectedLabelColor = LcarsInkDark,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("Query Computer") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_advisor_input"),
            )

            LcarsPillButton(
                text = if (insightState is AiInsightState.Loading || insightState is AiInsightState.Streaming) {
                    "Analyzing..."
                } else {
                    "Analyze Space"
                },
                code = "AI",
                color = LcarsGold,
                enabled = question.isNotBlank() &&
                    insightState !is AiInsightState.Loading &&
                    insightState !is AiInsightState.Streaming,
                onClick = { onAsk(question.trim(), includePhoto) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "ai_advisor_submit_button",
            )

            when (insightState) {
                is AiInsightState.Idle -> Unit
                is AiInsightState.Loading -> {
                    Surface(
                        color = LcarsPanelElevated,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = LcarsBlue,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                "Processing room telemetry...",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = LcarsBlue,
                            )
                        }
                    }
                }
                is AiInsightState.Streaming -> {
                    Surface(
                        color = LcarsPanelElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, LcarsBlue.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = insightState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LcarsPeach,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is AiInsightState.Success -> {
                    Surface(
                        color = LcarsPanelElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, LcarsMint.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = insightState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LcarsPeach,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is AiInsightState.Error -> {
                    Surface(
                        color = LcarsCoral.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, LcarsCoral),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = LcarsCoral)
                            Text(insightState.message, style = MaterialTheme.typography.bodySmall, color = LcarsCoral)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LcarsAutoFurnishSheet(
    roomName: String,
    autoLayoutState: AutoLayoutState,
    onGenerate: (styleGoal: String) -> Unit,
    onApplyLayout: (List<RoomFurnitureItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var styleGoal by remember { mutableStateOf("Cozy modern living room with sofa, coffee table, TV stand, rug, and plant") }

    val presets = listOf(
        "Living Room" to "Cozy modern living room with sofa, coffee table, TV stand, rug, and plant",
        "Home Office" to "Productive home office with desk, office chair, bookshelf, and filing cabinet",
        "Bedroom" to "Balanced bedroom with queen bed, two nightstands, dresser, and area rug",
        "Dining Space" to "Welcoming dining area with dining table and four chairs",
        "Garage / Storage" to "Organized storage room with storage racks, workbench, and large boxes",
    )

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LcarsLavender)
                Text(
                    text = "AI AUTO-FURNISH • $roomName".uppercase(),
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 1.0.sp,
                    color = LcarsLavender,
                )
            }
            LcarsDividerBar(colors = listOf(LcarsLavender, LcarsGold, LcarsBlue))

            Text(
                "Describe how you want to use this space. Gemini will arrange non-overlapping 3D furniture inside your exact measured walls.",
                style = MaterialTheme.typography.bodySmall,
                color = LcarsTextSecondary,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                presets.forEach { (label, prompt) ->
                    FilterChip(
                        selected = styleGoal == prompt,
                        onClick = { styleGoal = prompt },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LcarsLavender,
                            selectedLabelColor = LcarsInkDark,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = styleGoal,
                onValueChange = { styleGoal = it },
                label = { Text("Desired Room Setup") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_furnish_input"),
            )

            LcarsPillButton(
                text = if (autoLayoutState is AutoLayoutState.Loading) "Generating..." else "Generate 3D Layout",
                code = "GEN",
                color = LcarsLavender,
                enabled = styleGoal.isNotBlank() && autoLayoutState !is AutoLayoutState.Loading,
                onClick = { onGenerate(styleGoal.trim()) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "ai_furnish_generate_button",
            )

            when (autoLayoutState) {
                is AutoLayoutState.Idle -> Unit
                is AutoLayoutState.Loading -> {
                    Surface(
                        color = LcarsPanelElevated,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = LcarsLavender,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                "Calculating optimal floor placement...",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = LcarsLavender,
                            )
                        }
                    }
                }
                is AutoLayoutState.Success -> {
                    Surface(
                        color = LcarsPanelElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, LcarsMint),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = autoLayoutState.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LcarsPeach,
                            )
                            Text(
                                text = "OBJECTS (${autoLayoutState.items.size}): " +
                                    autoLayoutState.items.joinToString(", ") { it.label },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = LcarsBlue,
                            )
                            Spacer(Modifier.height(2.dp))
                            LcarsPillButton(
                                text = "Apply to 3D Holodeck",
                                code = "SET",
                                color = LcarsGold,
                                onClick = {
                                    onApplyLayout(autoLayoutState.items)
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "ai_furnish_apply_button",
                                leadingContent = {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = LcarsInkDark, modifier = Modifier.size(18.dp))
                                },
                            )
                        }
                    }
                }
                is AutoLayoutState.Error -> {
                    Surface(
                        color = LcarsCoral.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, LcarsCoral),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = LcarsCoral)
                            Text(autoLayoutState.message, style = MaterialTheme.typography.bodySmall, color = LcarsCoral)
                        }
                    }
                }
            }
        }
    }
}
