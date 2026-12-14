package com.example.ui.products

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.common.AgroAddFab
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DuplicateMergeGroup
import com.example.data.model.ProductGroup
import com.example.data.model.ProductVariant
import com.example.data.model.UserSettings
import com.example.data.model.toProductGroups
import com.example.data.util.AgroFormatter
import com.example.ui.common.StockBadge
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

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
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) } // null = all, "spray", "fertilizer", "pesticide" (فطري/حشري/حشائش/نوع آخر), "unclassified"
    var showUnclassifiedBanner by remember { mutableStateOf(true) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }

    val productGroups = remember(products) { products.filter { it.mergedInto.isNullOrBlank() }.toProductGroups() }
    val unclassifiedCount = remember(productGroups) { productGroups.count { it.isUnclassified() } }

    val filteredGroups = productGroups.filter { group ->
        val q = searchQuery.trim()
        val matchesSearch = q.isEmpty() ||
                group.baseName.contains(q, ignoreCase = true) ||
                group.categoryLabelAr().contains(q, ignoreCase = true) ||
                group.variants.any { v ->
                    val fullLabel = AgroFormatter.formatVariantLabel(v)
                    fullLabel.contains(q, ignoreCase = true) ||
                            v.sizeLabel().contains(q, ignoreCase = true) ||
                            v.sizeValue.toString().contains(q)
                }

        val matchesCategory = when (selectedCategoryFilter) {
            null -> true
            "unclassified" -> group.isUnclassified()
            "pesticide" -> group.isPesticideCategory()
            else -> group.category == selectedCategoryFilter
        }

        matchesSearch && matchesCategory
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("products_search_input"),
                placeholder = { Text("ابحث بالاسم، الحجم أو العبوة...", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = AgroEmerald)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )

            // Category filter chips
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CategoryChip(
                    label = "الكل (${productGroups.size})",
                    isSelected = selectedCategoryFilter == null,
                    onClick = { selectedCategoryFilter = null }
                )
                CategoryChip(
                    label = "رش (${productGroups.count { it.category == "spray" }})",
                    isSelected = selectedCategoryFilter == "spray",
                    onClick = { selectedCategoryFilter = if (selectedCategoryFilter == "spray") null else "spray" }
                )
                CategoryChip(
                    label = "تسميد (${productGroups.count { it.category == "fertilizer" }})",
                    isSelected = selectedCategoryFilter == "fertilizer",
                    onClick = { selectedCategoryFilter = if (selectedCategoryFilter == "fertilizer") null else "fertilizer" }
                )
                CategoryChip(
                    label = "مبيدات (${productGroups.count { it.isPesticideCategory() }})",
                    isSelected = selectedCategoryFilter == "pesticide",
                    onClick = { selectedCategoryFilter = if (selectedCategoryFilter == "pesticide") null else "pesticide" }
                )
                if (unclassifiedCount > 0) {
                    CategoryChip(
                        label = "غير مصنف ($unclassifiedCount)",
                        isSelected = selectedCategoryFilter == "unclassified",
                        chipColor = Color(0xFFD97706),
                        onClick = { selectedCategoryFilter = if (selectedCategoryFilter == "unclassified") null else "unclassified" }
                    )
                }
            }

            // Dismissible banner for unclassified products
            if (showUnclassifiedBanner && unclassifiedCount > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "يوجد $unclassifiedCount صنف غير مصنف. يرجى تعديلها واختيار التصنيف (رش / تسميد / نوع آخر).",
                                fontSize = 11.sp,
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

            Spacer(modifier = Modifier.height(4.dp))

            // Products count indicator & Clean Duplicates button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "قائمة الأصناف (${filteredGroups.size} صنف)",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )

                OutlinedButton(
                    onClick = { showDuplicatesDialog = true },
                    modifier = Modifier.testTag("clean_duplicates_btn"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (duplicateGroups.isNotEmpty()) Color(0xFFDC2626) else AgroForestGreen
                    ),
                    border = BorderStroke(1.dp, if (duplicateGroups.isNotEmpty()) Color(0xFFDC2626) else AgroForestGreen),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (duplicateGroups.isNotEmpty()) "تنظيف المكرر (${duplicateGroups.sumOf { it.duplicateVariants.size }})" else "تنظيف المكرر",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (filteredGroups.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "لا توجد نتائج مطابقة للبحث" else "لم يتم إضافة أي أصناف حتى الآن",
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 90.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredGroups, key = { it.groupId }) { group ->
                        ProductGroupCard(
                            group = group,
                            currencyLabel = settings.currencyLabel,
                            onEdit = { onEditProductGroup(group) }
                        )
                    }
                }
            }
        }

        // Floating Action Button to add product at physical bottom-left
        AgroAddFab(
            onClick = onAddProduct,
            contentDescription = "إضافة صنف جديد",
            testTag = "add_product_fab"
        )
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
            // Header: Base Name + Category Badge + Edit Button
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

            // Sizes List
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
            // Formatted size label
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
                    StockBadge(status = variant.stockStatus())
                }
            }

            // Prices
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
        "insecticide", "fungicide", "herbicide", "other" -> Pair(Color(0xFFF3E8FF), Color(0xFF6B21A8))
        else -> Pair(Color(0xFFFEF3C7), Color(0xFF92400E)) // unclassified
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
