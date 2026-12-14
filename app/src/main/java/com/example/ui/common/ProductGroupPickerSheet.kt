package com.example.ui.common

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProductTaxonomy
import com.example.data.model.ProductVariant
import com.example.data.util.AgroFormatter
import kotlinx.coroutines.delay

/** ألوان الشيت — مطابقة للموك المعتمد. */
private val SheetGreen = Color(0xFF1B5E20)
private val SheetGreenSoft = Color(0xFFE8F5E9)
private val SheetBorder = Color(0xFFE8EDE8)
private val SheetDivider = Color(0xFFF5F7F5)
private val SheetTextDark = Color(0xFF0F172A)
private val SheetTextMuted = Color(0xFF94A19A)
private val SheetChipBorder = Color(0xFFE3E8E3)
private val SheetChipBg = Color(0xFFF7FAF7)
private val SheetSelectedBorder = Color(0xFFE8B93E)
private val SheetSelectedBg = Color(0xFFFEF6D8)
private val SheetBlockedBorder = Color(0xFFE5484D)
private val SheetBlockedBg = Color(0xFFFCEBEB)

/** مجموعة أصناف: نفس الاسم الأساسي وكل أحجامه مع بعض. */
data class ProductGroup(
    val baseName: String,
    val variants: List<ProductVariant>
) {
    val first: ProductVariant get() = variants.first()
}

/**
 * القسم الرئيسي للفلترة: الحقول الجديدة أولاً، ثم القسم الفرعي، وبعدها التصنيف القديم.
 * البيانات نفسها مش بتتغير — ده تحديد للعرض بس.
 */
fun mainCategoryOf(v: ProductVariant): String {
    if (v.mainCategory == ProductTaxonomy.MAIN_FERTILIZER || v.mainCategory == ProductTaxonomy.MAIN_PESTICIDE) {
        return v.mainCategory
    }
    val sub = v.subCategory.ifBlank { v.effectiveSubCategory() }
    when (sub) {
        ProductTaxonomy.SUB_SPRAY_FOLIAR, ProductTaxonomy.SUB_SOIL -> return ProductTaxonomy.MAIN_FERTILIZER
        ProductTaxonomy.SUB_FUNGICIDE, ProductTaxonomy.SUB_INSECTICIDE,
        ProductTaxonomy.SUB_HERBICIDE, ProductTaxonomy.SUB_OTHER_PESTICIDE -> return ProductTaxonomy.MAIN_PESTICIDE
    }
    return v.effectiveMainCategory()
}

/** يجمع الأحجام تحت اسم الصنف الأساسي من غير أي تغيير في البيانات نفسها. */
fun buildProductGroups(products: List<ProductVariant>): List<ProductGroup> {
    val sorted = sortProductsForPicker(products)
    val map = LinkedHashMap<String, MutableList<ProductVariant>>()
    sorted.forEach { v ->
        val key = v.effectiveBaseName().ifBlank { v.name }
        map.getOrPut(key) { mutableListOf() }.add(v)
    }
    return map.map { (name, list) -> ProductGroup(name, list) }
}

/** سطر التصنيف داخل الكارت: تصنيف فرعي + تصنيف تفصيلي. */
fun productGroupCategoryLine(group: ProductGroup): String {
    val v = group.first
    val sub = ProductTaxonomy.subLabelAr(v.effectiveSubCategory())
    val main = ProductTaxonomy.mainLabelAr(v.effectiveMainCategory())
    val detailed = v.effectiveClassification()
        .take(2)
        .joinToString(" · ") { ProductTaxonomy.classificationLabel(it) }
    return listOf(sub.ifBlank { main }, detailed)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

private fun categoryIcon(sub: String): ImageVector = when (sub) {
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Icons.Outlined.Eco
    ProductTaxonomy.SUB_SOIL -> Icons.Outlined.Grass
    ProductTaxonomy.SUB_FUNGICIDE,
    ProductTaxonomy.SUB_INSECTICIDE,
    ProductTaxonomy.SUB_HERBICIDE,
    ProductTaxonomy.SUB_OTHER_PESTICIDE -> Icons.Outlined.BugReport
    else -> Icons.Outlined.Inventory2
}

/**
 * شيت اختيار الصنف الجديد: بحث ثابت فوق، شيبس تصنيف رئيسي وفرعي،
 * كروت أصناف متوسطة بأحجام متجمعة ورصيد مستقل لكل حجم، وشريط سفلي للتأكيد.
 * الشيت بيفتح على ٧٠٪ من الشاشة، والضغط على مقبض السحب يوسّعه.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductGroupPickerSheet(
    products: List<ProductVariant>,
    onSelectProduct: (ProductVariant) -> Unit,
    onDismiss: () -> Unit,
    selectedId: String? = null,
    onAddAnother: ((ProductVariant?) -> Unit)? = null,
    variantContent: (@Composable (ProductVariant) -> Unit)? = null,
    alreadyAddedIds: Set<String> = emptySet(),
    title: String = "اختيار الصنف",
    subtitle: String = "اختر الصنف وحجم العبوة"
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    var isExpanded by remember { mutableStateOf(false) }
    val sheetHeight by animateDpAsState(
        targetValue = if (isExpanded) screenHeight * 0.92f else screenHeight * 0.70f,
        label = "pickerSheetHeight"
    )

    var searchQuery by remember { mutableStateOf("") }
    var mainFilter by remember { mutableStateOf<String?>(null) }
    var subFilter by remember { mutableStateOf<String?>(null) }
    var expandedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingSelection by remember { mutableStateOf<ProductVariant?>(null) }
    var committedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var blockedNotice by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(blockedNotice) {
        if (blockedNotice) {
            delay(2200)
            blockedNotice = false
        }
    }
    val focusRequester = remember { FocusRequester() }

    val groups = remember(products) { buildProductGroups(products) }

    // (ش٤) كل الكروت مقفولة افتراضياً عند فتح الشيت

    val filteredGroups = remember(groups, searchQuery, mainFilter, subFilter) {
        groups.mapNotNull { group ->
            val variants = group.variants.filter { v ->
                (mainFilter == null || mainCategoryOf(v) == mainFilter) &&
                    (subFilter == null || v.effectiveSubCategory() == subFilter)
            }
            if (variants.isEmpty()) return@mapNotNull null
            val matches = searchQuery.isBlank() || variants.any { matchesProductSearch(it, searchQuery) }
            if (matches) group.copy(variants = variants) else null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.34f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 1.dp, bottom = 0.dp)
                    .clickable { isExpanded = !isExpanded },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD7DED8))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .testTag("product_group_picker_sheet")
        ) {
            // (ش١) الهيدر: X + العنوان + الوصف بمسافات رأسية 4dp
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 0.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SheetTextDark,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F4F1))
                            .clickable { onDismiss() }
                            .testTag("product_group_close"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = Color(0xFF6B7A72),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = SheetTextMuted,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // خانة البحث الثابتة
            CompactProductSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                focusRequester = focusRequester,
                placeholder = "ابحث باسم الصنف أو حجم العبوة...",
                testTag = "product_group_search",
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
            )

            // شيبس التصنيف الرئيسي
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                FilterChipItem(
                    label = "الكل",
                    selected = mainFilter == null,
                    testTag = "product_group_chip_all",
                    onClick = {
                        mainFilter = null
                        subFilter = null
                    }
                )
                ProductTaxonomy.mainCategories().forEach { main ->
                    FilterChipItem(
                        label = ProductTaxonomy.mainLabelAr(main),
                        selected = mainFilter == main,
                        testTag = "product_group_chip_$main",
                        onClick = {
                            mainFilter = if (mainFilter == main) null else main
                            subFilter = null
                        }
                    )
                }
            }

            // شيبس التصنيف الفرعي (بيظهر لما التصنيف الرئيسي متختار)
            val subs = mainFilter?.let { ProductTaxonomy.subCategoriesFor(it) } ?: emptyList()
            if (subs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    subs.forEach { sub ->
                        SubChipItem(
                            label = ProductTaxonomy.subLabelAr(sub),
                            selected = subFilter == sub,
                            testTag = "product_group_sub_$sub",
                            onClick = { subFilter = if (subFilter == sub) null else sub }
                        )
                    }
                }
            }

            // القايمة
            if (filteredGroups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "لا توجد نتائج",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.Gray
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredGroups, key = { it.baseName }) { group ->
                        ProductGroupCard(
                            group = group,
                            expanded = expandedGroups.contains(group.baseName),
                            onToggle = {
                                expandedGroups = if (expandedGroups.contains(group.baseName)) {
                                    expandedGroups - group.baseName
                                } else {
                                    expandedGroups + group.baseName
                                }
                            },
                            selectedIds = committedIds + listOfNotNull(pendingSelection?.id ?: selectedId),
                            blockedIds = alreadyAddedIds,
                            variantContent = variantContent,
                            onSelect = { variant -> pendingSelection = variant },
                            onBlocked = { blockedNotice = true }
                        )
                    }
                }
            }

            if (blockedNotice) {
                Text(
                    text = "المركب ده تم اختياره مسبقًا",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFB3261E),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp)
                        .testTag("product_group_blocked_notice")
                )
            }

            // (ش٥ + ش٦) الشريط السفلي: زر "تم الاختيار (n)" فقط بعرض الشيت وارتفاع 66.dp
            val chosen = pendingSelection
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFEEF1EE))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (chosen != null) SheetGreen else Color(0xFFB9C7BD))
                    .clickable(enabled = chosen != null) {
                        if (chosen != null) {
                            onSelectProduct(chosen)
                            onDismiss()
                        }
                    }
                    .testTag("product_group_confirm"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "تم الاختيار (${if (chosen != null) 1 else 0})",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FilterChipItem(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(15.dp))
            .clickable { onClick() }
            .testTag(testTag),
        shape = RoundedCornerShape(15.dp),
        color = if (selected) SheetGreen else SheetChipBg,
        border = BorderStroke(1.dp, if (selected) SheetGreen else SheetChipBorder)
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else Color(0xFF475569),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun SubChipItem(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SheetGreenSoft else SheetChipBg,
        border = BorderStroke(1.dp, if (selected) Color(0xFFB7DFC0) else SheetChipBorder)
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) SheetGreen else Color(0xFF6B7A72),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ProductGroupCard(
    group: ProductGroup,
    expanded: Boolean,
    onToggle: () -> Unit,
    selectedIds: Set<String>,
    blockedIds: Set<String> = emptySet(),
    variantContent: (@Composable (ProductVariant) -> Unit)? = null,
    onSelect: (ProductVariant) -> Unit,
    onBlocked: () -> Unit = {}
) {
    val allVariantsBlocked = group.variants.isNotEmpty() && group.variants.all { it.id in blockedIds }
    val cardSelected = !allVariantsBlocked && group.variants.any { it.id in selectedIds }
    val cardBlocked = group.variants.size <= 1 && group.variants.firstOrNull()?.id in blockedIds
    val markedCount = group.variants.count { it.id in selectedIds || it.id in blockedIds }
    val allMarked = group.variants.isNotEmpty() && markedCount == group.variants.size
    val someMarked = markedCount > 0 && !allMarked
    val categoryLine = remember(group) { productGroupCategoryLine(group) }
    val currentDensity = LocalDensity.current
    val variantTextDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale * (12.5f / 10.5f)
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_group_card_${group.baseName}"),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SheetBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // (ش٢ + ش٣) هيدر الكارت (المقفول والمفتوح): اسم الصنف + (التصنيف) في سطر واحد بدون فراغ تحته
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (allMarked) SheetBlockedBg else if (someMarked) SheetSelectedBg else Color.Transparent)
                    .border(
                        width = if (allMarked) 1.5.dp else if (someMarked) 2.dp else 0.dp,
                        color = if (allMarked) SheetBlockedBorder else if (someMarked) SheetSelectedBorder else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .fillMaxWidth()
                    .clickable {
                        if (cardBlocked) onBlocked()
                        else if (group.variants.size > 1) onToggle()
                        else onSelect(group.variants.first())
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SheetGreenSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(group.first.effectiveSubCategory()),
                        contentDescription = null,
                        tint = SheetGreen,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = group.baseName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SheetTextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (categoryLine.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "($categoryLine)",
                            fontSize = 10.5.sp,
                            color = SheetTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (group.variants.size == 1) {
                    val single = group.variants.first()
                    val singleBlocked = single.id in blockedIds
                    Spacer(modifier = Modifier.width(5.dp))
                    Surface(
                        modifier = Modifier.testTag("single_size_qty_chip"),
                        shape = RoundedCornerShape(6.dp),
                        color = if (singleBlocked) Color.White.copy(alpha = 0.7f) else SheetGreenSoft
                    ) {
                        Text(
                            text = "${AgroFormatter.formatQuantity(single.quantity)} عبوة",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (singleBlocked) SheetBlockedBorder else SheetGreen,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (allVariantsBlocked) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SheetBlockedBg,
                        border = BorderStroke(1.dp, SheetBlockedBorder)
                    ) {
                        Text(
                            text = "تم اختياره مسبقًا",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SheetBlockedBorder,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (markedCount > 0) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (allMarked) SheetBlockedBorder else SheetSelectedBorder),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                if (group.variants.size > 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "إغلاق الأحجام" else "عرض الأحجام",
                        tint = Color(0xFF9AA5A0),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (expanded && group.variants.size > 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFFF0F3F0))
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    group.variants.forEach { variant ->
                        val isBlocked = variant.id in blockedIds
                        val isSelected = variant.id in selectedIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { if (isBlocked) onBlocked() else onSelect(variant) }
                                .testTag("product_group_size_${variant.id}"),
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                isSelected -> SheetBlockedBg
                                isBlocked -> SheetBlockedBg
                                else -> Color.White
                            },
                            border = when {
                                isSelected -> BorderStroke(1.5.dp, SheetBlockedBorder)
                                isBlocked -> BorderStroke(1.dp, SheetBlockedBorder)
                                else -> BorderStroke(1.dp, SheetDivider)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = variant.sizeLabel(),
                                    fontSize = 13.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isBlocked) SheetBlockedBorder else Color(0xFF334155)
                                )
                                if (variantContent != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    CompositionLocalProvider(LocalDensity provides variantTextDensity) {
                                        variantContent.invoke(variant)
                                    }
                                }
                                if (isBlocked) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "تم اختياره مسبقًا",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SheetBlockedBorder
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isBlocked) Color.White.copy(alpha = 0.7f) else SheetGreenSoft
                                ) {
                                    Text(
                                        text = "${AgroFormatter.formatQuantity(variant.quantity)} عبوة",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isBlocked) SheetBlockedBorder else SheetGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
