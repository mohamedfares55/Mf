package com.example.ui.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.common.AgroAddFab
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.CompactProductSearchField
import com.example.ui.common.SegmentOptionItem
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.PaymentRecord
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    customers: List<Customer>,
    invoices: List<Invoice> = emptyList(),
    payments: List<PaymentRecord> = emptyList(),
    refunds: List<RefundRecord> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    currencyLabel: String = "جنيه",
    onCustomerClick: (Customer) -> Unit,
    onSaveCustomer: (Customer, Boolean) -> Unit,
    onMergeCustomers: (List<List<Customer>>) -> Unit = {},
    onBack: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf<String?>(null) } // "عميل" | "مزارع" | null
    var filterOnlyDebt by remember { mutableStateOf(false) } // عليهم مديونية
    var sortByBalanceDesc by remember { mutableStateOf(false) } // ترتيب حسب أعلى مديونية
    var showDialogForCustomer by remember { mutableStateOf<Customer?>(null) }
    var isNewDialog by remember { mutableStateOf(false) }
    var duplicateWarningData by remember { mutableStateOf<Pair<Customer, Customer>?>(null) }
    var showMergeDialog by remember { mutableStateOf(false) }

    val duplicateGroups = remember(customers) {
        AgroFormatter.findDuplicateCustomerGroups(customers)
    }

    val customerBalances = remember(customers, invoices, payments, refunds, salesReturns) {
        customers.associate { c ->
            c.id to AgroFormatter.customerBalance(c, customers, invoices, payments, refunds, salesReturns)
        }
    }

    val filteredCustomers = remember(customers, searchQuery, selectedTypeFilter, filterOnlyDebt, sortByBalanceDesc, customerBalances) {
        customers.filter { cust ->
            val matchesSearch = cust.name.contains(searchQuery, ignoreCase = true) ||
                    cust.phone.contains(searchQuery, ignoreCase = true) ||
                    cust.address.contains(searchQuery, ignoreCase = true)
            val matchesType = selectedTypeFilter == null || cust.type == selectedTypeFilter
            val bal = customerBalances[cust.id] ?: 0.0
            val matchesDebt = !filterOnlyDebt || bal > 0.01
            matchesSearch && matchesType && matchesDebt
        }.let { list ->
            if (sortByBalanceDesc) {
                list.sortedByDescending { customerBalances[it.id] ?: 0.0 }
            } else {
                list
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("العملاء والمزارعين", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AgroDarkGreen)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Search
            CompactProductSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                focusRequester = remember { FocusRequester() },
                placeholder = "بحث بالاسم أو الهاتف أو العنوان...",
                testTag = "customers_search_input"
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Type Filter & Debtors using AgroSegmentedControl
            val customerFilterItems = listOf(
                SegmentOptionItem(
                    value = "all",
                    label = "الكل (${customers.size})",
                    testTag = "filter_customers_all"
                ),
                SegmentOptionItem(
                    value = "عميل",
                    label = "العملاء",
                    testTag = "filter_customers_clients"
                ),
                SegmentOptionItem(
                    value = "مزارع",
                    label = "المزارعين",
                    testTag = "filter_customers_farmers"
                ),
                SegmentOptionItem(
                    value = "debtors",
                    label = "عليهم مديونية",
                    testTag = "filter_debtors_chip",
                    selectedColor = Color(0xFFDC2626)
                )
            )

            val currentCustomerFilter = when {
                filterOnlyDebt -> "debtors"
                selectedTypeFilter != null -> selectedTypeFilter
                else -> "all"
            }

            AgroSegmentedControl(
                items = customerFilterItems,
                selectedValue = currentCustomerFilter,
                onItemSelected = { selected ->
                    when (selected) {
                        "all" -> {
                            selectedTypeFilter = null
                            filterOnlyDebt = false
                        }
                        "عميل" -> {
                            selectedTypeFilter = if (selectedTypeFilter == "عميل" && !filterOnlyDebt) null else "عميل"
                            filterOnlyDebt = false
                        }
                        "مزارع" -> {
                            selectedTypeFilter = if (selectedTypeFilter == "مزارع" && !filterOnlyDebt) null else "مزارع"
                            filterOnlyDebt = false
                        }
                        "debtors" -> {
                            filterOnlyDebt = !filterOnlyDebt
                        }
                    }
                },
                layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                minBoxWidth = 85.dp,
                minHeight = 32.dp,
                fontSize = 11.sp,
                gap = 4.dp,
                cornerRadius = 6.dp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "قائمة الحسابات (${filteredCustomers.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )

                FilterChip(
                    selected = sortByBalanceDesc,
                    onClick = { sortByBalanceDesc = !sortByBalanceDesc },
                    label = { Text(if (sortByBalanceDesc) "مرتب: أعلى مديونية" else "ترتيب: افتراضي", fontSize = 10.5.sp) },
                    modifier = Modifier.testTag("sort_debt_chip")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (duplicateGroups.isNotEmpty()) {
                val totalDups = duplicateGroups.sumOf { it.size }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clickable { showMergeDialog = true }
                        .testTag("duplicate_customers_banner"),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFFF7ED),
                    border = BorderStroke(1.dp, Color(0xFFFDBA74))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFEA580C),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "يوجد $totalDups عملاء مكررين - دمجهم",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC2410C)
                            )
                        }
                        Text(
                            text = "عرض والدمج",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEA580C)
                        )
                    }
                }
            }

            if (filteredCustomers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.People, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(54.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty() || filterOnlyDebt) "لا توجد نتائج مطابقة للفلترة أو البحث" else "لم يتم تسجيل أي عملاء أو مزارعين حتى الآن",
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredCustomers, key = { it.id }) { customer ->
                        val balance = customerBalances[customer.id] ?: 0.0
                        CustomerCard(
                            customer = customer,
                            balance = balance,
                            currencyLabel = currencyLabel,
                            onClick = { onCustomerClick(customer) },
                            onEdit = {
                                showDialogForCustomer = customer
                                isNewDialog = false
                            }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(90.dp))
                    }
                }
            }
        }

        AgroAddFab(
            onClick = {
                showDialogForCustomer = Customer()
                isNewDialog = true
            },
            contentDescription = "إضافة عميل أو مزارع جديد",
            testTag = "add_customer_fab"
        )
    }
}

    showDialogForCustomer?.let { cust ->
        CustomerDialog(
            customer = cust,
            isNew = isNewDialog,
            allowOpeningBalance = isNewDialog,
            currencyLabel = currencyLabel,
            onDismiss = { showDialogForCustomer = null },
            onConfirm = { updated ->
                val newNorm = AgroFormatter.normalizeCustomerName(updated.name)
                val duplicate = if (isNewDialog) {
                    customers.firstOrNull { !it.isDeleted && AgroFormatter.normalizeCustomerName(it.name) == newNorm }
                } else {
                    val origNorm = AgroFormatter.normalizeCustomerName(cust.name)
                    if (origNorm != newNorm) {
                        customers.firstOrNull { !it.isDeleted && it.id != cust.id && AgroFormatter.normalizeCustomerName(it.name) == newNorm }
                    } else null
                }

                if (duplicate != null) {
                    duplicateWarningData = updated to duplicate
                } else {
                    onSaveCustomer(updated, isNewDialog)
                    showDialogForCustomer = null
                }
            }
        )
    }

    duplicateWarningData?.let { (candidate, existingDup) ->
        val existingBal = customerBalances[existingDup.id] ?: 0.0
        AlertDialog(
            onDismissRequest = { duplicateWarningData = null },
            title = {
                Text(
                    text = "يوجد عميل بنفس الاسم",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFFB45309)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "يوجد عميل مسجل بالفعل بنفس الاسم في النظام:",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("• الاسم: ${existingDup.name}", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("• الهاتف: ${existingDup.phone.ifBlank { "غير مسجل" }}", fontSize = 12.sp, color = Color.Gray)
                            Text(
                                text = "• الرصيد الحالي: " + when {
                                    existingBal > 0.01 -> "عليه ${AgroFormatter.formatMoney(existingBal)} $currencyLabel"
                                    existingBal < -0.01 -> "له ${AgroFormatter.formatMoney(-existingBal)} $currencyLabel"
                                    else -> "0 $currencyLabel"
                                },
                                fontSize = 12.sp,
                                color = when {
                                    existingBal > 0.01 -> Color(0xFFDC2626)
                                    existingBal < -0.01 -> Color(0xFF16A34A)
                                    else -> Color.DarkGray
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "هل ترغب في المتابعة والإضافة على أي حال؟",
                        fontSize = 12.5.sp,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomer(candidate, isNewDialog)
                        duplicateWarningData = null
                        showDialogForCustomer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                    modifier = Modifier.testTag("duplicate_warning_confirm_btn")
                ) {
                    Text("إضافة على أي حال", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { duplicateWarningData = null },
                    modifier = Modifier.testTag("duplicate_warning_cancel_btn")
                ) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    if (showMergeDialog && duplicateGroups.isNotEmpty()) {
        val sortedGroups = remember(duplicateGroups, invoices, customers) {
            duplicateGroups.map { grp ->
                grp.sortedWith(
                    compareByDescending<Customer> { c ->
                        invoices.count { AgroFormatter.invoiceBelongsToCustomer(it, c, customers) }
                    }.thenBy { c ->
                        c.createdAt?.seconds ?: Long.MAX_VALUE
                    }
                )
            }
        }

        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = {
                Text(
                    text = "دمج العملاء المكررين",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = AgroDarkGreen
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "سيتم نقل كل فواتير ومدفوعات المكرر إلى العميل الأساسي وإخفاء المكرر",
                            fontSize = 12.sp,
                            color = Color(0xFF92400E),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sortedGroups.indices.toList()) { groupIdx ->
                            val group = sortedGroups[groupIdx]
                            val primary = group.first()

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "مجموعة مكررة ${groupIdx + 1}: ${primary.name}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AgroDarkGreen
                                    )

                                    group.forEachIndexed { idx, cust ->
                                        val isPrimary = (idx == 0)
                                        val invCount = invoices.count { AgroFormatter.invoiceBelongsToCustomer(it, cust, customers) }
                                        val bal = customerBalances[cust.id] ?: 0.0

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isPrimary) Color(0xFFDCFCE7) else Color.White,
                                            border = BorderStroke(1.dp, if (isPrimary) Color(0xFF86EFAC) else Color(0xFFE2E8F0)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = cust.name,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        if (isPrimary) {
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Surface(
                                                                shape = RoundedCornerShape(4.dp),
                                                                color = AgroForestGreen
                                                            ) {
                                                                Text(
                                                                    text = "الأساسي",
                                                                    fontSize = 10.sp,
                                                                    color = Color.White,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = "الهاتف: ${cust.phone.ifBlank { "غير مسجل" }} | عدد الفواتير: $invCount",
                                                        fontSize = 11.sp,
                                                        color = Color.Gray
                                                    )
                                                }
                                                Text(
                                                    text = when {
                                                        bal > 0.01 -> "عليه: ${AgroFormatter.formatMoney(bal)} $currencyLabel"
                                                        bal < -0.01 -> "له: ${AgroFormatter.formatMoney(-bal)} $currencyLabel"
                                                        else -> "0 $currencyLabel"
                                                    },
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = when {
                                                        bal > 0.01 -> Color(0xFFDC2626)
                                                        bal < -0.01 -> Color(0xFF16A34A)
                                                        else -> Color.Gray
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMergeCustomers(sortedGroups)
                        showMergeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                    modifier = Modifier.testTag("merge_all_customers_btn")
                ) {
                    Text("دمج الكل", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMergeDialog = false },
                    modifier = Modifier.testTag("merge_customers_dismiss_btn")
                ) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun CustomerCard(
    customer: Customer,
    balance: Double = 0.0,
    currencyLabel: String = "جنيه",
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("customer_card_${customer.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    color = if (customer.type == "مزارع") Color(0xFFDCFCE7) else Color(0xFFE0F2FE)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (customer.type == "مزارع") "م" else "ع",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (customer.type == "مزارع") AgroForestGreen else Color(0xFF0369A1)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = customer.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (customer.type == "مزارع") AgroMintSoft else Color(0xFFE0F2FE)
                        ) {
                            Text(
                                text = customer.type,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (customer.type == "مزارع") AgroDarkGreen else Color(0xFF0369A1),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (customer.phone.isNotBlank() || customer.phone2.isNotBlank()) {
Row(
verticalAlignment = Alignment.CenterVertically,
modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF7F8F7)).border(1.dp, Color(0xFFE6E8E6), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp).testTag("card_phone_block")
) {
Icon(Icons.Default.Phone, contentDescription = null, tint = Color(0xFF5A5A5A), modifier = Modifier.size(12.dp))
Spacer(modifier = Modifier.width(6.dp))
Text(text = if (customer.phone2.isNotBlank()) customer.phone + " / " + customer.phone2 else customer.phone, fontSize = 12.sp, color = Color(0xFF5A5A5A))
}
}

                    if (customer.address.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = customer.address, fontSize = 12.sp, color = Color.Gray)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            balance > 0.01 -> Color(0xFFFEE2E2)
                            balance < -0.01 -> Color(0xFFDCFCE7)
                            else -> Color(0xFFF1F5F9)
                        }
                    ) {
                        Text(
                            text = when {
                                balance > 0.01 -> "عليه: ${AgroFormatter.formatMoney(balance)} $currencyLabel"
                                balance < -0.01 -> "له: ${AgroFormatter.formatMoney(-balance)} $currencyLabel (رصيد دائن)"
                                else -> "لا توجد مديونية (0)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                balance > 0.01 -> Color(0xFFDC2626)
                                balance < -0.01 -> Color(0xFF16A34A)
                                else -> Color.Gray
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = AgroEmerald, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun CustomerDialog(
    customer: Customer,
    isNew: Boolean,
    allowOpeningBalance: Boolean = false,
    currencyLabel: String = "جنيه",
    onDismiss: () -> Unit,
    onConfirm: (Customer) -> Unit
) {
    var name by remember { mutableStateOf(customer.name) }
    var phone by remember { mutableStateOf(customer.phone) }
    var address by remember { mutableStateOf(customer.address) }
    var type by remember { mutableStateOf(if (customer.type.isBlank()) "عميل" else customer.type) }
    var notes by remember { mutableStateOf(customer.notes) }
    var hasOpeningBalance by remember { mutableStateOf(false) }
    var openingBalanceStr by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isNew) "إضافة حساب جديد" else "تعديل بيانات الحساب",
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                errorMsg?.let {
                    Text(it, color = Color.Red, fontSize = 12.sp)
                }

                // Type Toggle: عميل / مزارع
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { type = "عميل" },
                        shape = RoundedCornerShape(8.dp),
                        color = if (type == "عميل") AgroDarkGreen else Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = "عميل",
                            color = if (type == "عميل") Color.White else Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { type = "مزارع" },
                        shape = RoundedCornerShape(8.dp),
                        color = if (type == "مزارع") AgroDarkGreen else Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = "مزارع",
                            color = if (type == "مزارع") Color.White else Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("الاسم بالكامل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_customer_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف (اختياري)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_customer_phone_input")
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان / القرية / المزرعة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_customer_address_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_customer_notes_input")
                )

                if (isNew && allowOpeningBalance) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "هل توجد مديونية سابقة؟",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AgroDarkGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (hasOpeningBalance) "نعم" else "لا",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasOpeningBalance) AgroDarkGreen else Color.Gray
                                    )
                                    Switch(
                                        checked = hasOpeningBalance,
                                        onCheckedChange = { checked ->
                                            hasOpeningBalance = checked
                                            if (!checked) {
                                                openingBalanceStr = ""
                                            }
                                            errorMsg = null
                                        },
                                        modifier = Modifier.testTag("dialog_customer_opening_balance_switch")
                                    )
                                }
                            }

                            if (hasOpeningBalance) {
                                OutlinedTextField(
                                    value = openingBalanceStr,
                                    onValueChange = {
                                        openingBalanceStr = it
                                        errorMsg = null
                                    },
                                    label = { Text("قيمة المديونية السابقة") },
                                    placeholder = { Text("0") },
                                    suffix = { Text(currencyLabel, fontSize = 12.sp, color = Color.Gray) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_customer_opening_balance_input")
                                )
                                val parsedPreview = openingBalanceStr.trim().toDoubleOrNull()
                                if (parsedPreview != null && parsedPreview > 0.0) {
                                    Text(
                                        text = "الرصيد الافتتاحي: ${AgroFormatter.formatMoney(AgroFormatter.roundTo2(parsedPreview))} $currencyLabel",
                                        fontSize = 11.sp,
                                        color = AgroForestGreen,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMsg = "اسم العميل أو المزارع مطلوب"
                        return@Button
                    }
                    val resolvedOpeningBalance = if (isNew && allowOpeningBalance) {
                        if (hasOpeningBalance) {
                            val parsed = openingBalanceStr.trim().toDoubleOrNull()
                            if (parsed == null || parsed <= 0.0) {
                                errorMsg = "يرجى إدخال قيمة مديونية سابقة صحيحة أكبر من صفر"
                                return@Button
                            }
                            AgroFormatter.roundTo2(parsed)
                        } else {
                            0.0
                        }
                    } else {
                        customer.openingBalance
                    }
                    onConfirm(
                        customer.copy(
                            name = name.trim(),
                            phone = phone.trim(),
                            address = address.trim(),
                            type = type,
                            notes = notes.trim(),
                            openingBalance = resolvedOpeningBalance
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                modifier = Modifier.testTag("dialog_customer_save_button")
            ) {
                Text("حفظ الحساب", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = Color.Gray)
            }
        }
    )
}
