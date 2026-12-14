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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockMovementFormScreen(
    isIncoming: Boolean,
    preSelectedProduct: ProductVariant?,
    products: List<ProductVariant>,
    settings: UserSettings,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (productId: String, quantity: Double, date: String, party: String, notes: String) -> Unit,
    onBack: () -> Unit
) {
    var selectedProduct by remember {
        mutableStateOf(preSelectedProduct ?: products.firstOrNull())
    }
    var productDropdownExpanded by remember { mutableStateOf(false) }

    var quantityStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var partyStr by remember { mutableStateOf("") }
    var notesStr by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val activeError = localError ?: errorMessage
    val themeColor = if (isIncoming) AgroForestGreen else Color(0xFFB45309)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isIncoming) "وارد مخزني جديد" else "صادر مخزني جديد",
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColor)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Error banner if any
            if (!activeError.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFEE2E2)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFB91C1C))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = activeError,
                            color = Color(0xFFB91C1C),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Product selection
            Text(
                text = "الصنف والعبوة المراد تسجيل الحركة لها:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )

            if (products.isEmpty()) {
                Text(
                    text = "تنبيه: لا يوجد أي أصناف مسجلة حتى الآن! يرجى إضافة صنف أولاً من شاشة الأصناف.",
                    color = Color.Red,
                    fontSize = 13.sp
                )
            } else {
                val pickableProducts = remember(products) {
                    products.filter { it.mergedInto.isNullOrBlank() }
                        .distinctBy { it.id }
                        .distinctBy { AgroBusinessLogic.duplicateKey(it) }
                }

                ExposedDropdownMenuBox(
                    expanded = productDropdownExpanded,
                    onExpandedChange = { productDropdownExpanded = !productDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedProduct?.displayName() ?: "اختر الصنف...",
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                            .testTag("movement_product_selector"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = productDropdownExpanded,
                        onDismissRequest = { productDropdownExpanded = false }
                    ) {
                        pickableProducts.forEach { prod ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(prod.displayName(), fontWeight = FontWeight.Bold)
                                        Text(
                                            "الرصيد بالمخزن: ${AgroFormatter.formatQuantity(prod.quantity)} عبوة",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                },
                                onClick = {
                                    selectedProduct = prod
                                    productDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Current Stock preview card
            selectedProduct?.let { prod ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = AgroMintSoft.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("الرصيد الحالي بالمخزن:", fontSize = 12.sp, color = Color.Gray)
                            Text(
                                text = "${AgroFormatter.formatQuantity(prod.quantity)} عبوة (${prod.sizeLabel()})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                        }
                        if (!isIncoming) {
                            val parsedQty = quantityStr.toDoubleOrNull() ?: 0.0
                            val projected = prod.quantity - parsedQty
                            Column(horizontalAlignment = Alignment.End) {
                                Text("الرصيد المتوقع بعد الصرف:", fontSize = 12.sp, color = Color.Gray)
                                Text(
                                    text = "${AgroFormatter.formatQuantity(projected)} عبوة",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (projected < 0 && !settings.allowNegativeStock) Color.Red else AgroDarkGreen
                                )
                            }
                        }
                    }
                }
            }

            // Quantity input
            OutlinedTextField(
                value = quantityStr,
                onValueChange = { quantityStr = it; localError = null },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("movement_quantity_input"),
                label = { Text(if (isIncoming) "كمية الوارد (عدد العبوات)" else "كمية الصادر (عدد العبوات)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )

            // Date
            OutlinedTextField(
                value = dateStr,
                onValueChange = { dateStr = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("movement_date_input"),
                label = { Text("التاريخ (يوم/شهر/سنة)") },
                leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )

            // Supplier or Destination
            OutlinedTextField(
                value = partyStr,
                onValueChange = { partyStr = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("movement_party_input"),
                label = {
                    Text(
                        if (isIncoming) "المورد / جهة التوريد / المصنع (اختياري)"
                        else "الجهة المستلمة / سبب الصرف (اختياري)"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )

            // Notes
            OutlinedTextField(
                value = notesStr,
                onValueChange = { notesStr = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("movement_notes_input"),
                label = { Text("ملاحظات إضافية (اختياري)") },
                maxLines = 3,
                shape = RoundedCornerShape(10.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Submit Button
            Button(
                onClick = {
                    val prod = selectedProduct
                    if (prod == null) {
                        localError = "يرجى اختيار صنف أولاً"
                        return@Button
                    }
                    val qty = quantityStr.toDoubleOrNull()
                    if (qty == null || qty <= 0) {
                        localError = "يرجى إدخال كمية صحيحة أكبر من الصفر"
                        return@Button
                    }

                    if (!isIncoming && (prod.quantity - qty < 0) && !settings.allowNegativeStock) {
                        localError = "لا يمكن صرف هذه الكمية لأن الرصيد الحالي (${AgroFormatter.formatQuantity(prod.quantity)}) غير كافٍ، وإعدادات النظام لا تسمح بالأرصدة السالبة."
                        return@Button
                    }

                    onSubmit(prod.id, qty, dateStr.trim(), partyStr.trim(), notesStr.trim())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_movement_button"),
                enabled = !isSubmitting && selectedProduct != null,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = themeColor)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(
                        imageVector = if (isIncoming) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isIncoming) "تأكيد وإضافة الوارد للمخزن" else "تأكيد وصرف الصادر من المخزن",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
