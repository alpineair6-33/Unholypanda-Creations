package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcarsAmber
import com.example.ui.theme.LcarsBlue
import com.example.ui.theme.LcarsGold
import com.example.ui.theme.LcarsInkDark
import com.example.ui.theme.LcarsLavender
import com.example.ui.theme.LcarsPeach
import com.example.ui.theme.LcarsPeriwinkle
import com.example.ui.theme.LcarsVoid
import com.example.ui.theme.SpaceGroteskFamily

/**
 * Iconic Star Trek LCARS sweeping L-elbow header band framing each screen.
 */
@Composable
fun LcarsHeaderBand(
    title: String,
    codeLabel: String,
    modifier: Modifier = Modifier,
    accentColor: Color = LcarsGold,
    secondaryBarColor: Color = LcarsBlue,
    trailingBarColor: Color = LcarsLavender,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Sweeping LCARS elbow corner block
            Canvas(
                modifier = Modifier
                    .width(72.dp)
                    .height(42.dp),
            ) {
                val w = size.width
                val h = size.height
                val barH = 14.dp.toPx()
                val railW = 28.dp.toPx()
                val outerR = 24.dp.toPx()
                val innerR = 12.dp.toPx()

                val path = Path().apply {
                    moveTo(0f, outerR)
                    quadraticTo(0f, 0f, outerR, 0f)
                    lineTo(w, 0f)
                    lineTo(w, barH)
                    lineTo(railW + innerR, barH)
                    quadraticTo(railW, barH, railW, barH + innerR)
                    lineTo(railW, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path, color = accentColor)
            }

            Spacer(Modifier.width(4.dp))

            // Horizontal segmented LCARS strip next to title
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title.uppercase(),
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = 1.6.sp,
                        color = LcarsPeach,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    Surface(
                        color = secondaryBarColor,
                        shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                    ) {
                        Text(
                            text = codeLabel.uppercase(),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            color = LcarsInkDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }

                // Signature segmented color strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier
                            .weight(2.2f)
                            .height(6.dp)
                            .background(secondaryBarColor),
                    )
                    Box(
                        Modifier
                            .weight(1.1f)
                            .height(6.dp)
                            .background(LcarsPeach),
                    )
                    Box(
                        Modifier
                            .weight(0.7f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                            .background(trailingBarColor),
                    )
                }
            }

            if (trailingContent != null) {
                Spacer(Modifier.width(8.dp))
                trailingContent()
            }
        }
    }
}

/**
 * Tactile LCARS capsule pill button with crisp high-contrast ink and bottom-right numeric tag.
 */
@Composable
fun LcarsPillButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    code: String? = null,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    testTag: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    val bg = if (enabled) color else color.copy(alpha = 0.35f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = bg,
        shape = RoundedCornerShape(percent = 50),
        modifier = modifier
            .height(height)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text.uppercase(),
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 1.0.sp,
                color = LcarsInkDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (code != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = code,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = LcarsInkDark.copy(alpha = 0.7f),
                )
            }
        }
    }
}

/**
 * Vertical LCARS section rail card — crisp dark deck surface with rounded left accent stripe.
 */
@Composable
fun LcarsDeckCard(
    accentColor: Color,
    modifier: Modifier = Modifier,
    sectionCode: String? = null,
    headerTitle: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 12.dp, bottomEnd = 12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (headerTitle != null || sectionCode != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(26.dp)
                            .background(accentColor),
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .background(accentColor.copy(alpha = 0.22f))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = (headerTitle ?: "").uppercase(),
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            color = accentColor,
                            maxLines = 1,
                        )
                    }
                    if (sectionCode != null) {
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .background(accentColor)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sectionCode.uppercase(),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = LcarsInkDark,
                            )
                        }
                    }
                }
            } else {
                // Thin top signature strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                ) {
                    Box(Modifier.width(36.dp).height(6.dp).background(accentColor))
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.weight(1f).height(6.dp).background(accentColor.copy(alpha = 0.45f)))
                }
            }
            Box(modifier = Modifier.padding(14.dp)) {
                content()
            }
        }
    }
}

/**
 * Compact LCARS decorative segmented divider bar.
 */
@Composable
fun LcarsDividerBar(
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(LcarsGold, LcarsPeach, LcarsBlue, LcarsPeriwinkle),
    height: Dp = 5.dp,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        colors.forEachIndexed { idx, color ->
            val weight = when (idx) {
                0 -> 2.4f
                1 -> 1.1f
                2 -> 1.6f
                else -> 0.8f
            }
            Box(
                modifier = Modifier
                    .weight(weight)
                    .height(height)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(color),
            )
        }
    }
}

/**
 * Iconic horizontal pill tab chip used inside bottom LCARS bar & segmented selectors.
 */
@Composable
fun LcarsTabPill(
    label: String,
    code: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val bgColor = if (selected) accentColor else LcarsVoid
    val textColor = if (selected) LcarsInkDark else accentColor
    val borderColor = if (selected) accentColor else accentColor.copy(alpha = 0.55f)

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(percent = 50),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, borderColor),
        modifier = modifier
            .height(48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = code,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = textColor.copy(alpha = if (selected) 0.72f else 0.75f),
                letterSpacing = 0.6.sp,
            )
            Text(
                text = label.uppercase(),
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.0.sp,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Classic LCARS side-rail status stripe for lists & metric panels.
 */
@Composable
fun LcarsSideRailStripe(
    color: Color,
    height: Dp,
    code: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(if (code != null) 28.dp else 10.dp)
            .height(height)
            .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
            .background(color),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (code != null) {
            Text(
                text = code,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                color = LcarsInkDark,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
    }
}
