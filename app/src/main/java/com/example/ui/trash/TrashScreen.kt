package com.example.ui.trash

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.data.model.TrashItem
import com.example.data.util.AgroFormatter
import com.example.ui.common.CompactProductSearchField
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

enum class TrashTypeFilter(val typeKey: String?, val labelAr: String) {
    ALL(null, "الكل"),
    CUSTOMERS("customer", "العملاء والمزارعين"),
    PRODUCTS("product", "الأصناف والعبوات"),
    RAW_MATERIALS("raw_material", "المواد الخام"),
    SUPPLIERS("supplier", "الموردين"),
    INCOMING_VOUCHERS("incoming_voucher", "فواتير الوارد"),
    OUTGOING_VOUCHERS("outgoing_voucher", "أذون الصرف"),
    RAW_INCOMING("raw_incoming", "وارد مادة خام"),
    STOCK_MOVEMENTS("stock_movement", "حركات المخزن"),
    EXPERIMENTS("experiment", "التجارب الحقلية"),
    INVOICES("invoice", "فاتورة ملغاة"),
    VISITS("visit", "الزيارات")
}

private fun TrashItem.displayTypeLabelAr(): String = when (type) {
    "product" -> "صنف"
    "incoming_voucher" -> "فاتورة وارد"
    "outgoing_voucher" -> "إذن صرف"
    "raw_incoming" -> "وارد مادة خام"
    "stock_movement" -> "حركة مخزن"
    "experiment" -> "تجربة"
    "invoice" -> "فاتورة ملغاة"
    "visit" -> "زيارة"
    else -> typeLabelAr()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    trashItems: List<TrashItem>,
    onRestoreItem: (TrashItem) -> Unit,
    onPermanentDeleteItem: (TrashItem) -> Unit,
    onEmptyTrash: () -> Unit,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(TrashTypeFilter.ALL) }

    var itemToRestore by remember { mutableStateOf<TrashItem?>(null) }
    var itemToDeletePermanently by remember { mutableStateOf<TrashItem?>(null) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }

    val filteredList = remember(trashItems, searchQuery, selectedFilter) {
        trashItems.filter { item ->
            val matchesType = selectedFilter.typeKey == null || item.type == selectedFilter.typeKey
            val matchesSearch = searchQuery.isBlank() ||
                    item.label.contains(searchQuery, ignoreCase = true) ||
                    item.summary.contains(searchQuery, ignoreCase = true) ||
                    item.displayTypeLabelAr().contains(searchQuery, ignoreCase = true)
            matchesType && matchesSearch
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "سلة المهملات",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("trash_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (trashItems.isNotEmpty()) {
                        IconButton(
                            onClick = { showEmptyTrashDialog = true },
                            modifier = Modifier.testTag("empty_trash_top_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "تفريغ سلة المهملات",
                                tint = Color(0xFFFFCDD2)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AgroDarkGreen)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Info & Safety Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFEF2F2),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCA5A5))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "يتم نقل السجلات المحذوفة هنا لإخفائها فوراً من القوائم والبحث دون فقدان بياناتها المالية. يمكنك استعادتها بنفس المعرف الأصلي أو حذفها نهائياً.",
                        fontSize = 11.sp,
                        color = Color(0xFF991B1B),
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar
            CompactProductSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                focusRequester = remember { FocusRequester() },
                placeholder = "بحث في سلة المهملات بالاسم أو البيان...",
                testTag = "trash_search_input"
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Type Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(TrashTypeFilter.values()) { filter ->
                    val count = if (filter.typeKey == null) {
                        trashItems.size
                    } else {
                        trashItems.count { it.type == filter.typeKey }
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = "${filter.labelAr} ($count)",
                                fontSize = 11.sp,
                                fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AgroDarkGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Summary Bar with Empty-Trash button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "العناصر في السلة (${filteredList.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )

                if (trashItems.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showEmptyTrashDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDC2626)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_empty_trash")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تفريغ سلة المهملات", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Trash Items List
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.RestoreFromTrash,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (trashItems.isEmpty()) "سلة المهملات فارغة" else "لا توجد عناصر مطابقة للبحث أو الفلتر",
                            color = Color.Gray,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList, key = { it.id }) { item ->
                        TrashItemCard(
                            item = item,
                            onRestore = { itemToRestore = item },
                            onPermanentDelete = { itemToDeletePermanently = item }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }

    // Restore confirmation dialog
    itemToRestore?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToRestore = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.RestoreFromTrash,
                    contentDescription = null,
                    tint = AgroDarkGreen,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "استعادة السجل",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هل تريد بالتأكيد استعادة \"${item.label}\" إلى قسم (${item.displayTypeLabelAr()})؟",
                        fontSize = 13.sp,
                        color = Color.Black
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "• المعرف الأصلي: ${item.originalId}",
                                fontSize = 11.sp,
                                color = Color.DarkGray
                            )
                            if (item.summary.isNotBlank()) {
                                Text(
                                    text = "• البيان: ${item.summary}",
                                    fontSize = 11.sp,
                                    color = Color.DarkGray
                                )
                            }
                            Text(
                                text = "• سيتم إعادة ربط كافة السجلات والفواتير التاريخية المرتبطة به تلقائياً دون تكرار.",
                                fontSize = 11.sp,
                                color = AgroEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val itm = item
                        itemToRestore = null
                        onRestoreItem(itm)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                    modifier = Modifier.testTag("confirm_restore_btn")
                ) {
                    Text("استعادة السجل", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToRestore = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // Permanent delete confirmation dialog
    itemToDeletePermanently?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDeletePermanently = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "حذف نهائي من سلة المهملات",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هل أنت متأكد من الحذف النهائي لـ \"${item.label}\"؟",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFEE2E2)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "⚠️ تحذير: سيتم حذف هذا السجل نهائياً من سلة المهملات ولا يمكن استعادته لاحقاً.",
                                fontSize = 12.sp,
                                color = Color(0xFFB91C1C),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "ملاحظة أمان: الفواتير والمدفوعات والمستندات التاريخية لن تُحذف وستظل محفوظة بأسمائها وتواريخها.",
                                fontSize = 11.sp,
                                color = Color.DarkGray
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val itm = item
                        itemToDeletePermanently = null
                        onPermanentDeleteItem(itm)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("confirm_permanent_delete_btn")
                ) {
                    Text("حذف نهائي", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDeletePermanently = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // Empty trash confirmation dialog
    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "تفريغ سلة المهملات بالكامل",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هل أنت متأكد من تفريغ سلة المهملات وحذف جميع العناصر (${trashItems.size} عنصر) نهائياً؟",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFEE2E2)
                    ) {
                        Text(
                            text = "⚠️ هذا الإجراء سيحذف كافة السجلات الموجودة في سلة المهملات ولا يمكن التراجع عنه. المستندات المالية التاريخية ستبقى محفوظة بلقطاتها السابقة.",
                            fontSize = 11.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(10.dp),
                            lineHeight = 16.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashDialog = false
                        onEmptyTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("confirm_empty_trash_btn")
                ) {
                    Text("تفريغ السلة نهائياً", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashDialog = false }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
private fun TrashItemCard(
    item: TrashItem,
    onRestore: () -> Unit,
    onPermanentDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trash_card_${item.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when (item.type) {
                            "customer" -> Color(0xFFDCFCE7)
                            "product" -> Color(0xFFE0F2FE)
                            "raw_material" -> Color(0xFFFEF3C7)
                            "supplier" -> Color(0xFFF3E8FF)
                            "incoming_voucher" -> Color(0xFFDCFCE7)
                            "outgoing_voucher" -> Color(0xFFFEF3C7)
                            "raw_incoming" -> Color(0xFFFEF3C7)
                            "stock_movement" -> Color(0xFFE0F2FE)
                            "experiment" -> Color(0xFFECFDF5)
                            "invoice" -> Color(0xFFFEE2E2)
                            "visit" -> Color(0xFFE3F2FD)
                            else -> Color(0xFFF1F5F9)
                        }
                    ) {
                        Text(
                            text = item.displayTypeLabelAr(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (item.type) {
                                "customer" -> AgroForestGreen
                                "product" -> Color(0xFF0369A1)
                                "raw_material" -> Color(0xFFB45309)
                                "supplier" -> Color(0xFF7E22CE)
                                "incoming_voucher" -> AgroForestGreen
                                "outgoing_voucher" -> Color(0xFFB45309)
                                "raw_incoming" -> Color(0xFFB45309)
                                "stock_movement" -> Color(0xFF0369A1)
                                "experiment" -> AgroDarkGreen
                                "invoice" -> Color(0xFFB91C1C)
                                "visit" -> Color(0xFF1565C0)
                                else -> Color.DarkGray
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = item.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1F2937)
                    )
                }

                // Delete date & time
                item.deletedAt?.let { ts ->
                    Text(
                        text = AgroFormatter.formatTimestamp(ts),
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                }
            }

            if (item.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.summary,
                    fontSize = 12.sp,
                    color = Color.DarkGray,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action buttons row: استعادة | حذف نهائي
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRestore,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AgroDarkGreen),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AgroDarkGreen),
                    modifier = Modifier.testTag("restore_btn_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestoreFromTrash,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("استعادة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onPermanentDelete,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDC2626)),
                    modifier = Modifier.testTag("perm_delete_btn_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حذف نهائي", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

