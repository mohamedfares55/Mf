package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

data class SegmentOptionItem<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val testTag: String? = null,
    val selectedColor: Color? = null,
    val selectedContentColor: Color? = null
)

enum class AgroSegmentedLayoutMode {
    AUTO_GRID_WRAP,    // CSS grid repeat(auto-fit, minmax(110px, 1fr)): wraps neatly, equal widths
    HORIZONTAL_SCROLL, // For long filter lists: smooth horizontal scroll with scroll snap feel & edge fade
    EQUAL_ROW          // Single row with equal weights (1f each)
}

/**
 * Shared AgroSegmentedControl component:
 * - Solves narrow/broken chips like "من المصنع" breaking into multiple lines.
 * - Every box has identical height (min 44px), uniform padding, border, radius and center alignment.
 * - Arabic labels never break into several lines (whiteSpace nowrap / maxLines = 1).
 * - Adapts fluidly across all device widths (320px, 360px, 390px, 768px, 1024px, 1440px).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> AgroSegmentedControl(
    items: List<SegmentOptionItem<T>>,
    selectedValue: T?,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    layoutMode: AgroSegmentedLayoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
    minBoxWidth: Dp = 110.dp,
    minHeight: Dp = 44.dp,
    defaultSelectedColor: Color = AgroDarkGreen,
    unselectedColor: Color = Color(0xFFF1F5F9),
    unselectedBorderColor: Color = Color(0xFFE2E8F0),
    unselectedTextColor: Color = Color(0xFF0F172A), // Forced dark/black text
    selectedTextColor: Color = Color.White,
    fontSize: TextUnit = 12.5.sp,
    cornerRadius: Dp = 8.dp,
    gap: Dp = 8.dp,
    singleRowScrollOnOverflow: Boolean = false,
    horizontalPadding: Dp = 8.dp,
    verticalPadding: Dp = 6.dp
) {
    if (items.isEmpty()) return

    when (layoutMode) {
        AgroSegmentedLayoutMode.AUTO_GRID_WRAP -> {
            BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
                val availableWidth = maxWidth
                val count = items.size
                val totalGaps = gap * (count - 1).coerceAtLeast(0)
                val widthIfSingleRow = (availableWidth - totalGaps) / count.coerceAtLeast(1)

                if (count > 0 && widthIfSingleRow >= minBoxWidth) {
                    // Fits comfortably in a single row with equal 1f widths
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { item ->
                            val isSelected = selectedValue == item.value
                            AgroSegmentBox(
                                item = item,
                                isSelected = isSelected,
                                onClick = { onItemSelected(item.value) },
                                modifier = Modifier.weight(1f),
                                minHeight = minHeight,
                                cornerRadius = cornerRadius,
                                defaultSelectedColor = defaultSelectedColor,
                                unselectedColor = unselectedColor,
                                unselectedBorderColor = unselectedBorderColor,
                                unselectedTextColor = unselectedTextColor,
                                selectedTextColor = selectedTextColor,
                                fontSize = fontSize,
                                horizontalPadding = horizontalPadding,
                                verticalPadding = verticalPadding
                            )
                        }
                    }
                } else if (singleRowScrollOnOverflow) {
                    val scrollState = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { item ->
                            val isSelected = selectedValue == item.value
                            AgroSegmentBox(
                                item = item,
                                isSelected = isSelected,
                                onClick = { onItemSelected(item.value) },
                                modifier = Modifier.widthIn(min = minBoxWidth),
                                minHeight = minHeight,
                                cornerRadius = cornerRadius,
                                defaultSelectedColor = defaultSelectedColor,
                                unselectedColor = unselectedColor,
                                unselectedBorderColor = unselectedBorderColor,
                                unselectedTextColor = unselectedTextColor,
                                selectedTextColor = selectedTextColor,
                                fontSize = fontSize,
                                horizontalPadding = horizontalPadding,
                                verticalPadding = verticalPadding
                            )
                        }
                    }
                } else {
                    // Wrap neatly with equal-like widths using FlowRow or calculated columns
                    // Calculate columns per row to fill available width equally
                    val columns = ((availableWidth + gap) / (minBoxWidth + gap)).toInt().coerceIn(1, count)
                    val itemWidth = (availableWidth - (gap * (columns - 1))) / columns

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalArrangement = Arrangement.spacedBy(gap),
                        maxItemsInEachRow = columns
                    ) {
                        items.forEach { item ->
                            val isSelected = selectedValue == item.value
                            AgroSegmentBox(
                                item = item,
                                isSelected = isSelected,
                                onClick = { onItemSelected(item.value) },
                                modifier = Modifier.width(itemWidth),
                                minHeight = minHeight,
                                cornerRadius = cornerRadius,
                                defaultSelectedColor = defaultSelectedColor,
                                unselectedColor = unselectedColor,
                                unselectedBorderColor = unselectedBorderColor,
                                unselectedTextColor = unselectedTextColor,
                                selectedTextColor = selectedTextColor,
                                fontSize = fontSize,
                                horizontalPadding = horizontalPadding,
                                verticalPadding = verticalPadding
                            )
                        }
                    }
                }
            }
        }

        AgroSegmentedLayoutMode.EQUAL_ROW -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isSelected = selectedValue == item.value
                    AgroSegmentBox(
                        item = item,
                        isSelected = isSelected,
                        onClick = { onItemSelected(item.value) },
                        modifier = Modifier.weight(1f),
                        minHeight = minHeight,
                        cornerRadius = cornerRadius,
                        defaultSelectedColor = defaultSelectedColor,
                        unselectedColor = unselectedColor,
                        unselectedBorderColor = unselectedBorderColor,
                        unselectedTextColor = unselectedTextColor,
                        selectedTextColor = selectedTextColor,
                        fontSize = fontSize
                    )
                }
            }
        }

        AgroSegmentedLayoutMode.HORIZONTAL_SCROLL -> {
            val scrollState = rememberScrollState()
            Box(modifier = modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val isSelected = selectedValue == item.value
                        AgroSegmentBox(
                            item = item,
                            isSelected = isSelected,
                            onClick = { onItemSelected(item.value) },
                            modifier = Modifier.widthIn(min = minBoxWidth),
                            minHeight = minHeight,
                            cornerRadius = cornerRadius,
                            defaultSelectedColor = defaultSelectedColor,
                            unselectedColor = unselectedColor,
                            unselectedBorderColor = unselectedBorderColor,
                            unselectedTextColor = unselectedTextColor,
                            selectedTextColor = selectedTextColor,
                            fontSize = fontSize
                        )
                    }
                }

                // Edge fade indicators if scrollable
                if (scrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(20.dp)
                            .height(minHeight)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.85f))
                                )
                            )
                    )
                }
                if (scrollState.canScrollBackward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(20.dp)
                            .height(minHeight)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.85f), Color.Transparent)
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> AgroSegmentBox(
    item: SegmentOptionItem<T>,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 44.dp,
    cornerRadius: Dp = 8.dp,
    defaultSelectedColor: Color = AgroDarkGreen,
    unselectedColor: Color = Color(0xFFF1F5F9),
    unselectedBorderColor: Color = Color(0xFFE2E8F0),
    unselectedTextColor: Color = Color(0xFF0F172A),
    selectedTextColor: Color = Color.White,
    fontSize: TextUnit = 12.5.sp,
    horizontalPadding: Dp = 8.dp,
    verticalPadding: Dp = 6.dp
) {
    val containerColor = if (isSelected) {
        item.selectedColor ?: defaultSelectedColor
    } else {
        unselectedColor
    }

    val contentColor = if (isSelected) {
        item.selectedContentColor ?: selectedTextColor
    } else {
        unselectedTextColor
    }

    val border = if (isSelected) {
        null
    } else {
        BorderStroke(1.dp, unselectedBorderColor)
    }

    val shape = RoundedCornerShape(cornerRadius)

    val boxModifier = modifier
        .heightIn(min = minHeight)
        .clip(shape)
        .then(
            if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier
        )
        .clickable { onClick() }

    Surface(
        modifier = boxModifier,
        shape = shape,
        color = containerColor,
        border = border,
        shadowElevation = if (isSelected) 1.dp else 0.dp
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            contentAlignment = Alignment.Center
        ) {
            if (item.subtitle == null) {
                Text(
                    text = item.label,
                    color = contentColor,
                    fontSize = fontSize,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = item.label,
                        color = contentColor,
                        fontSize = fontSize,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        color = if (isSelected) AgroMintSoft else Color(0xFF64748B),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
