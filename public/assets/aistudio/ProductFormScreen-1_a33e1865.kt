package com.example.ui.products

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PackageSize
import com.example.data.model.ProductGroup
import com.example.data.model.ProductVariant
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.common.AgroLogoBadge
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.SegmentOptionItem
import com.example.ui.theme.AgroBackground
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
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

// ---------------------------------------------------------------------------
// نوع الصنف (أسمدة / مبيدات) مشتق من التصنيف المخزَّن، من غير أي حقل جديد في الموديل
// ---------------------------------------------------------------------------
private const val TYPE_FERTILIZER = "fertilizer"
private const val TYPE_PESTICIDE = "pesticide"

/** التصنيفات المتاحة لكل نوع صنف. */
private data class ProductCategoryOption(
    val value: String,
    val label: String,
    val icon: ImageVector
)

private fun categoriesForType(type: String): List<ProductCategoryOption> =
    if (type == TYPE_PESTICIDE) {
        listOf(
            ProductCategoryOption("fungicide", "فطري", Icons.Default.Science),
            ProductCategoryOption("insecticide", "حشري", Icons.Default.BugReport),
            ProductCategoryOption("herbicide", "حشائش", Icons.Default.Grass),
            ProductCategoryOption("other", "نوع آخر", Icons.Default.MoreHoriz)
        )
    } else {
        listOf(
            ProductCategoryOption("fertilizer", "تسميد", Icons.Default.Eco),
            ProductCategoryOption("spray", "رش", Icons.Default.CleaningServices)
        )
    }

/** نوع الصنف المشتق من قيمة التصنيف. */
private fun typeOfCategory(category: String): String = when (category.trim().lowercase()) {
    "fertilizer", "spray", "تسميد", "رش" -> TYPE_FERTILIZER
    "insecticide", "fungicide", "herbicide", "other", "حشري", "فطري", "حشائش", "نوع آخر" -> TYPE_PESTICIDE
    else -> ""
}

// ألوان مطابقة للتصميم
private val FormCardBorder = Color(0xFFEDEFF2)
private val FormFieldBorder = Color(0xFFE2E8F0)
private val FormLabelColor = Color(0xFF334155)
private val SelectedMint = Color(0xFFE5F5EA)
private val SoftMint = Color(0xFFEAF6EC)
private val PackageCardBorder = Color(0xFFD8EDDF)
private val CancelButtonBg = Color(0xFFE7E8EC)
private val HeaderGradientStart = Color(0xFF2A6E32)
private val HeaderGradientEnd = Color(0xFF14532D)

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
    var category by remember {
        // الشاشة الجديدة تبدأ على «أسمدة / تسميد» زي التصميم،
        // أما صنف قديم بلا تصنيف فيفضل بلا تصنيف لحد ما المستخدم يختار
        mutableStateOf(if (initialCategory.isBlank() && isNew) "fertilizer" else initialCategory)
    }
    var productType by remember {
        mutableStateOf(
            if (initialCategory.isBlank()) TYPE_FERTILIZER
            else typeOfCategory(initialCategory).ifBlank { TYPE_FERTILIZER }
        )
    }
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

    /** تغيير نوع الصنف: يصفّر التصنيف لو مش متاح في النوع الجديد. */
    fun selectProductType(newType: String) {
        if (newType == productType) return
        productType = newType
        val allowed = categoriesForType(newType).map { it.value }
        if (category !in allowed) {
            category = ""
            categoryOther = ""
        }
        formError = null
    }

    val deletedVariantIds = remember { mutableStateListOf<String>() }

    // Dialog state for block deletion or confirmation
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
    val savedPackageSizes = remember(settings.packageSizes) { settings.parsedPackageSizes() }

    fun handleSave() {
        formError = null

        val cleanName = baseName.trim()
        if (cleanName.isBlank()) {
            formError = "اسم الصنف مطلوب"
            return
        }

        if (category.isBlank()) {
            formError = "يرجى اختيار التصنيف"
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

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            containerColor = AgroBackground,
            topBar = {
                ProductFormHeader(
                    title = if (isNew) "إضافة صنف جديد" else "تعديل الصنف والأحجام",
                    onBack = onBack
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                formError?.let { err -> FormErrorBanner(err) }

                // 1) البيانات الأساسية
                FormSectionCard(title = "البيانات الأساسية", icon = Icons.Default.Eco) {
                    Column {
                        FieldLabel("اسم الصنف *")
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = baseName,
                            onValueChange = { baseName = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("product_name_input"),
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            ),
                            placeholder = { Text("مثال: كوركتس K40", fontSize = 13.sp, color = TextMuted) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.LocalOffer,
                                    contentDescription = null,
                                    tint = Color(0xFF9AA3AF),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = formFieldColors()
                        )
                    }
                }

                // 2) نوع الصنف
                FormSectionCard(title = "نوع الصنف", icon = Icons.Default.Inventory2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TypeOptionCard(
                            label = "أسمدة",
                            icon = Icons.Default.Spa,
                            selected = productType == TYPE_FERTILIZER,
                            onClick = { selectProductType(TYPE_FERTILIZER) },
                            modifier = Modifier.weight(1f),
                            testTag = "product_type_fertilizer"
                        )
                        TypeOptionCard(
                            label = "مبيدات",
                            icon = Icons.Default.Science,
                            selected = productType == TYPE_PESTICIDE,
                            onClick = { selectProductType(TYPE_PESTICIDE) },
                            modifier = Modifier.weight(1f),
                            testTag = "product_type_pesticide"
                        )
                    }
                }

                // 3) التصنيف
                FormSectionCard(title = "التصنيف", icon = Icons.Default.LocalOffer) {
                    val options = categoriesForType(productType)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        options.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { option ->
                                    CategoryOptionCard(
                                        label = option.label,
                                        icon = option.icon,
                                        selected = category == option.value,
                                        onClick = {
                                            category = option.value
                                            if (option.value != "other") categoryOther = ""
                                            formError = null
                                        },
                                        modifier = Modifier.weight(1f),
                                        testTag = "category_segment_${option.label}"
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // «نوع آخر» بيحتاج كتابة النوع
                    if (category == "other") {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = categoryOther,
                            onValueChange = { categoryOther = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("product_category_other_input"),
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            ),
                            placeholder = { Text("اكتب نوع التصنيف", fontSize = 13.sp, color = TextMuted) },
                            shape = RoundedCornerShape(10.dp),
                            colors = formFieldColors()
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = SoftMint
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = AgroEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "خيارات التصنيف تتغير حسب نوع الصنف",
                                fontSize = 12.sp,
                                color = AgroDarkGreen
                            )
                        }
                    }
                }

                // 4) العبوات والأحجام
                FormSectionCard(title = "العبوات والأحجام", icon = Icons.Default.Redeem) {
                    sizeRows.forEachIndexed { index, row ->
                        key(row.stableKey) {
                            val isExisting = row.id.isNotEmpty()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("size_row_card_$index")
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, PackageCardBorder, RoundedCornerShape(14.dp))
                            ) {
                                // رأس العبوة: العنوان + حذف
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SoftMint)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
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
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("remove_size_row_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "حذف هذه العبوة",
                                            tint = Color(0xFFDC2626),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "العبوة ${index + 1}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.White)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // حجم العبوة + الوحدة
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        PackageSizeField(
                                            label = "حجم العبوة",
                                            value = row.sizeValueStr,
                                            onValueChange = { updateRow(index, row.copy(sizeValueStr = it)) },
                                            suggestions = savedPackageSizes,
                                            onPickSuggestion = { ps ->
                                                updateRow(
                                                    index,
                                                    row.copy(
                                                        sizeValueStr = AgroFormatter.formatSizeNumber(ps.value),
                                                        sizeUnit = ps.unit
                                                    )
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            testTag = "size_value_input_$index"
                                        )
                                        PackageDropdownField(
                                            label = "الوحدة",
                                            value = AgroFormatter.shortUnit(row.sizeUnit),
                                            options = allUnits.map { unit ->
                                                val short = AgroFormatter.shortUnit(unit)
                                                Pair(if (short != unit) "$unit ($short)" else unit, unit)
                                            },
                                            onSelect = { updateRow(index, row.copy(sizeUnit = it)) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "size_unit_picker_$index",
                                            onAddNew = { showNewUnitDialog = true },
                                            addNewLabel = "+ إضافة وحدة جديدة..."
                                        )
                                    }

                                    // الرصيد + الحد الأدنى
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        PackageTextField(
                                            label = if (isExisting) "الرصيد الحالي" else "الرصيد الافتتاحي",
                                            value = row.quantityStr,
                                            onValueChange = { updateRow(index, row.copy(quantityStr = it)) },
                                            placeholder = "0",
                                            modifier = Modifier.weight(1f),
                                            testTag = "size_quantity_input_$index"
                                        )
                                        PackageTextField(
                                            label = "الحد الأدنى للمخزون",
                                            value = row.minStockStr,
                                            onValueChange = { updateRow(index, row.copy(minStockStr = it)) },
                                            placeholder = "اختياري",
                                            modifier = Modifier.weight(1f),
                                            testTag = "size_min_stock_input_$index"
                                        )
                                    }

                                    // السعرين
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        PackageTextField(
                                            label = "سعر المزارع (${settings.currencyLabel})",
                                            value = row.farmerPriceStr,
                                            onValueChange = { updateRow(index, row.copy(farmerPriceStr = it)) },
                                            placeholder = "---",
                                            modifier = Modifier.weight(1f),
                                            testTag = "size_farmer_price_input_$index"
                                        )
                                        PackageTextField(
                                            label = "سعر العميل (${settings.currencyLabel})",
                                            value = row.customerPriceStr,
                                            onValueChange = { updateRow(index, row.copy(customerPriceStr = it)) },
                                            placeholder = "---",
                                            modifier = Modifier.weight(1f),
                                            testTag = "size_customer_price_input_$index"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // إضافة عبوة أخرى
                    OutlinedButton(
                        onClick = {
                            sizeRows.add(
                                FormSizeRow(
                                    id = "",
                                    stableKey = UUID.randomUUID().toString(),
                                    sizeValueStr = "",
                                    sizeUnit = if (productType == TYPE_PESTICIDE || category == "spray") "L" else "kg",
                                    quantityStr = "",
                                    farmerPriceStr = "",
                                    customerPriceStr = "",
                                    minStockStr = ""
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("add_size_row_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, AgroEmerald),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = AgroDarkGreen
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = AgroDarkGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "إضافة عبوة أخرى",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color(0xFF9AA3AF),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "يمكنك إضافة أكثر من حجم للصنف نفسه",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }

                // 5) إلغاء / حفظ
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { handleSave() },
                        modifier = Modifier
                            .weight(1.6f)
                            .height(54.dp)
                            .testTag("save_product_button"),
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AgroDarkGreen,
                            contentColor = Color.White,
                            disabledContainerColor = AgroDarkGreen.copy(alpha = 0.55f),
                            disabledContentColor = Color.White
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isNew) "حفظ الصنف" else "حفظ التعديلات",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("cancel_product_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFDDE1E7)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CancelButtonBg,
                            contentColor = Color(0xFF1F2937)
                        )
                    ) {
                        Text(
                            text = "إلغاء",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F2937)
                        )
                    }
                }

                if (!isNew && onDeleteProductGroup != null) {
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
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFDC2626)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "حذف الصنف بالكامل",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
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
}

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------
@Composable
private fun ProductFormHeader(title: String, onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .background(Brush.horizontalGradient(listOf(HeaderGradientStart, HeaderGradientEnd)))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawLeaf(
                center = Offset(size.width * 0.30f, size.height * 0.62f),
                length = size.height * 1.35f,
                width = size.height * 0.62f,
                angle = -24f,
                color = Color.White.copy(alpha = 0.07f)
            )
            drawLeaf(
                center = Offset(size.width * 0.45f, size.height * 0.52f),
                length = size.height * 1.05f,
                width = size.height * 0.5f,
                angle = 20f,
                color = Color.White.copy(alpha = 0.06f)
            )
            drawLeaf(
                center = Offset(size.width * 0.16f, size.height * 0.78f),
                length = size.height * 0.95f,
                width = size.height * 0.44f,
                angle = -6f,
                color = Color.Black.copy(alpha = 0.05f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("product_form_back_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "Agro Cortex",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = "للاسمدة والمخصبات الزراعية",
                    fontSize = 9.5.sp,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            AgroLogoBadge(size = 46.dp)
        }
    }
}

private fun DrawScope.drawLeaf(
    center: Offset,
    length: Float,
    width: Float,
    angle: Float,
    color: Color
) {
    rotate(degrees = angle, pivot = center) {
        val leaf = Path().apply {
            moveTo(center.x, center.y - length / 2f)
            quadraticBezierTo(
                center.x + width / 2f,
                center.y - length * 0.05f,
                center.x,
                center.y + length / 2f
            )
            quadraticBezierTo(
                center.x - width / 2f,
                center.y - length * 0.05f,
                center.x,
                center.y - length / 2f
            )
            close()
        }
        drawPath(path = leaf, color = color)
    }
}

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------
@Composable
private fun FormSectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, FormCardBorder),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AgroEmerald,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
            }
            content()
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = FormLabelColor,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Start
    )
}

@Composable
private fun formFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AgroEmerald,
    unfocusedBorderColor = FormFieldBorder,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    cursorColor = AgroEmerald,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)

@Composable
private fun FormErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFFEE2E2)
    ) {
        Text(
            text = message,
            color = Color(0xFFB91C1C),
            fontSize = 13.sp,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun RadioMark(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(
                width = if (selected) 2.dp else 1.5.dp,
                color = if (selected) AgroEmerald else Color(0xFFCBD5E1),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(AgroEmerald)
            )
        }
    }
}

@Composable
private fun TypeOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Surface(
        modifier = modifier
            .height(74.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) SelectedMint else Color.White,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AgroEmerald else FormFieldBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) AgroDarkGreen else AgroForestGreen,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) AgroDarkGreen else TextPrimary,
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))
            RadioMark(selected = selected)
        }
    }
}

@Composable
private fun CategoryOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SelectedMint else Color.White,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AgroEmerald else FormFieldBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) AgroDarkGreen else AgroForestGreen,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) AgroDarkGreen else TextPrimary,
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))
            RadioMark(selected = selected)
        }
    }
}

@Composable
private fun PackageTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    keyboardType: KeyboardType = KeyboardType.Decimal
) {
    Column(modifier = modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            ),
            placeholder = { Text(placeholder, fontSize = 13.sp, color = TextMuted) },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(10.dp),
            colors = formFieldColors()
        )
    }
}

@Composable
private fun PackageSizeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<PackageSize>,
    onPickSuggestion: (PackageSize) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(5.dp))
        Box {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                ),
                placeholder = { Text("0", fontSize = 13.sp, color = TextMuted) },
                trailingIcon = {
                    IconButton(
                        onClick = { expanded = true },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "أحجام محفوظة",
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(10.dp),
                colors = formFieldColors()
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                if (suggestions.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("لا توجد أحجام محفوظة", fontSize = 13.sp) },
                        onClick = { expanded = false }
                    )
                } else {
                    suggestions.forEach { ps ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${AgroFormatter.formatSizeNumber(ps.value)} ${AgroFormatter.shortUnit(ps.unit)}",
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                onPickSuggestion(ps)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PackageDropdownField(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    onAddNew: (() -> Unit)? = null,
    addNewLabel: String = "+ إضافة..."
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(5.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .border(1.dp, FormFieldBorder, RoundedCornerShape(10.dp))
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.first, fontSize = 13.sp) },
                        onClick = {
                            onSelect(option.second)
                            expanded = false
                        }
                    )
                }
                if (onAddNew != null) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = addNewLabel,
                                color = AgroEmerald,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            expanded = false
                            onAddNew()
                        }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// مكوّنات قديمة محتفظ بها عشان ما نكسرش أي استدعاء موجود
// ---------------------------------------------------------------------------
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
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = Color.Black,
                disabledBorderColor = Color(0xFF94A3B8),
                disabledLabelColor = Color.DarkGray
            ),
            shape = RoundedCornerShape(8.dp)
        )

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
