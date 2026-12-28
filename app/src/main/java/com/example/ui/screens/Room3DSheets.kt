package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.FurnitureCatalog
import com.example.domain.FurnitureCategory
import com.example.domain.FurnitureTemplate
import com.example.domain.RoomFurnitureItem
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.example.ui.components.LcarsDividerBar
import com.example.ui.components.LcarsPillButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsInkDark
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsPanelElevated
import com.example.ui.theme.LcarsPeach
import com.example.ui.theme.LcarsTextSecondary
import com.example.ui.theme.SpaceGroteskFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FurnitureCatalogSheet(
    unitSystem: UnitSystem,
    onAddTemplate: (FurnitureTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf<FurnitureCategory?>(null) }

    val filtered = remember(selectedCategory) {
        if (selectedCategory == null) FurnitureCatalog.templates
        else FurnitureCatalog.templates.filter { it.category == selectedCategory }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "OBJECT REPLICATOR CATALOG",
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                letterSpacing = 1.2.sp,
                color = LcarsGold,
            )
            LcarsDividerBar(colors = listOf(LcarsGold, LcarsLavender, LcarsBlue))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LcarsGold,
                            selectedLabelColor = LcarsInkDark,
                        ),
                    )
                }
                items(FurnitureCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LcarsLavender,
                            selectedLabelColor = LcarsInkDark,
                        ),
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(340.dp),
            ) {
                items(filtered, key = { it.type }) { template ->
                    Surface(
                        onClick = {
                            onAddTemplate(template)
                            onDismiss()
                        },
                        color = LcarsPanelElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, Color(template.defaultColorHex).copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("catalog_item_${template.type}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(template.defaultColorHex)),
                                )
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Add ${template.label}",
                                    tint = LcarsGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = template.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = LcarsPeach,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${UnitFormatter.formatLinear(template.widthMeters, unitSystem)} × ${UnitFormatter.formatLinear(template.depthMeters, unitSystem)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = LcarsTextSecondary,
                            )
                            Text(
                                text = "H ${UnitFormatter.formatLinear(template.heightMeters, unitSystem)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = LcarsBlue,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditFurnitureSheet(
    item: RoomFurnitureItem,
    unitSystem: UnitSystem,
    onUpdate: (RoomFurnitureItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val suffix = UnitFormatter.linearUnitSuffix(unitSystem)
    var label by remember { mutableStateOf(item.label) }
    var widthTxt by remember { mutableStateOf(String.format("%.2f", UnitFormatter.toEditableValue(item.widthMeters, unitSystem))) }
    var depthTxt by remember { mutableStateOf(String.format("%.2f", UnitFormatter.toEditableValue(item.depthMeters, unitSystem))) }
    var heightTxt by remember { mutableStateOf(String.format("%.2f", UnitFormatter.toEditableValue(item.heightMeters, unitSystem))) }
    var selectedColor by remember { mutableLongStateOf(item.colorHex) }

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
                text = "MODIFY OBJECT",
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                letterSpacing = 1.2.sp,
                color = LcarsLavender,
            )
            LcarsDividerBar()

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Object Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = widthTxt,
                    onValueChange = { widthTxt = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Width ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = depthTxt,
                    onValueChange = { depthTxt = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Depth ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = heightTxt,
                    onValueChange = { heightTxt = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Height ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                "COLOR FINISH",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = LcarsGold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FurnitureCatalog.paletteColors.forEach { hex ->
                    val isSelected = selectedColor == hex
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.Transparent,
                                shape = CircleShape,
                            )
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .clickable { selectedColor = hex },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LcarsPillButton(
                    text = "Cancel",
                    color = LcarsBlue,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                LcarsPillButton(
                    text = "Apply",
                    code = "MOD",
                    color = LcarsGold,
                    onClick = {
                        val w = widthTxt.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) } ?: item.widthMeters
                        val d = depthTxt.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) } ?: item.depthMeters
                        val h = heightTxt.toDoubleOrNull()?.let { UnitFormatter.fromEditableValue(it, unitSystem) } ?: item.heightMeters
                        onUpdate(
                            item.copy(
                                label = label.trim().ifEmpty { item.label },
                                widthMeters = w.coerceIn(0.15, 20.0),
                                depthMeters = d.coerceIn(0.15, 20.0),
                                heightMeters = h.coerceIn(0.02, 10.0),
                                colorHex = selectedColor,
                            ),
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.3f),
                )
            }
        }
    }
}
