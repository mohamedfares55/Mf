package com.example.ui.invoices

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.ProductVariant
import com.example.data.model.SalesReturn
import com.example.data.model.SalesReturnItem
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesReturnScreen(
    invoice: Invoice,
    existingReturns: List<SalesReturn> = emptyList(),
    currencyLabel: String = "جنيه",
    isSubmitting: Boolean = false,
    onConfirmReturn: (SalesReturn) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val invoiceReturns = remember(existingReturns, invoice.id) {
        existingReturns.filter { it.invoiceId == invoice.id }
    }

    // Compute per-line max returnable quantities = sold - already returned
    // available = sold - alreadyReturned; never negative, never above sold quantity
    val maxQuantities = remember(invoice.items, invoiceReturns) {
        val remainingReturnedPool = mutableMapOf<String, Double>()
        for (ret in invoiceReturns) {
            for (rItem in ret.items) {
                val key = returnItemKey(rItem.productId, rItem.productName, rItem.sizeLabel)
                remainingReturnedPool[key] = AgroFormatter.roundTo2(
                    (remainingReturnedPool[key] ?: 0.0) + rItem.quantity
                )
            }
        }
        invoice.items.map { item ->
            val key = returnItemKey(item.productId, item.productName, item.sizeLabel)
            val already = remainingReturnedPool[key] ?: 0.0
            val absorbed = minOf(item.quantity, already)
            remainingReturnedPool[key] = AgroFormatter.roundTo2(maxOf(0.0, already - absorbed))
            val available = AgroFormatter.roundTo2(maxOf(0.0, item.quantity - absorbed))
            available.coerceIn(0.0, item.quantity)
        }
    }

    val qtyTexts = remember(invoice.id, invoice.items.size) {
        mutableStateListOf<String>().apply {
            repeat(invoice.items.size) { add("0") }
        }
    }

    val parsedQuantities = invoice.items.indices.map { idx ->
        val raw = parseReturnNumber(qtyTexts.getOrNull(idx) ?: "0")
        raw.coerceIn(0.0, maxQuantities.getOrElse(idx) { 0.0 })
    }

    val returnTotal = AgroFormatter.roundTo2(
        invoice.items.indices.sumOf { idx ->
            val qty = parsedQuantities[idx]
            val price = invoice.items[idx].unitPrice
            AgroFormatter.roundTo2(qty * price)
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "مرتجع",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "فاتورة ${invoice.internalNumber} · ${invoice.date}",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sales_return_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AgroDarkGreen)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Customer & Invoice Total Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "العميل: ${invoice.customerSnapshot.name}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "الإجمالي: ${AgroFormatter.formatMoney(invoice.total)} $currencyLabel",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                }
            }

            // Amber hint line
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFEF3C7),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFFB45309),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "الكميات اللي هترجع بتتخصم من الفاتورة وترجع للمخزون تلقائي",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF92400E)
                    )
                }
            }

            // Items list (compact rows, 6dp spacing, 10dp card radius, 8dp inner padding, min height 68dp)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(invoice.items) { idx, item ->
                    val maxQty = maxQuantities.getOrElse(idx) { 0.0 }
                    val curQty = parsedQuantities.getOrElse(idx) { 0.0 }
                    val lineValue = AgroFormatter.roundTo2(curQty * item.unitPrice)
                    val (nameOnly, unitChip) = extractReturnLineNameAndUnit(item)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .testTag("sales_return_item_card_$idx"),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // On the right (Start in RTL): Item name + unit chip, and under it the annotated meta line
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = nameOnly,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (unitChip.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = AgroMintSoft
                                        ) {
                                            Text(
                                                text = unitChip,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AgroDarkGreen,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                val metaText = buildAnnotatedString {
                                    withStyle(SpanStyle(color = Color(0xFF64748B))) {
                                        append("مبيع ${AgroFormatter.formatQuantity(item.quantity)} · ")
                                    }
                                    withStyle(SpanStyle(color = Color(0xFFB91C1C), fontWeight = FontWeight.Bold)) {
                                        append("متاح ${AgroFormatter.formatQuantity(maxQty)}")
                                    }
                                    withStyle(SpanStyle(color = Color(0xFF64748B))) {
                                        append(" · سعر ${AgroFormatter.formatMoney(item.unitPrice)}")
                                    }
                                }

                                Text(
                                    text = metaText,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // On the left (End in RTL): Stepper (− [field] +) and line value
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isSubmitting && curQty > 0.0) {
                                            val next = AgroFormatter.roundTo2(maxOf(0.0, curQty - 1.0))
                                            qtyTexts[idx] = formatReturnInputValue(next)
                                        }
                                        .testTag("sales_return_minus_$idx"),
                                    shape = CircleShape,
                                    color = if (!isSubmitting && curQty > 0.0) Color(0xFFF1F5F9) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Remove,
                                            contentDescription = "إنقاص الكمية",
                                            tint = if (!isSubmitting && curQty > 0.0) AgroDarkGreen else Color(0xFF94A3B8),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }

                                BasicTextField(
                                    value = qtyTexts.getOrElse(idx) { "0" },
                                    onValueChange = { rawInput ->
                                        val sanitized = sanitizeDecimalInput(rawInput)
                                        val parsed = sanitized.toDoubleOrNull()
                                        if (parsed != null && parsed > maxQty) {
                                            qtyTexts[idx] = formatReturnInputValue(maxQty)
                                        } else {
                                            qtyTexts[idx] = sanitized
                                        }
                                    },
                                    enabled = !isSubmitting && maxQty > 0.0,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = Color(0xFF0F172A)
                                    ),
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(30.dp)
                                        .testTag("sales_return_qty_input_$idx"),
                                    decorationBox = { innerTextField ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, if (curQty > 0.0) AgroDarkGreen else Color(0xFFCBD5E1)),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                innerTextField()
                                            }
                                        }
                                    }
                                )

                                Surface(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isSubmitting && curQty < maxQty - 0.0001) {
                                            val next = AgroFormatter.roundTo2(minOf(maxQty, curQty + 1.0))
                                            qtyTexts[idx] = formatReturnInputValue(next)
                                        }
                                        .testTag("sales_return_plus_$idx"),
                                    shape = CircleShape,
                                    color = if (!isSubmitting && curQty < maxQty - 0.0001) AgroMintSoft else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (!isSubmitting && curQty < maxQty - 0.0001) AgroEmerald.copy(alpha = 0.5f) else Color(0xFFE2E8F0))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "زيادة الكمية",
                                            tint = if (!isSubmitting && curQty < maxQty - 0.0001) AgroDarkGreen else Color(0xFF94A3B8),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = AgroFormatter.formatMoney(lineValue),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (lineValue > 0.0) Color(0xFF15803D) else Color(0xFF64748B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }
            }

            // Compact Total Card ~44dp tall
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إجمالي المرتجع",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen
                    )
                    Text(
                        text = "${AgroFormatter.formatMoney(returnTotal)} $currencyLabel",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF15803D),
                        modifier = Modifier.testTag("sales_return_total_value")
                    )
                }
            }

            // Action Buttons
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    val itemsToReturn = invoice.items.mapIndexedNotNull { idx, item ->
                        val qty = AgroFormatter.roundTo2(parsedQuantities[idx])
                        if (qty <= 0.0) {
                            null
                        } else {
                            val unitPrice = AgroFormatter.roundTo2(item.unitPrice)
                            SalesReturnItem(
                                productId = item.productId,
                                productName = item.productName,
                                sizeLabel = item.sizeLabel,
                                quantity = qty,
                                unitPrice = unitPrice,
                                lineTotal = AgroFormatter.roundTo2(qty * unitPrice)
                            )
                        }
                    }
                    if (itemsToReturn.isEmpty()) return@Button
                    val sr = SalesReturn(
                        invoiceId = invoice.id,
                        invoiceNumber = invoice.internalNumber,
                        customerId = invoice.customerId.ifBlank { invoice.customerSnapshot.id },
                        customerNameSnapshot = invoice.customerSnapshot.name,
                        date = AgroFormatter.currentDateString(),
                        items = itemsToReturn,
                        total = AgroFormatter.roundTo2(itemsToReturn.sumOf { it.lineTotal })
                    )
                    onConfirmReturn(sr)
                },
                enabled = returnTotal > 0.0 && !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("confirm_sales_return_btn"),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D))
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "تأكيد المرتجع",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            TextButton(
                onClick = onBack,
                enabled = !isSubmitting,
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cancel_sales_return_btn")
            ) {
                Text(
                    text = "إلغاء",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF64748B)
                )
            }
        }
    }
}

private fun returnItemKey(productId: String, productName: String, sizeLabel: String): String {
    return if (productId.isNotBlank()) "pid:${productId.trim()}"
    else "name:${productName.trim()}|${sizeLabel.trim()}"
}

private fun parseReturnNumber(raw: String): Double {
    val clean = sanitizeDecimalInput(raw)
    return clean.toDoubleOrNull() ?: 0.0
}

private fun sanitizeDecimalInput(raw: String): String {
    val western = raw
        .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
        .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
        .replace('٫', '.')
        .replace(',', '.')
    val sb = StringBuilder()
    var seenDot = false
    for (ch in western) {
        if (ch in '0'..'9') {
            sb.append(ch)
        } else if (ch == '.' && !seenDot) {
            seenDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

private fun formatReturnInputValue(value: Double): String {
    val rounded = AgroFormatter.roundTo2(value)
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

private fun extractReturnLineNameAndUnit(item: InvoiceLineItem): Pair<String, String> {
    val cleanSize = item.sizeLabel
        .replace("\u2067", "")
        .replace("\u2068", "")
        .replace("\u2069", "")
        .trim()
    val sizeMatch = Regex("""^([\d.]+)\s*(.*)$""").find(cleanSize)
    val num = sizeMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val unit = sizeMatch?.groupValues?.getOrNull(2)?.trim() ?: ""

    val cleanName = item.productName
        .replace("\u2067", "")
        .replace("\u2068", "")
        .replace("\u2069", "")
        .trim()

    var cur = cleanName
    while (true) {
        val next = ProductVariant.deriveBaseName(cur).trim()
        if (next == cur || next.isEmpty()) break
        cur = next
    }
    val base = cur.trimEnd('-', '–', '—', '_', ' ').trim()
    val nameOnly = AgroFormatter.formatBaseName(base.ifBlank { cleanName })

    val sizePart = if (num != null && num > 0.0 && unit.isNotBlank()) {
        AgroFormatter.displaySizePart(num, unit)
    } else if (cleanSize.isNotEmpty()) {
        cleanSize
    } else {
        ""
    }
    return Pair(nameOnly, sizePart)
}
