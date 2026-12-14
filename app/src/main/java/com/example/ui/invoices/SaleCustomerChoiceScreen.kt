package com.example.ui.invoices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.common.CompactProductSearchField
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.PaymentRecord
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.common.AgroAddFab
import com.example.ui.customers.NewAccountFullScreen
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Eco
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.statusBarsPadding
import com.example.ui.common.AgroLogoBadge
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.ui.common.AgroTopBar

/**
 * Screen state within the sale customer selection flow:
 * 1. CHOICE: Large buttons "عميل جديد" vs "عميل موجود"
 * 2. EXISTING_LIST: Filterable list of existing customers with compact search
 * 3. CUSTOMER_ACTIONS_DIALOG: Pop-up after picking customer ("فاتورة جديدة" vs "فاتورة قديمة")
 * 4. UNPAID_INVOICES_LIST: List of customer's active invoices with remaining balance > 0
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleCustomerChoiceScreen(
    customers: List<Customer>,
    invoices: List<Invoice>,
    payments: List<PaymentRecord>,
    refunds: List<RefundRecord> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    currencyLabel: String,
    initialStep: String = "choice",
    initialCustomer: Customer? = null,
    onCustomerSelectedForNewInvoice: (Customer, String) -> Unit,
    onSaveNewCustomer: (Customer) -> Unit,
    onInvoiceClick: (Invoice, Customer?) -> Unit,
    onAddItemsToInvoice: (Invoice, Customer?) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    // Current sub-screen in the flow: "choice", "existing", "unpaid_invoices"
    var currentStep by remember(initialStep) { mutableStateOf(initialStep) }
    var showNewCustomerDialog by remember { mutableStateOf(false) }

    var selectedCustomerForDialog by remember { mutableStateOf<Customer?>(null) }
    var customerForUnpaidList by remember(initialCustomer) { mutableStateOf(initialCustomer) }

    // Intercept BackHandler for inner step transitions
    BackHandler(enabled = true) {
        when {
            selectedCustomerForDialog != null -> {
                selectedCustomerForDialog = null
            }
            showNewCustomerDialog -> {
                showNewCustomerDialog = false
            }
            currentStep == "unpaid_invoices" -> {
                currentStep = "existing"
            }
            currentStep == "existing" -> {
                currentStep = "choice"
            }
            else -> {
                onBack()
            }
        }
    }

    // Search query for existing customers list
    var customerSearchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    // Precalculate customer balances for fast display
    val customerBalances = remember(customers, invoices, payments, refunds, salesReturns) {
        customers.associate { c ->
            c.id to AgroFormatter.customerBalance(c, customers, invoices, payments, refunds, salesReturns)
        }
    }

    val allocations = remember(invoices, payments, customers, salesReturns) {
        AgroFormatter.invoiceAllocations(invoices, payments, customers, salesReturns)
    }

    // Filter active (non-deleted) customers
    val validCustomers = remember(customers, customerSearchQuery) {
        val q = customerSearchQuery.trim()
        customers.filter { !it.isDeleted }
            .filter { cust ->
                if (q.isEmpty()) true
                else cust.name.contains(q, ignoreCase = true) ||
                        cust.phone.contains(q, ignoreCase = true) ||
                        cust.address.contains(q, ignoreCase = true)
            }
            .sortedBy { it.name }
    }

    // Dialog for adding a new customer
    if (showNewCustomerDialog) {
        NewAccountFullScreen(
            customer = Customer(type = "عميل"),
            isNew = true,
            allowOpeningBalance = true,
            currencyLabel = currencyLabel,
            onDismiss = { showNewCustomerDialog = false },
            onConfirm = { newCust ->
                onSaveNewCustomer(newCust)
                showNewCustomerDialog = false
                // Proceed immediately to invoice form with this newly saved customer
                onCustomerSelectedForNewInvoice(newCust, currentStep)
            }
        )
    }

    // Modal action dialog when an existing customer is selected
    selectedCustomerForDialog?.let { cust ->
        val remainingInvoicesCount = remember(cust.id, invoices, allocations, customers) {
            invoices.count { inv ->
                inv.isActive() &&
                        AgroFormatter.invoiceBelongsToCustomer(inv, cust, customers) &&
                        AgroFormatter.effectiveRemaining(inv, allocations) > 0.01
            }
        }

        AlertDialog(
            onDismissRequest = { selectedCustomerForDialog = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = AgroMintSoft,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = AgroForestGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = cust.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        if (cust.phone.isNotBlank()) {
                            Text(
                                text = cust.phone,
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "اختر الإجراء المطلوب لحساب هذا العميل:",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )

                    // Button 1: "فاتورة جديدة"
                    Button(
                        onClick = {
                            val chosen = cust
                            selectedCustomerForDialog = null
                            onCustomerSelectedForNewInvoice(chosen, currentStep)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dialog_new_invoice_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen)
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "فاتورة جديدة",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Button 2: "فاتورة قديمة"
                    OutlinedButton(
                        onClick = {
                            val chosen = cust
                            selectedCustomerForDialog = null
                            customerForUnpaidList = chosen
                            currentStep = "unpaid_invoices"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dialog_old_invoice_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AgroDarkGreen),
                        border = BorderStroke(1.5.dp, AgroDarkGreen)
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الفواتير القديمة والتحصيل",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { selectedCustomerForDialog = null },
                    modifier = Modifier.testTag("dialog_cancel_customer_action_btn")
                ) {
                    Text("إلغاء", color = Color.Gray, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Step routing within the screen
    when (currentStep) {
        "choice" -> {
Box(Modifier.fillMaxSize().background(Color.White)) {
Column(Modifier.fillMaxSize()) {
AgroTopBar(title = "بدء عملية بيع", onBack = onBack, backTestTag = "sale_choice_back_btn")
Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp)) {
Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE1F1E6)), contentAlignment = Alignment.Center) {
Icon(Icons.Filled.Handshake, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(22.dp))
}
Spacer(Modifier.width(10.dp))
Text("اختيار العميل أو المزارع", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A4322))
}
Spacer(Modifier.height(14.dp))
Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFF7F9F7)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
Box(Modifier.size(64.dp).clip(CircleShape).background(Color(0xFFE1F1E6)), contentAlignment = Alignment.Center) {
Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(30.dp))
}
Spacer(Modifier.height(8.dp))
Text("عميل جديد", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A4322))
Spacer(Modifier.height(2.dp))
Text("تسجيل بيانات جديدة وتسجيل عميل أو مزارع", fontSize = 12.sp, color = Color(0xFF6B6B6B), textAlign = TextAlign.Center)
Spacer(Modifier.height(10.dp))
Box(
Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(AgroDarkGreen)
.clickable { showNewCustomerDialog = true }.testTag("sale_choice_new_customer_btn"),
contentAlignment = Alignment.Center
) {
Text("إنشاء حساب جديد", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
}
}
Spacer(Modifier.height(14.dp))
Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFF7F9F7)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
Box(Modifier.size(64.dp).clip(CircleShape).background(Color(0xFFE1F1E6)), contentAlignment = Alignment.Center) {
Icon(Icons.Filled.People, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(30.dp))
}
Spacer(Modifier.height(8.dp))
Text("عميل موجود", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A4322))
Spacer(Modifier.height(2.dp))
Text("اختيار عميل مسجل من القائمة ومراجعة مديونيته وفواتيره", fontSize = 12.sp, color = Color(0xFF6B6B6B), textAlign = TextAlign.Center)
Spacer(Modifier.height(10.dp))
Box(
Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE1F1E6))
.border(1.dp, AgroDarkGreen, RoundedCornerShape(12.dp))
.clickable { currentStep = "existing" }.testTag("sale_choice_existing_customer_btn"),
contentAlignment = Alignment.Center
) {
Text("اختيار من قائمة الحسابات", color = AgroDarkGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
}
}
Spacer(Modifier.height(20.dp))
}
}
}
}
"existing" -> {
            Scaffold(
                containerColor = Color.White,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = "اختيار عميل موجود",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { currentStep = "choice" },
                                modifier = Modifier.testTag("existing_customers_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "رجوع",
                                    tint = Color.White
                                )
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
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        // Compact Search Field
                        CompactProductSearchField(
                            query = customerSearchQuery,
                            onQueryChange = { customerSearchQuery = it },
                            focusRequester = searchFocusRequester,
                            placeholder = "ابحث عن عميل",
                            testTag = "existing_customer_search_input",
                            modifier = Modifier.testTag("existing_customer_search_input")
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "العملاء والمزارعين (${validCustomers.size})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                            Text(
                                text = "اضغط على العميل للاختيار",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        if (validCustomers.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 90.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = Color.LightGray,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (customerSearchQuery.isNotBlank()) "لا توجد نتائج مطابقة للبحث" else "لا يوجد عملاء مسجلين",
                                        color = Color.Gray,
                                        fontSize = 13.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    TextButton(onClick = { showNewCustomerDialog = true }) {
                                        Text("+ تسجيل عميل جديد الآن", color = AgroForestGreen, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 90.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(validCustomers, key = { it.id }) { cust ->
                                    val balance = customerBalances[cust.id] ?: 0.0
                                    ExistingCustomerRow(
                                        customer = cust,
                                        balance = balance,
                                        currencyLabel = currencyLabel,
                                        onClick = { selectedCustomerForDialog = cust }
                                    )
                                }
                            }
                        }
                    }

                    // Shared bottom-left AgroAddFab on existing customers list as well
                    AgroAddFab(
                        onClick = { showNewCustomerDialog = true },
                        contentDescription = "إضافة عميل جديد",
                        testTag = "existing_customers_add_fab"
                    )
                }
            }
        }

        "unpaid_invoices" -> {
            val cust = customerForUnpaidList
            // Invoices that still have a remaining balance (remaining > 0.01, status active)
            val unpaidInvoices = remember(cust?.id, invoices, allocations, customers) {
                if (cust == null) emptyList()
                else invoices.filter { inv ->
                    inv.isActive() &&
                            AgroFormatter.invoiceBelongsToCustomer(inv, cust, customers) &&
                            AgroFormatter.effectiveRemaining(inv, allocations) > 0.01
                }.sortedByDescending { it.date }
            }

            Scaffold(
                containerColor = Color.White,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "فواتير عليها متبقي",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = cust?.name ?: "",
                                    fontSize = 11.5.sp,
                                    color = AgroMintSoft
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { currentStep = "existing" },
                                modifier = Modifier.testTag("unpaid_invoices_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "رجوع",
                                    tint = Color.White
                                )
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
                            .padding(14.dp)
                    ) {
                        // Notice banner: "الإضافة على الفاتورة القديمة ستتوفر قريبًا"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFEFF6FF),
                            border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = Color(0xFF1D4ED8),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "الإضافة على الفاتورة القديمة ستتوفر قريبًا",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E40AF)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (unpaidInvoices.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 90.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.Receipt,
                                        contentDescription = null,
                                        tint = Color.LightGray,
                                        modifier = Modifier.size(54.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "لا توجد فواتير عليها متبقي",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.DarkGray
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "جميع فواتير هذا العميل مسددة بالكامل أو لم تصدر له فواتير نشطة.",
                                        fontSize = 12.sp,
                                        color = Color.Gray,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = {
                                            cust?.let { onCustomerSelectedForNewInvoice(it, currentStep) }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("إصدار فاتورة جديدة لهذا العميل", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "الفواتير غير المسددة بالكامل (${unpaidInvoices.size}):",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 90.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(unpaidInvoices, key = { it.id }) { inv ->
                                    val dynPaid = AgroFormatter.effectivePaid(inv, allocations)
                                    val dynRem = AgroFormatter.effectiveRemaining(inv, allocations)

                                    Card(
                                        onClick = { onInvoiceClick(inv, cust) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("unpaid_invoice_card_${inv.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "فاتورة: ${inv.internalNumber}",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AgroDarkGreen
                                                )
                                                Text(
                                                    text = inv.date,
                                                    fontSize = 12.sp,
                                                    color = Color.Gray
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(6.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "الإجمالي: ${AgroFormatter.formatMoney(inv.total)} $currencyLabel",
                                                    fontSize = 13.sp,
                                                    color = Color.DarkGray
                                                )
                                                Text(
                                                    text = "المسدد: ${AgroFormatter.formatMoney(dynPaid)} $currencyLabel",
                                                    fontSize = 13.sp,
                                                    color = AgroForestGreen
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color(0xFFFEE2E2)
                                                ) {
                                                    Text(
                                                        text = "المتبقي: ${AgroFormatter.formatMoney(dynRem)} $currencyLabel",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFDC2626),
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Button(
                                                    onClick = { onAddItemsToInvoice(inv, cust) },
                                                    modifier = Modifier.testTag("btn_add_items_${inv.id}"),
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "إضافة أصناف",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }

                                                Text(
                                                    text = "عرض التفاصيل ←",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AgroEmerald
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Shared bottom-left AgroAddFab directly on this screen to open new invoice
                    cust?.let { c ->
                        AgroAddFab(
                            onClick = { onCustomerSelectedForNewInvoice(c, currentStep) },
                            contentDescription = "فاتورة جديدة",
                            testTag = "unpaid_invoices_new_invoice_fab"
                        )
                    }
                }
            }
        }
    }
}



/**
 * Single row in the existing customers list showing:
 * Name, phone, and current balance with clear colored tag.
 */
@Composable
fun ExistingCustomerRow(
    customer: Customer,
    balance: Double,
    currencyLabel: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("existing_customer_card_${customer.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = customer.name,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (customer.type == "مزارع") AgroMintSoft else Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = customer.type,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (customer.type == "مزارع") AgroForestGreen else Color.DarkGray,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (customer.phone.isNotBlank() || customer.phone2.isNotBlank()) {
Spacer(modifier = Modifier.height(4.dp))
Row(
verticalAlignment = Alignment.CenterVertically,
modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF7F8F7)).border(1.dp, Color(0xFFE6E8E6), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp)
) {
Icon(Icons.Default.Phone, contentDescription = null, tint = Color(0xFF5A5A5A), modifier = Modifier.size(12.dp))
Spacer(modifier = Modifier.width(6.dp))
Text(text = if (customer.phone2.isNotBlank()) customer.phone + " / " + customer.phone2 else customer.phone, fontSize = 11.5.sp, color = Color(0xFF5A5A5A))
}
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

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
                        balance < -0.01 -> "له: ${AgroFormatter.formatMoney(-balance)} $currencyLabel"
                        else -> "الرصيد: 0"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        balance > 0.01 -> Color(0xFFDC2626)
                        balance < -0.01 -> Color(0xFF16A34A)
                        else -> Color.Gray
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
