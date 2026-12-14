package com.example.ui.inventory

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Sanitizer
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OutgoingLineItem
import com.example.data.model.OutgoingVoucher
import com.example.data.model.ProductTaxonomy
import com.example.data.model.ProductVariant
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.common.ProductGroupPickerSheet
import com.example.ui.common.ProductPickerDialog
import com.example.ui.common.TopHeaderActionItem
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft
import com.example.ui.theme.AgroSurfaceVariant
import com.example.ui.theme.CardBorder
import java.util.Calendar

data class OutgoingFormRow(
    val selectedProduct: ProductVariant? = null,
    val quantityStr: String = "",
    val quantityNote: String = "",
    val notes: String = ""
)

/**
 * OUTGOING "صادر جديد (إذن صرف)" — نفس تصميم شاشة «وارد جديد»:
 * هيدر أخضر متدرج باللوجو، أقسام بعناوين أيقونات، كروت بيضاء، وبار سفلي فيه
 * (إضافة سطر + حفظ الصادر + إلغاء) يطلع فوق الكيبورد بـ imePadding.
 */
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
        customerName: String,
        customerPhone: String,
        receiverName: String,
        totalValue: Double?,
        notes: String,
        items: List<OutgoingLineItem>
    ) -> Unit,
    onBack: () -> Unit
) {
    // بيانات الصرف
    var dateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var destinationReason by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var receiverName by remember { mutableStateOf("") }

    val context = LocalContext.current
    val calendar = remember { Calendar.getInstance() }
    val outgoingDatePicker = remember {
        android.app.DatePickerDialog(
            context,
            { _, y, m, d ->
                dateStr = String.format("%02d/%02d/%04d", d, m + 1, y)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    val rows = remember {
        mutableStateListOf(
            OutgoingFormRow(selectedProduct = preSelectedProduct)
        )
    }

    var localError by remember { mutableStateOf<String?>(null) }
    val activeError = localError ?: errorMessage

    val filteredProducts = remember(products) {
        products.filter { it.mergedInto.isNullOrBlank() }
            .distinctBy { it.id }
            .distinctBy { AgroBusinessLogic.duplicateKey(it) }
    }

    val computedTotalValue = rows.sumOf { row ->
        val sel = row.selectedProduct ?: return@sumOf 0.0
        val prod = products.find { it.id == sel.id } ?: sel
        val qty = row.quantityStr.toDoubleOrNull() ?: 0.0
        if (qty > 0.0) prod.customerPrice * qty else 0.0
    }

    fun resolveVoucherCategory(): Pair<String, String> {
        val firstSub = rows.firstOrNull()?.selectedProduct?.effectiveSubCategory().orEmpty()
        return if (firstSub.isNotBlank()) {
            ProductTaxonomy.legacyCategoryForSub(firstSub) to ProductTaxonomy.subLabelAr(firstSub)
        } else {
            "other" to "أسمدة ومبيدات"
        }
    }

    fun buildCurrentPreviewVoucherAndHtml(): Pair<OutgoingVoucher, String> {
        val previewItems = rows.mapNotNull { r ->
            val p = r.selectedProduct ?: return@mapNotNull null
            OutgoingLineItem(
                productId = p.id,
                productName = p.name,
                sizeLabel = p.sizeLabel(),
                quantity = r.quantityStr.toDoubleOrNull() ?: 0.0,
                quantityNote = r.quantityNote.trim(),
                notes = r.notes.trim()
            )
        }
        val (resolvedCategory, resolvedCategoryOther) = resolveVoucherCategory()
        val previewVoucher = OutgoingVoucher(
            id = "",
            internalNumber = "",
            date = dateStr.trim(),
            officerInCharge = "",
            category = resolvedCategory,
            categoryOther = resolvedCategoryOther,
            destinationReason = destinationReason.trim(),
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            receiverName = receiverName.trim(),
            items = previewItems,
            totalValue = computedTotalValue,
            notes = ""
        )
        return previewVoucher to AgroExportAndPrintHelper.buildOutgoingVoucherHtml(previewVoucher, settings, products)
    }

    fun submitForm() {
        if (dateStr.trim().isBlank()) {
            localError = "يرجى إدخال التاريخ"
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

        val (resolvedCategory, resolvedCategoryOther) = resolveVoucherCategory()
        localError = null
        onSubmit(
            "—",
            resolvedCategory,
            resolvedCategoryOther,
            dateStr.trim(),
            destinationReason.trim(),
            customerName.trim(),
            customerPhone.trim(),
            receiverName.trim(),
            computedTotalValue.takeIf { it > 0.0 },
            "",
            itemsToSubmit
        )
    }

    Scaffold(
        containerColor = AgroSurfaceVariant,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .background(Brush.horizontalGradient(listOf(AgroDarkGreen, AgroEmerald)))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                Text(
                    text = "صادر جديد (إذن صرف)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    modifier = Modifier
                        .align(Alignment.Top)
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    TopHeaderActionItem(
                        icon = Icons.Default.Share,
                        label = "مشاركة",
                        onClick = {
                            val (_, html) = buildCurrentPreviewVoucherAndHtml()
                            AgroExportAndPrintHelper.shareDocument(context, html, "فاتورة صادر")
                        },
                        testTag = "top_action_share"
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .width(1.dp)
                            .height(28.dp)
                            .background(Color.White.copy(alpha = 0.35f))
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    TopHeaderActionItem(
                        icon = Icons.Default.Print,
                        label = "طباعة",
                        onClick = {
                            val (_, html) = buildCurrentPreviewVoucherAndHtml()
                            AgroExportAndPrintHelper.printHtml(context, html, "فاتورة صادر")
                        },
                        testTag = "top_action_print"
                    )
                    TopHeaderActionItem(
                        icon = Icons.Default.Image,
                        label = "حفظ\nكصورة",
                        onClick = {
                            val (voucher, html) = buildCurrentPreviewVoucherAndHtml()
                            AgroExportAndPrintHelper.saveInvoiceAsImage(
                                context,
                                html,
                                voucher.internalNumber
                            ) { success, msg ->
                                Toast.makeText(
                                    context,
                                    if (success) "تم حفظ فاتورة الصادر كصورة في الاستوديو" else (msg ?: "فشل حفظ الصورة"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        testTag = "top_action_image"
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AgroDarkGreen)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "إجمالي قيمة الصادر",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "${AgroFormatter.formatMoney(computedTotalValue)} ${settings.currencyLabel}",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AgroDarkGreen,
                            modifier = Modifier.testTag("outgoing_computed_total_text")
                        )
                    }
                }

                Surface(
                    color = Color.White,
                    shadowElevation = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                rows.add(OutgoingFormRow(selectedProduct = null))
                            },
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("add_outgoing_line_fab"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AgroEmerald),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "إضافة صنف آخر",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = { submitForm() },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("save_outgoing_voucher_btn"),
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(10.dp),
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
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.height(40.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CardBorder),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "إلغاء",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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

            // بيانات الصرف
            Card(
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, CardBorder),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SectionTitle(icon = Icons.Default.Groups, title = "بيانات الصرف")

                    // Row 1: اسم العميل | التاريخ *
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutgoingLabeledField(
                            label = "اسم العميل",
                            icon = Icons.Default.Person,
                            value = customerName,
                            onChange = { customerName = it },
                            placeholder = "اختياري",
                            testTag = "outgoing_customer_name_input",
                            modifier = Modifier.weight(1f)
                        )
                        OutgoingLabeledField(
                            label = "التاريخ *",
                            icon = Icons.Default.CalendarToday,
                            value = dateStr,
                            onChange = { dateStr = it; localError = null },
                            trailingIcon = Icons.Default.CalendarToday,
                            onTrailingClick = { outgoingDatePicker.show() },
                            testTag = "outgoing_date_input",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 2: المستلم | رقم التليفون
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutgoingLabeledField(
                            label = "المستلم",
                            icon = Icons.Default.Groups,
                            value = receiverName,
                            onChange = { receiverName = it },
                            placeholder = "اختياري",
                            testTag = "outgoing_receiver_input",
                            modifier = Modifier.weight(1f)
                        )
                        OutgoingLabeledField(
                            label = "رقم التليفون",
                            icon = Icons.Default.Phone,
                            value = customerPhone,
                            onChange = { customerPhone = it },
                            placeholder = "اختياري",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            testTag = "outgoing_customer_phone_input",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 3: الوجهة / سبب الصرف, full width
                    OutgoingLabeledField(
                        label = "الوجهة / سبب الصرف",
                        icon = Icons.Default.LocalShipping,
                        value = destinationReason,
                        onChange = { destinationReason = it },
                        placeholder = "مثال: محطة الإنتاج، مزرعة التجربة، صرف إداري...",
                        testTag = "outgoing_destination_input",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

            // 3) الأصناف المراد صرفها
            val selectedProductsCount = rows.count { it.selectedProduct != null }
            SectionTitle(
                icon = Icons.Default.Inventory2,
                title = "الأصناف المراد صرفها ($selectedProductsCount)"
            )

            rows.forEachIndexed { index, row ->
                OutgoingLineItemEditor(
                    index = index,
                    row = row,
                    filteredProducts = filteredProducts,
                    allowNegativeStock = settings.allowNegativeStock,
                    alreadyAddedIds = rows.filterIndexed { i, _ -> i != index }.mapNotNull { it.selectedProduct?.id }.toSet(),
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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun OutgoingLineItemEditor(
    index: Int,
    row: OutgoingFormRow,
    filteredProducts: List<ProductVariant>,
    allowNegativeStock: Boolean,
    alreadyAddedIds: Set<String> = emptySet(),
    onUpdate: (OutgoingFormRow) -> Unit,
    onRemove: () -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    val prod = row.selectedProduct
    val sizePart = remember(prod) {
        prod?.let { p ->
            if (p.sizeValue > 0.0 && p.sizeUnit.isNotBlank()) {
                AgroFormatter.displaySizePart(p.sizeValue, p.sizeUnit)
            } else {
                p.sizeUnit.trim()
            }
        }
    }
    val namePart = remember(prod, sizePart) {
        prod?.let { p ->
            var next = AgroFormatter.formatBaseName(p.effectiveBaseName().ifBlank { p.name }).trim()
            if (!sizePart.isNullOrBlank() && next.endsWith(sizePart) && next.length > sizePart.length) {
                val candidate = next.removeSuffix(sizePart).trimEnd('-', '–', '—', '_', ' ').trim()
                if (candidate.isNotBlank()) next = candidate
            }
            next
        }
    }
    val qtyNow = row.quantityStr.toDoubleOrNull() ?: 0.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("outgoing_line_card_$index"),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFFAFAFA),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFFE8F5EE))
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "الصنف ${index + 1}",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF146C43)
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showPicker = true }
                        .testTag("outgoing_product_selector_$index"),
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sub = prod?.effectiveSubCategory().orEmpty()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = outgoingCategoryTint(sub)
                        ) {
                            Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = outgoingCategoryIcon(sub),
                                    contentDescription = null,
                                    tint = outgoingCategoryTintText(sub),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(7.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = namePart ?: "اختر الصنف المراد صرفه...",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (prod != null) Color(0xFF0F172A) else Color(0xFF94A3B8)
                            )
                            if (!sizePart.isNullOrBlank()) {
                                Text(
                                    text = sizePart,
                                    fontSize = 10.sp,
                                    color = Color(0xFF64748B),
                                    maxLines = 1
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF1F6F2),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = qtyNow - 1.0
                                    onUpdate(row.copy(quantityStr = AgroFormatter.formatQuantity(if (next < 0.0) 0.0 else next)))
                                }
                                .testTag("outgoing_qty_minus_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "-",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF146C43)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(26.dp)
                                .testTag("outgoing_qty_input_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicTextField(
                                value = row.quantityStr,
                                onValueChange = { typed ->
                                    onUpdate(row.copy(quantityStr = typed.filter { c -> c.isDigit() || c == '.' }))
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (row.quantityStr.isBlank()) {
                                Text(
                                    text = "1",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AgroEmerald)
                                .clickable {
                                    val next = qtyNow + 1.0
                                    onUpdate(row.copy(quantityStr = AgroFormatter.formatQuantity(next)))
                                }
                                .testTag("outgoing_qty_plus_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFFFDEDED))
                        .border(BorderStroke(1.dp, Color(0xFFF5CFCF)), RoundedCornerShape(9.dp))
                        .clickable(onClick = onRemove)
                        .testTag("delete_outgoing_line_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف",
                        tint = Color(0xFFC0392B),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            prod?.let { p ->
                val projected = p.quantity - qtyNow
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "بعد الصرف: ${AgroFormatter.formatQuantity(projected)} عبوة",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (projected < 0 && !allowNegativeStock) Color(0xFFC0392B) else AgroForestGreen
                    )
                    Text(
                        text = "الرصيد الحالي: ${AgroFormatter.formatQuantity(p.quantity)} عبوة",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroForestGreen
                    )
                }
            }

            if (showPicker) {
                ProductGroupPickerSheet(
                    products = filteredProducts,
                    title = "اختيار الصنف للصرف",
                    alreadyAddedIds = alreadyAddedIds,
                    selectedId = prod?.id,
                    onSelectProduct = { p ->
                        onUpdate(row.copy(selectedProduct = p))
                        showPicker = false
                    },
                    onDismiss = { showPicker = false },
                    variantContent = { p ->
                        Text(
                            text = "الرصيد بالمخزن: " + AgroFormatter.formatQuantity(p.quantity) + " عبوة",
                            fontSize = 10.5.sp,
                            color = Color.Gray
                        )
                    }
                )
            }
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
private fun OutgoingLabeledField(
    label: String,
    icon: ImageVector,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
    trailingIcon: ImageVector? = null,
    onTrailingClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    testTag: String = "",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AgroDarkGreen,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag(testTag),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 13.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onChange,
                        singleLine = true,
                        maxLines = 1,
                        keyboardOptions = keyboardOptions,
                        textStyle = TextStyle(
                            fontSize = 12.8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F172A)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    if (onTrailingClick != null) {
                        IconButton(
                            onClick = onTrailingClick,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = trailingIcon,
                                contentDescription = null,
                                tint = AgroForestGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = trailingIcon,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

internal fun outgoingCategoryIcon(sub: String): ImageVector = when (sub) {
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Icons.Default.Sanitizer
    ProductTaxonomy.SUB_SOIL -> Icons.Default.LocalFlorist
    ProductTaxonomy.SUB_FUNGICIDE -> Icons.Default.Eco
    ProductTaxonomy.SUB_INSECTICIDE -> Icons.Default.BugReport
    ProductTaxonomy.SUB_HERBICIDE -> Icons.Default.Grass
    else -> Icons.Default.Category
}

internal fun outgoingCategoryTint(sub: String): Color = when (sub) {
    ProductTaxonomy.SUB_INSECTICIDE, ProductTaxonomy.SUB_HERBICIDE -> Color(0xFFFEF3C7)
    ProductTaxonomy.SUB_FUNGICIDE -> AgroMintSoft
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Color(0xFFE0F2FE)
    ProductTaxonomy.SUB_SOIL -> Color(0xFFDCFCE7)
    else -> Color(0xFFF1F5F9)
}

internal fun outgoingCategoryTintText(sub: String): Color = when (sub) {
    ProductTaxonomy.SUB_INSECTICIDE, ProductTaxonomy.SUB_HERBICIDE -> Color(0xFFB45309)
    ProductTaxonomy.SUB_FUNGICIDE -> AgroDarkGreen
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Color(0xFF0369A1)
    ProductTaxonomy.SUB_SOIL -> Color(0xFF166534)
    else -> Color(0xFF64748B)
}
