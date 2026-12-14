package com.example.ui.products

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Sanitizer
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DuplicateMergeGroup
import com.example.data.model.ProductGroup
import com.example.data.model.ProductTaxonomy
import com.example.data.model.ProductVariant
import com.example.data.model.StockStatus
import com.example.data.model.UserSettings
import com.example.data.model.toProductGroups
import com.example.data.util.AgroFormatter
import com.example.ui.common.AgroLogoBadge
import com.example.ui.common.CompactProductSearchField
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

// ---------------------------------------------------------------------------------------------
// شاشة الأصناف والمخزون — تصميم الصورة المرجعية: هيدر، تابين رئيسيين بالأرقام، شرائح فرعية
// بالأرقام، بحث وتصفية، وكارت واسع لكل صنف وتحته عبواته.
// ---------------------------------------------------------------------------------------------

@Composable
fun ProductsScreen(
    products: List<ProductVariant>,
    settings: UserSettings,
    duplicateGroups: List<DuplicateMergeGroup> = emptyList(),
    onMergeDuplicates: (List<DuplicateMergeGroup>) -> Unit = {},
    onAddProduct: () -> Unit,
    onEditProductGroup: (ProductGroup) -> Unit = {},
    onEditProduct: (ProductVariant) -> Unit = { variant ->
        // Fallback for legacy caller
        val group = products.filter { it.mergedInto.isNullOrBlank() }.toProductGroups().firstOrNull { it.groupId == variant.effectiveGroupId() }
        if (group != null) onEditProductGroup(group)
    },
    onDeleteProduct: (ProductVariant) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedMain by remember { mutableStateOf(ProductTaxonomy.MAIN_PESTICIDE) }
    var selectedSub by remember { mutableStateOf<String?>(null) }
    var stockFilter by remember { mutableStateOf<String?>(null) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showUnclassifiedBanner by remember { mutableStateOf(true) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }
    var expandedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }

    val productGroups = remember(products) {
        products.filter { it.mergedInto.isNullOrBlank() }.toProductGroups()
    }
    val fertilizerGroups = remember(productGroups) {
        productGroups.filter { it.effectiveMainCategory() == ProductTaxonomy.MAIN_FERTILIZER }
    }
    // المبيدات + أي صنف لسه من غير قسم (عشان ما يختفيش من القائمة، ويظهر له تنبيه التصنيف)
    val pesticideGroups = remember(productGroups) {
        productGroups.filter { it.effectiveMainCategory() != ProductTaxonomy.MAIN_FERTILIZER }
    }
    val unclassifiedGroups = remember(productGroups) {
        productGroups.filter { it.effectiveMainCategory().isBlank() }
    }
    val unclassifiedCount = unclassifiedGroups.size

    val mainGroups = when (selectedMain) {
        ProductTaxonomy.MAIN_FERTILIZER -> fertilizerGroups
        ProductTaxonomy.MAIN_PESTICIDE -> pesticideGroups
        else -> unclassifiedGroups
    }

    val subChips = ProductTaxonomy.subCategoriesFor(selectedMain).map { sub ->
        sub to mainGroups.count { it.effectiveSubCategory() == sub }
    }

    val subOrder = ProductTaxonomy.subCategoriesFor(selectedMain)
    val filteredGroups = mainGroups.filter { group ->
        val q = searchQuery.trim()
        val matchesSearch = q.isEmpty() ||
            group.baseName.contains(q, ignoreCase = true) ||
            group.effectiveDescription().contains(q, ignoreCase = true) ||
            group.subCategoryLabelAr().contains(q, ignoreCase = true) ||
            group.effectiveClassification().any {
                ProductTaxonomy.classificationLabel(it).contains(q, ignoreCase = true)
            } ||
            group.variants.any { v ->
                val fullLabel = AgroFormatter.formatVariantLabel(v)
                fullLabel.contains(q, ignoreCase = true) ||
                    v.sizeLabel().contains(q, ignoreCase = true) ||
                    v.sizeValue.toString().contains(q)
            }

        val matchesSub = selectedSub == null || group.effectiveSubCategory() == selectedSub

        val matchesStock = when (stockFilter) {
            "in" -> group.groupStockStatus() == StockStatus.IN_STOCK
            "low" -> group.groupStockStatus() == StockStatus.LOW_STOCK
            "out" -> group.groupStockStatus() == StockStatus.OUT_OF_STOCK
            else -> true
        }

        matchesSearch && matchesSub && matchesStock
    }.let { list ->
        if (selectedSub == null) {
            list.sortedBy { group ->
                val idx = subOrder.indexOf(group.effectiveSubCategory())
                if (idx >= 0) idx else Int.MAX_VALUE
            }
        } else {
            list
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                ProductsHeader()

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // 1. التابات الرئيسية (دائماً مفتوحة وظاهرة بدون طي)
                    item(key = "primary_tabs") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PrimaryTab(
                                label = "مبيدات",
                                count = pesticideGroups.size,
                                icon = Icons.Default.Science,
                                selected = selectedMain == ProductTaxonomy.MAIN_PESTICIDE,
                                testTag = "products_tab_pesticides",
                                onClick = {
                                    if (selectedMain != ProductTaxonomy.MAIN_PESTICIDE) {
                                        selectedMain = ProductTaxonomy.MAIN_PESTICIDE
                                        selectedSub = null
                                    }
                                }
                            )
                            PrimaryTab(
                                label = "أسمدة",
                                count = fertilizerGroups.size,
                                icon = Icons.Default.Spa,
                                selected = selectedMain == ProductTaxonomy.MAIN_FERTILIZER,
                                testTag = "products_tab_fertilizers",
                                onClick = {
                                    if (selectedMain != ProductTaxonomy.MAIN_FERTILIZER) {
                                        selectedMain = ProductTaxonomy.MAIN_FERTILIZER
                                        selectedSub = null
                                    }
                                }
                            )
                        }
                    }

                    // 2. الشرائح الفرعية بالأرقام والأيقونات (دائماً ظاهرة بدون طي)
                    if (subChips.isNotEmpty()) {
                        item(key = "sub_categories") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SubCategoryChip(
                                    label = "الكل",
                                    count = mainGroups.size,
                                    icon = Icons.Default.Category,
                                    selected = selectedSub == null,
                                    testTag = "products_sub_chip_all",
                                    onClick = { selectedSub = null }
                                )
                                subChips.forEach { (sub, count) ->
                                    SubCategoryChip(
                                        label = ProductTaxonomy.subLabelAr(sub),
                                        count = count,
                                        icon = subIcon(sub),
                                        selected = selectedSub == sub,
                                        testTag = "products_sub_chip_$sub",
                                        onClick = {
                                            selectedSub = if (selectedSub == sub) null else sub
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 3. البحث + التصفية
                    item(key = "search_row") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactProductSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                focusRequester = remember { FocusRequester() },
                                placeholder = "ابحث بالاسم أو الحجم",
                                testTag = "products_search_input",
                                modifier = Modifier.weight(1f)
                            )

                            Box {
                                Surface(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("products_filter_button")
                                        .clickable { showFilterMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (stockFilter != null) AgroDarkGreen else AgroMintSoft
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.FilterAlt,
                                            contentDescription = "تصفية",
                                            tint = if (stockFilter != null) Color.White else AgroDarkGreen,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "تصفية",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (stockFilter != null) Color.White else AgroDarkGreen
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showFilterMenu,
                                    onDismissRequest = { showFilterMenu = false }
                                ) {
                                    FilterMenuItem("كل الأصناف", stockFilter == null) {
                                        stockFilter = null
                                        showFilterMenu = false
                                    }
                                    FilterMenuItem("المتوفر فقط", stockFilter == "in") {
                                        stockFilter = "in"
                                        showFilterMenu = false
                                    }
                                    FilterMenuItem("مخزون منخفض", stockFilter == "low") {
                                        stockFilter = "low"
                                        showFilterMenu = false
                                    }
                                    FilterMenuItem("نفد المخزون", stockFilter == "out") {
                                        stockFilter = "out"
                                        showFilterMenu = false
                                    }
                                }
                            }
                        }
                    }

                    // 4. تنظيف المكرر + غير المصنف
                    if (duplicateGroups.isNotEmpty()) {
                        item(key = "duplicates_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${filteredGroups.size} صنف",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AgroDarkGreen
                                )
                                Surface(
                                    modifier = Modifier
                                        .testTag("clean_duplicates_btn")
                                        .clickable { showDuplicatesDialog = true },
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFFEE2E2)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.AutoFixHigh,
                                            contentDescription = null,
                                            tint = Color(0xFFDC2626),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "تنظيف المكرر (${duplicateGroups.sumOf { it.duplicateVariants.size }})",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFB91C1C)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showUnclassifiedBanner && unclassifiedCount > 0) {
                        item(key = "unclassified_banner") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "يوجد $unclassifiedCount صنف غير مصنف. عدّله واختر القسم والتصنيف.",
                                            fontSize = 10.sp,
                                            color = Color(0xFF92400E),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    IconButton(
                                        onClick = { showUnclassifiedBanner = false },
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Clear,
                                            contentDescription = "إغلاق التنبيه",
                                            tint = Color(0xFF92400E),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. قائمة الأصناف (كل كارت صنف مطوي افتراضياً ويُفتح/يُطوى بالضغط عليه)
                    if (filteredGroups.isEmpty()) {
                        item(key = "empty_state") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Category,
                                    contentDescription = null,
                                    tint = Color.LightGray,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (searchQuery.isNotBlank()) "لا توجد نتائج مطابقة للبحث"
                                    else "لا توجد أصناف في هذا القسم",
                                    color = Color.Gray,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    } else {
                        items(filteredGroups, key = { it.groupId }) { group ->
                            val isExpanded = expandedGroups.contains(group.groupId)
                            ProductGroupCardV2(
                                group = group,
                                currencyLabel = settings.currencyLabel,
                                isExpanded = isExpanded,
                                onToggle = {
                                    expandedGroups = if (isExpanded) {
                                        expandedGroups - group.groupId
                                    } else {
                                        expandedGroups + group.groupId
                                    }
                                },
                                onEditGroup = { onEditProductGroup(group) },
                                onEditVariant = { variant -> onEditProduct(variant) },
                                onDeleteVariant = { variant -> onDeleteProduct(variant) }
                            )
                        }
                    }
                }
            }

            // زر إضافة صنف جديد ثابت أسفل الشاشة فوق شريط التنقل السفلي
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = Color(0xFFF8FAFC).copy(alpha = 0.97f),
                shadowElevation = 6.dp
            ) {
                Button(
                    onClick = onAddProduct,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .height(48.dp)
                        .testTag("add_product_fab"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "إضافة صنف جديد",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }

    if (showDuplicatesDialog) {
        if (duplicateGroups.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showDuplicatesDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = AgroForestGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تنظيف الأصناف المكررة", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                },
                text = {
                    Text(
                        text = "المخزن نظيف تماماً! لا توجد أي أصناف أو عبوات مكررة مسجلة في قاعدة البيانات.",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { showDuplicatesDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                    ) {
                        Text("حسناً")
                    }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { showDuplicatesDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Color(0xFFDC2626))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تنظيف ودمج الأصناف المكررة (${duplicateGroups.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = "تم اكتشاف أصناف مسجلة بأكثر من مستند لنفس الاسم والحجم. سيتم دمج الكميات بالكامل في الصنف الأساسي وإخفاء المستند المكرر دون حذف أي بيانات أو فواتير:",
                            fontSize = 13.sp,
                            color = Color.DarkGray
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        duplicateGroups.forEachIndexed { idx, group ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${idx + 1}. الصنف الأساسي المعتمد:",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AgroDarkGreen
                                    )
                                    Text(
                                        text = "• ${group.canonicalVariant.displayName()} (رصيد حالي: ${AgroFormatter.formatQuantity(group.canonicalVariant.quantity)} عبوة)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.Black
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "المستندات المكررة المراد دمجها (${group.duplicateVariants.size}):",
                                        fontSize = 11.sp,
                                        color = Color(0xFFDC2626),
                                        fontWeight = FontWeight.Bold
                                    )
                                    group.duplicateVariants.forEach { dup ->
                                        Text(
                                            text = "• ${dup.displayName()} [ID: ${dup.id.take(8)}...] (رصيد: ${AgroFormatter.formatQuantity(dup.quantity)} عبوة)",
                                            fontSize = 11.sp,
                                            color = Color.DarkGray
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    HorizontalDivider(color = Color(0xFFE2E8F0))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "الرصيد بعد الدمج: ${AgroFormatter.formatQuantity(group.totalStockAfter)} عبوة (مطابق تماماً)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AgroDarkGreen
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ضمان الأمان: لا يتم حذف أي سجل، ويتم تسجيل حركة مخزنية من نوع دمج (merge) وسجل تدقيق رسمي لكل صنف.",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDuplicatesDialog = false
                            onMergeDuplicates(duplicateGroups)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                    ) {
                        Text("تأكيد دمج الأصناف")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDuplicatesDialog = false }) {
                        Text("إلغاء", color = Color.Gray)
                    }
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// الهيدر
// ---------------------------------------------------------------------------------------------

@Composable
private fun ProductsHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(Brush.horizontalGradient(listOf(AgroDarkGreen, AgroForestGreen, AgroEmerald)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.height * 1.05f,
                center = Offset(size.width * 0.22f, -size.height * 0.15f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.height * 0.7f,
                center = Offset(size.width * 0.02f, size.height * 1.05f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ArrowForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "الأصناف والمخزون",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.weight(1f))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Agro Cortex",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "للاسمدة والمخصبات الزراعية",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 8.5.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AgroLogoBadge(size = 38.dp)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// التابات والشرائح
// ---------------------------------------------------------------------------------------------

@Composable
private fun PrimaryTab(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .testTag(testTag)
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) AgroDarkGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) AgroDarkGreen else Color(0xFFE2E8F0)),
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else AgroDarkGreen,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else AgroDarkGreen,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = if (selected) Color.White.copy(alpha = 0.22f) else Color(0xFFF1F5F9)
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else AgroDarkGreen,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SubCategoryChip(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .testTag(testTag)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) AgroDarkGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) AgroDarkGreen else Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else AgroDarkGreen,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else Color(0xFF334155),
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = count.toString(),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White.copy(alpha = 0.9f) else Color(0xFF64748B),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun FilterMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) AgroDarkGreen else Color(0xFF334155)
            )
        },
        onClick = onClick
    )
}

// ---------------------------------------------------------------------------------------------
// كارت الصنف — كارت واسع زي الصورة: أيقونة في مكان صورة الشيكارة، الاسم والوصف والتصنيف،
// وتحته سطر لكل عبوة بأسعارها ورصيدها وحالتها.
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProductGroupCardV2(
    group: ProductGroup,
    currencyLabel: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onEditGroup: () -> Unit,
    onEditVariant: (ProductVariant) -> Unit,
    onDeleteVariant: (ProductVariant) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_group_card_${group.groupId}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, if (isExpanded) AgroEmerald else Color(0xFFE8EEF3)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            val packageCount = group.variants.size
            val packageCountLabel = "$packageCount ${if (packageCount in 3..10) "عبوات" else "عبوة"}"
            val primaryClassLabel = group.subCategoryLabelAr().ifBlank { group.categoryLabelAr() }

            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onToggle() },
                            onLongClick = { menuOpen = true }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(60.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = AgroMintSoft
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = subIcon(group.subCategory.ifBlank { group.effectiveSubCategory() }),
                                contentDescription = null,
                                tint = AgroDarkGreen,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AgroFormatter.bidiIsolate(group.baseName),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        ProductCategoryBadge(
                            category = group.category,
                            label = primaryClassLabel
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = packageCountLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen,
                        maxLines = 1
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("product_group_expand_${group.groupId}")
                            .clickable { onToggle() },
                        shape = CircleShape,
                        color = if (isExpanded) AgroMintSoft else Color.White,
                        border = BorderStroke(1.dp, if (isExpanded) AgroEmerald else Color(0xFFE2E8F0))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) "طي العبوات" else "عرض العبوات",
                                tint = AgroDarkGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("تعديل الصنف", fontSize = 13.sp) },
                        modifier = Modifier.testTag("edit_product_group_${group.groupId}"),
                        onClick = {
                            menuOpen = false
                            onEditGroup()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isExpanded) "طي العبوات" else "عرض العبوات", fontSize = 13.sp) },
                        onClick = {
                            menuOpen = false
                            onToggle()
                        }
                    )
                    if (group.variants.size == 1) {
                        DropdownMenuItem(
                            text = { Text("حذف الصنف", fontSize = 13.sp, color = Color(0xFFDC2626)) },
                            onClick = {
                                menuOpen = false
                                onDeleteVariant(group.variants.first())
                            }
                        )
                    }
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(5.dp))
                HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
                Spacer(modifier = Modifier.height(4.dp))

                val primaryClassLabelNormalized = primaryClassLabel.trim()
                val extraClasses = group.effectiveClassification()
                    .map { ProductTaxonomy.classificationLabel(it).trim() }
                    .filter { it.isNotBlank() && it != primaryClassLabelNormalized }
                    .distinct()
                val formulation = group.effectiveFormulation()
                if (extraClasses.isNotEmpty() || formulation.isNotBlank()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        extraClasses.take(3).forEach { label ->
                            ProductCategoryBadge(
                                category = "classification",
                                label = label
                            )
                        }
                        if (formulation.isNotBlank()) {
                            ProductCategoryBadge(
                                category = "formulation",
                                label = formulation
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .testTag("edit_product_group_chip_${group.groupId}")
                            .clickable { onEditGroup() },
                        shape = RoundedCornerShape(8.dp),
                        color = AgroMintSoft
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "تعديل الصنف",
                                tint = AgroDarkGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "تعديل",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    group.variants.forEach { variant ->
                        PackageRowV2(
                            variant = variant,
                            currencyLabel = currencyLabel,
                            onClick = { onEditVariant(variant) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PackageRowV2(
    variant: ProductVariant,
    currencyLabel: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("package_row_${variant.id}")
            .clickable { onClick() },
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // شريحة الحجم
            Surface(shape = RoundedCornerShape(7.dp), color = AgroMintSoft) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = unitIcon(variant.sizeUnit),
                        contentDescription = null,
                        tint = AgroDarkGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = AgroFormatter.bidiIsolate(variant.sizeLabel()),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            ColumnDivider()

            PriceColumn(
                label = "سعر المزارع",
                value = "${AgroFormatter.formatMoney(variant.farmerPrice)} $currencyLabel",
                color = Color(0xFF0D9488),
                modifier = Modifier.weight(1f)
            )

            ColumnDivider()

            PriceColumn(
                label = "سعر العميل",
                value = "${AgroFormatter.formatMoney(variant.customerPrice)} $currencyLabel",
                color = Color(0xFF1D4ED8),
                modifier = Modifier.weight(1f)
            )

            ColumnDivider()

            PriceColumn(
                label = "الرصيد الكلي",
                value = AgroFormatter.formatQuantity(variant.quantity),
                color = Color(0xFF0F172A),
                modifier = Modifier.weight(0.75f)
            )

            Spacer(modifier = Modifier.width(4.dp))

            StockPill(status = variant.stockStatus(), compact = true)
        }
    }
}

@Composable
private fun PriceColumn(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 9.sp,
            color = Color(0xFF94A3B8),
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ColumnDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(Color(0xFFE2E8F0))
    )
}

// ---------------------------------------------------------------------------------------------
// عناصر مساعدة
// ---------------------------------------------------------------------------------------------

@Composable
private fun CategoryIconBox(category: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = categoryTint(category)
    ) {
        Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = null,
                tint = categoryTintText(category),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun StockPill(status: StockStatus, compact: Boolean = false) {
    val (bg, fg, label) = when (status) {
        StockStatus.IN_STOCK -> Triple(Color(0xFFDCFCE7), Color(0xFF15803D), "متوفر")
        StockStatus.LOW_STOCK -> Triple(Color(0xFFFEE2E2), Color(0xFFB91C1C), "مخزون منخفض!")
        StockStatus.OUT_OF_STOCK -> Triple(Color(0xFFFEE2E2), Color(0xFFB91C1C), "نفد المخزون!")
    }
    Surface(shape = RoundedCornerShape(20.dp), color = bg) {
        Text(
            text = label,
            fontSize = if (compact) 9.sp else 10.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 2.dp else 3.dp)
        )
    }
}

private fun ProductGroup.groupStockStatus(): StockStatus = when {
    variants.all { it.quantity <= 0.0 } -> StockStatus.OUT_OF_STOCK
    variants.any { it.stockStatus() == StockStatus.LOW_STOCK } -> StockStatus.LOW_STOCK
    else -> StockStatus.IN_STOCK
}

internal fun subIcon(sub: String): ImageVector = when (sub) {
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Icons.Default.Sanitizer
    ProductTaxonomy.SUB_SOIL -> Icons.Default.LocalFlorist
    ProductTaxonomy.SUB_FUNGICIDE -> Icons.Default.Eco
    ProductTaxonomy.SUB_INSECTICIDE -> Icons.Default.BugReport
    ProductTaxonomy.SUB_HERBICIDE -> Icons.Default.Grass
    ProductTaxonomy.SUB_OTHER_PESTICIDE -> Icons.Default.Category
    else -> Icons.Default.Category
}

internal fun categoryIcon(sub: String): ImageVector = subIcon(sub)

internal fun categoryTint(sub: String): Color = when (sub) {
    ProductTaxonomy.SUB_INSECTICIDE, ProductTaxonomy.SUB_HERBICIDE -> Color(0xFFFEF3C7)
    ProductTaxonomy.SUB_FUNGICIDE -> AgroMintSoft
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Color(0xFFE0F2FE)
    ProductTaxonomy.SUB_SOIL -> Color(0xFFDCFCE7)
    else -> Color(0xFFF1F5F9)
}

internal fun categoryTintText(sub: String): Color = when (sub) {
    ProductTaxonomy.SUB_INSECTICIDE, ProductTaxonomy.SUB_HERBICIDE -> Color(0xFFB45309)
    ProductTaxonomy.SUB_FUNGICIDE -> AgroDarkGreen
    ProductTaxonomy.SUB_SPRAY_FOLIAR -> Color(0xFF0369A1)
    ProductTaxonomy.SUB_SOIL -> Color(0xFF166534)
    else -> Color(0xFF64748B)
}

private fun unitIcon(unit: String): ImageVector = when (AgroFormatter.shortUnit(unit)) {
    "لتر", "مل" -> Icons.Default.Sanitizer
    "ك", "جم" -> Icons.Default.Grass
    else -> Icons.Default.Category
}

// ---------------------------------------------------------------------------------------------
// عناصر قديمة محفوظة بنفس التوقيع (ممكن تكون مستخدمة في شاشات تانية)
// ---------------------------------------------------------------------------------------------

@Composable
fun ProductGroupCard(
    group: ProductGroup,
    currencyLabel: String,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_group_card_${group.groupId}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AgroFormatter.bidiIsolate(group.baseName),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ProductCategoryBadge(category = group.category, label = group.categoryLabelAr())
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("edit_product_group_${group.groupId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "تعديل الصنف",
                        tint = AgroDarkGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "الأحجام والأسعار المتوفرة (${group.variants.size}):",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.DarkGray
            )

            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                group.variants.forEach { variant ->
                    SizeRowItem(
                        variant = variant,
                        currencyLabel = currencyLabel
                    )
                }
            }
        }
    }
}

@Composable
fun SizeRowItem(
    variant: ProductVariant,
    currencyLabel: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF8FAFC)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.1f)) {
                Text(
                    text = AgroFormatter.bidiIsolate(AgroFormatter.formatVariantLabel(variant)),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = "الرصيد: ${AgroFormatter.formatQuantity(variant.quantity)} عبوة",
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StockPill(status = variant.stockStatus(), compact = true)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "سعر العميل", fontSize = 10.sp, color = Color.Gray)
                    Text(
                        text = "${AgroFormatter.formatMoney(variant.customerPrice)} $currencyLabel",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "سعر المزارع", fontSize = 10.sp, color = Color.Gray)
                    Text(
                        text = "${AgroFormatter.formatMoney(variant.farmerPrice)} $currencyLabel",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0D9488)
                    )
                }
            }
        }
    }
}

@Composable
fun ProductCategoryBadge(
    category: String,
    label: String
) {
    val (bgColor, textColor) = when (category) {
        "spray" -> Pair(AgroMintSoft, AgroDarkGreen)
        "fertilizer" -> Pair(Color(0xFFE0E7FF), Color(0xFF3730A3))
        "fungicide" -> Pair(Color(0xFFDCFCE7), Color(0xFF166534))
        "insecticide" -> Pair(Color(0xFFFEF3C7), Color(0xFF92400E))
        "herbicide" -> Pair(Color(0xFFECFCCB), Color(0xFF4D7C0F))
        "classification" -> Pair(Color(0xFFF1F5F9), Color(0xFF334155))
        "formulation" -> Pair(Color(0xFFEDE9FE), Color(0xFF5B21B6))
        "other" -> Pair(Color(0xFFF3E8FF), Color(0xFF6B21A8))
        else -> Pair(Color(0xFFFEF3C7), Color(0xFF92400E))
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun CategoryChip(
    label: String,
    isSelected: Boolean,
    chipColor: Color = AgroDarkGreen,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) chipColor else Color.White,
        shadowElevation = if (isSelected) 2.dp else 1.dp
    ) {
        Text(
            text = label,
            color = if (isSelected) Color.White else Color.DarkGray,
            fontSize = 11.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}
