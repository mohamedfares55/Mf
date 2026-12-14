package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProductVariant
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.common.CompactProductSearchField
import com.example.ui.theme.AgroDarkGreen

/**
 * Removes "كورتكس" or "cortex" prefix for grouping and alphabetical sorting.
 */
fun cleanBaseNameForSorting(rawBaseName: String): String {
    val trimmed = rawBaseName.trim()
    val cleaned = trimmed.replace(Regex("""^(?:كورتكس|cortex)\s*[-–_:]*\s*""", RegexOption.IGNORE_CASE), "").trim()
    return if (cleaned.isNotEmpty()) cleaned else trimmed
}

/**
 * Normalizes Arabic letters for consistent alphabetical collation.
 */
fun normalizeArabicForSorting(text: String): String {
    return text.lowercase()
        .replace(Regex("""[أإآ]"""), "ا")
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .replace(Regex("""[\s\-_]+"""), " ")
        .trim()
}

/**
 * Converts variant size to common units (Liters for volume, Kilograms for weight)
 * for reliable ascending numerical sorting across sizes (0.5 L before 1 L; 70 g before 1 kg; 5 kg before 10 kg before 20 kg).
 */
fun normalizedSizeInCommonUnit(prod: ProductVariant): Pair<String, Double> {
    var sizeVal = prod.sizeValue
    val unitStr = prod.sizeUnit.trim().lowercase()

    // If sizeVal is 0, infer from unit string or variant name
    if (sizeVal <= 0.0) {
        val combined = "$unitStr ${prod.name.lowercase()}".trim()
        val numMatch = Regex("""([\d]+(?:\.[\d]+)?)""").find(combined)
        if (numMatch != null) {
            sizeVal = numMatch.value.toDoubleOrNull() ?: 0.0
        } else if (combined.contains("نصف") || combined.contains("نص")) {
            sizeVal = 0.5
        } else if (combined.contains("ربع")) {
            sizeVal = 0.25
        } else {
            sizeVal = 1.0
        }
    }

    val clean = unitStr.ifBlank { prod.name.lowercase() }
    return when {
        clean.contains("مل") || clean.contains("ml") || clean.contains("سم") || clean.contains("cm") -> {
            "volume" to (sizeVal * 0.001)
        }
        clean.contains("لتر") || clean.contains("l") || clean.contains("liter") || clean.contains("litre") -> {
            "volume" to sizeVal
        }
        clean.contains("جم") || clean.contains("جرام") || clean.contains("غرام") || clean == "g" || clean == "gm" -> {
            "weight" to (sizeVal * 0.001)
        }
        clean.contains("كجم") || clean.contains("كيلو") || clean == "kg" || clean.contains("كيلوجرام") -> {
            "weight" to sizeVal
        }
        clean.contains("طن") || clean.contains("ton") -> {
            "weight" to (sizeVal * 1000.0)
        }
        else -> {
            "other" to sizeVal
        }
    }
}

/**
 * Normalizes size units and values (kept for backwards compatibility).
 */
fun normalizeUnitAndSize(sizeValue: Double, sizeUnit: String): Pair<String, Double> {
    return normalizedSizeInCommonUnit(ProductVariant(sizeValue = sizeValue, sizeUnit = sizeUnit))
}

/**
 * Sorts products so that sizes of the same product are adjacent and ascending by size:
 * 1. BaseName (alphabetical, with "كورتكس" prefix ignored).
 * 2. Size converted to common unit (0.5 L before 1 L; 70 g before 1 kg; 5 kg before 10 kg before 20 kg).
 */
fun sortProductsForPicker(products: List<ProductVariant>): List<ProductVariant> {
    val validProducts = products.filter { it.mergedInto.isNullOrBlank() }
        .distinctBy { it.id }
        .distinctBy { AgroBusinessLogic.duplicateKey(it) }

    return validProducts.sortedWith(
        compareBy<ProductVariant> {
            val base = it.effectiveBaseName().ifBlank { it.name }
            normalizeArabicForSorting(cleanBaseNameForSorting(base))
        }
        .thenBy {
            val (unitType, _) = normalizedSizeInCommonUnit(it)
            unitType
        }
        .thenBy {
            val (_, commonSize) = normalizedSizeInCommonUnit(it)
            commonSize
        }
    )
}

/**
 * Case-insensitive search that matches any part of display label or baseName,
 * and ignores the word order of "كورتكس".
 */
fun matchesProductSearch(prod: ProductVariant, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true

    val displayLabel = AgroFormatter.displayVariantLabel(prod.effectiveBaseName(), prod.sizeValue, prod.sizeUnit).lowercase()
    val baseName = prod.effectiveBaseName().lowercase()
    val rawName = prod.name.lowercase()

    // 1. Direct substring match
    if (displayLabel.contains(q) || baseName.contains(q) || rawName.contains(q)) {
        return true
    }

    // 2. Token match (independent of word order)
    val tokens = q.split("""\s+""".toRegex()).filter { it.isNotEmpty() }
    val target = "$displayLabel $baseName $rawName"
    if (tokens.isNotEmpty() && tokens.all { target.contains(it) }) {
        return true
    }

    // 3. Ignore word "كورتكس" / "cortex"
    val qWithoutCortex = q.replace("كورتكس", "").replace("cortex", "").trim()
    if (qWithoutCortex.isNotEmpty()) {
        val targetWithoutCortex = target.replace("كورتكس", "").replace("cortex", "").trim()
        if (targetWithoutCortex.contains(qWithoutCortex)) return true
        val subTokens = qWithoutCortex.split("""\s+""".toRegex()).filter { it.isNotEmpty() }
        if (subTokens.isNotEmpty() && subTokens.all { targetWithoutCortex.contains(it) }) return true
    }

    return false
}

/**
 * Reusable searchable product picker dialog.
 * Opens keyboard automatically, shows sorted product list, live filters,
 * and displays "لا توجد نتائج" if nothing matches.
 * Allows custom itemContent to keep each screen's list item appearance unchanged.
 * Spacing between dialog title, search field, and list is reduced to 8.dp.
 */
@Composable
fun ProductPickerDialog(
    products: List<ProductVariant>,
    title: String = "اختيار الصنف",
    onSelectProduct: (ProductVariant) -> Unit,
    onDismiss: () -> Unit,
    selectedId: String? = null,
    itemContent: (@Composable (ProductVariant) -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val sortedProducts = remember(products) {
        sortProductsForPicker(products)
    }

    val filteredProducts = remember(sortedProducts, searchQuery) {
        if (searchQuery.isBlank()) {
            sortedProducts
        } else {
            sortedProducts.filter { matchesProductSearch(it, searchQuery) }
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(120)
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 0.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact search field (36dp) with auto-focused keyboard
                CompactProductSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    focusRequester = focusRequester
                )

                if (filteredProducts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "لا توجد نتائج",
                            color = Color.Gray,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { prod ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectProduct(prod) }
                                    .testTag("product_picker_item_${prod.id}"),
                                shape = RoundedCornerShape(8.dp),
                                color = if (prod.id == selectedId) Color(0xFFF0FAF2) else Color(0xFFF8FAFC),
                                border = BorderStroke(if (prod.id == selectedId) 1.4.dp else 1.dp, if (prod.id == selectedId) AgroDarkGreen else Color(0xFFE2E8F0))
                            ) {
                                if (itemContent != null) {
                                    Box(modifier = Modifier.padding(10.dp)) {
                                        itemContent(prod)
                                    }
                                } else {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = AgroFormatter.displayVariantLabel(prod.effectiveBaseName(), prod.sizeValue, prod.sizeUnit),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = AgroDarkGreen
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "الرصيد: ${AgroFormatter.formatQuantity(prod.quantity)} عبوة | سعر العميل: ${AgroFormatter.formatMoney(prod.customerPrice)} | سعر المزارع: ${AgroFormatter.formatMoney(prod.farmerPrice)}",
                                            fontSize = 11.sp,
                                            color = Color.DarkGray
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_product_picker_dialog_btn")
            ) {
                Text("إلغاء", color = Color.Gray, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Overload for Sales Invoice picker preserving exact item styling and price display.
 */
@Composable
fun ProductPickerDialog(
    products: List<ProductVariant>,
    saleType: String,
    onSelectProduct: (ProductVariant) -> Unit,
    onDismiss: () -> Unit
) {
    ProductPickerDialog(
        products = products,
        title = "اختيار الصنف",
        onSelectProduct = onSelectProduct,
        onDismiss = onDismiss,
        itemContent = { prod ->
            Column {
                Text(
                    text = AgroFormatter.displayVariantLabel(prod.effectiveBaseName(), prod.sizeValue, prod.sizeUnit),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = AgroDarkGreen
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "الرصيد: ${AgroFormatter.formatQuantity(prod.quantity)} عبوة | سعر العميل: ${AgroFormatter.formatMoney(prod.customerPrice)} | سعر المزارع: ${AgroFormatter.formatMoney(prod.farmerPrice)}",
                    fontSize = 11.sp,
                    color = Color.DarkGray
                )
            }
        }
    )
}
