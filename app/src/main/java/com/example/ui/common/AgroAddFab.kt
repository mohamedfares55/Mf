package com.example.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AgroDarkGreen

/**
 * Shared compact Floating Action Button for adding items/lines.
 * Displays only a "+" icon with no text.
 * Matches the SmallFloatingActionButton design of ProductsScreen / app lists.
 *
 * CRITICAL: The app layout is RTL (Arabic). To guarantee this button is on the
 * physical LEFT of the screen regardless of surrounding RTL direction without any clipping,
 * it enforces LayoutDirection.Ltr locally for positioning at BottomStart (physical bottom-left).
 */
@Composable
fun AgroAddFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String = "agro_add_fab",
    containerColor: Color = AgroDarkGreen
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomStart
        ) {
            SmallFloatingActionButton(
                onClick = onClick,
                containerColor = containerColor,
                contentColor = Color.White,
                shape = FloatingActionButtonDefaults.smallShape,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = modifier
                    .testTag(testTag)
                    .padding(start = 16.dp, bottom = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = contentDescription,
                    tint = Color.White
                )
            }
        }
    }
}
