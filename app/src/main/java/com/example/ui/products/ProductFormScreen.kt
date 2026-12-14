package com.example.ui.products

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.common.AgroLogoBadge
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.SegmentOptionItem
import com.example.data.model.PackageSize
import com.example.data.model.ProductGroup
import com.example.data.model.ProductTaxonomy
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    // القسم الرئيسي / الفرعي / التصنيف التفصيلي / صيغة المستحضر
    val initialMainCategory = groupToEdit?.effectiveMainCategory()
        ?: productToEdit?.effectiveMainCategory()
        ?: ""
    val initialSubCategory = groupToEdit?.effectiveSubCategory()
        ?: productToEdit?.effectiveSubCategory()
        ?: ""
    var mainCategory by remember { mutableStateOf(initialMainCategory) }
    var subCategory by remember { mutableStateOf(initialSubCategory) }
    var category by remember {
        mutableStateOf(
            if (initialSubCategory.isNotBlank()) ProductTaxonomy.legacyCategoryForSub(initialSubCategory)
            else initialCategory
        )
    }
    var categoryOther by remember { mutableStateOf(initialCategoryOther) }
    var fertClass by remember {
        mutableStateOf(
            groupToEdit?.effectiveFertClass() ?: productToEdit?.effectiveFertClass() ?: ""
        )
    }
    var classification by remember {
        mutableStateOf(
            (groupToEdit?.effectiveClassification() ?: productToEdit?.effectiveClassification() ?: emptyList())
                .filter { isPesticideClassificationKey(it) }
        )
    }
    var formulation by remember {
        mutableStateOf(
            groupToEdit?.effectiveFormulation() ?: productToEdit?.effectiveFormulation() ?: ""
        )
    }
    var lastAutoDescription by remember { mutableStateOf("") }
    var showFertClassPicker by remember { mutableStateOf(false) }
    var showFormulationPicker by remember { mutableStateOf(false) }
    var description by remember {
        mutableStateOf(
            groupToEdit?.description?.takeIf { it.isNotBlank() }
                ?: productToEdit?.description
                ?: ""
        )
    }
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
    val scrollState = rememberScrollState()
    var pendingScrollToNewRow by remember { mutableStateOf(false) }

    LaunchedEffect(sizeRows.size, pendingScrollToNewRow) {
        if (pendingScrollToNewRow) {
            withFrameNanos { }
            scrollState.animateScrollTo(scrollState.maxValue)
            pendingScrollToNewRow = false
        }
    }

    fun addNewSizeRow() {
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
        pendingScrollToNewRow = true
    }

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

        if (mainCategory.isBlank()) {
            formError = "يرجى اختيار القسم الرئيسي (أسمدة / مبيدات)"
            return
        }

        if (subCategory.isBlank()) {
            formError = "يرجى اختيار القسم الفرعي"
            return
        }

        if (mainCategory == ProductTaxonomy.MAIN_FERTILIZER && fertClass.isBlank()) {
            formError = "يرجى اختيار التصنيف التفصيلي"
            return
        }

        val needsOtherText = subCategory == ProductTaxonomy.SUB_OTHER_PESTICIDE || fertClass == "أنواع أخرى"
        if (needsOtherText && categoryOther.trim().isBlank()) {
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
                    categoryOther = if (subCategory == ProductTaxonomy.SUB_OTHER_PESTICIDE || fertClass == "أنواع أخرى") categoryOther.trim() else "",
                    mainCategory = mainCategory,
                    subCategory = subCategory,
                    classification = classification,
                    fertClass = fertClass,
                    formulation = if (mainCategory == ProductTaxonomy.MAIN_PESTICIDE) formulation else "",
                    sizeValue = sVal,
                    sizeUnit = row.sizeUnit,
                    customerPrice = custPrice,
                    farmerPrice = farmPrice,
                    minStock = minStk,
                    quantity = initialQty,
                    description = description.trim()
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
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(listOf(AgroDarkGreen, AgroEmerald))
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = if (isNew) "إضافة صنف جديد" else "تعديل الصنف والأحجام",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.weight(1f))

                if (!isNew && onDeleteProductGroup != null) {
                    IconButton(
                        onClick = { showDeleteGroupDialog = true },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("delete_product_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف الصنف بالكامل",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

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

                Spacer(modifier = Modifier.width(8.dp))

                AgroLogoBadge(size = 34.dp)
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
                        .verticalScroll(scrollState)
                        .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                // 1 & 2. القسم الرئيسي ثم القسم الفرعي (+ تفاصيل التصنيف التابعة للقسم الفرعي)
                Column {
                    FormSectionTitle(
                        title = "القسم الرئيسي (مطلوب) *",
                        icon = Icons.Default.Inventory2
                    )
                    Spacer(modifier = Modifier.height(3.dp))

                    AgroSegmentedControl(
                        items = listOf(
                            SegmentOptionItem(
                                value = ProductTaxonomy.MAIN_FERTILIZER,
                                label = "أسمدة",
                                testTag = "main_category_أسمدة"
                            ),
                            SegmentOptionItem(
                                value = ProductTaxonomy.MAIN_PESTICIDE,
                                label = "مبيدات",
                                testTag = "main_category_مبيدات"
                            )
                        ),
                        selectedValue = mainCategory,
                        onItemSelected = { selected ->
                            if (selected != mainCategory) {
                                mainCategory = selected
                                if (!ProductTaxonomy.subCategoriesFor(selected).contains(subCategory)) {
                                    subCategory = ""
                                    category = ""
                                    fertClass = ""
                                    classification = emptyList()
                                    formulation = ""
                                    categoryOther = ""
                                }
                                val trimmedDesc = description.trim()
                                if (trimmedDesc.isNotBlank() &&
                                    (trimmedDesc == lastAutoDescription.trim() ||
                                        !descriptionBelongsToMain(trimmedDesc, selected, existingProducts))
                                ) {
                                    description = ""
                                    lastAutoDescription = ""
                                }
                            }
                        },
                        layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                        minBoxWidth = 110.dp,
                        minHeight = 32.dp
                    )

                    if (mainCategory.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        FormSectionTitle(
                            title = "القسم الفرعي (مطلوب) *",
                            icon = Icons.Default.Category
                        )
                        Spacer(modifier = Modifier.height(3.dp))

                        AgroSegmentedControl(
                            items = ProductTaxonomy.subCategoriesFor(mainCategory).map { sub ->
                                SegmentOptionItem(
                                    value = sub,
                                    label = ProductTaxonomy.subLabelAr(sub),
                                    testTag = "sub_category_$sub"
                                )
                            },
                            selectedValue = subCategory,
                            onItemSelected = { selected ->
                                subCategory = selected
                                category = ProductTaxonomy.legacyCategoryForSub(selected)
                                fertClass = ""
                                classification = emptyList()
                                formulation = ""
                            },
                            layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                            minBoxWidth = 130.dp,
                            minHeight = 32.dp
                        )
                    }

                    // أسمدة: تصنيف تفصيلي واحد
                    if (mainCategory == ProductTaxonomy.MAIN_FERTILIZER && subCategory.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        FormSectionTitle(
                            title = "التصنيف التفصيلي (مطلوب) *",
                            icon = Icons.Default.LocalOffer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        PickerField(
                            value = fertClass,
                            placeholder = "اختر التصنيف",
                            testTag = "fert_class_picker",
                            onClick = { showFertClassPicker = true }
                        )
                    }

                    // مبيدات: اختيار متعدد + صيغة المستحضر
                    if (mainCategory == ProductTaxonomy.MAIN_PESTICIDE && subCategory.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        FormSectionTitle(
                            title = "التصنيف التفصيلي (اختيار متعدد)",
                            icon = Icons.Default.LocalOffer
                        )
                        Spacer(modifier = Modifier.height(3.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            ProductTaxonomy.classificationsFor(subCategory).forEach { (key, label) ->
                                val isSelected = classification.contains(key)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        val newList = if (isSelected) classification - key else classification + key
                                        classification = newList
                                        val auto = ProductTaxonomy.autoDescription(subCategory, newList, fertClass)
                                        if (description.isBlank() || description == lastAutoDescription) {
                                            description = auto
                                        }
                                        lastAutoDescription = auto
                                    },
                                    label = { Text(label, fontSize = 11.5.sp) },
                                    modifier = Modifier
                                        .height(28.dp)
                                        .testTag("classification_$key"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AgroDarkGreen,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(5.dp))
                        FormSectionTitle(
                            title = "صيغة المستحضر (اختياري)",
                            icon = Icons.Default.Science
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        PickerField(
                            value = if (formulation.isBlank()) "" else "$formulation — ${ProductTaxonomy.formulationLabelAr(formulation)}",
                            placeholder = "اختر صيغة المستحضر",
                            testTag = "formulation_picker",
                            onClick = { showFormulationPicker = true }
                        )
                    }

                    // أنواع أخرى: نص حر
                    val needsOtherText = subCategory == ProductTaxonomy.SUB_OTHER_PESTICIDE ||
                            fertClass == "أنواع أخرى"
                    if (needsOtherText) {
                        Spacer(modifier = Modifier.height(5.dp))
                        CompactFormField(
                            value = categoryOther,
                            onValueChange = { categoryOther = it },
                            fieldLabel = "اكتب التصنيف (مطلوب) *",
                            placeholder = "مثال: منظم نمو، مخصب ورقي...",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("product_category_other_input")
                        )
                    }
                }

                // 3. اسم الصنف (مطلوب)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FormSectionTitle(
                        title = "اسم الصنف (مطلوب) *",
                        icon = Icons.Default.Eco
                    )
                    CompactFormField(
                        value = baseName,
                        onValueChange = { baseName = it },
                        placeholder = "مثال: هاي فوس، K40، هيوميك...",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_name_input")
                    )
                }

                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                // 3. Dynamic Sizes List Header
                FormSectionTitle(
                    title = "الأحجام والعبوات (${sizeRows.size}) *",
                    icon = Icons.Default.Redeem
                )

                // Size Rows
                sizeRows.forEachIndexed { index, row ->
                    key(row.stableKey) {
                        val isExisting = row.id.isNotEmpty()
                        val hasEnteredData = isExisting ||
                            row.sizeValueStr.isNotBlank() ||
                            row.quantityStr.isNotBlank() ||
                            row.farmerPriceStr.isNotBlank() ||
                            row.customerPriceStr.isNotBlank() ||
                            row.minStockStr.isNotBlank()

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("size_row_card_$index"),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Header of row: Size # + formatted live preview + remove button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val liveNum = row.sizeValueStr.trim().toDoubleOrNull() ?: 0.0
                                    val liveLabel = AgroFormatter.formatVariantLabel(
                                        baseName.ifBlank { "الصنف" },
                                        liveNum,
                                        row.sizeUnit
                                    )

                                    Text(
                                        text = "الحجم #${index + 1}: ${AgroFormatter.bidiIsolate(liveLabel)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = AgroDarkGreen,
                                        modifier = Modifier.weight(1f)
                                    )

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color(0xFFFDEDED))
                                            .border(BorderStroke(1.dp, Color(0xFFF5CFCF)), RoundedCornerShape(9.dp))
                                            .clickable {
                                                if (sizeRows.size <= 1) {
                                                    formError = "يجب أن يحتوي الصنف على حجم واحد على الأقل."
                                                    return@clickable
                                                }

                                                if (hasEnteredData) {
                                                    pendingDeleteRowIndex = index
                                                } else {
                                                    sizeRows.removeAt(index)
                                                }
                                            }
                                            .testTag("remove_size_row_$index"),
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

                                // Size value + Unit selector
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CompactFormField(
                                        value = row.sizeValueStr,
                                        onValueChange = { updateRow(index, row.copy(sizeValueStr = it)) },
                                        fieldLabel = "قيمة الحجم",
                                        placeholder = "مثال: 1 أو 0.5",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("size_value_input_$index")
                                    )

                                    UnitPicker(
                                        modifier = Modifier.weight(1f),
                                        selectedUnit = row.sizeUnit,
                                        availableUnits = allUnits,
                                        onSelectUnit = { updateRow(index, row.copy(sizeUnit = it)) },
                                        onAddNewUnitClick = { showNewUnitDialog = true }
                                    )
                                }

                                // Quantities: Current stock / initial stock + Min stock
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CompactFormField(
                                        value = row.quantityStr,
                                        onValueChange = { updateRow(index, row.copy(quantityStr = it)) },
                                        fieldLabel = if (isExisting) "الرصيد الحالي" else "الرصيد الافتتاحي",
                                        placeholder = "0",
                                        supportingText = if (isExisting) "تسوية رصيد الصنف" else null,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("size_quantity_input_$index")
                                    )

                                    CompactFormField(
                                        value = row.minStockStr,
                                        onValueChange = { updateRow(index, row.copy(minStockStr = it)) },
                                        fieldLabel = "الحد الأدنى (اختياري)",
                                        placeholder = "0",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("size_min_stock_input_$index")
                                    )
                                }

                                // Prices section title + Farmer price + Customer price
                                FormSectionTitle(
                                    title = "الأسعار",
                                    icon = Icons.Default.Payments,
                                    modifier = Modifier.padding(top = 1.dp)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CompactFormField(
                                        value = row.farmerPriceStr,
                                        onValueChange = { updateRow(index, row.copy(farmerPriceStr = it)) },
                                        fieldLabel = "سعر المزارع (${settings.currencyLabel})",
                                        placeholder = "0",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("size_farmer_price_input_$index")
                                    )

                                    CompactFormField(
                                        value = row.customerPriceStr,
                                        onValueChange = { updateRow(index, row.copy(customerPriceStr = it)) },
                                        fieldLabel = "سعر العميل (${settings.currencyLabel})",
                                        placeholder = "0",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("size_customer_price_input_$index")
                                    )
                                }
                            }
                        }
                    }
                }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    shadowElevation = 8.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { addNewSizeRow() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("add_size_row_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AgroDarkGreen),
                                border = BorderStroke(1.dp, AgroDarkGreen),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "إضافة حجم",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = { handleSave() },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(44.dp)
                                    .testTag("save_product_button"),
                                enabled = !isSaving,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                                } else {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "حفظ الصنف",
                                        fontSize = 15.sp,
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
    }

    // Dialog: التصنيف التفصيلي للأسمدة
    if (showFertClassPicker) {
        OptionPickerDialog(
            title = "التصنيف التفصيلي",
            options = ProductTaxonomy.fertilizersFor(subCategory),
            selected = fertClass,
            labelFor = { it },
            onDismiss = { showFertClassPicker = false },
            onPick = { picked ->
                fertClass = picked
                val auto = ProductTaxonomy.autoDescription(subCategory, classification, picked)
                if (description.isBlank() || description == lastAutoDescription) {
                    description = auto
                }
                lastAutoDescription = auto
                showFertClassPicker = false
            },
            onClear = {
                fertClass = ""
                showFertClassPicker = false
            }
        )
    }

    // Dialog: صيغة المستحضر
    if (showFormulationPicker) {
        OptionPickerDialog(
            title = "صيغة المستحضر",
            options = ProductTaxonomy.formulations,
            selected = formulation,
            labelFor = { code -> "$code — ${ProductTaxonomy.formulationLabelAr(code)}" },
            onDismiss = { showFormulationPicker = false },
            onPick = { picked ->
                formulation = picked
                showFormulationPicker = false
            },
            onClear = {
                formulation = ""
                showFormulationPicker = false
            }
        )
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
                                categoryOther = if (subCategory == ProductTaxonomy.SUB_OTHER_PESTICIDE || fertClass == "أنواع أخرى") categoryOther.trim() else "",
                                mainCategory = mainCategory,
                                subCategory = subCategory,
                                classification = classification,
                                fertClass = fertClass,
                                formulation = if (mainCategory == ProductTaxonomy.MAIN_PESTICIDE) formulation else "",
                                sizeValue = sVal,
                                sizeUnit = row.sizeUnit,
                                customerPrice = custPrice,
                                farmerPrice = farmPrice,
                                minStock = minStk,
                                quantity = initialQty,
                                description = description.trim()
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

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = "الوحدة",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF475569)
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(35.dp)
                    .clickable { expanded = true },
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFCBD5E1))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = AgroFormatter.shortUnit(selectedUnit),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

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

// ---------------------------------------------------------------------------------------------
// قائمة أوصاف الصنف القياسية — تعرض كل الأوصاف مقسمة مع البحث بدون اشتراط تصنيف مسبق
// ---------------------------------------------------------------------------------------------

object ProductDescriptionCatalog {

    val pesticideDescriptions: List<String> = listOf(
        "مبيد فطري جهازي",
        "مبيد فطري وقائي",
        "مبيد فطري علاجي",
        "مبيد فطري تلامسي",
        "مبيد حشري جهازي",
        "مبيد حشري تلامسي",
        "مبيد حشري بالمعدة",
        "مبيد حشري بالتنفس",
        "مبيد حشائش انتقائي",
        "مبيد حشائش غير انتقائي",
        "مبيد حشائش قبل الإنبات",
        "مبيد حشائش بعد الإنبات",
        "مبيد أكاروسي",
        "مبيد نيماتودا",
        "مبيد قواقع وبزاقات",
        "مبيد بكتيري",
        "مبيد حيوي",
        "منظم نمو نباتي"
    )

    val fertilizerDescriptions: List<String> = listOf(
        "سماد مركب متوازن",
        "سماد مركب عالي نيتروجين",
        "سماد مركب عالي فوسفور",
        "سماد مركب عالي بوتاسيوم",
        "سماد ورقى",
        "سماد أرضي",
        "سماد سائل",
        "يوريا 46%",
        "نترات نشادر",
        "سلفات نشادر",
        "سلفات بوتاسيوم",
        "نترات بوتاسيوم",
        "سوبر فوسفات",
        "سماد كالسيوم",
        "سماد ماغنيسيوم",
        "سماد هيوميك",
        "سماد عناصر صغرى",
        "سماد عضوي",
        "سماد حيوي",
        "محسن تربة",
        "أحماض أمينية",
        "طحالب بحرية"
    )

    /** أوصاف كل تصنيف — التصنيفات هي نفس قيم الموديل (رش / تسميد / فطري / حشري / حشائش / نوع آخر) */
    val byCategory: Map<String, List<String>> = mapOf(
        "fungicide" to listOf(
            "مبيد فطري جهازي",
            "مبيد فطري وقائي",
            "مبيد فطري علاجي",
            "مبيد فطري تلامسي"
        ),
        "insecticide" to listOf(
            "مبيد حشري جهازي",
            "مبيد حشري تلامسي",
            "مبيد حشري بالمعدة",
            "مبيد حشري بالتنفس"
        ),
        "herbicide" to listOf(
            "مبيد حشائش انتقائي",
            "مبيد حشائش غير انتقائي",
            "مبيد حشائش قبل الإنبات",
            "مبيد حشائش بعد الإنبات"
        ),
        "other" to listOf(
            "مبيد أكاروسي",
            "مبيد نيماتودا",
            "مبيد قواقع وبزاقات",
            "مبيد بكتيري",
            "مبيد حيوي",
            "منظم نمو نباتي"
        ),
        "spray" to listOf(
            "سماد ورقى",
            "سماد مركب متوازن",
            "سماد مركب عالي بوتاسيوم",
            "سماد مركب عالي فوسفور",
            "أحماض أمينية",
            "سماد هيوميك",
            "سماد عناصر صغرى",
            "طحالب بحرية"
        ),
        "fertilizer" to fertilizerDescriptions
    )

    fun descriptionsFor(category: String): List<String> = byCategory[category].orEmpty()

    fun categoryLabel(category: String): String = when (category) {
        "fungicide" -> "فطري"
        "insecticide" -> "حشري"
        "herbicide" -> "حشائش"
        "other" -> "نوع آخر"
        "spray" -> "رش"
        "fertilizer" -> "تسميد"
        else -> ""
    }

    val formulations: List<String> = listOf(
        "EC", "SC", "WP", "WG", "SL", "EW", "CS", "GR", "DP", "SP"
    )
}

// ---------------------------------------------------------------------------------------------
// مكونات مساعدة مضغوطة + اختيار التصنيف التفصيلي / صيغة المستحضر
// ---------------------------------------------------------------------------------------------

@Composable
private fun FormSectionTitle(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AgroEmerald,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AgroDarkGreen
        )
    }
}

@Composable
private fun CompactFormField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fieldLabel: String? = null,
    placeholder: String = "",
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        if (!fieldLabel.isNullOrBlank()) {
            Text(
                text = fieldLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(35.dp),
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = keyboardOptions,
                    cursorBrush = SolidColor(AgroDarkGreen),
                    textStyle = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F172A)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                fontSize = 10.sp,
                color = Color.Gray
            )
        }
    }
}

private fun isPesticideClassificationKey(key: String): Boolean =
    key.startsWith("fung_") || key.startsWith("ins_") || key.startsWith("herb_") || key.startsWith("oth_")

private fun descriptionBelongsToMain(
    desc: String,
    targetMain: String,
    existingProducts: List<ProductVariant>
): Boolean {
    val clean = desc.trim()
    if (clean.isEmpty()) return true
    return when (targetMain) {
        ProductTaxonomy.MAIN_FERTILIZER -> {
            ProductDescriptionCatalog.fertilizerDescriptions.any { it.equals(clean, ignoreCase = true) } ||
                ProductDescriptionCatalog.descriptionsFor("spray").any { it.equals(clean, ignoreCase = true) } ||
                ProductDescriptionCatalog.descriptionsFor("fertilizer").any { it.equals(clean, ignoreCase = true) } ||
                ProductTaxonomy.foliarFertilizers.any { it.equals(clean, ignoreCase = true) } ||
                ProductTaxonomy.soilFertilizers.any { it.equals(clean, ignoreCase = true) } ||
                existingProducts.any {
                    it.effectiveMainCategory() == ProductTaxonomy.MAIN_FERTILIZER &&
                        it.description.trim().equals(clean, ignoreCase = true)
                }
        }
        ProductTaxonomy.MAIN_PESTICIDE -> {
            ProductDescriptionCatalog.pesticideDescriptions.any { it.equals(clean, ignoreCase = true) } ||
                ProductDescriptionCatalog.descriptionsFor("fungicide").any { it.equals(clean, ignoreCase = true) } ||
                ProductDescriptionCatalog.descriptionsFor("insecticide").any { it.equals(clean, ignoreCase = true) } ||
                ProductDescriptionCatalog.descriptionsFor("herbicide").any { it.equals(clean, ignoreCase = true) } ||
                ProductDescriptionCatalog.descriptionsFor("other").any { it.equals(clean, ignoreCase = true) } ||
                existingProducts.any {
                    it.effectiveMainCategory() == ProductTaxonomy.MAIN_PESTICIDE &&
                        it.description.trim().equals(clean, ignoreCase = true)
                }
        }
        else -> true
    }
}

private fun descriptionCategoryKey(sub: String): String = when (sub) {
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> "spray"
    ProductTaxonomy.SUB_SOIL -> "fertilizer"
    ProductTaxonomy.SUB_FUNGICIDE -> "fungicide"
    ProductTaxonomy.SUB_INSECTICIDE -> "insecticide"
    ProductTaxonomy.SUB_HERBICIDE -> "herbicide"
    ProductTaxonomy.SUB_OTHER_PESTICIDE -> "other"
    else -> ""
}

@Composable
private fun PickerField(
    value: String,
    placeholder: String,
    testTag: String,
    clickTestTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
            .testTag(clickTestTag ?: testTag)
            .clickable { onClick() },
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = value.ifBlank { placeholder },
                fontSize = 13.sp,
                fontWeight = if (value.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                color = if (value.isNotBlank()) Color(0xFF0F172A) else Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = Color(0xFF64748B),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun OptionPickerDialog(
    title: String,
    options: List<String>,
    selected: String,
    labelFor: (String) -> String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    onClear: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = options.filter {
        query.isBlank() || it.contains(query.trim(), ignoreCase = true) ||
            labelFor(it).contains(query.trim(), ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AgroDarkGreen)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("ابحث...", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    filtered.forEach { option ->
                        val isSelected = option == selected
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 1.dp)
                                .clickable { onPick(option) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) AgroMintSoft else Color(0xFFF8FAFC)
                        ) {
                            Text(
                                text = labelFor(option),
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) AgroDarkGreen else Color(0xFF0F172A),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            text = "لا يوجد اختيار مطابق",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
        dismissButton = {
            TextButton(onClick = onClear) { Text("مسح", color = Color(0xFFDC2626)) }
        }
    )
}
