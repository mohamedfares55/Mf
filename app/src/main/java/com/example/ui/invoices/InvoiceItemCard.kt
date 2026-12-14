package com.example.ui.invoices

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Invoice
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@Composable
fun InvoiceItemCard(
    invoice: Invoice,
    currencyLabel: String,
    dynamicPaid: Double? = null,
    dynamicRemaining: Double? = null,
    dynamicStatus: String? = null,
    onClick: () -> Unit
) {
    val isCancelled = invoice.isCancelled()
    val finalPaid = dynamicPaid ?: invoice.paidAmount
    val finalRemaining = dynamicRemaining ?: invoice.remaining
    val status = dynamicStatus ?: when {
        finalRemaining <= 0.001 -> "paid"
        finalPaid > 0.001 -> "partial"
        else -> "unpaid"
    }
    val totalAmountColor = when {
        isCancelled -> Color(0xFF9CA3AF)
        status == "paid" -> Color(0xFF15803D)
        status == "partial" -> Color(0xFFB45309)
        else -> Color(0xFFB91C1C)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("invoice_item_${invoice.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCancelled) Color(0xFFFEF2F2) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Internal Number + Status & Source badges + Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = invoice.internalNumber,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCancelled) Color(0xFFDC2626) else AgroDarkGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (invoice.source == "warehouse") AgroMintSoft else Color(0xFFE0E7FF)
                    ) {
                        Text(
                            text = invoice.sourceLabelAr(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (invoice.source == "warehouse") AgroDarkGreen else Color(0xFF3730A3),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (isCancelled) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFFEE2E2)
                        ) {
                            Text(
                                text = "ملغاة",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(6.dp))
                        val (statusText, statusBg, statusColor) = when (status) {
                            "paid" -> Triple("مسددة", Color(0xFFDCFCE7), Color(0xFF15803D))
                            "partial" -> Triple("جزئي", Color(0xFFFEF3C7), Color(0xFFB45309))
                            else -> Triple("غير مسددة", Color(0xFFFEE2E2), Color(0xFFB91C1C))
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = statusBg
                        ) {
                            Text(
                                text = statusText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = invoice.date,
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Customer snapshot row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Person, contentDescription = null, tint = AgroEmerald, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = invoice.customerSnapshot.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.DarkGray
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "• ${invoice.saleTypeLabelAr()}",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Amounts Row: Total, Paid, Remaining
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "الإجمالي:", fontSize = 11.sp, color = Color.Gray)
                    Text(
                        text = "${AgroFormatter.formatMoney(invoice.total)} $currencyLabel",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = totalAmountColor
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "المدفوع:", fontSize = 11.sp, color = Color.Gray)
                    Text(
                        text = "${AgroFormatter.formatMoney(finalPaid)} $currencyLabel",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AgroForestGreen
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "المتبقي:", fontSize = 11.sp, color = Color.Gray)
                    Text(
                        text = "${AgroFormatter.formatMoney(finalRemaining)} $currencyLabel",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (finalRemaining > 0 && !isCancelled) Color(0xFFDC2626) else Color.DarkGray
                    )
                }
            }

            // Retention info if cancelled
            if (isCancelled && invoice.cancelledAt != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFFEE2E2).copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.HourglassBottom, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تاريخ الإلغاء: ${AgroFormatter.formatTimestamp(invoice.cancelledAt)} • ${AgroFormatter.formatRemainingRetention(invoice.cancelledAt)} للحذف",
                            fontSize = 11.sp,
                            color = Color(0xFFB91C1C),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
