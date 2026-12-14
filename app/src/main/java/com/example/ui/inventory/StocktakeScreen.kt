package com.example.ui.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import com.example.ui.common.CompactProductSearchField
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProductVariant
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StocktakeScreen(
    products: List<ProductVariant>,
    isSubmitting: Boolean,
    onSaveStocktake: (productId: String, actualQty: Double, date: String, note: String) -> Unit,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedVariantForDialog by remember { mutableStateOf<ProductVariant?>(null) }
    var filterOnlyDifferences by remember { mutableStateOf(false) }

    val pickableProducts = remember(products) {
        products.filter { it.mergedInto.isNullOrBlank() }
            .distinctBy { it.id }
            .distinctBy { AgroBusinessLogic.duplicateKey(it) }
    }

    val filteredProducts = pickableProducts.filter {
        val label = AgroFormatter.formatVariantLabel(it)
        label.contains(searchQuery, ignoreCase = true) ||
                it.sizeLabel().contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "جرد المخزن الفعلي (مطابقة الأرصدة)",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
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
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Info banner explaining stocktake
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = AgroMintSoft
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "إرشادات الجرد الفعلي:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = AgroDarkGreen
                    )
                    Text(
                        text = "اختر أي صنف واضغط 'تسجيل جرد' لإدخال الرصيد الفعلي الموجود على الأرفف. سيقوم النظام بحساب الفارق تلقائياً وتحديث رصيد المخزن وتسجيل حركة جرد وتوثيقها في سجل العمليات.",
                        fontSize = 12.sp,
                        color = Color.DarkGray,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search bar
            CompactProductSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                focusRequester = remember { FocusRequester() },
                placeholder = "ابحث بالاسم أو الحجم",
                testTag = "stocktake_search_input"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "قائمة الأصناف الجاهزة للجرد (${filteredProducts.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("لا توجد أصناف", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { variant ->
                        StocktakeVariantCard(
                            variant = variant,
                            onStartStocktake = { selectedVariantForDialog = variant }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    selectedVariantForDialog?.let { variant ->
        StocktakeEntryDialog(
            variant = variant,
            isSubmitting = isSubmitting,
            onDismiss = { selectedVariantForDialog = null },
            onConfirm = { actualQty, date, note ->
                onSaveStocktake(variant.id, actualQty, date, note)
                selectedVariantForDialog = null
            }
        )
    }
}

@Composable
fun StocktakeVariantCard(
    variant: ProductVariant,
    onStartStocktake: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("stocktake_item_${variant.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = variant.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
                Text(
                    text = "العبوة: ${variant.sizeLabel()}",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "الرصيد الدفتري (المسجل): ${AgroFormatter.formatQuantity(variant.quantity)} عبوة",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgroForestGreen
                )
            }

            Button(
                onClick = onStartStocktake,
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("btn_stocktake_${variant.id}")
            ) {
                Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تسجيل جرد", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun StocktakeEntryDialog(
    variant: ProductVariant,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (actualQty: Double, date: String, note: String) -> Unit
) {
    var actualQtyStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var noteStr by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val actualQty = actualQtyStr.toDoubleOrNull()
    val difference = if (actualQty != null) actualQty - variant.quantity else null

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Column {
                Text(text = "مطابقة جرد الصنف", fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                Text(text = variant.displayName(), fontSize = 13.sp, color = Color.Gray)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                errorMsg?.let {
                    Text(it, color = Color.Red, fontSize = 12.sp)
                }

                // System quantity
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "الرصيد الدفتري الحالي: ${AgroFormatter.formatQuantity(variant.quantity)} عبوة",
                        modifier = Modifier.padding(10.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                }

                // Actual quantity input
                OutlinedTextField(
                    value = actualQtyStr,
                    onValueChange = { actualQtyStr = it; errorMsg = null },
                    label = { Text("الرصيد الفعلي بعد العد اليدوي") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stocktake_actual_qty_input")
                )

                // Calculated difference preview automatically
                if (difference != null) {
                    val diffColor = when {
                        difference > 0 -> AgroForestGreen
                        difference < 0 -> Color(0xFFDC2626)
                        else -> Color.Gray
                    }
                    val diffLabel = when {
                        difference > 0 -> "فائض: +${AgroFormatter.formatQuantity(difference)} عبوة"
                        difference < 0 -> "عجز: ${AgroFormatter.formatQuantity(difference)} عبوة"
                        else -> "مطابق تماماً (لا يوجد فارق)"
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = diffColor.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "الفارق المحسوب تلقائياً: $diffLabel",
                            color = diffColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Date
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("تاريخ الجرد") },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stocktake_date_input")
                )

                // Note / Reason
                OutlinedTextField(
                    value = noteStr,
                    onValueChange = { noteStr = it },
                    label = { Text("سبب الفارق / ملاحظات الجرد (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("stocktake_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val actual = actualQtyStr.toDoubleOrNull()
                    if (actual == null || actual < 0) {
                        errorMsg = "يرجى إدخال كمية فعلية صحيحة (صفر أو أكبر)"
                        return@Button
                    }
                    onConfirm(actual, dateStr.trim(), noteStr.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                enabled = !isSubmitting,
                modifier = Modifier.testTag("confirm_save_stocktake_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                } else {
                    Text("حفظ وتعديل الرصيد", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("إلغاء", color = Color.Gray)
            }
        }
    )
}
