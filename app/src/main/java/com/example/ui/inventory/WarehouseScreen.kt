package com.example.ui.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Sanitizer
import com.example.data.model.ProductGroup
import com.example.data.model.ProductTaxonomy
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.CompactProductSearchField
import com.example.ui.common.SegmentOptionItem
import com.example.data.model.ProductVariant
import com.example.data.model.StockStatus
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.common.StockBadge
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseScreen(
    products: List<ProductVariant>,
    onNewIncoming: (ProductVariant?) -> Unit,
    onNewOutgoing: (ProductVariant?) -> Unit,
    onStocktake: () -> Unit,
    onViewMovementsHistory: (ProductVariant?) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("all") }
    var selectedSub by remember { mutableStateOf<String?>(null) }

    val cleanProducts = remember(products) {
        products.filter { it.mergedInto.isNullOrBlank() }
            .distinctBy { it.id }
            .distinctBy { AgroBusinessLogic.duplicateKey(it) }
    }

    val typeOptions = listOf(
        Triple("all", "الكل", Icons.Default.Inventory2),
        Triple(ProductTaxonomy.MAIN_FERTILIZER, "أسمدة", Icons.Default.LocalFlorist),
        Triple(ProductTaxonomy.MAIN_PESTICIDE, "مبيدات", Icons.Default.Sanitizer)
    )

    val subOptions: List<Pair<String, String>> = when (selectedType) {
        ProductTaxonomy.MAIN_FERTILIZER -> listOf(
            ProductTaxonomy.SUB_SOIL to "تسميد أرضي",
            ProductTaxonomy.SUB_SPRAY_FOLIAR to "رش ورقي"
        )
        ProductTaxonomy.MAIN_PESTICIDE -> listOf(
            ProductTaxonomy.SUB_FUNGICIDE to "فطري",
            ProductTaxonomy.SUB_INSECTICIDE to "حشري",
            ProductTaxonomy.SUB_HERBICIDE to "حشائش"
        )
        else -> emptyList()
    }

    val allGroups = remember(cleanProducts) {
        cleanProducts
            .groupBy { it.effectiveGroupId().ifBlank { it.effectiveBaseName().trim() } }
            .map { (key, list) ->
                val first = list.first()
                ProductGroup(
                    groupId = key,
                    baseName = first.effectiveBaseName(),
                    category = first.normalizedCategory(),
                    categoryOther = first.categoryOther,
                    variants = list.sortedWith(compareBy({ it.sizeUnit }, { it.sizeValue })),
                    description = list.firstOrNull { it.description.isNotBlank() }?.description?.trim() ?: "",
                    mainCategory = list.firstOrNull { it.mainCategory.isNotBlank() }?.mainCategory ?: "",
                    subCategory = list.firstOrNull { it.subCategory.isNotBlank() }?.subCategory ?: "",
                    classification = list.flatMap { it.classification }.distinct(),
                    fertClass = list.firstOrNull { it.fertClass.isNotBlank() }?.fertClass ?: "",
                    formulation = list.firstOrNull { it.formulation.isNotBlank() }?.formulation ?: ""
                )
            }
            .sortedBy { it.baseName }
    }

    val filteredGroups = allGroups.mapNotNull { group ->
        val kept = group.variants.filter { v ->
            val matchesSearch = searchQuery.isBlank() ||
                group.baseName.contains(searchQuery, ignoreCase = true) ||
                v.name.contains(searchQuery, ignoreCase = true) ||
                v.sizeLabel().contains(searchQuery, ignoreCase = true)
            val matchesType = selectedType == "all" ||
                v.effectiveMainCategory() == selectedType ||
                group.effectiveMainCategory() == selectedType
            val matchesSub = selectedSub == null || v.effectiveSubCategory() == selectedSub
            matchesSearch && matchesType && matchesSub
        }
        if (kept.isEmpty()) null else group.copy(variants = kept)
    }

    val displayedTotal = filteredGroups.sumOf { g -> g.variants.sumOf { it.quantity } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Action Toolbar: وارد جديد | صادر جديد | جرد فعلي | سجل الحركات
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f).height(30.dp)
                    .clickable { onNewIncoming(null) }
                    .testTag("warehouse_action_incoming"),
                shape = RoundedCornerShape(10.dp),
                color = AgroForestGreen
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("وارد جديد", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f).height(30.dp)
                    .clickable { onNewOutgoing(null) }
                    .testTag("warehouse_action_outgoing"),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFB45309)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("صادر جديد", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f).height(30.dp)
                    .clickable { onStocktake() }
                    .testTag("warehouse_action_stocktake"),
                shape = RoundedCornerShape(10.dp),
                color = AgroDarkGreen
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Assessment, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("جرد المخزن", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f).height(30.dp)
                    .clickable { onViewMovementsHistory(null) }
                    .testTag("warehouse_action_history"),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF334155)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("سجل الحركات", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Search
        CompactProductSearchField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            focusRequester = remember { FocusRequester() },
            placeholder = "بحث في المخزن باسم الصنف أو العبوة...",
            testTag = "warehouse_search_input",
            modifier = Modifier.height(34.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        typeOptions.forEach { option ->
            val selected = selectedType == option.first
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clickable {
                        selectedType = option.first
                        selectedSub = null
                    }
                    .testTag("warehouse_type_" + option.first),
                shape = RoundedCornerShape(10.dp),
                color = if (selected) AgroDarkGreen else Color.White,
                border = BorderStroke(1.dp, if (selected) AgroDarkGreen else Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = option.third,
                        contentDescription = null,
                        tint = if (selected) Color.White else AgroDarkGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = option.second,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else Color(0xFF0F172A)
                    )
                }
            }
        }
    }

    if (subOptions.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            subOptions.forEach { sub ->
                val selected = selectedSub == sub.first
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clickable { selectedSub = if (selected) null else sub.first }
                        .testTag("warehouse_sub_" + sub.first),
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) AgroEmerald else Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, if (selected) AgroEmerald else Color(0xFFE2E8F0))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = sub.second,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else Color(0xFF334155)
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    if (filteredGroups.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Inventory,
                    contentDescription = null,
                    tint = Color.LightGray,
                    modifier = Modifier.size(54.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("لا توجد أصناف مطابقة لخيارات الفلترة", color = Color.Gray, fontSize = 14.sp)
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("warehouse_v52"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filteredGroups, key = { it.groupId }) { group ->
                WarehouseGroupCard(
                    group = group,
                    onHistory = { onViewMovementsHistory(it) }
                )
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = AgroMintSoft
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory,
                            contentDescription = null,
                            tint = AgroDarkGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "إجمالي المخزون: " + AgroFormatter.formatQuantity(displayedTotal) + " عبوة",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
    }
}

@Composable
fun WarehouseGroupCard(
    group: ProductGroup,
    onHistory: (ProductVariant) -> Unit
) {
    val isFert = group.effectiveMainCategory() == ProductTaxonomy.MAIN_FERTILIZER
    val typeLabel = ProductTaxonomy.mainLabelAr(group.effectiveMainCategory())
        .ifBlank { group.categoryLabelAr() }
    val badgeBg = if (isFert) AgroMintSoft else Color(0xFFFEF3C7)
    val badgeTint = if (isFert) AgroEmerald else Color(0xFFB45309)
    val badgeIcon = if (isFert) Icons.Default.LocalFlorist else Icons.Default.Sanitizer

    Card(
        modifier = Modifier.fillMaxWidth().testTag("warehouse_group_" + group.groupId),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = badgeTint,
                        modifier = Modifier.padding(5.dp).size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = AgroFormatter.bidiIsolate(group.baseName),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "(" + typeLabel + ")",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF64748B)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            val lines = group.variants.chunked(3)
            if (lines.size == 1 && lines[0].size == 1) {
                val only = lines[0][0]
                WarehouseVariantChip(
                    variant = only,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onHistory(only) }
                )
            } else {
                lines.forEachIndexed { index, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        line.forEach { v ->
                            WarehouseVariantChip(
                                variant = v,
                                modifier = Modifier.weight(1f),
                                onClick = { onHistory(v) }
                            )
                        }
                    }
                    if (index != lines.lastIndex) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WarehouseVariantChip(
    variant: ProductVariant,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val qty = variant.quantity
    val tone = when {
        qty < 5.0 -> 2
        qty < 20.0 -> 1
        else -> 0
    }
    val chipBg = when (tone) {
        2 -> Color(0xFFFEE2E2)
        1 -> Color(0xFFFEF3C7)
        else -> Color(0xFFEAF9EF)
    }
    val chipBorder = when (tone) {
        2 -> Color(0xFFFCA5A5)
        1 -> Color(0xFFFCD34D)
        else -> Color(0xFFBBF7D0)
    }
    val chipFg = when (tone) {
        2 -> Color(0xFFDC2626)
        1 -> Color(0xFFB45309)
        else -> Color(0xFF15803D)
    }
    val statusLabel = when (tone) {
        2 -> if (qty <= 0.0) "نافد" else "منخفض"
        1 -> "منخفض"
        else -> "متوفر"
    }

    Surface(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clickable { onClick() }
            .testTag("warehouse_chip_v49"),
        shape = RoundedCornerShape(10.dp),
        color = chipBg,
        border = BorderStroke(1.dp, chipBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = variant.sizeLabel(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = chipFg,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = null,
                    tint = chipFg,
                    modifier = Modifier.size(12.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusLabel + " " + AgroFormatter.formatQuantity(qty) + " عبوة",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = chipFg,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
