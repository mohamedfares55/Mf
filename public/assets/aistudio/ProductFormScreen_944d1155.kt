package com.example.ui.products

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.common.AgroLogoBadge
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.SegmentOptionItem
import com.example.data.model.PackageSize
import com.example.data.model.ProductGroup
import com.example.data.model.ProductVariant
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroMintSoft
import kotlinx.coroutines.launch
import java.util.UUID

data class FormSizeRow(
    val id: String = "", // empty if newly added
    val stableKey: String = UUID.randomUUID().toString(),
    val sizeValueStr: String = "",
    val sizeUnit: String = "L",
    val quantityStr: String = "",
    val farmerPriceStr: String = "",
    val customerPriceStr: String = "",
    val minStockStr: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductFormScreen(
    groupToEdit: ProductGroup? = null,
    productToEdit: ProductVariant? = null,
    existingProducts: List<ProductVariant> = emptyList(),
    settings: UserSettings,
    isSaving: Boolean,
    onSaveGroup: (
        groupId: String?,
        baseName: String,
        category: String,
        categoryOther: String,
        sizeRows: List<ProductVariant>,
        deletedVariantIds: List<String>
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSave: (ProductVariant) -> Unit = {},
    onCheckCanDelete: suspend (String) -> Pair<Boolean, String> = { Pair(true, "") },
    onAddNewPackageSize: (PackageSize) -> Unit = {},
    onDeleteProductGroup: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val isNew = groupToEdit == null && productToEdit == null

    // Effective initial data
    val initialBaseName = groupToEdit?.baseName
        ?: productToEdit?.effectiveBaseName()
        ?: ""

    val initialCategory = groupToEdit?.category
        ?: productToEdit?.normalizedCategory()
        ?: ""

    val initialCategoryOther = groupToEdit?.categoryOther
        ?: productToEdit?.categoryOther
        ?: ""

    var baseName by remember { mutableStateOf(initialBaseName) }
    var category by remember { mutableStateOf(initialCategory) } // "spray", "fertilizer", "other"
    var categoryOther by remember { mutableStateOf(initialCategoryOther) }
    var formError by remember { mutableStateOf<String?>(null) }

    // Dynamic size rows - loaded once with real saved values or empty for new
    val sizeRows = remember {
        mutableStateListOf<FormSizeRow>().apply {
            if (groupToEdit != null && groupToEdit.variants.isNotEmpty()) {
                addAll(groupToEdit.variants.map { v ->
                    FormSizeRow(
                        id = v.id,
                        stableKey = if (v.id.isNotBlank()) v.id else UUID.randomUUID().toString(),
                        sizeValueStr = if (v.sizeValue > 0) AgroFormatter.formatSizeNumber(v.sizeValue) else "",
                        sizeUnit = v.sizeUnit,
                        quantityStr = if (v.quantity != 0.0) AgroFormatter.formatQuantity(v.quantity) else "0",
                        farmerPriceStr = if (v.farmerPrice > 0) v.farmerPrice.toString() else "",
                        customerPriceStr = if (v.customerPrice > 0) v.customerPrice.toString() else "",
                        minStockStr = if (v.minStock > 0) v.minStock.toString() else ""
                    )
                })
            } else if (productToEdit != null) {
                add(
                    FormSizeRow(
                        id = productToEdit.id,
                        stableKey = if (productToEdit.id.isNotBlank()) productToEdit.id else UUID.randomUUID().toString(),
                        sizeValueStr = if (productToEdit.sizeValue > 0) AgroFormatter.formatSizeNumber(productToEdit.sizeValue) else "",
                        sizeUnit = productToEdit.sizeUnit,
                        quantityStr = if (productToEdit.quantity != 0.0) AgroFormatter.formatQuantity(productToEdit.quantity) else "0",
                        farmerPriceStr = if (productToEdit.farmerPrice > 0) productToEdit.farmerPrice.toString() else "",
                        customerPriceStr = if (productToEdit.customerPrice > 0) productToEdit.customerPrice.toString() else "",
                        minStockStr = if (productToEdit.minStock > 0) productToEdit.minStock.toString() else ""
                    )
                )
            } else {
                add(
                    FormSizeRow(
                        id = "",
                        stableKey = UUID.randomUUID().toString(),
                        sizeValueStr = "",
                        sizeUnit = "L",
                        quantityStr = "",
                        farmerPriceStr = "",
                        customerPriceStr = "",
                        minStockStr = ""
                    )
                )
            }
        }
    }

    fun updateRow(index: Int, updated: FormSizeRow) {
        if (index in sizeRows.indices) {
            sizeRows[index] = updated
        }
    }

    val deletedVariantIds = remember { mutableStateListOf<String>() }

    // Dialog state for block deletion or confirmation
    var blockDeleteReason by remember { mutableStateOf<String?>(null) }
    var pendingDeleteRowIndex by remember { mutableStateOf<Int?>(null) }
    var showDeleteGroupDialog by remember { mutableStateOf(false) }
    var showNewUnitDialog by remember { mutableStateOf(false) }
    var pendingQuantityChangesDialog by remember { mutableStateOf<List<Pair<String, Pair<Double, Double>>>?>(null) }

    // Available units
    val defaultUnits = listOf("كجم", "جم", "لتر", "مل", "سم³")
    val userUnits = remember(settings.packageSizes) {
        settings.parsedPackageSizes().map { it.unit }.filter { it.isNotBlank() }.distinct()
    }
    val allUnits = remember(userUnits) {
        (defaultUnits + userUnits).distinct()
    }

    fun handleSave() {
        formError = null

        val cleanName = baseName.trim()
        if (cleanName.isBlank()) {
            formError = "اسم الصنف مطلوب"
            return
        }

        if (category.isBlank()) {
            formError = "يرجى اختيار تصنيف الصنف (رش / تسميد / نوع آخر)"
            return
        }

        if (category == "other" && categoryOther.trim().isBlank()) {
            formError = "يرجى إدخال نوع التصنيف"
            return
        }

        if (sizeRows.isEmpty()) {
            formError = "يجب إضافة حجم واحد على الأقل"
            return
        }

        // Validate each row
        for ((idx, row) in sizeRows.withIndex()) {
            val sVal = row.sizeValueStr.trim().toDoubleOrNull()
            if (sVal == null || sVal <= 0.0) {
                formError = "يرجى إدخال قيمة صحيحة للحجم أكبر من الصفر في السطر رقم ${idx + 1}"
                return
            }
            if (row.sizeUnit.isBlank()) {
                formError = "يرجى اختيار الوحدة في السطر رقم ${idx + 1}"
                return
            }

            // الرصيد الافتتاحي إجباري للحجم الجديد
            if (row.id.isEmpty()) {
                val qStr = row.quantityStr.trim()
                if (qStr.isBlank() || qStr.toDoubleOrNull() == null) {
                    formError = "الرصيد الافتتاحي مطلوب في السطر رقم ${idx + 1}"
                    return
                }
            }

            // السعرين إجباريين
            if (row.customerPriceStr.trim().isBlank() || row.customerPriceStr.trim().toDoubleOrNull() == null) {
                formError = "سعر العميل مطلوب في السطر رقم ${idx + 1}"
                return
            }
            if (row.farmerPriceStr.trim().isBlank() || row.farmerPriceStr.trim().toDoubleOrNull() == null) {
                formError = "سعر المزارع مطلوب في السطر رقم ${idx + 1}"
                return
            }
            val qVal = row.quantityStr.trim().toDoubleOrNull() ?: 0.0
            if (!settings.allowNegativeStock && qVal < 0.0) {
                formError = "الكمية لا يمكن أن تكون سالبة في السطر رقم ${idx + 1}"
                return
            }
            val cpVal = row.customerPriceStr.trim().toDoubleOrNull() ?: 0.0
            if (cpVal < 0.0) {
                formError = "سعر العميل لا يمكن أن يكون سالباً في السطر رقم ${idx + 1}"
                return
            }
            val fpVal = row.farmerPriceStr.trim().toDoubleOrNull() ?: 0.0
            if (fpVal < 0.0) {
                formError = "سعر المزارع لا يمكن أن يكون سالباً في السطر رقم ${idx + 1}"
                return
            }
            val msVal = row.minStockStr.trim().toDoubleOrNull() ?: 0.0
            if (msVal < 0.0) {
                formError = "الحد الأدنى لا يمكن أن يكون سالباً في السطر رقم ${idx + 1}"
                return
            }
        }

        // Check duplicate size + unit inside the current form
        val duplicates = sizeRows.groupBy { "${it.sizeValueStr.trim().toDoubleOrNull()}_${AgroFormatter.shortUnit(it.sizeUnit)}" }
            .filter { it.value.size > 1 }
        if (duplicates.isNotEmpty()) {
            formError = "يوجد تكرار في الأحجام لنفس الصنف. كل حجم يجب أن يكون فريداً داخل الصنف."
            return
        }

        // Block saving a new product with the same name + size + unit as an existing one, with an Arabic message
        for (row in sizeRows) {
            val sVal = row.sizeValueStr.trim().toDoubleOrNull() ?: 0.0
            val rowKey = AgroBusinessLogic.duplicateKey(
                ProductVariant(baseName = cleanName, sizeValue = sVal, sizeUnit = row.sizeUnit)
            )
            val conflict = existingProducts.find { existing ->
                existing.id != row.id && !deletedVariantIds.contains(existing.id) &&
                existing.mergedInto.isNullOrBlank() &&
                AgroBusinessLogic.duplicateKey(existing) == rowKey
            }
            if (conflict != null) {
                val label = AgroFormatter.formatVariantLabel(cleanName, sVal, row.sizeUnit)
                formError = "يوجد صنف مسجل مسبقاً بنفس الاسم والحجم والوحدة ($label). لا يمكن تكرار الأصناف."
                return
            }
        }

        // Detect any changes to existing size quantities
        val changedSizes = mutableListOf<Pair<String, Pair<Double, Double>>>()
        for (row in sizeRows) {
            if (row.id.isNotBlank()) {
                val originalQty = groupToEdit?.variants?.find { it.id == row.id }?.quantity
                    ?: productToEdit?.takeIf { it.id == row.id }?.quantity
                    ?: existingProducts.find { it.id == row.id }?.quantity
                    ?: 0.0
                val newQty = row.quantityStr.trim().toDoubleOrNull() ?: 0.0
                if (Math.abs(newQty - originalQty) > 0.0001) {
                    val sVal = row.sizeValueStr.trim().toDoubleOrNull() ?: 0.0
                    val sizeLabel = AgroFormatter.displayVariantLabel(cleanName, sVal, row.sizeUnit)
                    changedSizes.add(sizeLabel to (originalQty to newQty))
                }
            }
        }

        val doSave = {
            val variantsToSave = sizeRows.map { row ->
                val sVal = row.sizeValueStr.trim().toDoubleOrNull() ?: 0.0
                val custPrice = row.customerPriceStr.trim().toDoubleOrNull() ?: 0.0
                val farmPrice = row.farmerPriceStr.trim().toDoubleOrNull() ?: 0.0
                val minStk = row.minStockStr.trim().toDoubleOrNull() ?: 0.0
                val initialQty = row.quantityStr.trim().toDoubleOrNull() ?: 0.0

                ProductVariant(
                    id = row.id,
                    groupId = groupToEdit?.groupId ?: "",
                    baseName = cleanName,
                    name = AgroFormatter.formatVariantLabel(cleanName, sVal, row.sizeUnit),
                    category = category,
                    categoryOther = if (category == "other") categoryOther.trim() else "",
                    sizeValue = sVal,
                    sizeUnit = row.sizeUnit,
                    customerPrice = custPrice,
                    farmerPrice = farmPrice,
                    minStock = minStk,
                    quantity = initialQty
                )
            }

            onSaveGroup(
                groupToEdit?.groupId,
                cleanName,
                category,
                categoryOther.trim(),
                variantsToSave,
                deletedVariantIds.toList()
            )
        }

        if (changedSizes.isNotEmpty()) {
            pendingQuantityChangesDialog = changedSizes
        } else {
            doSave()
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .background(
                        Brush.horizontalGradient(listOf(AgroDarkGreen, AgroEmerald))
                    )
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
                    text = if (isNew) "إضافة صنف جديد" else "تعديل الصنف والأحجام",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.weight(1f))

                AgroLogoBadge(size = 40.dp)

                Spacer(modifier = Modifier.width(8.dp))

                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = "Agro Cortex",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "للاسمدة والمخصبات الزراعية",
                        fontSize = 9.sp,
                        color = Color.White
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            formError?.let { err ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEE2E2)
                ) {
                    Text(
                        text = err,
                        color = Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 1. Base Name
            OutlinedTextField(
                value = baseName,
                onValueChange = { baseName = it },
                label = { Text("اسم الصنف (مطلوب) *") },
                placeholder = { Text("مثال: هاي فوس، K40، هيوميك...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input"),
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )

            // 2. Category selection: segmented choice "رش" | "تسميد" | "نوع آخر"
            Column {
                Text(
                    text = "التصنيف (مطلوب) *",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
                Spacer(modifier = Modifier.height(8.dp))
                val categoryItems = listOf(
                    SegmentOptionItem(
                        value = "spray",
                        label = "رش",
                        testTag = "category_segment_رش"
                    ),
                    SegmentOptionItem(
                        value = "fertilizer",
                        label = "تسميد",
                        testTag = "category_segment_تسميد"
                    ),
                    SegmentOptionItem(
                        value = "other",
                        label = "نوع آخر",
                        testTag = "category_segment_نوع آخر"
                    )
                )

                AgroSegmentedControl(
                    items = categoryItems,
                    selectedValue = category,
                    onItemSelected = { selected -> category = selected },
                    layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                    minBoxWidth = 110.dp,
                    minHeight = 44.dp
                )

                // If "نوع آخر" is chosen, show required text field
                if (category == "other") {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = categoryOther,
                        onValueChange = { categoryOther = it },
                        label = { Text("نوع التصنيف (مطلوب) *") },
                        placeholder = { Text("مثال: مبيد، منظم نمو، مخصب ورقي...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_category_other_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

            // 3. Dynamic Sizes List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الأحجام والعبوات (${sizeRows.size}) *",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )

                OutlinedButton(
                    onClick = {
                        sizeRows.add(
                            FormSizeRow(
                                id = "",
                                stableKey = UUID.randomUUID().toString(),
                                sizeValueStr = "",
                                sizeUnit = if (category == "spray") "L" else "kg",
                                quantityStr = "",
                                farmerPriceStr = "",
                                customerPriceStr = "",
                                minStockStr = ""
                            )
                        )
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("add_size_row_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+ إضافة حجم", fontSize = 13.sp)
                }
            }

            // Size Rows
            sizeRows.forEachIndexed { index, row ->
                key(row.stableKey) {
                    val isExisting = row.id.isNotEmpty()

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("size_row_card_$index"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Header of row: Size # + formatted live preview + remove button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val liveNum = row.sizeValueStr.trim().toDoubleOrNull() ?: 0.0
                                val liveLabel = AgroFormatter.formatVariantLabel(baseName.ifBlank { "الصنف" }, liveNum, row.sizeUnit)

                                Text(
                                    text = "الحجم #${index + 1}: ${AgroFormatter.bidiIsolate(liveLabel)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = AgroDarkGreen
                                )

                                IconButton(
                                    onClick = {
                                        if (sizeRows.size <= 1) {
                                            formError = "يجب أن يحتوي الصنف على حجم واحد على الأقل. لحذف الصنف بالكامل استخدم زر 'حذف الصنف بالكامل' بالأسفل."
                                            return@IconButton
                                        }

                                        if (isExisting) {
                                            pendingDeleteRowIndex = index
                                        } else {
                                            sizeRows.removeAt(index)
                                        }
                                    },
                                    modifier = Modifier.testTag("remove_size_row_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "حذف هذا الحجم",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Size value + Unit selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = row.sizeValueStr,
                                    onValueChange = { updateRow(index, row.copy(sizeValueStr = it)) },
                                    label = { Text("قيمة الحجم") },
                                    placeholder = { Text("مثال: 1 أو 0.5") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("size_value_input_$index"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )

                                UnitPicker(
                                    modifier = Modifier.weight(1f),
                                    selectedUnit = row.sizeUnit,
                                    availableUnits = allUnits,
                                    onSelectUnit = { updateRow(index, row.copy(sizeUnit = it)) },
                                    onAddNewUnitClick = { showNewUnitDialog = true }
                                )
                            }

                            // Quantities: Current stock (read-only for existing, editable for new) + Min stock
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = row.quantityStr,
                                    onValueChange = { updateRow(index, row.copy(quantityStr = it)) },
                                    readOnly = false,
                                    label = { Text(if (isExisting) "الرصيد الحالي" else "الرصيد الافتتاحي") },
                                    placeholder = { Text("0") },
                                    supportingText = {
                                        if (isExisting) Text("تسوية رصيد الصنف", fontSize = 10.sp, color = Color.Gray)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("size_quantity_input_$index"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )

                                OutlinedTextField(
                                    value = row.minStockStr,
                                    onValueChange = { updateRow(index, row.copy(minStockStr = it)) },
                                    label = { Text("الحد الأدنى (اختياري)") },
                                    placeholder = { Text("0") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("size_min_stock_input_$index"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }

                            // Prices: Farmer price + Customer price
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = row.farmerPriceStr,
                                    onValueChange = { updateRow(index, row.copy(farmerPriceStr = it)) },
                                    label = { Text("سعر المزارع (${settings.currencyLabel})") },
                                    placeholder = { Text("0") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("size_farmer_price_input_$index"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )

                                OutlinedTextField(
                                    value = row.customerPriceStr,
                                    onValueChange = { updateRow(index, row.copy(customerPriceStr = it)) },
                                    label = { Text("سعر العميل (${settings.currencyLabel})") },
                                    placeholder = { Text("0") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("size_customer_price_input_$index"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Submit Button
            Button(
                onClick = { handleSave() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_product_button"),
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
                } else {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isNew) "حفظ الصنف والأحجام" else "حفظ التعديلات",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            if (!isNew && onDeleteProductGroup != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showDeleteGroupDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_product_group_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                    border = BorderStroke(1.dp, Color(0xFFDC2626))
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFFDC2626))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "حذف الصنف بالكامل",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626)
                    )
                }
            }
        }
    }

    // Dialog: Confirm deletion of existing variant
    pendingDeleteRowIndex?.let { idx ->
        val row = sizeRows.getOrNull(idx)
        val qty = row?.quantityStr?.toDoubleOrNull() ?: 0.0
        val textMessage = if (qty > 0.0) {
            "هل أنت متأكد من حذف هذا الحجم؟ رصيده الحالي ${AgroFormatter.formatQuantity(qty)} سيتم إخفاؤه."
        } else {
            "هل أنت متأكد من حذف هذا الحجم؟"
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteRowIndex = null },
            title = {
                Text(
                    text = "تأكيد حذف الحجم",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Text(
                    text = textMessage,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (row != null && row.id.isNotEmpty()) {
                            deletedVariantIds.add(row.id)
                        }
                        sizeRows.removeAt(idx)
                        pendingDeleteRowIndex = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("نعم، احذف الحجم", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRowIndex = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // Dialog: Confirm deletion of whole product group
    if (showDeleteGroupDialog) {
        val totalQty = sizeRows.sumOf { it.quantityStr.toDoubleOrNull() ?: 0.0 }
        val groupTextMessage = if (totalQty > 0.0) {
            "هل أنت متأكد من حذف هذا الصنف بالكامل بجميع أحجامه؟ رصيده الحالي ${AgroFormatter.formatQuantity(totalQty)} سيتم إخفاؤه."
        } else {
            "هل أنت متأكد من حذف هذا الصنف بالكامل؟"
        }
        AlertDialog(
            onDismissRequest = { showDeleteGroupDialog = false },
            title = {
                Text(
                    text = "حذف الصنف بالكامل",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Text(
                    text = groupTextMessage,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteGroupDialog = false
                        onDeleteProductGroup?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("نعم، احذف الصنف بالكامل", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteGroupDialog = false }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // Dialog: Add new unit
    if (showNewUnitDialog) {
        var newUnitName by remember { mutableStateOf("") }
        var unitError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showNewUnitDialog = false },
            title = {
                Text(text = "إضافة وحدة قياس جديدة", fontWeight = FontWeight.Bold, color = AgroDarkGreen)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    unitError?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
                    OutlinedTextField(
                        value = newUnitName,
                        onValueChange = { newUnitName = it },
                        label = { Text("اسم الوحدة (مثال: شيكارة، كيس، جالون)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newUnitName.trim()
                        if (clean.isBlank()) {
                            unitError = "يرجى كتابة اسم الوحدة"
                        } else {
                            onAddNewPackageSize(PackageSize(1.0, clean))
                            showNewUnitDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewUnitDialog = false }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // Dialog: Confirmation of Stock Adjustment
    pendingQuantityChangesDialog?.let { changes ->
        AlertDialog(
            onDismissRequest = { pendingQuantityChangesDialog = null },
            title = {
                Text(text = "تأكيد تعديل رصيد المخزن", fontWeight = FontWeight.Bold, color = AgroDarkGreen)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هل تريد تأكيد تسوية رصيد الأصناف التالية؟",
                        fontSize = 13.sp,
                        color = Color(0xFF1E293B)
                    )
                    changes.forEach { (label, diff) ->
                        val (oldQ, newQ) = diff
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = label,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = AgroDarkGreen
                                )
                                Text(
                                    text = "تعديل الرصيد من ${AgroFormatter.formatQuantity(oldQ)} إلى ${AgroFormatter.formatQuantity(newQ)} عبوة",
                                    fontSize = 12.sp,
                                    color = Color(0xFF334155),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingQuantityChangesDialog = null
                        val cleanName = baseName.trim()
                        val variantsToSave = sizeRows.map { row ->
                            val sVal = row.sizeValueStr.trim().toDoubleOrNull() ?: 0.0
                            val custPrice = row.customerPriceStr.trim().toDoubleOrNull() ?: 0.0
                            val farmPrice = row.farmerPriceStr.trim().toDoubleOrNull() ?: 0.0
                            val minStk = row.minStockStr.trim().toDoubleOrNull() ?: 0.0
                            val initialQty = row.quantityStr.trim().toDoubleOrNull() ?: 0.0

                            ProductVariant(
                                id = row.id,
                                groupId = groupToEdit?.groupId ?: "",
                                baseName = cleanName,
                                name = AgroFormatter.formatVariantLabel(cleanName, sVal, row.sizeUnit),
                                category = category,
                                categoryOther = if (category == "other") categoryOther.trim() else "",
                                sizeValue = sVal,
                                sizeUnit = row.sizeUnit,
                                customerPrice = custPrice,
                                farmerPrice = farmPrice,
                                minStock = minStk,
                                quantity = initialQty
                            )
                        }

                        onSaveGroup(
                            groupToEdit?.groupId,
                            cleanName,
                            category,
                            categoryOther.trim(),
                            variantsToSave,
                            deletedVariantIds.toList()
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                    modifier = Modifier.testTag("confirm_quantity_adjustment_btn")
                ) {
                    Text("تأكيد وحفظ")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingQuantityChangesDialog = null },
                    modifier = Modifier.testTag("cancel_quantity_adjustment_btn")
                ) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun CategorySegmentOption(
    modifier: Modifier = Modifier,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clickable { onClick() }
            .testTag("category_segment_$label"),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) AgroDarkGreen else Color(0xFFF1F5F9),
        shadowElevation = if (isSelected) 2.dp else 0.dp
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (isSelected) Color.White else Color.DarkGray,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun UnitPicker(
    modifier: Modifier = Modifier,
    selectedUnit: String,
    availableUnits: List<String>,
    onSelectUnit: (String) -> Unit,
    onAddNewUnitClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = AgroFormatter.shortUnit(selectedUnit),
            onValueChange = {},
            readOnly = true,
            label = { Text("الوحدة") },
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            enabled = false,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                disabledTextColor = Color.Black,
                disabledBorderColor = Color(0xFF94A3B8),
                disabledLabelColor = Color.DarkGray
            ),
            shape = RoundedCornerShape(8.dp)
        )

        // Transparent overlay to catch clicks
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            availableUnits.forEach { unit ->
                val short = AgroFormatter.shortUnit(unit)
                val fullLabel = if (short != unit) "$unit ($short)" else unit
                DropdownMenuItem(
                    text = { Text(fullLabel) },
                    onClick = {
                        onSelectUnit(unit)
                        expanded = false
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("+ إضافة وحدة جديدة...", color = AgroEmerald, fontWeight = FontWeight.Bold) },
                onClick = {
                    expanded = false
                    onAddNewUnitClick()
                }
            )
        }
    }
}

@Composable
fun NewPackageSizeDialog(
    onDismiss: () -> Unit,
    onConfirm: (PackageSize) -> Unit
) {
    var sizeValueStr by remember { mutableStateOf("1") }
    var selectedUnit by remember { mutableStateOf("L") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val units = listOf("L", "kg", "g", "ml", "cm³")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة حجم عبوة جديد", fontWeight = FontWeight.Bold, color = AgroDarkGreen) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                errorMsg?.let { Text(it, color = Color.Red, fontSize = 12.sp) }
                OutlinedTextField(
                    value = sizeValueStr,
                    onValueChange = { sizeValueStr = it },
                    label = { Text("القيمة (رقم)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("الوحدة:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                val unitItems = units.map { u ->
                    SegmentOptionItem(
                        value = u,
                        label = AgroFormatter.shortUnit(u)
                    )
                }
                AgroSegmentedControl(
                    items = unitItems,
                    selectedValue = selectedUnit,
                    onItemSelected = { selectedUnit = it },
                    layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                    minBoxWidth = 70.dp,
                    minHeight = 44.dp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = sizeValueStr.toDoubleOrNull()
                    if (v == null || v <= 0) {
                        errorMsg = "يرجى إدخال قيمة صحيحة للحجم"
                    } else {
                        onConfirm(PackageSize(v, selectedUnit))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
            ) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
