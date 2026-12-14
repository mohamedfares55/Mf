package com.example.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Sanitizer
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.OutgoingLineItem
import com.example.data.model.ProductTaxonomy
import com.example.data.model.ProductVariant
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.common.ProductPickerDialog
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft
import com.example.ui.theme.AgroSurfaceVariant
import com.example.ui.theme.CardBorder

/**
 * OUTGOING "صادر جديد (إذن صرف)" — نفس تصميم شاشة «وارد جديد»:
 * هيدر أخضر متدرج باللوجو، أقسام بعناوين أيقونات، كروت بيضاء، وبار سفلي فيه
 * (إضافة سطر + حفظ الصادر + إلغاء) يطلع فوق الكيبورد بـ imePadding.
 */
data class OutgoingFormRow(
    val selectedProduct: ProductVariant? = null,
    val quantityStr: String = "",
    val quantityNote: String = "",
    val notes: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutgoingFormScreen(
    products: List<ProductVariant>,
    settings: UserSettings,
    preSelectedProduct: ProductVariant?,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (
        officerInCharge: String,
        category: String,
        categoryOther: String,
        date: String,
        destinationReason: String,
        totalValue: Double?,
        notes: String,
        items: List<OutgoingLineItem>
    ) -> Unit,
    onBack: () -> Unit
) {
    // نوع الصادر: رش | تسميد | نوع آخر
    var outgoingType by remember {
        mutableStateOf(preSelectedProduct?.normalizedCategory()?.ifBlank { "spray" } ?: "spray")
    }
    var outgoingTypeOther by remember { mutableStateOf(preSelectedProduct?.categoryOther ?: "") }

    // بيانات الصرف
    var officerInCharge by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var destinationReason by remember { mutableStateOf("") }
    var totalValueStr by remember { mutableStateOf("") }
    var generalNotes by remember { mutableStateOf("") }

    // فلتر تصنيف الأصناف: قسم رئيسي ثم نوع
    var filterMain by remember { mutableStateOf("") }
    var filterSub by remember { mutableStateOf("") }

    val rows = remember {
        mutableStateListOf(
            OutgoingFormRow(selectedProduct = preSelectedProduct ?: products.firstOrNull())
        )
    }

    var localError by remember { mutableStateOf<String?>(null) }
    val activeError = localError ?: errorMessage

    val filteredProducts = remember(products, outgoingType, filterMain, filterSub) {
        products.filter { it.mergedInto.isNullOrBlank() }
            .distinctBy { it.id }
            .distinctBy { AgroBusinessLogic.duplicateKey(it) }
            .filter { p ->
                val norm = p.normalizedCategory()
                norm == outgoingType || norm.isBlank()
            }
            .filter { p ->
                when {
                    filterSub.isNotBlank() -> p.effectiveSubCategory() == filterSub
                    filterMain.isNotBlank() -> p.effectiveMainCategory() == filterMain
                    else -> true
                }
            }
    }

    fun submitForm() {
        val officer = officerInCharge.trim()
        if (officer.isBlank()) {
            localError = "يرجى إدخال اسم المسؤول عن عملية الصرف"
            return
        }
        if (outgoingType == "other" && outgoingTypeOther.trim().isBlank()) {
            localError = "يرجى تحديد نوع الصادر عند اختيار (نوع آخر)"
            return
        }
        if (rows.isEmpty()) {
            localError = "يجب إضافة صنف واحد على الأقل"
            return
        }

        val itemsToSubmit = mutableListOf<OutgoingLineItem>()
        for ((idx, row) in rows.withIndex()) {
            val prod = row.selectedProduct
            if (prod == null) {
                localError = "يرجى اختيار الصنف للسطر رقم ${idx + 1}"
                return
            }
            val qty = row.quantityStr.toDoubleOrNull()
            if (qty == null || qty <= 0) {
                localError = "يرجى إدخال كمية صحيحة أكبر من الصفر للسطر رقم ${idx + 1}"
                return
            }
            if (!settings.allowNegativeStock && (prod.quantity - qty < 0)) {
                localError = "لا يمكن صرف هذه الكمية للصنف (${prod.displayName()}) لأن الرصيد الحالي (${AgroFormatter.formatQuantity(prod.quantity)}) غير كافٍ، وإعدادات النظام لا تسمح بالأرصدة السالبة."
                return
            }
            itemsToSubmit.add(
                OutgoingLineItem(
                    productId = prod.id,
                    productName = prod.name,
                    sizeLabel = prod.sizeLabel(),
                    quantity = qty,
                    quantityNote = row.quantityNote.trim(),
                    notes = row.notes.trim()
                )
            )
        }

        localError = null
        onSubmit(
            officer,
            outgoingType,
            outgoingTypeOther.trim(),
            dateStr.trim(),
            destinationReason.trim(),
            totalValueStr.toDoubleOrNull(),
            generalNotes.trim(),
            itemsToSubmit
        )
    }

    Scaffold(
        containerColor = AgroSurfaceVariant,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .background(Brush.horizontalGradient(listOf(AgroDarkGreen, AgroEmerald)))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "صادر جديد (إذن صرف)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.weight(1f))

                Image(
                    painter = painterResource(id = R.drawable.agro_cortex_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = "Agro Cortex",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "للاسمدة والمخصبات الزراعية",
                        fontSize = 8.5.sp,
                        color = Color.White
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                rows.add(OutgoingFormRow(selectedProduct = filteredProducts.firstOrNull()))
                            }
                            .testTag("add_outgoing_line_fab"),
                        shape = CircleShape,
                        color = AgroEmerald
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "إضافة صنف",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { submitForm() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_outgoing_voucher_btn"),
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "حفظ الصادر",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CardBorder),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = "إلغاء",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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

            // 1) نوع الصادر
            SectionTitle(icon = Icons.Default.LocalShipping, title = "نوع الصادر (مطلوب) *")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutgoingChoicePill(
                    text = "رش",
                    selected = outgoingType == "spray",
                    onClick = { outgoingType = "spray"; localError = null },
                    testTag = "outgoing_type_spray",
                    modifier = Modifier.weight(1f)
                )
                OutgoingChoicePill(
                    text = "تسميد",
                    selected = outgoingType == "fertilizer",
                    onClick = { outgoingType = "fertilizer"; localError = null },
                    testTag = "outgoing_type_fertilizer",
                    modifier = Modifier.weight(1f)
                )
                OutgoingChoicePill(
                    text = "نوع آخر",
                    selected = outgoingType == "other",
                    onClick = { outgoingType = "other"; localError = null },
                    testTag = "outgoing_type_other",
                    modifier = Modifier.weight(1f)
                )
            }

            if (outgoingType == "other") {
                OutlinedTextField(
                    value = outgoingTypeOther,
                    onValueChange = { outgoingTypeOther = it; localError = null },
                    label = { Text("نوع الصادر بالتفصيل (مطلوب) *") },
                    placeholder = { Text("مثال: صيانة، عينات، مكافحة...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("outgoing_type_other_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }

            // 2) بيانات الصرف
            SectionTitle(icon = Icons.Default.Groups, title = "بيانات الصرف")
            OutlinedTextField(
                value = officerInCharge,
                onValueChange = { officerInCharge = it; localError = null },
                label = { Text("اسم المسؤول عن عملية الصرف (مطلوب) *") },
                placeholder = { Text("اسم المهندس أو أمين المخزن المسؤول") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_officer_input"),
                shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
                value = dateStr,
                onValueChange = { dateStr = it },
                label = { Text("التاريخ (يوم/شهر/سنة) *") },
                leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_date_input"),
                shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
                value = destinationReason,
                onValueChange = { destinationReason = it },
                label = { Text("الوجهة / سبب الصرف (اختياري)") },
                placeholder = { Text("مثال: محطة الإنتاج، مزرعة التجربة، صرف إداري...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_destination_input"),
                shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
                value = totalValueStr,
                onValueChange = { totalValueStr = it },
                label = { Text("قيمة العملية (${settings.currencyLabel}) (اختياري)") },
                placeholder = { Text("إذا تم تحديد قيمة مالية ستظهر في فاتورة الصادر") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_total_value_input"),
                shape = RoundedCornerShape(10.dp)
            )

            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

            // 3) فلتر تصنيف الأصناف
            SectionTitle(icon = Icons.Default.Category, title = "تصنيف الأصناف")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutgoingChoicePill(
                    text = "كل الأصناف",
                    selected = filterMain.isBlank(),
                    onClick = { filterMain = ""; filterSub = "" },
                    testTag = "outgoing_filter_all",
                    modifier = Modifier.weight(1f)
                )
                OutgoingChoicePill(
                    text = "مبيدات",
                    selected = filterMain == ProductTaxonomy.MAIN_PESTICIDE,
                    onClick = {
                        filterMain = ProductTaxonomy.MAIN_PESTICIDE
                        filterSub = ""
                    },
                    testTag = "outgoing_filter_pesticide",
                    modifier = Modifier.weight(1f)
                )
                OutgoingChoicePill(
                    text = "أسمدة",
                    selected = filterMain == ProductTaxonomy.MAIN_FERTILIZER,
                    onClick = {
                        filterMain = ProductTaxonomy.MAIN_FERTILIZER
                        filterSub = ""
                    },
                    testTag = "outgoing_filter_fertilizer",
                    modifier = Modifier.weight(1f)
                )
            }

            if (filterMain.isNotBlank()) {
                val subs = ProductTaxonomy.subCategoriesFor(filterMain)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    subs.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { sub ->
                                OutgoingChoicePill(
                                    text = ProductTaxonomy.subLabel(sub),
                                    selected = filterSub == sub,
                                    onClick = { filterSub = if (filterSub == sub) "" else sub },
                                    testTag = "outgoing_filter_sub_$sub",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4) الأصناف المراد صرفها
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(
                    icon = Icons.Default.Inventory2,
                    title = "الأصناف المراد صرفها (${rows.size})",
                    modifier = Modifier.weight(1f)
                )
            }

            rows.forEachIndexed { index, row ->
                OutgoingLineItemEditor(
                    index = index,
                    row = row,
                    filteredProducts = filteredProducts,
                    allowNegativeStock = settings.allowNegativeStock,
                    onUpdate = { updated -> rows[index] = updated },
                    onRemove = {
                        if (rows.size > 1) {
                            rows.removeAt(index)
                        } else {
                            localError = "يجب أن يحتوي إذن الصرف على سطر صنف واحد على الأقل"
                        }
                    }
                )
            }

            // 5) ملاحظات
            SectionTitle(icon = Icons.Default.Notes, title = "ملاحظات على الإذن")
            OutlinedTextField(
                value = generalNotes,
                onValueChange = { generalNotes = it },
                label = { Text("ملاحظات إضافية (اختياري)") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_general_notes_input"),
                shape = RoundedCornerShape(10.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutgoingLineItemEditor(
    index: Int,
    row: OutgoingFormRow,
    filteredProducts: List<ProductVariant>,
    allowNegativeStock: Boolean,
    onUpdate: (OutgoingFormRow) -> Unit,
    onRemove: () -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("outgoing_line_card_$index"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "صنف #${index + 1}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroForestGreen
                )
                IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف السطر",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // أيقونة التصنيف + اختيار الصنف
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val sub = row.selectedProduct?.effectiveSubCategory().orEmpty()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = outgoingCategoryTint(sub)
                ) {
                    Box(modifier = Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = outgoingCategoryIcon(sub),
                            contentDescription = null,
                            tint = outgoingCategoryTintText(sub),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = row.selectedProduct?.let { p -> AgroFormatter.formatVariantLabel(p) }
                            ?: "اختر الصنف المراد صرفه...",
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = {
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = AgroDarkGreen
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("outgoing_product_selector_$index"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { showPicker = true }
                    )
                }
            }

            if (showPicker) {
                ProductPickerDialog(
                    products = filteredProducts,
                    title = "اختيار الصنف للصرف",
                    onSelectProduct = { p ->
                        onUpdate(row.copy(selectedProduct = p))
                        showPicker = false
                    },
                    onDismiss = { showPicker = false },
                    itemContent = { p ->
                        val isUnclassified = p.normalizedCategory().isBlank()
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = p.displayName(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = AgroDarkGreen
                                )
                                if (isUnclassified) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFFFEF3C7)
                                    ) {
                                        Text(
                                            text = "غير مصنف",
                                            color = Color(0xFFB45309),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "الرصيد المتاح بالمخزن: ${AgroFormatter.formatQuantity(p.quantity)} عبوة",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                )
            }

            // الرصيد الحالي والمتبقي بعد الصرف
            row.selectedProduct?.let { prod ->
                val parsedQty = row.quantityStr.toDoubleOrNull() ?: 0.0
                val projected = prod.quantity - parsedQty
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = AgroMintSoft.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الرصيد الحالي: ${AgroFormatter.formatQuantity(prod.quantity)} عبوة",
                            fontSize = 11.sp,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "المتبقي بعد الصرف: ${AgroFormatter.formatQuantity(projected)} عبوة",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (projected < 0 && !allowNegativeStock) Color.Red else AgroDarkGreen
                        )
                    }
                }
            }

            OutlinedTextField(
                value = row.quantityStr,
                onValueChange = { onUpdate(row.copy(quantityStr = it)) },
                label = { Text("الكمية المصروفة (تخصم من المخزن) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_qty_input_$index"),
                shape = RoundedCornerShape(10.dp)
            )

            OutlinedTextField(
                value = row.quantityNote,
                onValueChange = { onUpdate(row.copy(quantityNote = it)) },
                label = { Text("ملاحظة الكمية (اختياري - لا تؤثر في المخزن)") },
                placeholder = { Text("مثال: صرف تجريبي، عينات 250مل، استبدال تالف...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_qty_note_input_$index"),
                shape = RoundedCornerShape(10.dp)
            )

            OutlinedTextField(
                value = row.notes,
                onValueChange = { onUpdate(row.copy(notes = it)) },
                label = { Text("ملاحظات خاصة بهذا الصنف (اختياري)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("outgoing_line_notes_input_$index"),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}

// ---------------- عناصر مساعدة ----------------

@Composable
private fun SectionTitle(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AgroForestGreen,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AgroDarkGreen
        )
    }
}

@Composable
private fun OutgoingChoicePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) AgroForestGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) AgroForestGreen else CardBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else Color(0xFF1E293B),
                maxLines = 1
            )
        }
    }
}

private fun outgoingCategoryIcon(sub: String): ImageVector = when (sub) {
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Icons.Default.Sanitizer
    ProductTaxonomy.SUB_SOIL -> Icons.Default.LocalFlorist
    ProductTaxonomy.SUB_FUNGICIDE -> Icons.Default.Eco
    ProductTaxonomy.SUB_INSECTICIDE -> Icons.Default.BugReport
    ProductTaxonomy.SUB_HERBICIDE -> Icons.Default.Grass
    else -> Icons.Default.Category
}

private fun outgoingCategoryTint(sub: String): Color = when (sub) {
    ProductTaxonomy.SUB_INSECTICIDE, ProductTaxonomy.SUB_HERBICIDE -> Color(0xFFFEF3C7)
    ProductTaxonomy.SUB_FUNGICIDE -> AgroMintSoft
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Color(0xFFE0F2FE)
    ProductTaxonomy.SUB_SOIL -> Color(0xFFDCFCE7)
    else -> Color(0xFFF1F5F9)
}

private fun outgoingCategoryTintText(sub: String): Color = when (sub) {
    ProductTaxonomy.SUB_INSECTICIDE, ProductTaxonomy.SUB_HERBICIDE -> Color(0xFFB45309)
    ProductTaxonomy.SUB_FUNGICIDE -> AgroDarkGreen
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Color(0xFF0369A1)
    ProductTaxonomy.SUB_SOIL -> Color(0xFF166534)
    else -> Color(0xFF64748B)
}
