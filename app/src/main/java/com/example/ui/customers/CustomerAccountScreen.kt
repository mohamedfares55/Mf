package com.example.ui.customers

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CurrencyPound
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.SegmentOptionItem
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.InvoiceAllocationResult
import com.example.data.model.LedgerEntry
import com.example.data.model.LedgerEntryType
import com.example.data.model.PaymentRecord
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.common.TopHeaderActionItem
import com.example.ui.invoices.InvoiceItemCard
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerAccountScreen(
    customer: Customer,
    invoices: List<Invoice>,
    payments: List<PaymentRecord>,
    refunds: List<RefundRecord> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    allCustomers: List<Customer> = emptyList(),
    currencyLabel: String,
    onInvoiceClick: (Invoice) -> Unit,
    onSalesReturn: (Invoice) -> Unit = {},
    onAddSale: () -> Unit = {},
    onAddPayment: (amount: Double, date: String, methodNote: String, notes: String, invoiceId: String?, allocationMode: String) -> Unit = { _, _, _, _, _, _ -> },
    onEditPayment: (paymentId: String, newAmount: Double, newDate: String, newMethod: String, newNotes: String, newInvoiceId: String?, newAllocationMode: String?) -> Unit = { _, _, _, _, _, _, _ -> },
    onVoidPayment: (paymentId: String) -> Unit = {},
    onRestorePayment: (paymentId: String) -> Unit = {},
    onMoveCancelledInvoiceToTrash: (Invoice) -> Unit = {},
    onEditCustomer: (Customer, Boolean) -> Unit = { _, _ -> },
    onDeleteCustomer: (Customer) -> Unit = {},
    onPrintAccountStatement: () -> Unit = {},
    onShareAccountStatement: () -> Unit = {},
    onPrintInvoice: (List<Invoice>) -> Unit = {},
    onShareInvoicePdf: (List<Invoice>) -> Unit = {},
    onShareInvoiceImage: (List<Invoice>) -> Unit = {},
    onSaveInvoiceImage: (List<Invoice>) -> Unit = {},
    onExportAccountStatementExcel: () -> Unit = {},
    onPrintAccountStatementWithFilter: ((String?, String?) -> Unit)? = null,
    onShareAccountStatementWithFilter: ((String?, String?) -> Unit)? = null,
    onExportAccountStatementExcelWithFilter: ((String?, String?) -> Unit)? = null,
    onSaveAccountStatementImage: (() -> Unit)? = null,
    initialAction: String? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var sortDescending by remember { mutableStateOf(false) } // false = oldest to newest (default), true = newest to oldest
    var expandedEntries by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showVoidedPayments by remember { mutableStateOf(false) }
    var entryTypeFilter by remember { mutableStateOf("all") } // "all" | "invoices" | "payments"
    var showFilterMenu by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showShareMenu by remember { mutableStateOf(false) }
    var pendingInvoiceAction by remember { mutableStateOf<String?>(null) }

    var showSecondaryMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    LaunchedEffect(initialAction) {
        if (initialAction == "payment") {
            showPaymentDialog = true
        }
    }
    var invoiceToTrashByAccount by remember { mutableStateOf<Invoice?>(null) }
    var paymentToEdit by remember { mutableStateOf<PaymentRecord?>(null) }
    var paymentToVoid by remember { mutableStateOf<PaymentRecord?>(null) }
    var paymentToRestore by remember { mutableStateOf<PaymentRecord?>(null) }

    // Derive the continuous ledger dynamically via the single shared function
    val computation = remember(customer, invoices, payments, refunds, salesReturns, allCustomers) {
        AgroBusinessLogic.computeAccount(
            customerId = customer.id,
            invoices = invoices,
            payments = payments,
            refunds = refunds,
            fromDate = null,
            toDate = null,
            allCustomers = allCustomers,
            customer = customer,
            salesReturns = salesReturns
        )
    }

    val allocations = remember(invoices, payments, salesReturns, allCustomers, customer) {
        val customersForAlloc = if (allCustomers.isNotEmpty()) allCustomers else listOf(customer)
        AgroFormatter.invoiceAllocations(invoices, payments, customersForAlloc, salesReturns)
    }

    val customerInvoices = remember(customer, invoices, allCustomers) {
        if (allCustomers.isNotEmpty()) {
            invoices.filter { AgroFormatter.invoiceBelongsToCustomer(it, customer, allCustomers) }
        } else {
            invoices.filter { it.customerId == customer.id }
        }
    }
    val customerInvoiceIds = remember(customerInvoices) {
        customerInvoices.map { it.id }.filter { it.isNotBlank() }.toSet()
    }
    val activeInvoices = customerInvoices.filter { it.isActive() }
    val customerPayments = remember(payments, customer.id, customerInvoiceIds) {
        val custPays = payments.filter { p ->
            p.customerId == customer.id || (p.invoiceId.isNotBlank() && p.invoiceId in customerInvoiceIds)
        }
        val activePays = custPays.filter { !it.isVoided() }
        val voidedPays = custPays.filter { it.isVoided() }
        activePays + voidedPays
    }
    val voidedPayments = remember(customerPayments) { customerPayments.filter { it.isVoided() } }
    val pooledPartsByPaymentId = remember(customerInvoices, payments, salesReturns, customer.id, customerInvoiceIds) {
        val activeCustInvoices = customerInvoices.filter { it.isActive() }
        val custPays = payments.filter { p ->
            !p.isVoided() && (p.customerId == customer.id || (p.invoiceId.isNotBlank() && p.invoiceId in customerInvoiceIds))
        }
        val partsByInv = AgroBusinessLogic.paymentPartsForInvoices(
            activeCustInvoices,
            custPays,
            AgroBusinessLogic.openingRemainingAfterAccountPool(customer, custPays),
            salesReturns
        )
        val invoiceNumberMap = activeCustInvoices.associate { it.id to it.internalNumber.ifBlank { it.id } }
        val grouped = mutableMapOf<String, MutableList<Pair<String, Double>>>()
        for ((invId, partsList) in partsByInv) {
            val invLabel = invoiceNumberMap[invId] ?: invId
            for (part in partsList) {
                if (part.fromAccountPool) {
                    grouped.getOrPut(part.payment.id) { mutableListOf() }.add(invLabel to part.amount)
                }
            }
        }
        grouped.mapValues { it.value.toList() }
    }

    val displayedEntries = remember(computation.ledgerEntries, sortDescending, entryTypeFilter) {
        val filtered = when (entryTypeFilter) {
            "invoices" -> computation.ledgerEntries.filter {
                it.type == LedgerEntryType.INVOICE || it.type == LedgerEntryType.CANCELLED_INVOICE
            }
            "payments" -> computation.ledgerEntries.filter {
                it.type == LedgerEntryType.PAYMENT_AT_SALE ||
                    it.type == LedgerEntryType.PAYMENT_INVOICE ||
                    it.type == LedgerEntryType.PAYMENT_ACCOUNT
            }
            else -> computation.ledgerEntries
        }
        if (sortDescending) filtered.reversed() else filtered
    }

    fun triggerPrint() {
        if (onPrintAccountStatementWithFilter != null) {
            onPrintAccountStatementWithFilter(null, null)
        } else {
            onPrintAccountStatement()
        }
    }

    fun triggerShare() {
        if (onShareAccountStatementWithFilter != null) {
            onShareAccountStatementWithFilter(null, null)
        } else {
            onShareAccountStatement()
        }
    }

    fun triggerExcel() {
        if (onExportAccountStatementExcelWithFilter != null) {
            onExportAccountStatementExcelWithFilter(null, null)
        } else {
            onExportAccountStatementExcel()
        }
    }

    fun triggerSaveImage() {
        onSaveAccountStatementImage?.invoke()
    }

    fun runHeaderInvoiceAction(action: String, targetInvoices: List<Invoice>) {
        when (action) {
            "print" -> onPrintInvoice(targetInvoices)
            "share_pdf" -> onShareInvoicePdf(targetInvoices)
            "share_image" -> onShareInvoiceImage(targetInvoices)
            "save_image" -> onSaveInvoiceImage(targetInvoices)
            "return" -> targetInvoices.firstOrNull()?.let { onSalesReturn(it) }
        }
    }

    fun pickInvoiceForHeaderAction(action: String) {
        val candidates = activeInvoices
        when {
            candidates.isEmpty() -> {
                Toast.makeText(context, "لا توجد فواتير لهذا العميل", Toast.LENGTH_SHORT).show()
            }
            candidates.size == 1 -> {
                runHeaderInvoiceAction(action, listOf(candidates.first()))
            }
            else -> {
                pendingInvoiceAction = action
            }
        }
    }

    Scaffold(
        containerColor = Color(0xFFF2F5F4),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF0A4D21), Color(0xFF156D33))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .clickable { showSecondaryMenu = true }
                                .padding(vertical = 2.dp, horizontal = 2.dp)
                                .testTag("customer_secondary_menu_btn"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "صورة العميل",
                                    tint = AgroDarkGreen,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = customer.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (customer.type == "مزارع") "الحساب الجاري للمزارع" else "الحساب الجاري للعميل",
                                    fontSize = 11.sp,
                                    color = Color(0xFFDCFCE7),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showSecondaryMenu,
                            onDismissRequest = { showSecondaryMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("تعديل بيانات الحساب") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = AgroEmerald) },
                                onClick = {
                                    showSecondaryMenu = false
                                    showEditDialog = true
                                },
                                modifier = Modifier.testTag("menu_edit_customer")
                            )
                            DropdownMenuItem(
                                text = { Text("حذف العميل / المزارع", color = Color(0xFFDC2626)) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFDC2626)) },
                                onClick = {
                                    showSecondaryMenu = false
                                    showDeleteDialog = true
                                },
                                modifier = Modifier.testTag("menu_delete_customer")
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(Color.White.copy(alpha = 0.35f))
                    )
                    Spacer(modifier = Modifier.width(4.dp))

                    Box {
                        TopHeaderActionItem(
                            icon = Icons.Default.Share,
                            label = "مشاركة",
                            onClick = { showShareMenu = true },
                            testTag = "top_action_share"
                        )
                        DropdownMenu(
                            expanded = showShareMenu,
                            onDismissRequest = { showShareMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("مشاركة PDF") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = AgroEmerald) },
                                onClick = {
                                    showShareMenu = false
                                    pickInvoiceForHeaderAction("share_pdf")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("مشاركة كصورة") },
                                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, tint = AgroEmerald) },
                                onClick = {
                                    showShareMenu = false
                                    pickInvoiceForHeaderAction("share_image")
                                }
                            )
                        }
                    }
                    TopHeaderActionItem(
                        icon = Icons.Default.Print,
                        label = "طباعة",
                        onClick = { pickInvoiceForHeaderAction("print") },
                        testTag = "top_action_pdf"
                    )
                    TopHeaderActionItem(
                        icon = Icons.Default.Image,
                        label = "حفظ\nكصورة",
                        onClick = { pickInvoiceForHeaderAction("save_image") },
                        testTag = "top_action_image"
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ================= 1. THREE SUMMARY STAT CARDS =================
            item {
                val balance = computation.currentBalance
                val balanceValueText = when {
                    balance > 0 -> "${AgroFormatter.formatMoney(balance)} $currencyLabel"
                    balance < 0 -> "${AgroFormatter.formatMoney(-balance)} $currencyLabel"
                    else -> "${AgroFormatter.formatMoney(0.0)} $currencyLabel"
                }
                val balanceTitle = if (balance < -0.001) "رصيد دائن" else "المديونية الحالية"
                val balanceColor = when {
                    balance > 0 -> Color(0xFFC62828)
                    balance < 0 -> Color(0xFF15803D)
                    else -> AgroForestGreen
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "إجمالي المبيعات",
                        value = "${AgroFormatter.formatMoney(computation.totalSales)} $currencyLabel",
                        valueColor = AgroDarkGreen,
                        gradientColors = listOf(Color.White, Color(0xFFE6F0FD)),
                        icon = Icons.Default.ShoppingCart,
                        iconTint = Color(0xFF1565C0),
                        iconCircleBg = null
                    )

                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "المدفوع",
                        value = "${AgroFormatter.formatMoney(computation.totalPayments)} $currencyLabel",
                        valueColor = AgroForestGreen,
                        gradientColors = listOf(Color.White, Color(0xFFE9F7EE)),
                        icon = Icons.Default.AccountBalanceWallet,
                        iconTint = Color(0xFF15803D),
                        iconCircleBg = null
                    )

                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = balanceTitle,
                        value = balanceValueText,
                        valueColor = balanceColor,
                        gradientColors = listOf(Color.White, Color(0xFFFEF6F6)),
                        icon = Icons.Default.CurrencyPound,
                        iconTint = if (balance < -0.001) Color(0xFF15803D) else Color(0xFFB91C1C),
                        iconCircleBg = if (balance < -0.001) Color(0xFFDCFCE7) else Color(0xFFFDE8E8),
                        valueTestTag = "customer_balance_large"
                    )
                }
            }

            // ================= 2. QUICK ACTION BUTTONS =================
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTileButton(
                        modifier = Modifier.weight(1f).testTag("btn_customer_add_sale"),
                        icon = Icons.Default.Add,
                        label = "إضافة بيعة",
                        gradientColors = listOf(Color(0xFF1B773B), Color(0xFF0E4D23)),
                        contentColor = Color.White,
                        borderColor = null,
                        onClick = onAddSale
                    )

                    QuickActionTileButton(
                        modifier = Modifier.weight(1f).testTag("btn_customer_add_payment"),
                        icon = Icons.Default.AccountBalanceWallet,
                        label = "إضافة دفعة",
                        gradientColors = listOf(Color(0xFF238D46), Color(0xFF12632E)),
                        contentColor = Color.White,
                        borderColor = null,
                        onClick = { showPaymentDialog = true }
                    )

                    QuickActionTileButton(
                        modifier = Modifier.weight(1f).testTag("btn_customer_return"),
                        icon = Icons.Default.AssignmentReturn,
                        label = "مرتجع",
                        gradientColors = listOf(Color(0xFFD97706), Color(0xFFB45309)),
                        contentColor = Color.White,
                        borderColor = null,
                        onClick = { pickInvoiceForHeaderAction("return") }
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        QuickActionTileButton(
                            modifier = Modifier.fillMaxWidth().testTag("btn_customer_statement"),
                            icon = Icons.Default.Description,
                            label = "كشف الحساب",
                            gradientColors = listOf(Color.White, Color(0xFFF8FAFC)),
                            contentColor = AgroDarkGreen,
                            borderColor = AgroDarkGreen.copy(alpha = 0.55f),
                            onClick = { showExportMenu = true }
                        )
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("طباعة A4 كشف الحساب") },
                                leadingIcon = { Icon(Icons.Default.Print, contentDescription = null, tint = AgroEmerald) },
                                onClick = {
                                    showExportMenu = false
                                    triggerPrint()
                                },
                                modifier = Modifier.testTag("menu_print_statement")
                            )
                            DropdownMenuItem(
                                text = { Text("مشاركة PDF كشف الحساب") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = AgroEmerald) },
                                onClick = {
                                    showExportMenu = false
                                    triggerShare()
                                },
                                modifier = Modifier.testTag("menu_share_statement")
                            )
                            DropdownMenuItem(
                                text = { Text("تصدير ملف Excel (CSV)") },
                                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, tint = AgroEmerald) },
                                onClick = {
                                    showExportMenu = false
                                    triggerExcel()
                                },
                                modifier = Modifier.testTag("menu_excel_statement")
                            )
                            DropdownMenuItem(
                                text = { Text("حفظ كصورة") },
                                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, tint = AgroEmerald) },
                                onClick = {
                                    showExportMenu = false
                                    triggerSaveImage()
                                },
                                modifier = Modifier.testTag("menu_save_image_statement")
                            )
                        }
                    }
                }
            }

            // ================= 3. FINANCIAL LEDGER SECTION HEADER BAR =================
            item {
                val filterLabel = when (entryTypeFilter) {
                    "invoices" -> "الفواتير"
                    "payments" -> "التحصيل"
                    else -> "كل الحركات"
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEEF4EF),
                    border = BorderStroke(0.6.dp, Color(0xFFDCE7DE)),
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = null,
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "سجل الحركات المالية",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E293B)
                            )
                        }

                        Box {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFD6EEDA),
                                modifier = Modifier
                                    .clickable { showFilterMenu = true }
                                    .testTag("ledger_filter_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = filterLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AgroDarkGreen
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "تصفية الحركات",
                                        tint = AgroDarkGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showFilterMenu,
                                onDismissRequest = { showFilterMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("كل الحركات") },
                                    onClick = {
                                        entryTypeFilter = "all"
                                        showFilterMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("الفواتير فقط") },
                                    onClick = {
                                        entryTypeFilter = "invoices"
                                        showFilterMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("التحصيل والدفعات فقط") },
                                    onClick = {
                                        entryTypeFilter = "payments"
                                        showFilterMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (sortDescending) "الترتيب: الأقدم أولاً" else "الترتيب: الأحدث أولاً") },
                                    onClick = {
                                        sortDescending = !sortDescending
                                        showFilterMenu = false
                                    }
                                )
                                if (voidedPayments.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (showVoidedPayments) "إخفاء الدفعات المحذوفة"
                                                else "عرض الدفعات المحذوفة (${voidedPayments.size})"
                                            )
                                        },
                                        onClick = {
                                            showVoidedPayments = !showVoidedPayments
                                            showFilterMenu = false
                                        },
                                        modifier = Modifier.testTag("chip_show_voided_payments")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ================= 4. LEDGER ENTRIES (INVOICE + COLLECTION CARDS) =================
            if (displayedEntries.isEmpty()) {
                item {
                    EmptyListPlaceholder("لا توجد حركات مسجلة في هذا الحساب الجاري")
                }
            } else {
                items(displayedEntries, key = { it.id }) { entry ->
                    val isExpanded = expandedEntries.contains(entry.id)
                    LedgerEntryCard(
                        entry = entry,
                        payments = payments,
                        currencyLabel = currencyLabel,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            expandedEntries = if (isExpanded) {
                                expandedEntries - entry.id
                            } else {
                                expandedEntries + entry.id
                            }
                        },
                        onInvoiceClick = {
                            if (entry.relatedInvoice != null) {
                                onInvoiceClick(entry.relatedInvoice)
                            }
                        },
                        onEditPayment = { pay -> paymentToEdit = pay },
                        onVoidPayment = { pay -> paymentToVoid = pay },
                        allocations = allocations,
                        pooledPartsByPaymentId = pooledPartsByPaymentId,
                        onTrashCancelledInvoice = { invoiceToTrashByAccount = it }
                    )
                }
            }

            if (showVoidedPayments && voidedPayments.isNotEmpty()) {
                item {
                    Text(
                        text = "دفعات محذوفة (لا تؤثر على الرصيد)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B)
                    )
                }
                items(voidedPayments, key = { "voided_" + it.id }) { pay ->
                    PaymentHistoryCard(
                        payment = pay,
                        currencyLabel = currencyLabel,
                        onRestore = { paymentToRestore = pay }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // ================= ADD PAYMENT DIALOG =================
    if (showPaymentDialog) {
        val openingBalanceRemaining = remember(customer, customerPayments) {
            AgroBusinessLogic.openingBalanceRemaining(customer, customerPayments)
        }
        CustomerPaymentDialog(
            customer = customer,
            currentBalance = computation.currentBalance,
            openingBalanceRemaining = openingBalanceRemaining,
            activeInvoicesWithRemaining = activeInvoices.filter { it.remaining > 0 },
            currencyLabel = currencyLabel,
            onDismiss = { showPaymentDialog = false },
            onConfirm = { amount, date, method, notes, invId, allocMode ->
                onAddPayment(amount, date, method, notes, invId, allocMode)
                showPaymentDialog = false
            }
        )
    }

    // ================= EDIT PAYMENT DIALOG =================
    if (paymentToEdit != null) {
        EditPaymentDialog(
            payment = paymentToEdit!!,
            customer = customer,
            activeInvoices = activeInvoices,
            currencyLabel = currencyLabel,
            onDismiss = { paymentToEdit = null },
            onConfirm = { newAmount, newDate, newMethod, newNotes, newInvId, newAllocMode ->
                onEditPayment(paymentToEdit!!.id, newAmount, newDate, newMethod, newNotes, newInvId, newAllocMode)
                paymentToEdit = null
            }
        )
    }

    // ================= VOID PAYMENT CONFIRMATION DIALOG =================
    if (paymentToVoid != null) {
        val p = paymentToVoid!!
        AlertDialog(
            onDismissRequest = { paymentToVoid = null },
            title = {
                Text(
                    text = "تأكيد حذف الدفعة",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Column {
                    Text(
                        text = "هل أنت متأكد من حذف هذه الدفعة؟",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "قيمة الدفعة: ${AgroFormatter.formatMoney(p.amount)} $currencyLabel\nتاريخ إضافة الدفعة: ${p.effectiveDate()}\n\nتنبيه: سيتم تحويل حالة الدفعة إلى (ملغاة) واستبعادها من جميع الأرصدة والحسابات، ولن يتم حذفها نهائياً.",
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onVoidPayment(p.id)
                        paymentToVoid = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("confirm_void_payment_dialog_btn")
                ) {
                    Text("نعم، حذف الدفعة")
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentToVoid = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // ================= RESTORE PAYMENT CONFIRMATION DIALOG =================
    if (paymentToRestore != null) {
        val p = paymentToRestore!!
        AlertDialog(
            onDismissRequest = { paymentToRestore = null },
            title = {
                Text(
                    text = "استرجاع الدفعة",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
            },
            text = {
                Text(
                    text = "هل تريد استرجاع هذه الدفعة؟ سيتم إضافتها إلى المدفوع وتحديث المتبقي",
                    fontSize = 14.sp,
                    color = Color(0xFF1E293B)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestorePayment(p.id)
                        paymentToRestore = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen),
                    modifier = Modifier.testTag("confirm_restore_payment_dialog_btn")
                ) {
                    Text("استرجاع", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { paymentToRestore = null },
                    modifier = Modifier.testTag("cancel_restore_payment_dialog_btn")
                ) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // ================= EDIT CUSTOMER DIALOG =================
    if (showEditDialog) {
        CustomerEditDialog(
            customer = customer,
            onDismiss = { showEditDialog = false },
            onConfirm = { updated, updateOldInvoices ->
                onEditCustomer(updated, updateOldInvoices)
                showEditDialog = false
            }
        )
    }

    // ================= DELETE CUSTOMER DIALOG =================
    if (showDeleteDialog) {
        CustomerDeleteDialog(
            customer = customer,
            invoicesCount = activeInvoices.size,
            outstandingBalance = computation.currentBalance,
            currencyLabel = currencyLabel,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                onDeleteCustomer(customer)
                showDeleteDialog = false
            }
        )
    }

    // ================= TRASH CANCELLED INVOICE DIALOG =================
    if (invoiceToTrashByAccount != null) {
        val inv = invoiceToTrashByAccount!!
        AlertDialog(
            onDismissRequest = { invoiceToTrashByAccount = null },
            title = {
                Text("نقل الفاتورة إلى سلة المهملات", fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
            },
            text = {
                Text(
                    text = "هل أنت متأكد من نقل الفاتورة الملغاة (${inv.internalNumber}) إلى سلة المهملات؟ سيتم حفظ نسخة كاملة بأصنافها وعميلها مع إمكانية استعادتها لاحقاً ولن تؤثر على الأرصدة أو المخزون.",
                    fontSize = 13.sp,
                    color = Color.DarkGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMoveCancelledInvoiceToTrash(inv)
                        invoiceToTrashByAccount = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                    modifier = Modifier.testTag("confirm_trash_inv_account_btn")
                ) {
                    Text("نعم، نقل إلى السلة", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { invoiceToTrashByAccount = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // ================= HEADER INVOICE PICKER DIALOG =================
    if (pendingInvoiceAction != null) {
        val actionToRun = pendingInvoiceAction!!
        val candidates = activeInvoices
        AlertDialog(
            onDismissRequest = { pendingInvoiceAction = null },
            title = {
                Text("اختر الفاتورة", fontWeight = FontWeight.Bold, color = AgroDarkGreen)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (candidates.size >= 2 && actionToRun != "return") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    pendingInvoiceAction = null
                                    runHeaderInvoiceAction(actionToRun, candidates)
                                }
                                .testTag("merge_all_invoices_option"),
                            shape = RoundedCornerShape(10.dp),
                            color = AgroMintSoft,
                            border = BorderStroke(1.2.dp, AgroDarkGreen)
                        ) {
                            Text(
                                text = "دمج كل الفواتير في فاتورة واحدة",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }
                    candidates.forEach { inv ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    pendingInvoiceAction = null
                                    runHeaderInvoiceAction(actionToRun, listOf(inv))
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Text(
                                text = "فاتورة ${inv.internalNumber} - ${inv.date} - ${AgroFormatter.formatMoney(inv.total)} جنيه",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF0F172A),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingInvoiceAction = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
private fun SummaryStatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    valueColor: Color,
    gradientColors: List<Color>,
    icon: ImageVector,
    iconTint: Color,
    iconCircleBg: Color?,
    valueTestTag: String? = null
) {
    Surface(
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 1.dp,
        border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(gradientColors))
                .padding(horizontal = 7.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF334155),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = value,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
                )
            }
            Spacer(modifier = Modifier.width(3.dp))
            if (iconCircleBg != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(iconCircleBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionTileButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    gradientColors: List<Color>,
    contentColor: Color,
    borderColor: Color?,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        shadowElevation = if (borderColor == null) 2.dp else 1.dp,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(gradientColors))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CustomerAccountInvoiceCard(
    invoice: Invoice,
    payments: List<PaymentRecord>,
    currencyLabel: String,
    onClick: () -> Unit,
    allocations: Map<String, InvoiceAllocationResult> = emptyMap()
) {
    var isExpanded by remember { mutableStateOf(false) }
    val rem = AgroFormatter.effectiveRemaining(invoice, allocations)
    val paid = AgroFormatter.effectivePaid(invoice, allocations)
    val effectiveStatus = AgroFormatter.effectiveStatus(invoice, allocations)
    val isCancelled = invoice.isCancelled()

    val (statusText, statusBg, statusColor) = when (effectiveStatus) {
        "cancelled" -> Triple("ملغاة", Color(0xFFFEE2E2), Color(0xFFDC2626))
        "paid" -> Triple("مسددة", Color(0xFFDCFCE7), Color(0xFF15803D))
        "partial" -> Triple("جزئي", Color(0xFFFEF3C7), Color(0xFFB45309))
        else -> Triple("غير مسددة", Color(0xFFFEE2E2), Color(0xFFB91C1C))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("account_invoice_item_${invoice.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = if (isCancelled) Color(0xFFFFF1F2) else Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // First line: invoice number (bold) + date + a status chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = invoice.internalNumber.ifBlank { "فاتورة" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCancelled) Color(0xFFDC2626) else AgroDarkGreen
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• ${invoice.date}",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Second line: "الإجمالي X - المدفوع Y - المتبقي Z"
            Text(
                text = "الإجمالي: ${AgroFormatter.formatMoney(invoice.total)} $currencyLabel - المدفوع: ${AgroFormatter.formatMoney(paid)} $currencyLabel - المتبقي: ${AgroFormatter.formatMoney(rem)} $currencyLabel",
                fontSize = 12.sp,
                color = Color.DarkGray,
                fontWeight = FontWeight.Medium
            )

            // Collapsed product list by default
            if (invoice.items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .clickable { isExpanded = !isExpanded }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isExpanded) "إخفاء الأصناف" else "عرض الأصناف (${invoice.items.size})",
                        fontSize = 11.sp,
                        color = AgroEmerald,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = AgroEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .background(Color(0xFFF8FAFC), shape = RoundedCornerShape(6.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        invoice.items.forEach { line ->
                            val productLabel = AgroFormatter.displayVariantLabelFromSnapshot(line.productName, line.sizeLabel)
                            Text(
                                text = "• $productLabel × ${AgroFormatter.formatQuantity(line.quantity)}",
                                fontSize = 11.5.sp,
                                color = Color(0xFF334155),
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LedgerEntryCard(
    entry: LedgerEntry,
    payments: List<PaymentRecord>,
    currencyLabel: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onInvoiceClick: () -> Unit,
    onEditPayment: ((PaymentRecord) -> Unit)? = null,
    onVoidPayment: ((PaymentRecord) -> Unit)? = null,
    allocations: Map<String, InvoiceAllocationResult> = emptyMap(),
    pooledPartsByPaymentId: Map<String, List<Pair<String, Double>>> = emptyMap(),
    onTrashCancelledInvoice: ((Invoice) -> Unit)? = null
) {
    val isInvoice = entry.type == LedgerEntryType.INVOICE || entry.type == LedgerEntryType.CANCELLED_INVOICE
    val isCancelled = entry.isCancelled

    if (isInvoice && entry.relatedInvoice != null) {
        val inv = entry.relatedInvoice
        val rem = AgroFormatter.effectiveRemaining(inv, allocations)
        val paid = AgroFormatter.effectivePaid(inv, allocations)
        val effectiveStatus = AgroFormatter.effectiveStatus(inv, allocations)
        val (statusText, statusBg, statusColor) = when (effectiveStatus) {
            "cancelled" -> Triple("ملغاة", Color(0xFFFEE2E2), Color(0xFFDC2626))
            "paid" -> Triple("مسددة", Color(0xFFDCFCE7), Color(0xFF15803D))
            "partial" -> Triple("جزئي", Color(0xFFFEF3C7), Color(0xFFB45309))
            else -> Triple("غير مسددة", Color(0xFFFEE2E2), Color(0xFFB91C1C))
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onInvoiceClick() }
                .testTag("ledger_entry_${entry.id}"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = if (isCancelled) Color(0xFFFFF1F2) else Color.White),
            border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Start: Document icon + فاتورة بيع
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = if (isCancelled) Color(0xFFDC2626) else Color(0xFF15803D),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isCancelled) "فاتورة ملغاة" else "فاتورة بيع",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCancelled) Color(0xFFDC2626) else Color(0xFF1E293B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Middle: Invoice number + Date with Calendar icon
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = inv.internalNumber.ifBlank { entry.title },
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCancelled) Color(0xFFDC2626) else Color(0xFF0F172A),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = entry.date,
                                fontSize = 11.5.sp,
                                color = Color(0xFF475569),
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .width(1.dp)
                            .height(34.dp)
                            .background(Color(0xFFCBD5E1))
                    )

                    // End: Status pill + Total amount
                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusBg
                        ) {
                            Text(
                                text = statusText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${AgroFormatter.formatMoney(inv.total)} $currencyLabel",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isCancelled) Color(0xFFDC2626) else Color(0xFFC62828),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Gray pill row: المدفوع | المتبقي
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF3F4F6)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "المدفوع: ${AgroFormatter.formatMoney(paid)} $currencyLabel",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color(0xFFCBD5E1))
                        )
                        Text(
                            text = "المتبقي: ${AgroFormatter.formatMoney(rem)} $currencyLabel",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (rem > 0) Color(0xFFC62828) else AgroForestGreen,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isCancelled && onTrashCancelledInvoice != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { onTrashCancelledInvoice(inv) },
                        modifier = Modifier.testTag("trash_ledger_inv_" + entry.id)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF991B1B))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نقل إلى سلة المهملات", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
                    }
                }

                if (inv.items.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable { onToggleExpand() }
                                .padding(vertical = 2.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isExpanded) "إخفاء الأصناف" else "عرض الأصناف",
                                fontSize = 12.sp,
                                color = AgroDarkGreen,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = AgroDarkGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .background(Color(0xFFF8FAFC), shape = RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            inv.items.forEach { line ->
                                val productLabel = AgroFormatter.displayVariantLabelFromSnapshot(line.productName, line.sizeLabel)
                                Text(
                                    text = "• $productLabel × ${AgroFormatter.formatQuantity(line.quantity)}",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF334155),
                                    fontWeight = FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    } else if (entry.relatedPayment != null) {
        val pay = entry.relatedPayment
        var showPayActionsMenu by remember { mutableStateOf(false) }

        Box(modifier = Modifier.fillMaxWidth()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .let {
                        if (!isCancelled && (onEditPayment != null || onVoidPayment != null)) {
                            it.clickable { showPayActionsMenu = true }
                        } else {
                            it
                        }
                    }
                    .testTag("ledger_entry_${entry.id}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = if (isCancelled) Color.Gray else Color(0xFF15803D),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تحصيل دفعة",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCancelled) Color.Gray else Color(0xFF1E293B),
                        modifier = Modifier.weight(1f)
                    )

                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = entry.date,
                        fontSize = 12.sp,
                        color = Color(0xFF475569),
                        maxLines = 1
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .width(1.dp)
                            .height(20.dp)
                            .background(Color(0xFFCBD5E1))
                    )

                    Text(
                        text = "${AgroFormatter.formatMoney(entry.credit)} $currencyLabel",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isCancelled) Color.Gray else AgroDarkGreen,
                        maxLines = 1
                    )
                }
            }

            if (!isCancelled && (onEditPayment != null || onVoidPayment != null)) {
                DropdownMenu(
                    expanded = showPayActionsMenu,
                    onDismissRequest = { showPayActionsMenu = false }
                ) {
                    if (onEditPayment != null) {
                        DropdownMenuItem(
                            text = { Text("تعديل الدفعة") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = AgroDarkGreen) },
                            onClick = {
                                showPayActionsMenu = false
                                onEditPayment(pay)
                            },
                            modifier = Modifier.testTag("edit_payment_ledger_${pay.id}")
                        )
                    }
                    if (onVoidPayment != null) {
                        DropdownMenuItem(
                            text = { Text("حذف الدفعة", color = Color(0xFFDC2626)) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFDC2626)) },
                            onClick = {
                                showPayActionsMenu = false
                                onVoidPayment(pay)
                            },
                            modifier = Modifier.testTag("void_payment_ledger_${pay.id}")
                        )
                    }
                }
            }
        }
    } else {
        // Opening balance, Refund, or Sales Return card
        val isRefund = entry.type == LedgerEntryType.REFUND
        val isSalesReturn = entry.type == LedgerEntryType.SALES_RETURN
        val iconTint = when {
            isSalesReturn -> Color(0xFF15803D)
            isRefund -> Color(0xFFB45309)
            else -> Color(0xFFC2410C)
        }
        val amountValue = if (entry.debit > 0) entry.debit else entry.credit
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ledger_entry_${entry.id}"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when {
                        isSalesReturn -> Icons.Default.AssignmentReturn
                        isRefund -> Icons.Default.Undo
                        else -> Icons.Default.Description
                    },
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.type.labelAr,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                    if (isSalesReturn && entry.description.isNotBlank()) {
                        Text(
                            text = entry.description,
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = entry.date,
                    fontSize = 12.sp,
                    color = Color(0xFF475569),
                    maxLines = 1
                )

                Box(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .width(1.dp)
                        .height(20.dp)
                        .background(Color(0xFFCBD5E1))
                )

                Text(
                    text = "${AgroFormatter.formatMoney(amountValue)} $currencyLabel",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = iconTint,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CustomerPaymentCard(
    payment: PaymentRecord,
    currencyLabel: String,
    onEdit: (() -> Unit)? = null,
    onVoid: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null
) {
    PaymentHistoryCard(payment = payment, currencyLabel = currencyLabel, onEdit = onEdit, onVoid = onVoid, onRestore = onRestore)
}

@Composable
fun PaymentHistoryCard(
    payment: PaymentRecord,
    currencyLabel: String,
    onEdit: (() -> Unit)? = null,
    onVoid: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    pooledAllocations: List<Pair<String, Double>> = emptyList()
) {
    val isVoid = payment.isVoided()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_record_${payment.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isVoid) Color(0xFFF1F5F9) else Color.White
        ),
        border = if (isVoid) BorderStroke(1.dp, Color(0xFFE2E8F0)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isVoid) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Line: "دفعة بتاريخ X - المبلغ Y - الطريقة"
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "دفعة بتاريخ ${payment.effectiveDate()}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isVoid) Color.Gray else AgroDarkGreen
                        )
                        if (isVoid) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFFEE2E2)
                            ) {
                                Text(
                                    text = "ملغاة",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "المبلغ: ${AgroFormatter.formatMoney(payment.amount)} $currencyLabel - الطريقة: ${payment.methodLabelAr()}${if (payment.invoiceInternalNumberSnapshot.isNotBlank()) " (فاتورة ${payment.invoiceInternalNumberSnapshot})" else ""}",
                        fontSize = 12.sp,
                        color = if (isVoid) Color.Gray else AgroForestGreen,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (!isVoid && (onEdit != null || onVoid != null)) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onEdit != null) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.size(32.dp).testTag("btn_edit_payment_${payment.id}")
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "تعديل الدفعة",
                                    tint = AgroDarkGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (onVoid != null) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFFFDEDED))
                                    .border(BorderStroke(1.dp, Color(0xFFF5CFCF)), RoundedCornerShape(9.dp))
                                    .clickable(onClick = onVoid)
                                    .testTag("btn_void_payment_${payment.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف",
                                    tint = Color(0xFFC0392B),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                } else if (isVoid && onRestore != null) {
                    TextButton(
                        onClick = onRestore,
                        modifier = Modifier.testTag("btn_restore_payment_${payment.id}"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "استرجاع",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroForestGreen
                        )
                    }
                } else if (isVoid) {
                    Text(
                        text = "مستبعدة من الحسابات",
                        fontSize = 11.sp,
                        color = Color(0xFFDC2626),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            val payMode = payment.effectiveAllocationMode()
            if (payMode == "opening_balance" && !isVoid) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "خصم من المديونية السابقة",
                    fontSize = 11.sp,
                    color = Color(0xFFC2410C),
                    fontWeight = FontWeight.Medium
                )
            } else if (payMode == "total_account" && !isVoid) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "خصم من إجمالي الحساب",
                    fontSize = 11.sp,
                    color = Color(0xFF047857),
                    fontWeight = FontWeight.Medium
                )
            } else if (payment.invoiceId.isBlank() && !isVoid && pooledAllocations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "موزعة على: ${pooledAllocations.joinToString("، ") { "${it.first} (${AgroFormatter.formatMoney(it.second)} $currencyLabel)" }}",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }

            if (payment.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ملاحظات: ${payment.notes}",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
private fun EmptyListPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Description, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(message, color = Color.Gray, fontSize = 13.sp)
        }
    }
}

// ================= DIALOGS =================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerPaymentDialog(
    customer: Customer,
    currentBalance: Double = 0.0,
    openingBalanceRemaining: Double = customer.openingBalance,
    activeInvoicesWithRemaining: List<Invoice>,
    currencyLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, date: String, methodNote: String, notes: String, invoiceId: String?, allocationMode: String) -> Unit
) {
    var amountStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var paymentMethod by remember { mutableStateOf("كاش") } // كاش / تحويل / أخرى
    var allocationMode by remember { mutableStateOf("total_account") } // "opening_balance" | "invoice" | "total_account"
    var selectedInvoiceId by remember { mutableStateOf(activeInvoicesWithRemaining.firstOrNull()?.id ?: "") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showInvoiceDropdown by remember { mutableStateOf(false) }

    val methods = listOf("كاش", "تحويل", "أخرى")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تسجيل دفعة جديدة: ${customer.name}",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFDC2626), fontSize = 12.sp)
                }

                // Amount
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        amountStr = it
                        errorMsg = null
                    },
                    label = { Text("المبلغ ($currencyLabel) *") },
                    placeholder = { Text("أدخل قيمة الدفعة") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_dialog_amount_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                // Warning if amount exceeds the debt
                val enteredAmount = amountStr.toDoubleOrNull() ?: 0.0
                if (enteredAmount > 0.0) {
                    if (currentBalance > 0.01 && enteredAmount > currentBalance) {
                        val creditAmt = enteredAmount - currentBalance
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFEF3C7),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCD34D)),
                            modifier = Modifier.fillMaxWidth().testTag("payment_excess_warning")
                        ) {
                            Text(
                                text = "تنبيه: المبلغ المدخل (${AgroFormatter.formatMoney(enteredAmount)}) يتجاوز إجمالي المديونية (${AgroFormatter.formatMoney(currentBalance)})؛ سيتحول رصيد العميل إلى دائن (له ${AgroFormatter.formatMoney(creditAmt)} $currencyLabel).",
                                fontSize = 11.sp,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    } else if (currentBalance <= 0.01) {
                        val totalCredit = enteredAmount + (-currentBalance)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFEFF6FF),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE)),
                            modifier = Modifier.fillMaxWidth().testTag("payment_credit_warning")
                        ) {
                            Text(
                                text = "ملاحظة: لا توجد مديونية حالية؛ سيُضاف المبلغ إلى رصيد العميل الدائن (له ${AgroFormatter.formatMoney(totalCredit)} $currencyLabel).",
                                fontSize = 11.sp,
                                color = Color(0xFF1E40AF),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }

                // Date
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("تاريخ إضافة الدفعة (يوم/شهر/سنة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_dialog_date_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                // Method using AgroSegmentedControl
                Text("طريقة الدفع:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                val methodItems = methods.map { m ->
                    SegmentOptionItem(
                        value = m,
                        label = m,
                        testTag = "pay_method_$m"
                    )
                }
                AgroSegmentedControl(
                    items = methodItems,
                    selectedValue = paymentMethod,
                    onItemSelected = { paymentMethod = it },
                    layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                    minBoxWidth = 80.dp,
                    minHeight = 44.dp
                )

                // Three explicit allocation modes
                Text("تطبيق على:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            allocationMode = "opening_balance"
                            errorMsg = null
                        }
                        .testTag("payment_mode_opening_balance")
                ) {
                    RadioButton(
                        selected = allocationMode == "opening_balance",
                        onClick = {
                            allocationMode = "opening_balance"
                            errorMsg = null
                        }
                    )
                    Column {
                        Text("خصم من المديونية السابقة", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        if (customer.openingBalance > 0.0) {
                            Text(
                                text = "المتبقي من المديونية السابقة: ${AgroFormatter.formatMoney(openingBalanceRemaining)} $currencyLabel",
                                fontSize = 10.5.sp,
                                color = Color(0xFFC2410C)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            allocationMode = "invoice"
                            errorMsg = null
                        }
                        .testTag("payment_mode_invoice")
                ) {
                    RadioButton(
                        selected = allocationMode == "invoice",
                        onClick = {
                            allocationMode = "invoice"
                            errorMsg = null
                        }
                    )
                    Text("خصم من فاتورة محددة", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }

                if (allocationMode == "invoice") {
                    if (activeInvoicesWithRemaining.isNotEmpty()) {
                        val selInv = activeInvoicesWithRemaining.find { it.id == selectedInvoiceId }
                        ExposedDropdownMenuBox(
                            expanded = showInvoiceDropdown,
                            onExpandedChange = { showInvoiceDropdown = !showInvoiceDropdown }
                        ) {
                            OutlinedTextField(
                                value = selInv?.let { "فاتورة ${it.internalNumber} (متبقي: ${AgroFormatter.formatMoney(it.remaining)} $currencyLabel)" } ?: "اختر الفاتورة",
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showInvoiceDropdown) },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("payment_invoice_selector"),
                                shape = RoundedCornerShape(8.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = showInvoiceDropdown,
                                onDismissRequest = { showInvoiceDropdown = false }
                            ) {
                                activeInvoicesWithRemaining.forEach { inv ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("فاتورة ${inv.internalNumber} (${inv.date})", fontWeight = FontWeight.Bold)
                                                Text("إجمالي: ${AgroFormatter.formatMoney(inv.total)} | متبقي: ${AgroFormatter.formatMoney(inv.remaining)} $currencyLabel", fontSize = 11.sp, color = Color.Gray)
                                            }
                                        },
                                        onClick = {
                                            selectedInvoiceId = inv.id
                                            showInvoiceDropdown = false
                                            errorMsg = null
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "لا توجد فواتير نشطة عليها متبقي حالياً",
                            fontSize = 11.sp,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            allocationMode = "total_account"
                            errorMsg = null
                        }
                        .testTag("payment_mode_total_account")
                ) {
                    RadioButton(
                        selected = allocationMode == "total_account",
                        onClick = {
                            allocationMode = "total_account"
                            errorMsg = null
                        }
                    )
                    Text("تخصيم تلقائي من الإجمالي", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }

                val modeHint = when (allocationMode) {
                    "opening_balance" -> "تُخصم هذه الدفعة من المديونية السابقة قبل استخدام التطبيق فقط ولا تؤثر على مبالغ الفواتير."
                    "invoice" -> "تُخصم هذه الدفعة من الفاتورة المحددة فقط."
                    else -> "تُخصم الدفعة من إجمالي الحساب (المديونية السابقة + الفواتير معًا)، دون ربطها بفاتورة معينة."
                }
                Text(
                    text = modeHint,
                    fontSize = 11.sp,
                    color = Color.Gray
                )

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات إضافية") },
                    placeholder = { Text("أي تفاصيل إضافية عن السداد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_dialog_notes_input"),
                    shape = RoundedCornerShape(8.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountStr.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        errorMsg = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                        return@Button
                    }
                    val invId = if (allocationMode == "invoice") {
                        val cleanInv = selectedInvoiceId.trim()
                        if (cleanInv.isEmpty()) {
                            errorMsg = "يرجى اختيار فاتورة محددة"
                            return@Button
                        }
                        cleanInv
                    } else {
                        null
                    }
                    onConfirm(
                        amount,
                        dateStr.trim().ifBlank { AgroFormatter.currentDateString() },
                        paymentMethod,
                        notes.trim(),
                        invId,
                        allocationMode
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                modifier = Modifier.testTag("payment_dialog_save_btn")
            ) {
                Text("حفظ الدفعة", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = Color.Gray)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPaymentDialog(
    payment: PaymentRecord,
    customer: Customer,
    activeInvoices: List<Invoice>,
    currencyLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (newAmount: Double, newDate: String, newMethod: String, newNotes: String, newInvoiceId: String?, newAllocationMode: String?) -> Unit
) {
    val initialStoredMode = payment.effectiveAllocationMode()
    var amountStr by remember { mutableStateOf(payment.amount.toString()) }
    var dateStr by remember { mutableStateOf(payment.effectiveDate()) }
    var paymentMethod by remember { mutableStateOf(if (payment.method.isNotBlank()) payment.method else "كاش") }
    var selectedMode by remember {
        mutableStateOf(
            when {
                initialStoredMode.isNotEmpty() -> initialStoredMode
                payment.invoiceId.isNotBlank() -> "invoice"
                else -> ""
            }
        )
    }
    var selectedInvoiceId by remember { mutableStateOf(payment.invoiceId) }
    var notes by remember { mutableStateOf(payment.notes) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showInvoiceDropdown by remember { mutableStateOf(false) }
    var showConfirmPrompt by remember { mutableStateOf(false) }

    val methods = listOf("كاش", "تحويل", "أخرى")

    if (showConfirmPrompt) {
        val parsedAmt = amountStr.toDoubleOrNull() ?: 0.0
        AlertDialog(
            onDismissRequest = { showConfirmPrompt = false },
            title = {
                Text("تأكيد تعديل الدفعة", fontWeight = FontWeight.Bold, color = AgroDarkGreen)
            },
            text = {
                Text(
                    "هل أنت متأكد من حفظ التعديلات على هذه الدفعة بقيمة ${AgroFormatter.formatMoney(parsedAmt)} $currencyLabel؟ سيتم إعادة احتساب كشف الحساب والأرصدة فوراً وتسجيل العملية في سجل العمليات.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val invId = if (selectedMode == "invoice") selectedInvoiceId.ifBlank { null } else null
                        val modeToPersist: String? = when {
                            initialStoredMode.isEmpty() && selectedMode == "" -> null
                            initialStoredMode.isEmpty() && selectedMode == "invoice" && payment.invoiceId == (invId ?: "") -> null
                            else -> selectedMode
                        }
                        onConfirm(
                            parsedAmt,
                            dateStr.trim().ifBlank { AgroFormatter.currentDateString() },
                            paymentMethod,
                            notes.trim(),
                            invId,
                            modeToPersist
                        )
                        showConfirmPrompt = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                    modifier = Modifier.testTag("confirm_edit_payment_modal_btn")
                ) {
                    Text("نعم، حفظ التعديل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmPrompt = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تعديل الدفعة (${payment.invoiceInternalNumberSnapshot.ifBlank { "دفعة على الحساب" }})",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFDC2626), fontSize = 12.sp)
                }

                // Amount
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it; errorMsg = null },
                    label = { Text("المبلغ المعدل ($currencyLabel) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_payment_amount_input"),
                    shape = RoundedCornerShape(10.dp)
                )

                // Date
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("تاريخ الدفعة (dd/MM/yyyy) *") },
                    singleLine = true,
                    trailingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.fillMaxWidth().testTag("edit_payment_date_input"),
                    shape = RoundedCornerShape(10.dp)
                )

                // Method
                Text("طريقة الدفع:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    methods.forEach { m ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { paymentMethod = m }
                                .testTag("edit_method_$m"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (paymentMethod == m) AgroDarkGreen else Color(0xFFF1F5F9)
                        ) {
                            Text(
                                text = m,
                                color = if (paymentMethod == m) Color.White else Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(vertical = 8.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }

                // Allocation type (Applied-to)
                Text("نوع التخصيص:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                if (initialStoredMode.isEmpty() && payment.invoiceId.isBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { selectedMode = "" }
                    ) {
                        RadioButton(
                            selected = selectedMode == "",
                            onClick = { selectedMode = "" }
                        )
                        Text("دفعة على الحساب (مسجلة سابقاً)", fontSize = 12.sp)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { selectedMode = "opening_balance" }
                ) {
                    RadioButton(
                        selected = selectedMode == "opening_balance",
                        onClick = { selectedMode = "opening_balance" }
                    )
                    Text("خصم من المديونية السابقة", fontSize = 12.sp)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { selectedMode = "invoice" }
                ) {
                    RadioButton(
                        selected = selectedMode == "invoice",
                        onClick = { selectedMode = "invoice" }
                    )
                    Text("خصم من فاتورة محددة", fontSize = 12.sp)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { selectedMode = "total_account" }
                ) {
                    RadioButton(
                        selected = selectedMode == "total_account",
                        onClick = { selectedMode = "total_account" }
                    )
                    Text("تخصيم تلقائي من الإجمالي", fontSize = 12.sp)
                }

                if (selectedMode == "invoice") {
                    if (activeInvoices.isEmpty()) {
                        Text("لا توجد فواتير نشطة متاحة للربط، سيتم تسجيلها على الحساب.", fontSize = 11.sp, color = Color.Gray)
                    } else {
                        ExposedDropdownMenuBox(
                            expanded = showInvoiceDropdown,
                            onExpandedChange = { showInvoiceDropdown = !showInvoiceDropdown }
                        ) {
                            val selectedInv = activeInvoices.find { it.id == selectedInvoiceId }
                            val labelText = if (selectedInv != null) {
                                "${selectedInv.internalNumber} (الإجمالي: ${AgroFormatter.formatMoney(selectedInv.total)} $currencyLabel)"
                            } else {
                                "اختر فاتورة..."
                            }
                            OutlinedTextField(
                                value = labelText,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("الفاتورة المرتبطة بالدفعة") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showInvoiceDropdown) },
                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = showInvoiceDropdown,
                                onDismissRequest = { showInvoiceDropdown = false }
                            ) {
                                activeInvoices.forEach { inv ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${inv.internalNumber} | تاريخ: ${inv.date} | إجمالي: ${AgroFormatter.formatMoney(inv.total)} $currencyLabel")
                                        },
                                        onClick = {
                                            selectedInvoiceId = inv.id
                                            showInvoiceDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_payment_notes_input"),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountStr.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        errorMsg = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                        return@Button
                    }
                    if (selectedMode == "invoice" && activeInvoices.isNotEmpty() && selectedInvoiceId.isBlank()) {
                        errorMsg = "يرجى اختيار فاتورة محددة"
                        return@Button
                    }
                    showConfirmPrompt = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                modifier = Modifier.testTag("save_edit_payment_btn")
            ) {
                Text("متابعة التعديل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun CustomerEditDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onConfirm: (updated: Customer, updateOldInvoices: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(customer.name) }
    var phone by remember { mutableStateOf(customer.phone) }
    var address by remember { mutableStateOf(customer.address) }
    var type by remember { mutableStateOf(customer.type.ifBlank { "عميل" }) }
    var notes by remember { mutableStateOf(customer.notes) }
    var updateOldInvoices by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل بيانات الحساب", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFDC2626), fontSize = 12.sp)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("الاسم *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_customer_name"),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("edit_customer_phone"),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان / القرية") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_customer_address"),
                    shape = RoundedCornerShape(8.dp)
                )

                Text("نوع الحساب:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                val accountTypeItems = listOf(
                    SegmentOptionItem(
                        value = "عميل",
                        label = "عميل (مشتري عادي)",
                        testTag = "edit_cust_type_customer"
                    ),
                    SegmentOptionItem(
                        value = "مزارع",
                        label = "مزارع",
                        testTag = "edit_cust_type_farmer"
                    )
                )
                AgroSegmentedControl(
                    items = accountTypeItems,
                    selectedValue = type,
                    onItemSelected = { type = it },
                    layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                    minBoxWidth = 110.dp,
                    minHeight = 44.dp
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_customer_notes"),
                    shape = RoundedCornerShape(8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = updateOldInvoices,
                        onCheckedChange = { updateOldInvoices = it }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "تحديث البيانات في الفواتير السابقة",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMsg = "الاسم مطلوب"
                        return@Button
                    }
                    onConfirm(
                        customer.copy(
                            name = name.trim(),
                            phone = phone.trim(),
                            address = address.trim(),
                            type = type,
                            notes = notes.trim()
                        ),
                        updateOldInvoices
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                modifier = Modifier.testTag("edit_customer_save_btn")
            ) {
                Text("حفظ التعديلات", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = Color.Gray)
            }
        }
    )
}

@Composable
fun CustomerDeleteDialog(
    customer: Customer,
    invoicesCount: Int = 0,
    outstandingBalance: Double,
    currencyLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(36.dp))
        },
        title = {
            Text("حذف العميل / المزارع", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "هل أنت متأكد من حذف هذا العميل؟ سيتم نقله إلى سلة المهملات وإخفاؤه من القائمة والبحث وخيارات الفواتير الجديدة.",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.Black
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF8FAFC)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "• الاسم: ${customer.name} (${customer.type})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "• عدد الفواتير المسجلة: $invoicesCount فاتورة",
                            fontSize = 12.sp,
                            color = Color.DarkGray
                        )
                        Text(
                            text = "• الرصيد الحالي: ${AgroFormatter.formatMoney(outstandingBalance)} $currencyLabel",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (outstandingBalance > 0) Color(0xFFDC2626) else if (outstandingBalance < 0) Color(0xFF16A34A) else Color.DarkGray
                        )
                    }
                }

                if (Math.abs(outstandingBalance) > 0.001) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFEE2E2)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "⚠️ تحذير: رصيد غير مصفى!",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "رصيد هذا الحساب (${AgroFormatter.formatMoney(outstandingBalance)} $currencyLabel) ليس صفراً. سيظل هذا الرصيد محسوباً في إجمالي المديونيات وتقارير الديون تحت اسمه المسجل موسوماً بـ \"(محذوف)\". يُنصح بتسوية الحساب أولاً.",
                                color = Color(0xFFB91C1C),
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Text(
                    text = "ملاحظة أمان: لا يتم حذف أي فواتير أو مدفوعات تاريخية. يمكن استعادة العميل في أي وقت من سلة المهملات بنفس المعرف وكافة بياناته.",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.testTag("confirm_delete_customer_btn")
            ) {
                Text("نقل إلى سلة المهملات", fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = Color.Gray)
            }
        }
    )
}

