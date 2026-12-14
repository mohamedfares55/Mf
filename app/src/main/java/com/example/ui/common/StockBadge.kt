package com.example.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StockStatus
import com.example.ui.theme.StockInStock
import com.example.ui.theme.StockLow
import com.example.ui.theme.StockOut

@Composable
fun StockBadge(status: StockStatus, modifier: Modifier = Modifier) {
    val (bgColor, textColor, label) = when (status) {
        StockStatus.IN_STOCK -> Triple(Color(0xFFDCFCE7), StockInStock, "متوفر")
        StockStatus.LOW_STOCK -> Triple(Color(0xFFFEF3C7), StockLow, "مخزون منخفض")
        StockStatus.OUT_OF_STOCK -> Triple(Color(0xFFFEE2E2), StockOut, "نفد المخزون")
    }

    Box(
        modifier = modifier
            .background(bgColor, shape = RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
