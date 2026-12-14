package com.example.ui.inventory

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.CompactProductSearchField
import com.example.ui.common.SegmentOptionItem
import com.example.data.model.IncomingVoucher
import com.example.data.model.IncomingVoucherLineItem
import com.example.data.model.OutgoingVoucher
import com.example.data.model.ProductVariant
import com.example.data.model.StockMovement
import com.example.data.model.UserSettings
import com.example.data.model.toIncomingVoucherFallback
import com.example.data.model.toOutgoingVoucherFallback
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementsListScreen(
    title: String,
    movements: List<StockMovement>,
    outgoingVouchers: List<OutgoingVoucher> = emptyList(),
    incomingVouchers: List<IncomingVoucher> = emptyList(),
    products: List<ProductVariant> = emptyList(),
    settings: UserSettings = UserSettings(),
    filterType: String?, // "incoming", "outgoing", or null (for all)
    focusVariant: ProductVariant?,
    onNewMovement: (() -> Unit)? = null,
    onDeleteIncomingVoucher: ((IncomingVoucher) -> Unit)? = null,
    onDeleteOutgoingVoucher: ((OutgoingVoucher) -> Unit)? = null,
    onDeleteMovement: ((StockMovement) -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var dateFilterQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf(filterType) }
    var incomingVoucherToDelete by remember { mutableStateOf<IncomingVoucher?>(null) }
    var outgoingVoucherToDelete by remember { mutableStateOf<OutgoingVoucher?>(null) }
    var movementToDelete by remember { mutableStateOf<StockMovement?>(null) }

    val filteredList = movements.filter { mov ->
        val matchesType = selectedTypeFilter == null || mov.type == selectedTypeFilter
        val matchesVariant = focusVariant == null || mov.productId == focusVariant.id
        val formattedLabel = AgroFormatter.formatVariantLabelFromSnapshot(mov.productName, mov.sizeLabel)
        val matchesSearch = mov.productName.contains(searchQuery, ignoreCase = true) ||
                formattedLabel.contains(searchQuery, ignoreCase = true) ||
                mov.sizeLabel.contains(searchQuery, ignoreCase = true) ||
                mov.party.contains(searchQuery, ignoreCase = true) ||
                mov.notes.contains(searchQuery, ignoreCase = true)
        val matchesDate = dateFilterQuery.isBlank() || mov.date.contains(dateFilterQuery.trim())

        matchesType && matchesVariant && matchesSearch && matchesDate
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        if (focusVariant != null) {
                            Text(
                                text = "الصنف: ${focusVariant.displayName()}",
                                fontSize = 11.sp,
                                color = AgroMintSoft
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AgroDarkGreen)
            )
        },
        floatingActionButton = {
            if (onNewMovement != null) {
                SmallFloatingActionButton(
                    onClick = onNewMovement,
                    containerColor = AgroDarkGreen,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("movements_new_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة جديد")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Filters row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactProductSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    focusRequester = remember { FocusRequester() },
                    placeholder = "بحث بالصنف، المورد، السبب...",
                    testTag = "movements_search_input",
                    modifier = Modifier.weight(1.5f)
                )

                OutlinedTextField(
                    value = dateFilterQuery,
                    onValueChange = { dateFilterQuery = it },
                    modifier = Modifier.weight(1f).testTag("movements_date_filter_input"),
                    placeholder = { Text("فلترة بالتاريخ", fontSize = 12.5.sp) },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = AgroEmerald) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }

            if (filterType == null) {
                Spacer(modifier = Modifier.height(4.dp))
                // Quick filter for type: All | Incoming | Outgoing | Stocktake using AgroSegmentedControl
                val typeFilterItems = listOf(
                    SegmentOptionItem(
                        value = "all",
                        label = "الكل",
                        testTag = "movement_filter_all"
                    ),
                    SegmentOptionItem(
                        value = "incoming",
                        label = "الوارد فقط",
                        testTag = "movement_filter_incoming",
                        selectedColor = AgroForestGreen
                    ),
                    SegmentOptionItem(
                        value = "outgoing",
                        label = "الصادر فقط",
                        testTag = "movement_filter_outgoing",
                        selectedColor = Color(0xFFB45309)
                    ),
                    SegmentOptionItem(
                        value = "stocktake",
                        label = "الجرد فقط",
                        testTag = "movement_filter_stocktake",
                        selectedColor = AgroDarkGreen
                    )
                )

                AgroSegmentedControl(
                    items = typeFilterItems,
                    selectedValue = selectedTypeFilter ?: "all",
                    onItemSelected = { selected ->
                        selectedTypeFilter = if (selected == "all") null else selected
                    },
                    layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                    minBoxWidth = 85.dp,
                    minHeight = 32.dp,
                    fontSize = 11.sp,
                    gap = 4.dp,
                    cornerRadius = 6.dp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "سجل العمليات والحركات (${filteredList.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )

            Spacer(modifier = Modifier.height(4.dp))

            val displayItems = remember(filteredList, incomingVouchers, products) {
                val result = mutableListOf<MovementRowItem>()
                val groupedVoucherMap = mutableMapOf<String, MutableList<StockMovement>>()
                val voucherFirstIndexMap = mutableMapOf<String, Int>()

                for (mov in filteredList) {
                    val vNum = extractIncomingVoucherNumber(mov)
                    if (vNum != null) {
                        if (!groupedVoucherMap.containsKey(vNum)) {
                            groupedVoucherMap[vNum] = mutableListOf()
                            voucherFirstIndexMap[vNum] = result.size
                            result.add(MovementRowItem.Single(mov))
                        }
                        groupedVoucherMap[vNum]!!.add(mov)
                    } else {
                        result.add(MovementRowItem.Single(mov))
                    }
                }

                for ((vNum, movList) in groupedVoucherMap) {
                    val idx = voucherFirstIndexMap[vNum] ?: continue
                    val matchedVoucher = incomingVouchers.find {
                        it.internalNumber.equals(vNum, ignoreCase = true) ||
                        it.number.equals(vNum, ignoreCase = true) ||
                        it.id == vNum
                    }

                    val finalVoucher = if (matchedVoucher != null) {
                        matchedVoucher
                    } else {
                        IncomingVoucher(
                            id = vNum,
                            number = vNum,
                            internalNumber = vNum,
                            date = movList.firstOrNull()?.date ?: "",
                            source = movList.firstOrNull()?.party?.ifBlank { "من المصنع" } ?: "من المصنع",
                            notes = movList.mapNotNull { it.notes.ifBlank { null } }.distinct().joinToString(" | "),
                            lines = movList.map { m ->
                                val p = products.find { it.id == m.productId }
                                val bName = p?.effectiveBaseName() ?: m.productName
                                val sVal = p?.sizeValue ?: 0.0
                                val sUnit = p?.sizeUnit ?: m.sizeLabel
                                IncomingVoucherLineItem(
                                    productId = m.productId,
                                    productName = m.productName,
                                    baseName = bName,
                                    sizeValue = sVal,
                                    sizeUnit = sUnit,
                                    quantity = Math.abs(m.quantityChange),
                                    notes = m.notes
                                )
                            }
                        )
                    }

                    val totalQty = if (finalVoucher.lines.isNotEmpty()) {
                        finalVoucher.lines.sumOf { it.quantity }
                    } else {
                        movList.sumOf { Math.abs(it.quantityChange) }
                    }

                    result[idx] = MovementRowItem.GroupedIncoming(
                        voucherNumber = vNum,
                        voucher = finalVoucher,
                        isRealVoucher = matchedVoucher != null,
                        movements = movList,
                        date = finalVoucher.date.ifBlank { movList.firstOrNull()?.date ?: "" },
                        source = finalVoucher.source.ifBlank { movList.firstOrNull()?.party?.ifBlank { "من المصنع" } ?: "من المصنع" },
                        totalQuantity = totalQty
                    )
                }

                result
            }

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("لا توجد حركات مسجلة مطابقة للبحث", color = Color.Gray, fontSize = 14.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayItems, key = { it.key }) { item ->
                        when (item) {
                            is MovementRowItem.Single -> {
                                val realOutgoing = if (item.movement.type == "outgoing" && item.movement.relatedVoucherId.isNotBlank()) {
                                    outgoingVouchers.find { it.internalNumber == item.movement.relatedVoucherId || it.id == item.movement.relatedVoucherId }
                                } else null
                                val realIncoming = if (item.movement.type == "incoming" && item.movement.relatedVoucherId.isNotBlank()) {
                                    incomingVouchers.find {
                                        (it.internalNumber.isNotBlank() && it.internalNumber == item.movement.relatedVoucherId) ||
                                        (it.number.isNotBlank() && it.number == item.movement.relatedVoucherId) ||
                                        (it.id.isNotBlank() && it.id == item.movement.relatedVoucherId)
                                    }
                                } else null

                                MovementItemCard(
                                    movement = item.movement,
                                    settings = settings,
                                    context = context,
                                    products = products,
                                    onGetVoucher = {
                                        realOutgoing ?: item.movement.toOutgoingVoucherFallback()
                                    },
                                    onGetIncomingVoucher = {
                                        realIncoming ?: item.movement.toIncomingVoucherFallback()
                                    },
                                    realOutgoingVoucher = realOutgoing,
                                    realIncomingVoucher = realIncoming,
                                    onRequestDeleteOutgoingVoucher = if (onDeleteOutgoingVoucher != null) {
                                        { v -> outgoingVoucherToDelete = v }
                                    } else null,
                                    onRequestDeleteIncomingVoucher = if (onDeleteIncomingVoucher != null) {
                                        { v -> incomingVoucherToDelete = v }
                                    } else null,
                                    onRequestDeleteMovement = if (onDeleteMovement != null) {
                                        { m -> movementToDelete = m }
                                    } else null
                                )
                            }
                            is MovementRowItem.GroupedIncoming -> {
                                GroupedIncomingVoucherCard(
                                    item = item,
                                    settings = settings,
                                    products = products,
                                    context = context,
                                    onRequestDeleteIncomingVoucher = if (item.isRealVoucher && onDeleteIncomingVoucher != null) {
                                        { v -> incomingVoucherToDelete = v }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    incomingVoucherToDelete?.let { voucher ->
        val voucherNum = voucher.number.ifBlank { voucher.internalNumber }
        AlertDialog(
            onDismissRequest = { incomingVoucherToDelete = null },
            title = {
                Text(
                    text = "حذف فاتورة الوارد",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Text(
                    text = "هل تريد حذف الفاتورة $voucherNum؟ سيتم إرجاع الكميات للمخزن ونقلها إلى سلة المهملات",
                    fontSize = 14.sp,
                    color = Color.Black
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = voucher
                        incomingVoucherToDelete = null
                        onDeleteIncomingVoucher?.invoke(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("حذف", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { incomingVoucherToDelete = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    outgoingVoucherToDelete?.let { voucher ->
        val voucherNum = voucher.internalNumber
        AlertDialog(
            onDismissRequest = { outgoingVoucherToDelete = null },
            title = {
                Text(
                    text = "حذف إذن الصرف",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Text(
                    text = "هل تريد حذف الفاتورة $voucherNum؟ سيتم إرجاع الكميات للمخزن ونقلها إلى سلة المهملات",
                    fontSize = 14.sp,
                    color = Color.Black
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = voucher
                        outgoingVoucherToDelete = null
                        onDeleteOutgoingVoucher?.invoke(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("حذف", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { outgoingVoucherToDelete = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    movementToDelete?.let { mov ->
        AlertDialog(
            onDismissRequest = { movementToDelete = null },
            title = {
                Text(
                    text = "حذف حركة مخزن",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Text(
                    text = "هل تريد حذف هذه الحركة؟ سيتم عكس أثرها على رصيد الصنف ونقلها إلى سلة المهملات",
                    fontSize = 14.sp,
                    color = Color.Black
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = mov
                        movementToDelete = null
                        onDeleteMovement?.invoke(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("حذف", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { movementToDelete = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun MovementItemCard(
    movement: StockMovement,
    settings: UserSettings = UserSettings(),
    context: android.content.Context = LocalContext.current,
    products: List<ProductVariant> = emptyList(),
    onGetVoucher: () -> OutgoingVoucher = { movement.toOutgoingVoucherFallback() },
    onGetIncomingVoucher: () -> IncomingVoucher = { movement.toIncomingVoucherFallback() },
    realOutgoingVoucher: OutgoingVoucher? = null,
    realIncomingVoucher: IncomingVoucher? = null,
    onRequestDeleteOutgoingVoucher: ((OutgoingVoucher) -> Unit)? = null,
    onRequestDeleteIncomingVoucher: ((IncomingVoucher) -> Unit)? = null,
    onRequestDeleteMovement: ((StockMovement) -> Unit)? = null
) {
    val isDeletableStandalone = (movement.type == "incoming" || movement.type == "outgoing") &&
        movement.relatedVoucherId.isBlank() &&
        movement.relatedInvoiceId.isBlank() &&
        movement.relatedExperimentId.isBlank()
    val isIncoming = movement.type == "incoming" || movement.quantityChange > 0
    val badgeColor = when (movement.type) {
        "incoming" -> AgroForestGreen
        "outgoing" -> Color(0xFFB45309)
        "stocktake" -> AgroDarkGreen
        "adjustment", "edit_adjustment" -> Color(0xFF7C3AED)
        else -> Color(0xFF2563EB)
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("movement_card_${movement.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Type badge & Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = movement.typeLabelAr(),
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Text(
                    text = movement.date,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Product Name & Size
            val matchedProd = products.find { it.id == movement.productId }
            val cleanDisplayLabel = formatCleanMovementProductName(movement.productName, movement.sizeLabel, matchedProd)
            Text(
                text = AgroFormatter.bidiIsolate(cleanDisplayLabel),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )

            if (movement.party.isNotBlank()) {
                Text(
                    text = "الجهة / المورد / السبب: ${movement.party}",
                    fontSize = 12.sp,
                    color = Color.DarkGray,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (movement.notes.isNotBlank()) {
                Text(
                    text = "ملاحظات: ${movement.notes}",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quantities: Change, Before, After
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val changeStr = if (movement.quantityChange > 0) "+${AgroFormatter.formatQuantity(movement.quantityChange)}"
                else AgroFormatter.formatQuantity(movement.quantityChange)

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (movement.quantityChange > 0) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                ) {
                    Text(
                        text = "الكمية: $changeStr عبوة",
                        color = if (movement.quantityChange > 0) AgroForestGreen else Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "قبل: ${AgroFormatter.formatQuantity(movement.quantityBefore)}  ←  بعد: ${AgroFormatter.formatQuantity(movement.quantityAfter)}",
                    fontSize = 12.sp,
                    color = Color.DarkGray,
                    fontWeight = FontWeight.Medium
                )
            }

            // OUTGOING VOUCHER ACTIONS: buttons "طباعة" and "مشاركة PDF" in the outgoing list/details
            if (movement.type == "outgoing") {
                val voucher = onGetVoucher()
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildOutgoingVoucherHtml(voucher, settings, products)
                            AgroExportAndPrintHelper.printHtml(
                                context,
                                html,
                                "فاتورة_صادر_${voucher.internalNumber}"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_outgoing_voucher_${movement.id}"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309))
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("طباعة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildOutgoingVoucherHtml(voucher, settings, products)
                            AgroExportAndPrintHelper.shareDocument(
                                context,
                                html,
                                "فاتورة_صادر_${voucher.internalNumber}"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_outgoing_voucher_${movement.id}"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاركة PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    if (realOutgoingVoucher != null && onRequestDeleteOutgoingVoucher != null) {
                        OutlinedButton(
                            onClick = { onRequestDeleteOutgoingVoucher(realOutgoingVoucher) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = BorderStroke(1.dp, Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_delete_voucher_${realOutgoingVoucher.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else if (isDeletableStandalone && onRequestDeleteMovement != null) {
                        OutlinedButton(
                            onClick = { onRequestDeleteMovement(movement) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = BorderStroke(1.dp, Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_delete_movement_${movement.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // INCOMING VOUCHER ACTIONS: buttons "طباعة", "مشاركة PDF", "حفظ كصورة" in the incoming history
            if (movement.type == "incoming") {
                val voucher = onGetIncomingVoucher()
                val voucherNum = voucher.internalNumber.ifBlank { voucher.number }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildIncomingVoucherHtml(voucher, settings, products)
                            AgroExportAndPrintHelper.printHtml(
                                context,
                                html,
                                "فاتورة_وارد_$voucherNum"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_incoming_voucher_${movement.id}"),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309))
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("طباعة", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildIncomingVoucherHtml(voucher, settings, products)
                            AgroExportAndPrintHelper.shareDocument(
                                context,
                                html,
                                "فاتورة_وارد_$voucherNum"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_incoming_voucher_${movement.id}"),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("مشاركة PDF", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildIncomingVoucherHtml(voucher, settings, products)
                            AgroExportAndPrintHelper.saveInvoiceAsImage(
                                context,
                                html,
                                voucherNum
                            ) { success, msg ->
                                Toast.makeText(
                                    context,
                                    if (success) "تم حفظ فاتورة الوارد كصورة في الاستوديو" else (msg ?: "فشل حفظ الصورة"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_incoming_voucher_image_${movement.id}"),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("حفظ كصورة", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    if (realIncomingVoucher != null && onRequestDeleteIncomingVoucher != null) {
                        OutlinedButton(
                            onClick = { onRequestDeleteIncomingVoucher(realIncomingVoucher) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = BorderStroke(1.dp, Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_delete_voucher_${realIncomingVoucher.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("حذف", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    } else if (isDeletableStandalone && onRequestDeleteMovement != null) {
                        OutlinedButton(
                            onClick = { onRequestDeleteMovement(movement) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = BorderStroke(1.dp, Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_delete_movement_${movement.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("حذف", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

fun extractIncomingVoucherNumber(movement: StockMovement): String? {
    if (movement.type != "incoming") return null
    if (movement.relatedVoucherId.isNotBlank() && (movement.relatedVoucherId.startsWith("IN-", ignoreCase = true) || movement.relatedVoucherId.startsWith("IN", ignoreCase = true))) {
        return movement.relatedVoucherId.uppercase()
    }
    val match = Regex("""(IN-\d+)""", RegexOption.IGNORE_CASE).find(movement.notes)
    if (match != null) {
        return match.groupValues[1].uppercase()
    }
    if (movement.relatedVoucherId.isNotBlank()) {
        return movement.relatedVoucherId
    }
    return null
}

fun formatCleanMovementProductName(storedName: String, sizeLabel: String, matchedProd: ProductVariant?): String {
    if (matchedProd != null && matchedProd.baseName.isNotBlank()) {
        return AgroFormatter.displayVariantLabel(matchedProd.effectiveBaseName(), matchedProd.sizeValue, matchedProd.sizeUnit)
    }
    var clean = storedName.trim()
    val segments = clean.split(" - ").map { it.trim() }.filter { it.isNotEmpty() }
    if (segments.size >= 2) {
        val uniqueSegments = mutableListOf<String>()
        for (seg in segments) {
            if (uniqueSegments.isEmpty() || !uniqueSegments.last().equals(seg, ignoreCase = true)) {
                uniqueSegments.add(seg)
            }
        }
        if (uniqueSegments.size == 1) {
            clean = uniqueSegments.first()
        } else if (uniqueSegments.size == 2) {
            return AgroFormatter.displayVariantLabelFromSnapshot(uniqueSegments[0], uniqueSegments[1])
        } else {
            clean = uniqueSegments.joinToString(" - ")
        }
    }
    return AgroFormatter.displayVariantLabelFromSnapshot(clean, sizeLabel)
}

sealed class MovementRowItem {
    abstract val key: String

    data class Single(val movement: StockMovement) : MovementRowItem() {
        override val key: String get() = movement.id
    }

    data class GroupedIncoming(
        val voucherNumber: String,
        val voucher: IncomingVoucher,
        val isRealVoucher: Boolean = false,
        val movements: List<StockMovement>,
        val date: String,
        val source: String,
        val totalQuantity: Double
    ) : MovementRowItem() {
        override val key: String get() = "voucher_group_$voucherNumber"
    }
}

@Composable
fun GroupedIncomingVoucherCard(
    item: MovementRowItem.GroupedIncoming,
    settings: UserSettings = UserSettings(),
    products: List<ProductVariant> = emptyList(),
    context: android.content.Context = LocalContext.current,
    onRequestDeleteIncomingVoucher: ((IncomingVoucher) -> Unit)? = null
) {
    val voucher = item.voucher
    val voucherNum = voucher.internalNumber.ifBlank { item.voucherNumber }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("grouped_incoming_card_${item.voucherNumber}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Type badge & Voucher number & Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AgroForestGreen.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "وارد",
                            color = AgroForestGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = voucherNum,
                            color = AgroDarkGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = item.date,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Source
            Text(
                text = "المصدر: ${item.source}",
                fontSize = 12.sp,
                color = Color.DarkGray
            )

            // Optional Signatures
            if (voucher.receiverName.isNotBlank() || voucher.responsibleName.isNotBlank()) {
                val sigs = mutableListOf<String>()
                if (voucher.receiverName.isNotBlank()) sigs.add("المستلم: ${voucher.receiverName}")
                if (voucher.responsibleName.isNotBlank()) sigs.add("المسؤول: ${voucher.responsibleName}")
                Text(
                    text = sigs.joinToString(" | "),
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (voucher.notes.isNotBlank()) {
                Text(
                    text = "ملاحظات: ${voucher.notes}",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Products list
            Text(
                text = "الأصناف الواردة:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
            Spacer(modifier = Modifier.height(4.dp))

            val linesToDisplay = if (voucher.lines.isNotEmpty()) {
                voucher.lines.map { line ->
                    val matchedProd = products.find { it.id == line.productId }
                    val name = if (matchedProd != null) {
                        AgroFormatter.displayVariantLabel(matchedProd.effectiveBaseName(), matchedProd.sizeValue, matchedProd.sizeUnit)
                    } else if (line.baseName.isNotBlank()) {
                        AgroFormatter.displayVariantLabel(line.baseName, line.sizeValue, line.sizeUnit)
                    } else {
                        formatCleanMovementProductName(line.productName, line.sizeUnit, null)
                    }
                    name to line.quantity
                }
            } else {
                item.movements.map { m ->
                    val matchedProd = products.find { it.id == m.productId }
                    val name = formatCleanMovementProductName(m.productName, m.sizeLabel, matchedProd)
                    name to Math.abs(m.quantityChange)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                linesToDisplay.forEach { (name, qty) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "• ${AgroFormatter.bidiIsolate(name)}",
                            fontSize = 12.sp,
                            color = Color(0xFF1E293B),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${AgroFormatter.formatQuantity(qty)} عبوة",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroForestGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Total quantity
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFFDCFCE7),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إجمالي الكمية الواردة:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroForestGreen
                    )
                    Text(
                        text = "${AgroFormatter.formatQuantity(item.totalQuantity)} عبوة",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroForestGreen
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val html = AgroExportAndPrintHelper.buildIncomingVoucherHtml(voucher, settings, products)
                        AgroExportAndPrintHelper.printHtml(
                            context,
                            html,
                            "فاتورة_وارد_$voucherNum"
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("print_grouped_incoming_$voucherNum"),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309))
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("طباعة", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Button(
                    onClick = {
                        val html = AgroExportAndPrintHelper.buildIncomingVoucherHtml(voucher, settings, products)
                        AgroExportAndPrintHelper.shareDocument(
                            context,
                            html,
                            "فاتورة_وارد_$voucherNum"
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("share_grouped_incoming_$voucherNum"),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("مشاركة PDF", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Button(
                    onClick = {
                        val html = AgroExportAndPrintHelper.buildIncomingVoucherHtml(voucher, settings, products)
                        AgroExportAndPrintHelper.saveInvoiceAsImage(
                            context,
                            html,
                            voucherNum
                        ) { success, msg ->
                            Toast.makeText(
                                context,
                                if (success) "تم حفظ فاتورة الوارد كصورة في الاستوديو" else (msg ?: "فشل حفظ الصورة"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("save_image_grouped_incoming_$voucherNum"),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("حفظ كصورة", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                if (item.isRealVoucher && onRequestDeleteIncomingVoucher != null) {
                    OutlinedButton(
                        onClick = { onRequestDeleteIncomingVoucher(voucher) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("btn_delete_voucher_${voucher.id}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("حذف", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

