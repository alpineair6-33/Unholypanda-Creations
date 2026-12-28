package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppSettings
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.example.ui.components.LcarsDeckCard
import com.example.ui.components.LcarsHeaderBand
import com.example.ui.components.LcarsTabPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsInkDark
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsMint
import com.example.ui.theme.LcarsPeach
import com.example.ui.theme.LcarsTextSecondary
import com.example.ui.theme.LcarsVoid

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSetUnitSystem: (UnitSystem) -> Unit,
    onSetCameraHeight: (Double) -> Unit,
    onSetDefaultCeiling: (Double) -> Unit,
    onSetShowGrid: (Boolean) -> Unit,
    onSetShowLevel: (Boolean) -> Unit,
    onSetAnnotateSnapshots: (Boolean) -> Unit,
    onSetReportSubtitle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var subtitleDraft by remember(settings.reportHeaderSubtitle) {
        mutableStateOf(settings.reportHeaderSubtitle)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LcarsVoid)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LcarsHeaderBand(
            title = "Config",
            codeLabel = "SYS-03",
            accentColor = LcarsLavender,
            secondaryBarColor = LcarsGold,
            trailingBarColor = LcarsBlue,
        )

        // Unit System
        LcarsDeckCard(
            accentColor = LcarsGold,
            headerTitle = "Measurement Units",
            sectionCode = "UNT",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LcarsTabPill(
                    label = "Imperial",
                    code = "FT / IN",
                    selected = settings.unitSystem == UnitSystem.IMPERIAL,
                    accentColor = LcarsGold,
                    onClick = { onSetUnitSystem(UnitSystem.IMPERIAL) },
                    modifier = Modifier.weight(1f),
                    testTag = "unit_imperial_pill",
                )
                LcarsTabPill(
                    label = "Metric",
                    code = "M / CM",
                    selected = settings.unitSystem == UnitSystem.METRIC,
                    accentColor = LcarsBlue,
                    onClick = { onSetUnitSystem(UnitSystem.METRIC) },
                    modifier = Modifier.weight(1f),
                    testTag = "unit_metric_pill",
                )
            }
        }

        // Camera & Sensor Calibration
        LcarsDeckCard(
            accentColor = LcarsBlue,
            headerTitle = "Optical Calibration",
            sectionCode = "IMU",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Camera Holding Height", style = MaterialTheme.typography.bodyLarge, color = LcarsPeach)
                    Text(
                        UnitFormatter.formatLinear(settings.cameraHeightMeters, settings.unitSystem),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp,
                        color = LcarsBlue,
                    )
                }
                Text(
                    "Used for ground-plane raycast distance estimates when marking corners with your camera.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LcarsTextSecondary,
                )
                Slider(
                    value = settings.cameraHeightMeters.toFloat(),
                    onValueChange = { onSetCameraHeight(it.toDouble()) },
                    valueRange = 0.8f..2.2f,
                    colors = SliderDefaults.colors(
                        thumbColor = LcarsGold,
                        activeTrackColor = LcarsBlue,
                    ),
                )

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Default Ceiling Height", style = MaterialTheme.typography.bodyLarge, color = LcarsPeach)
                    Text(
                        UnitFormatter.formatLinear(settings.defaultCeilingMeters, settings.unitSystem),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp,
                        color = LcarsGold,
                    )
                }
                Slider(
                    value = settings.defaultCeilingMeters.toFloat(),
                    onValueChange = { onSetDefaultCeiling(it.toDouble()) },
                    valueRange = 2.0f..5.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = LcarsGold,
                        activeTrackColor = LcarsGold,
                    ),
                )
            }
        }

        // Overlays & Snapshots
        LcarsDeckCard(
            accentColor = LcarsMint,
            headerTitle = "HUD Overlays",
            sectionCode = "HUD",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleRow(
                    title = "Blueprint Grid Overlay",
                    subtitle = "Display precision alignment grid over camera feed",
                    checked = settings.showGridOverlay,
                    onCheckedChange = onSetShowGrid,
                )
                ToggleRow(
                    title = "Horizon Spirit Level",
                    subtitle = "Show live IMU pitch/roll level indicator",
                    checked = settings.showLevelIndicator,
                    onCheckedChange = onSetShowLevel,
                )
                ToggleRow(
                    title = "Annotate Snapshots",
                    subtitle = "Draw measured lines & area watermark onto saved photos",
                    checked = settings.annotateSnapshots,
                    onCheckedChange = onSetAnnotateSnapshots,
                )
            }
        }

        // PDF Report Branding
        LcarsDeckCard(
            accentColor = LcarsLavender,
            headerTitle = "PDF Report Header",
            sectionCode = "PDF",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Optional inspector, company, or project subtitle printed at the top of every exported PDF report.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LcarsTextSecondary,
                )
                OutlinedTextField(
                    value = subtitleDraft,
                    onValueChange = {
                        subtitleDraft = it
                        onSetReportSubtitle(it)
                    },
                    label = { Text("Report Subtitle / Company") },
                    placeholder = { Text("e.g., Starfleet Engineering Survey") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = LcarsPeach)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LcarsTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LcarsInkDark,
                checkedTrackColor = LcarsGold,
            ),
        )
    }
}
