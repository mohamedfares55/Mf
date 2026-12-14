package com.example.ui.inventory

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Coronavirus
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.IncomingVoucher
import com.example.data.model.IncomingVoucherLineItem
import com.example.data.model.ProductVariant
import com.example.data.model.RawMaterial
import com.example.data.model.Supplier
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.common.ProductPickerDialog
import com.example.ui.common.ProductGroupPickerSheet
import com.example.ui.common.TopHeaderActionItem
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft
import com.example.ui.theme.AgroSurfaceVariant
import com.example.ui.theme.CardBorder
import com.example.ui.theme.StockInStock
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingFormScreen(
    products: List<ProductVariant>,
    rawMaterials: List<RawMaterial>,
    suppliers: List<Supplier>,
    settings: UserSettings,
    preSelectedProduct: ProductVariant?,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmitCompoundVoucher: (
        date: String,
        source: String,
        notes: String,
        lines: List<IncomingVoucherLineItem>,
        onComplete: (Boolean, IncomingVoucher?) -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onSubmitCompoundIncoming: (
        productId: String,
        quantity: Double,
        date: String,
        supplier: String,
        notes: String,
        purchaseCostPerUnit: Double?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSubmitRawIncoming: (
        material: RawMaterial,
        supplier: Supplier,
        quantity: Double,
        unitPrice: Double,
        date: String,
        paymentMethod: String,
        notes: String
    ) -> Unit,
    onSaveNewRawMaterialInline: (RawMaterial) -> Unit,
    onSaveNewSupplierInline: (Supplier) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val calendar = Calendar.getInstance()

    // 1. Top-level choice: "compounds" (أسمدة) | "pesticides" (مبيدات) | "raw" (مواد خام)
    var incomingCategory by remember { mutableStateOf("compounds") } // "compounds" | "pesticides" | "raw"

    // 2. Classification: compounds -> "fertilizer" | "spray", pesticides -> "insecticide" | "fungicide" | "herbicide", raw -> "export"
    var voucherClassification by remember { mutableStateOf("") }

    // ---------------- State for Compounds / Pesticides Multi-Line ----------------
    var compoundDateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var compoundSourceStr by remember { mutableStateOf("من المصنع") }
    var compoundNotesStr by remember { mutableStateOf("") }
    var compoundReceiverNameStr by remember { mutableStateOf("") } // mapped to اسم المنتج (اختياري)
    var compoundResponsibleNameStr by remember { mutableStateOf("") } // mapped to اسم المورد (اختياري)

    val compoundRows = remember {
        mutableStateListOf(
            IncomingCompoundRow(
                selectedProduct = preSelectedProduct,
                categoryFilter = "all",
                quantityStr = ""
            )
        )
    }
    var savedVoucherDialog by remember { mutableStateOf<IncomingVoucher?>(null) }

    // ---------------- State for Raw Materials (مواد خام) ----------------
    var selectedRawMaterial by remember { mutableStateOf<RawMaterial?>(rawMaterials.firstOrNull()) }
    var rawMaterialDropdownExpanded by remember { mutableStateOf(false) }
    var selectedSupplier by remember { mutableStateOf<Supplier?>(suppliers.firstOrNull()) }
    var supplierDropdownExpanded by remember { mutableStateOf(false) }
    var rawQuantityStr by remember { mutableStateOf("") }
    var rawPriceStr by remember { mutableStateOf("") }
    var rawDateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var rawPaymentMethod by remember { mutableStateOf("مقدمًا") } // "مقدمًا" | "آجل"
    var supplierPhoneInput by remember { mutableStateOf("") }
    var rawNotesStr by remember { mutableStateOf("") }

    // Dialogs for inline creation
    var showNewRawMaterialDialog by remember { mutableStateOf(false) }
    var showNewSupplierDialog by remember { mutableStateOf(false) }

    var localError by remember { mutableStateOf<String?>(null) }
    val activeError = localError ?: errorMessage

    // A message set before any line existed (for example from removing the last line) must not
    // sit on screen after the user has filled rows, so re-check whenever the line list changes.
    LaunchedEffect(compoundRows.toList()) {
        if (compoundRows.isNotEmpty()) localError = null
    }

    // Date Picker Dialogs
    val compoundDatePicker = remember {
        android.app.DatePickerDialog(
            context,
            { _, y, m, d ->
                compoundDateStr = String.format("%02d/%02d/%04d", d, m + 1, y)
                localError = null
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    val rawDatePicker = remember {
        android.app.DatePickerDialog(
            context,
            { _, y, m, d ->
                rawDateStr = String.format("%02d/%02d/%04d", d, m + 1, y)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun syncRowClassifications(newClassification: String) {
        val effective = newClassification.ifBlank { "all" }
        compoundRows.indices.forEach { idx ->
            compoundRows[idx] = compoundRows[idx].copy(categoryFilter = effective)
        }
    }

    fun buildCurrentPreviewVoucherAndHtml(): Pair<IncomingVoucher, String> {
        val previewItems = compoundRows.mapNotNull { row ->
            val prod = row.selectedProduct ?: return@mapNotNull null
            IncomingVoucherLineItem(
                productId = prod.id,
                productName = prod.name,
                baseName = prod.effectiveBaseName().ifBlank { prod.name },
                sizeValue = prod.sizeValue,
                sizeUnit = prod.sizeUnit.ifBlank { prod.sizeLabel() },
                quantity = row.quantityStr.toDoubleOrNull() ?: 0.0,
                notes = row.notes.trim()
            )
        }
        val previewVoucher = IncomingVoucher(
            id = "",
            number = "",
            internalNumber = "",
            date = compoundDateStr.trim(),
            source = compoundSourceStr.trim().ifBlank { "من المصنع" },
            voucherType = incomingCategory,
            classification = voucherClassification,
            notes = compoundNotesStr.trim(),
            receiverName = compoundReceiverNameStr.trim(),
            responsibleName = compoundResponsibleNameStr.trim(),
            lines = previewItems
        )
        return previewVoucher to AgroExportAndPrintHelper.buildIncomingVoucherHtml(previewVoucher, settings, products)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = AgroSurfaceVariant,
        topBar = {
            // HEADER replaces the TopAppBar: 90dp horizontalGradient AgroDarkGreen to AgroEmerald
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(AgroDarkGreen, AgroEmerald)
                        )
                    )
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                Text(
                    text = "وارد جديد",
                    fontSize = 20.sp,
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
                            AgroExportAndPrintHelper.shareDocument(context, html, "فاتورة وارد")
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
                            AgroExportAndPrintHelper.printHtml(context, html, "فاتورة وارد")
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
                                voucher.internalNumber.ifBlank { voucher.number }
                            ) { success, msg ->
                                Toast.makeText(
                                    context,
                                    if (success) "تم حفظ فاتورة الوارد كصورة في الاستوديو" else (msg ?: "فشل حفظ الصورة"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        testTag = "top_action_image"
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
            // Error banner if any
            if (!activeError.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEE2E2),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5))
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

            if (incomingCategory != "raw") {
                // ==================== SECTION A: أسمدة ومبيدات ====================
                // 3, 4, 5. Card titled by type ("بيانات وارد الأسمدة" / "... المبيدات") with Icons.Default.CalendarMonth
                val sectionTitle = "بيانات الوارد:"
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
                        SectionHeader(icon = Icons.Default.CalendarMonth, title = sectionTitle)

                        // First tight row: date and source
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LabeledField(
                                label = "التاريخ *",
                                icon = Icons.Default.Event,
                                value = compoundDateStr,
                                onChange = { compoundDateStr = it; localError = null },
                                trailingIcon = Icons.Default.CalendarMonth,
                                onTrailingClick = { compoundDatePicker.show() },
                                testTag = "incoming_compound_date_input",
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                            LabeledField(
                                label = "المصدر *",
                                icon = Icons.Default.Groups,
                                value = compoundSourceStr,
                                onChange = { compoundSourceStr = it; localError = null },
                                placeholder = "من المصنع",
                                trailingIcon = Icons.Default.Factory,
                                testTag = "incoming_compound_source_input",
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Second tight row: supplier and receiver
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            var supplierCompoundDropdownExpanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(
                                expanded = supplierCompoundDropdownExpanded,
                                onExpandedChange = { supplierCompoundDropdownExpanded = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                LabeledField(
                                    label = "اسم المورد",
                                    icon = Icons.Default.LocalShipping,
                                    value = compoundResponsibleNameStr,
                                    onChange = {
                                        compoundResponsibleNameStr = it
                                        supplierCompoundDropdownExpanded = true
                                    },
                                    placeholder = "اختر أو اكتب",
                                    trailingIcon = Icons.Default.KeyboardArrowDown,
                                    onTrailingClick = { supplierCompoundDropdownExpanded = !supplierCompoundDropdownExpanded },
                                    testTag = "incoming_compound_responsible_name_input",
                                    compact = true,
                                    modifier = Modifier.menuAnchor()
                                )
                                val distinctSupplierNames = remember(suppliers) {
                                    suppliers.map { it.name }.distinct().filter { it.isNotBlank() }
                                }
                                if (distinctSupplierNames.isNotEmpty()) {
                                    ExposedDropdownMenu(
                                        expanded = supplierCompoundDropdownExpanded,
                                        onDismissRequest = { supplierCompoundDropdownExpanded = false }
                                    ) {
                                        distinctSupplierNames.filter {
                                            compoundResponsibleNameStr.isBlank() || it.contains(compoundResponsibleNameStr, ignoreCase = true)
                                        }.take(10).forEach { supName ->
                                            DropdownMenuItem(
                                                text = { Text(supName, fontSize = 13.sp) },
                                                onClick = {
                                                    compoundResponsibleNameStr = supName
                                                    supplierCompoundDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            LabeledField(
                                label = "المستلم",
                                icon = Icons.Default.Person,
                                value = compoundReceiverNameStr,
                                onChange = { compoundReceiverNameStr = it },
                                placeholder = "اسم المستلم",
                                testTag = "incoming_compound_receiver_input",
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }                // 6. "الأصناف الواردة (count)" Icons.Outlined.Inventory2
                Card(
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val selectedProductsCount = compoundRows.count { it.selectedProduct != null }
                        SectionHeader(icon = Icons.Outlined.Inventory2, title = "الاصناف الواردة ($selectedProductsCount):")

                        compoundRows.forEachIndexed { index, row ->
                            IncomingCompoundRowEditor(
                                index = index,
                                row = row,
                                products = products,
                                voucherType = incomingCategory,
                                alreadyAddedIds = compoundRows.filterIndexed { i, _ -> i != index }.mapNotNull { it.selectedProduct?.id }.toSet(),
                                onUpdate = { updated -> compoundRows[index] = updated },
                                onAddAnother = { pick ->
                                    compoundRows.add(
                                        if (pick != null) IncomingCompoundRow(selectedProduct = pick) else IncomingCompoundRow()
                                    )
                                },
                                onRemove = {
                                    if (compoundRows.size > 1) {
                                        compoundRows.removeAt(index)
                                    } else {
                                        localError = "يجب أن يحتوي الوارد على سطر صنف واحد على الأقل"
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                // ==================== SECTION B: مواد خام ====================
                Card(
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SectionHeader(icon = Icons.Default.CalendarMonth, title = "بيانات وارد المواد الخام")

                        // 1. اسم المادة الخام (مطلوب) * with Icons.Default.Inventory2 + add-new action
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Inventory2,
                                        contentDescription = null,
                                        tint = AgroDarkGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "اسم المادة الخام (مطلوب) *",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AgroDarkGreen
                                    )
                                }
                                TextButton(
                                    onClick = { showNewRawMaterialDialog = true },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("add_new_raw_material_inline_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = AgroForestGreen)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("+ إضافة مادة جديدة", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroForestGreen)
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { rawMaterialDropdownExpanded = true }
                                        .testTag("raw_material_selector"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedRawMaterial?.let { "${it.name} (${it.unit})" } ?: "اختر المادة الخام...",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selectedRawMaterial != null) Color(0xFF0F172A) else Color(0xFF94A3B8),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF64748B))
                                    }
                                }
                                DropdownMenu(
                                    expanded = rawMaterialDropdownExpanded,
                                    onDismissRequest = { rawMaterialDropdownExpanded = false }
                                ) {
                                    if (rawMaterials.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("لا توجد مواد خام مسجلة. اضغط (+ إضافة مادة جديدة)") },
                                            onClick = {
                                                rawMaterialDropdownExpanded = false
                                                showNewRawMaterialDialog = true
                                            }
                                        )
                                    } else {
                                        rawMaterials.forEach { rm ->
                                            DropdownMenuItem(
                                                text = { Text("${rm.name} (${rm.unit})", fontWeight = FontWeight.Bold) },
                                                onClick = {
                                                    selectedRawMaterial = rm
                                                    rawMaterialDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 2. المورد (مطلوب) * with Icons.Default.LocalShipping + add-new action
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalShipping,
                                        contentDescription = null,
                                        tint = AgroDarkGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "المورد (مطلوب) *",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AgroDarkGreen
                                    )
                                }
                                TextButton(
                                    onClick = { showNewSupplierDialog = true },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("add_new_supplier_inline_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = AgroForestGreen)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("+ إضافة مورد جديد", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroForestGreen)
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { supplierDropdownExpanded = true }
                                        .testTag("raw_supplier_selector"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedSupplier?.let { "${it.name}${if (it.phone.isNotBlank()) " • ${it.phone}" else ""}" } ?: "اختر المورد...",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selectedSupplier != null) Color(0xFF0F172A) else Color(0xFF94A3B8),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF64748B))
                                    }
                                }
                                DropdownMenu(
                                    expanded = supplierDropdownExpanded,
                                    onDismissRequest = { supplierDropdownExpanded = false }
                                ) {
                                    if (suppliers.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("لا يوجد موردين مسجلين. اضغط (+ إضافة مورد جديد)") },
                                            onClick = {
                                                supplierDropdownExpanded = false
                                                showNewSupplierDialog = true
                                            }
                                        )
                                    } else {
                                        suppliers.forEach { sup ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(sup.name, fontWeight = FontWeight.Bold)
                                                        if (sup.phone.isNotBlank()) {
                                                            Text(sup.phone, fontSize = 11.sp, color = Color.Gray)
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    selectedSupplier = sup
                                                    if (sup.phone.isNotBlank()) {
                                                        supplierPhoneInput = sup.phone
                                                    }
                                                    supplierDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. الكمية الواردة (unit) * with Icons.Default.Scale
                        LabeledField(
                            label = "الكمية الواردة (${selectedRawMaterial?.unit ?: "الوحدة"}) *",
                            icon = Icons.Default.Scale,
                            value = rawQuantityStr,
                            onChange = { rawQuantityStr = it; localError = null },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            testTag = "raw_quantity_input"
                        )

                        // 4. سعر الخام الوارد للوحدة (currency) * with Icons.Default.Payments
                        LabeledField(
                            label = "سعر الخام الوارد للوحدة (${settings.currencyLabel}) *",
                            icon = Icons.Default.Payments,
                            value = rawPriceStr,
                            onChange = { rawPriceStr = it; localError = null },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            testTag = "raw_price_input"
                        )

                        // 5. إجمالي تكلفة المادة الخام (تلقائي) as a read-only field with Icons.Default.Calculate
                        val rawQty = rawQuantityStr.toDoubleOrNull() ?: 0.0
                        val rawPrc = rawPriceStr.toDoubleOrNull() ?: 0.0
                        val rawTotalCost = rawQty * rawPrc
                        LabeledField(
                            label = "إجمالي تكلفة المادة الخام (تلقائي)",
                            icon = Icons.Default.Calculate,
                            value = "${AgroFormatter.formatMoney(rawTotalCost)} ${settings.currencyLabel}",
                            onChange = {},
                            readOnly = true,
                            testTag = "raw_total_cost_display"
                        )

                        // 6. التاريخ (يوم/شهر/سنة) * with Icons.Default.Event
                        LabeledField(
                            label = "التاريخ (يوم/شهر/سنة) *",
                            icon = Icons.Default.Event,
                            value = rawDateStr,
                            onChange = { rawDateStr = it },
                            trailingIcon = Icons.Default.CalendarMonth,
                            onTrailingClick = { rawDatePicker.show() },
                            testTag = "raw_date_input"
                        )

                        // 7. طريقة الدفع with two ChoicePill: مقدمًا and آجل
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Payment,
                                    contentDescription = null,
                                    tint = AgroDarkGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "طريقة الدفع (مطلوب) *",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AgroDarkGreen
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChoicePill(
                                    text = "مقدمًا",
                                    icon = null,
                                    selected = rawPaymentMethod == "مقدمًا",
                                    onClick = { rawPaymentMethod = "مقدمًا" },
                                    modifier = Modifier.weight(1f),
                                    testTag = "raw_payment_method_مقدمًا"
                                )
                                ChoicePill(
                                    text = "آجل",
                                    icon = null,
                                    selected = rawPaymentMethod == "آجل",
                                    onClick = { rawPaymentMethod = "آجل" },
                                    modifier = Modifier.weight(1f),
                                    testTag = "raw_payment_method_آجل"
                                )
                            }
                        }

                        // 8. رقم هاتف المورد (اختياري) with Icons.Default.Phone
                        LabeledField(
                            label = "رقم هاتف المورد (اختياري)",
                            icon = Icons.Default.Phone,
                            value = supplierPhoneInput,
                            onChange = { supplierPhoneInput = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            testTag = "raw_supplier_phone_input"
                        )

                        // 9. ملاحظات إضافية (اختياري) with Icons.Default.Notes
                        LabeledField(
                            label = "ملاحظات إضافية (اختياري)",
                            icon = Icons.Default.Notes,
                            value = rawNotesStr,
                            onChange = { rawNotesStr = it },
                            minLines = 2,
                            testTag = "raw_notes_input"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
                }

                // BOTTOM BAR: Surface White, shadowElevation 12dp, padding 12dp
                Surface(
                    color = Color.White,
                    shadowElevation = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (incomingCategory != "raw") {
                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        compoundRows.add(
                                            IncomingCompoundRow(
                                                selectedProduct = null,
                                                categoryFilter = "all",
                                                quantityStr = ""
                                            )
                                        )
                                    }
                                    .testTag("add_incoming_compound_line_fab"),
                                shape = CircleShape,
                                color = AgroEmerald
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "إضافة صنف",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Button(
                            onClick = {
                                if (incomingCategory != "raw") {
                                    val date = compoundDateStr.trim()
                                    if (date.isBlank()) {
                                        localError = "يرجى إدخال تاريخ الوارد"
                                        return@Button
                                    }
                                    val source = compoundSourceStr.trim().ifBlank { "من المصنع" }
                                    if (compoundRows.isEmpty()) {
                                        localError = "يجب إضافة صنف واحد على الأقل في الوارد"
                                        return@Button
                                    }
                                    val itemsToSubmit = mutableListOf<IncomingVoucherLineItem>()
                                    for ((idx, row) in compoundRows.withIndex()) {
                                        val prod = row.selectedProduct
                                        if (prod == null) {
                                            localError = "يرجى اختيار الصنف في السطر رقم (${idx + 1})"
                                            return@Button
                                        }
                                        val qty = row.quantityStr.toDoubleOrNull()
                                        if (qty == null || qty <= 0.0) {
                                            localError = "يرجى إدخال كمية واردة صحيحة أكبر من الصفر في السطر رقم (${idx + 1})"
                                            return@Button
                                        }
                                        itemsToSubmit.add(
                                            IncomingVoucherLineItem(
                                                productId = prod.id,
                                                productName = prod.name,
                                                baseName = prod.effectiveBaseName().ifBlank { prod.name },
                                                sizeValue = prod.sizeValue,
                                                sizeUnit = prod.sizeUnit.ifBlank { prod.sizeLabel() },
                                                quantity = qty,
                                                notes = row.notes.trim()
                                            )
                                        )
                                    }

                                    localError = null

                                    val packedNotes = buildString {
                                        append(compoundNotesStr.trim())
                                        val meta = mutableListOf<String>()
                                        if (compoundReceiverNameStr.isNotBlank()) meta.add("RECV=${compoundReceiverNameStr.trim()}")
                                        if (compoundResponsibleNameStr.isNotBlank()) meta.add("RESP=${compoundResponsibleNameStr.trim()}")
                                        if (meta.isNotEmpty()) {
                                            if (isNotEmpty()) append("\n")
                                            append("[META_SIG:${meta.joinToString("|")}]")
                                        }
                                    }

                                    onSubmitCompoundVoucher(
                                        date,
                                        source,
                                        packedNotes,
                                        itemsToSubmit
                                    ) { success, voucher ->
                                        if (success && voucher != null) {
                                            savedVoucherDialog = voucher
                                        }
                                    }
                                } else {
                                    // Raw material submit
                                    val mat = selectedRawMaterial
                                    if (mat == null) {
                                        localError = "يرجى اختيار المادة الخام"
                                        return@Button
                                    }
                                    val sup = selectedSupplier
                                    if (sup == null) {
                                        localError = "يرجى اختيار المورد"
                                        return@Button
                                    }
                                    val q = rawQuantityStr.toDoubleOrNull()
                                    if (q == null || q <= 0) {
                                        localError = "يرجى إدخال كمية واردة صحيحة أكبر من الصفر"
                                        return@Button
                                    }
                                    val p = rawPriceStr.toDoubleOrNull()
                                    if (p == null || p < 0) {
                                        localError = "يرجى إدخال سعر صحيح للوحدة"
                                        return@Button
                                    }

                                    val effectiveSup = if (supplierPhoneInput.isNotBlank() && sup.phone.isBlank()) {
                                        sup.copy(phone = supplierPhoneInput.trim())
                                    } else sup

                                    onSubmitRawIncoming(
                                        mat,
                                        effectiveSup,
                                        q,
                                        p,
                                        rawDateStr.trim(),
                                        rawPaymentMethod,
                                        rawNotesStr.trim()
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag(if (incomingCategory != "raw") "save_compound_incoming_btn" else "save_raw_incoming_btn"),
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Icon(Icons.Default.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (incomingCategory != "raw") "تأكيد وإضافة الوارد للمخزن وإصدار الفاتورة" else "تأكيد وحفظ وارد المادة الخام",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Voucher Success Dialog
    if (savedVoucherDialog != null) {
        val voucher = savedVoucherDialog!!
        AlertDialog(
            onDismissRequest = {
                savedVoucherDialog = null
                onBack()
            },
            title = {
                Text(
                    text = "فاتورة وارد (${voucher.internalNumber.ifBlank { voucher.number }})",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF0FDF4),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("التاريخ: ${voucher.date}", fontSize = 12.sp)
                            Text("المصدر: ${voucher.source}", fontSize = 12.sp)
                            if (voucher.classification.isNotBlank()) {
                                val classLabel = when (voucher.classification) {
                                    "fertilizer" -> "تسميد"
                                    "spray" -> "رش"
                                    "insecticide" -> "حشري"
                                    "fungicide" -> "فطري"
                                    "herbicide" -> "حشائش"
                                    "export" -> "تصدير"
                                    else -> voucher.classification
                                }
                                Text("التصنيف: $classLabel", fontSize = 12.sp)
                            }
                            Text("عدد الأصناف: ${voucher.lines.size}", fontSize = 12.sp)
                            val totalQty = voucher.lines.sumOf { it.quantity }
                            Text("إجمالي الكمية: ${AgroFormatter.formatQuantity(totalQty)} عبوة", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroForestGreen)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        savedVoucherDialog = null
                        onBack()
                    },
                    modifier = Modifier.testTag("dismiss_incoming_voucher_dialog_btn")
                ) {
                    Text("تم / إغلاق", fontWeight = FontWeight.Bold, color = AgroForestGreen)
                }
            }
        )
    }

    // Inline dialog to add new Raw Material
    if (showNewRawMaterialDialog) {
        var newMatName by remember { mutableStateOf("") }
        var newMatUnit by remember { mutableStateOf("كجم") }
        var newMatNotes by remember { mutableStateOf("") }
        var dialogErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showNewRawMaterialDialog = false },
            title = { Text("إضافة مادة خام جديدة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!dialogErr.isNullOrBlank()) {
                        Text(dialogErr!!, color = Color.Red, fontSize = 12.sp)
                    }
                    OutlinedTextField(
                        value = newMatName,
                        onValueChange = { newMatName = it; dialogErr = null },
                        label = { Text("اسم المادة الخام *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_raw_material_name_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newMatUnit,
                        onValueChange = { newMatUnit = it },
                        label = { Text("وحدة القياس (كجم / لتر / طن...) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_raw_material_unit_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newMatNotes,
                        onValueChange = { newMatNotes = it },
                        label = { Text("ملاحظات (اختياري)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = newMatName.trim()
                        if (cleanName.isBlank()) {
                            dialogErr = "اسم المادة الخام مطلوب"
                            return@Button
                        }
                        val created = RawMaterial(
                            id = "",
                            name = cleanName,
                            unit = newMatUnit.trim().ifBlank { "كجم" },
                            notes = newMatNotes.trim()
                        )
                        onSaveNewRawMaterialInline(created)
                        selectedRawMaterial = created
                        showNewRawMaterialDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen),
                    modifier = Modifier.testTag("confirm_add_raw_material_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewRawMaterialDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Inline dialog to add new Supplier
    if (showNewSupplierDialog) {
        var newSupName by remember { mutableStateOf("") }
        var newSupPhone by remember { mutableStateOf("") }
        var newSupNotes by remember { mutableStateOf("") }
        var supDialogErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showNewSupplierDialog = false },
            title = { Text("إضافة مورد جديد", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!supDialogErr.isNullOrBlank()) {
                        Text(supDialogErr!!, color = Color.Red, fontSize = 12.sp)
                    }
                    OutlinedTextField(
                        value = newSupName,
                        onValueChange = { newSupName = it; supDialogErr = null },
                        label = { Text("اسم المورد *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_supplier_name_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newSupPhone,
                        onValueChange = { newSupPhone = it },
                        label = { Text("رقم الهاتف (اختياري)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_supplier_phone_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newSupNotes,
                        onValueChange = { newSupNotes = it },
                        label = { Text("ملاحظات (اختياري)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = newSupName.trim()
                        if (cleanName.isBlank()) {
                            supDialogErr = "اسم المورد مطلوب"
                            return@Button
                        }
                        val created = Supplier(
                            id = "",
                            name = cleanName,
                            phone = newSupPhone.trim(),
                            notes = newSupNotes.trim()
                        )
                        onSaveNewSupplierInline(created)
                        selectedSupplier = created
                        supplierPhoneInput = created.phone
                        showNewSupplierDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen),
                    modifier = Modifier.testTag("confirm_add_supplier_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewSupplierDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

// ---------------- Composable Helpers ----------------

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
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
private fun ChoicePill(
    text: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Surface(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AgroForestGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) AgroForestGreen else CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else Color(0xFF1E293B)
            )
            if (icon != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else Color(0xFF64748B),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    icon: ImageVector,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
    trailingIcon: ImageVector? = null,
    onTrailingClick: (() -> Unit)? = null,
    minLines: Int = 1,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    compact: Boolean = false,
    testTag: String = "",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AgroDarkGreen,
                modifier = Modifier.size(if (compact) 13.dp else 16.dp)
            )
            Text(
                text = label,
                fontSize = if (compact) 11.5.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (minLines > 1) 72.dp else if (compact) 44.dp else 52.dp)
                .testTag(testTag),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 9.dp else 14.dp, vertical = if (minLines > 1) 10.dp else 4.dp),
                verticalAlignment = if (minLines > 1) Alignment.Top else Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (minLines > 1) Alignment.TopStart else Alignment.CenterStart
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
                        readOnly = readOnly,
                        enabled = enabled,
                        singleLine = minLines == 1,
                        maxLines = if (minLines > 1) minLines else 1,
                        keyboardOptions = keyboardOptions,
                        textStyle = TextStyle(
                            fontSize = if (compact) 12.8.sp else 13.5.sp,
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

data class IncomingCompoundRow(
    val selectedProduct: ProductVariant? = null,
    val categoryFilter: String = "all", // "all" | "spray" | "fertilizer" | "insecticide" | "fungicide" | "herbicide"
    val quantityStr: String = "",
    val notes: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingCompoundRowEditor(
    index: Int,
    row: IncomingCompoundRow,
    products: List<ProductVariant>,
    voucherType: String = "compounds",
    alreadyAddedIds: Set<String> = emptySet(),
    onUpdate: (IncomingCompoundRow) -> Unit,
    onRemove: () -> Unit,
    onAddAnother: ((ProductVariant?) -> Unit)? = null
) {
    var showPicker by remember { mutableStateOf(false) }

    val availableProducts = remember(products, row.categoryFilter, voucherType) {
        val base = products.filter { it.mergedInto.isNullOrBlank() }
            .distinctBy { it.id }
            .distinctBy { AgroBusinessLogic.duplicateKey(it) }
        val filtered = base.filter { p ->
            val norm = p.normalizedCategory()
            when (row.categoryFilter) {
                "fertilizer" -> norm == "fertilizer" || norm.isBlank()
                "spray" -> norm == "spray" || norm.isBlank()
                "insecticide" -> norm == "insecticide" || norm.isBlank()
                "fungicide" -> norm == "fungicide" || norm.isBlank()
                "herbicide" -> norm == "herbicide" || norm.isBlank()
                "other" -> norm == "other" || norm.isBlank()
                else -> true
            }
        }
        filtered.ifEmpty { base }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_compound_line_card_$index"),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFFAFAFA),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // The product name sits on the first line and the pack size on its own line under
            // it, so نصف لتر and لتر stay distinguishable on the row instead of both reading لتر.
            val sizePart = remember(row.selectedProduct) {
                row.selectedProduct?.let { p ->
                    if (p.sizeValue > 0.0 && p.sizeUnit.isNotBlank()) {
                        AgroFormatter.displaySizePart(p.sizeValue, p.sizeUnit)
                    } else {
                        p.sizeUnit.trim()
                    }
                }
            }
            val namePart = remember(row.selectedProduct, sizePart) {
                row.selectedProduct?.let { p ->
                    var cur = (p.effectiveBaseName().ifBlank { p.name })
                        .replace("\u2067", "")
                        .replace("\u2068", "")
                        .replace("\u2069", "")
                        .trim()
                    val trailingPackRegex = Regex(
                        """^(.*?)(?:\s*[-–_]?\s*[\d.]+\s*(?:كيلوجرام|كيلو|كجم|جرام|غرام|جم|لتر|ملليلتر|مل|سم³|سم3|kg|gm|g|liter|litre|l|ml|cm³|cm3|ك)|\s+[-–_]?\s*(?:(?:نصف|نص|ربع)\s+)?(?:كيلوجرام|كيلو|كجم|جرام|غرام|جم|لتر|ملليلتر|مل|سم³|سم3|kg|gm|g|liter|litre|l|ml|cm³|cm3))$""",
                        RegexOption.IGNORE_CASE
                    )
                    while (true) {
                        var next = ProductVariant.deriveBaseName(cur).trim()
                        val m = trailingPackRegex.find(next)
                        if (m != null && m.groupValues[1].isNotBlank()) {
                            next = m.groupValues[1].trim()
                        }
                        if (!sizePart.isNullOrBlank() && next.endsWith(sizePart) && next.length > sizePart.length) {
                            val candidate = next.removeSuffix(sizePart).trimEnd('-', '–', '—', '_', ' ').trim()
                            if (candidate.isNotBlank()) next = candidate
                        }
                        next = next.trimEnd('-', '–', '—', '_', ' ').trim()
                        if (next == cur || next.isEmpty()) break
                        cur = next
                    }
                    AgroFormatter.formatBaseName(cur.ifBlank { p.effectiveBaseName().ifBlank { p.name } })
                }
            }
            val qtyNow = row.quantityStr.toDoubleOrNull() ?: 0.0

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
                        .testTag("incoming_product_selector_$index"),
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
                        val sub = row.selectedProduct?.effectiveSubCategory().orEmpty()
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
                                text = namePart ?: "اختر الصنف المراد توريده...",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (row.selectedProduct != null) Color(0xFF0F172A) else Color(0xFF94A3B8)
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
                            imageVector = Icons.Default.KeyboardArrowDown,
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
                                .testTag("incoming_qty_minus_$index"),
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
                                .testTag("incoming_qty_input_$index"),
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
                                .testTag("incoming_qty_plus_$index"),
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
                        .testTag("delete_incoming_line_$index"),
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

            // Stock line, only once a product is chosen
            row.selectedProduct?.let { prod ->
                val parsedQty = row.quantityStr.toDoubleOrNull() ?: 0.0
                val projected = prod.quantity + parsedQty
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "بعد الوارد: ${AgroFormatter.formatQuantity(projected)} عبوة",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StockInStock
                    )
                    Text(
                        text = "الرصيد الحالي: ${AgroFormatter.formatQuantity(prod.quantity)} عبوة",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StockInStock
                    )
                }
            }

            if (showPicker) {
                ProductGroupPickerSheet(
                    products = availableProducts,
                    alreadyAddedIds = alreadyAddedIds,
                    selectedId = row.selectedProduct?.id,
                    onSelectProduct = { p ->
                        onUpdate(row.copy(selectedProduct = p))
                        showPicker = false
                    },
                    onDismiss = { showPicker = false },
                    onAddAnother = onAddAnother
                )
            }
        }
    }
}