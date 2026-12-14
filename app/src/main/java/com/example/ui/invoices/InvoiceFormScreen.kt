package com.example.ui.invoices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ArrowDropDown
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.data.model.toProductGroups
import com.example.ui.common.ProductGroupPickerSheet
import com.example.ui.common.ProductPickerDialog
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import android.webkit.WebView
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import com.example.data.model.Customer
import com.example.data.model.CustomerSnapshot
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.SegmentOptionItem
import com.example.ui.customers.CustomerDialog
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceFormScreen(
    invoiceToEdit: Invoice? = null,
    startWithNewLine: Boolean = false,
    preSelectedCustomer: Customer? = null,
    lockCustomer: Boolean = false,
    customers: List<Customer>,
    products: List<ProductVariant>,
    settings: UserSettings,
    invoices: List<Invoice> = emptyList(),
    payments: List<PaymentRecord> = emptyList(),
    refunds: List<RefundRecord> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    isSubmitting: Boolean,
    onSubmitNewInvoice: (saleType: String, source: String, date: String, customer: Customer, items: List<InvoiceLineItem>, paymentMethod: String, advancePaid: Double, notes: String, paymentMethodType: String) -> Unit,
    onSubmitEditInvoice: (originalInvoice: Invoice, updatedCustomer: Customer, newSource: String, newDate: String, newItems: List<InvoiceLineItem>, newNotes: String, adjustedInitialPayment: Double?) -> Unit,
    onSaveNewCustomerInline: (Customer) -> Unit,
    onBack: () -> Unit
) {
    val isEditMode = invoiceToEdit != null

    // Sale type: "customer" (مبيعات عملاء) vs "farmer" (مبيعات مزارعين)
    var saleType by remember {
        mutableStateOf(
            invoiceToEdit?.saleType ?: if (preSelectedCustomer?.type == "مزارع") "farmer" else "customer"
        )
    }

    // Source: "warehouse" (من المخزن) vs "factory" (من المصنع) - farmer sales are always "warehouse"
    var source by remember { mutableStateOf(invoiceToEdit?.source ?: "warehouse") }

    var dateStr by remember { mutableStateOf(invoiceToEdit?.date ?: AgroFormatter.currentDateString()) }

    // Selected customer
    var selectedCustomer by remember {
        mutableStateOf(
            preSelectedCustomer ?: if (invoiceToEdit != null) {
                customers.find { AgroFormatter.invoiceBelongsToCustomer(invoiceToEdit, it, customers) } ?: Customer(
                    id = invoiceToEdit.customerSnapshot.id.ifBlank { invoiceToEdit.customerId },
                    name = invoiceToEdit.customerSnapshot.name,
                    phone = invoiceToEdit.customerSnapshot.phone,
                    address = invoiceToEdit.customerSnapshot.address
                )
            } else {
                customers.firstOrNull()
            }
        )
    }

    // حالة البيع: "cash" (كاش / نقدًا) vs "credit" (آجل)
    var saleStatus by remember {
        mutableStateOf(
            if (invoiceToEdit != null) {
                if (invoiceToEdit.paymentMethod == "cash") "cash" else "credit"
            } else "cash"
        )
    }

    // When "credit": "هل سيتم دفع مبلغ الآن؟"
    // "none" ("لا، الفاتورة كلها آجل") vs "partial" ("نعم، سيتم دفع جزء من الفاتورة")
    var payNowChoice by remember {
        mutableStateOf(
            if (invoiceToEdit != null) {
                if (invoiceToEdit.paidAmount > 0.0 && invoiceToEdit.paymentMethod != "cash") "partial" else "none"
            } else "none"
        )
    }

    // EMPTY field "المبلغ المدفوع", typed manually, never pre-filled with total
    var partialPaidStr by remember {
        mutableStateOf(
            if (invoiceToEdit != null && invoiceToEdit.paidAmount > 0.0 && invoiceToEdit.paymentMethod != "cash") {
                invoiceToEdit.paidAmount.toString()
            } else ""
        )
    }

    // Method for paid amount: "كاش" / "تحويل" / "أخرى", default "كاش"
    var paymentMethodType by remember { mutableStateOf("كاش") }

    var notesStr by remember { mutableStateOf(invoiceToEdit?.notes ?: "") }
    var formError by remember { mutableStateOf<String?>(null) }
    var showLowerTotalWarningDialog by remember { mutableStateOf(false) }

    // Line items list
    var lineItems by remember {
        mutableStateOf(
            invoiceToEdit?.items?.toMutableList() ?: mutableListOf(
                InvoiceLineItem()
            )
        )
    }

    var extraLineAppended by remember(invoiceToEdit?.id) { mutableStateOf(false) }
    LaunchedEffect(invoiceToEdit?.id) {
        if (startWithNewLine && isEditMode && !extraLineAppended) {
            extraLineAppended = true
            lineItems = (lineItems + InvoiceLineItem()).toMutableList()
        }
    }

    var showCustomerDropdown by remember { mutableStateOf(false) }
    var showInlineCustomerDialog by remember { mutableStateOf(false) }

    // Calculated totals live
    val totalAmount by remember {
        derivedStateOf {
            AgroFormatter.roundTo2(lineItems.sumOf { it.quantity * it.unitPrice })
        }
    }

    LaunchedEffect(totalAmount, saleStatus, payNowChoice) {
        if (saleStatus == "credit" && payNowChoice == "partial") {
            val currentPaid = partialPaidStr.toDoubleOrNull()
            if (currentPaid != null && currentPaid > totalAmount) {
                partialPaidStr = if (totalAmount > 0.0) AgroFormatter.formatQuantity(totalAmount) else ""
            }
        }
    }

    val computedPaid by remember {
        derivedStateOf {
            if (saleStatus == "cash") {
                totalAmount
            } else {
                if (payNowChoice == "partial") {
                    AgroFormatter.roundTo2((partialPaidStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalAmount))
                } else {
                    0.0
                }
            }
        }
    }

    val computedRemaining by remember {
        derivedStateOf {
            AgroFormatter.roundTo2(maxOf(0.0, totalAmount - computedPaid))
        }
    }

    val context = LocalContext.current
    val calendar = remember { Calendar.getInstance() }
    val invoiceDatePicker = remember {
        android.app.DatePickerDialog(
            context,
            { _, y, m, d ->
                dateStr = String.format("%02d/%02d/%04d", d, m + 1, y)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    val scrollState = rememberScrollState()
    val lineItemsListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val localView = LocalView.current
    var alreadyConsumedBottomPx by remember { mutableIntStateOf(0) }
    var pendingFocusLineIndex by remember { mutableStateOf<Int?>(null) }
    var focusRequestToken by remember { mutableStateOf(0) }
    var showPreview by remember { mutableStateOf(false) }

    val prevBalance = selectedCustomer?.let {
        AgroFormatter.customerBalance(it, customers, invoices, payments, refunds, salesReturns)
    } ?: 0.0
    val balanceAfterOp = prevBalance + (totalAmount - computedPaid)

    fun performSubmit() {
        val cust = selectedCustomer
        if (cust == null) {
            formError = "يرجى اختيار عميل للفاتورة"
            return
        }
        // Ignore completely empty lines; validate remaining lines
        val linesToSave = lineItems.filterNot {
            it.productId.isBlank() && it.productName.isBlank() && it.quantity <= 0.0 && it.unitPrice <= 0.0
        }
        if (linesToSave.isEmpty()) {
            formError = "يرجى التحقق من الأصناف، واختيار صنف وتحديد كمية وسعر صحيحين لكل سطر"
            return
        }
        val invalidLine = linesToSave.find { it.productId.isBlank() || it.quantity <= 0 || it.unitPrice < 0 }
        if (invalidLine != null) {
            formError = "يرجى التحقق من الأصناف، واختيار صنف وتحديد كمية وسعر صحيحين لكل سطر"
            return
        }

        if (saleStatus == "credit" && payNowChoice == "partial") {
            val paidVal = partialPaidStr.toDoubleOrNull()
            if (paidVal == null || paidVal <= 0.0 || paidVal >= totalAmount) {
                formError = "في حالة دفع جزء من الفاتورة، يجب أن يكون المبلغ المدفوع أكبر من صفر وأقل من إجمالي الفاتورة (${AgroFormatter.formatMoney(totalAmount)})"
                return
            }
        }

        val finalPaymentMethod = if (saleStatus == "cash") "cash" else (if (payNowChoice == "partial") "advance" else "credit")
        val finalPaidAmount = if (saleStatus == "cash") totalAmount else (if (payNowChoice == "partial") (partialPaidStr.toDoubleOrNull() ?: 0.0) else 0.0)

        fun prepareLinesWithSaleDates(lines: List<InvoiceLineItem>): List<InvoiceLineItem> {
            val todayStr = AgroFormatter.currentDateString()
            val originalItems = invoiceToEdit?.items.orEmpty()
            return lines.mapIndexed { index, line ->
                val resolvedSaleDate = if (!isEditMode) {
                    todayStr
                } else {
                    val origAtPos = originalItems.getOrNull(index)
                    val isSameOriginalLine = origAtPos != null && origAtPos.productId == line.productId
                    when {
                        isSameOriginalLine -> line.saleDate.ifBlank { origAtPos!!.saleDate }
                        line.saleDate.isNotBlank() -> line.saleDate
                        else -> todayStr
                    }
                }
                line.copy(saleDate = resolvedSaleDate)
            }
        }

        val finalLines = prepareLinesWithSaleDates(linesToSave)

        if (isEditMode) {
            if (totalAmount < invoiceToEdit!!.paidAmount) {
                showLowerTotalWarningDialog = true
                return
            }
            onSubmitEditInvoice(
                invoiceToEdit!!,
                cust,
                source,
                dateStr.trim(),
                finalLines,
                notesStr.trim(),
                if (finalPaymentMethod == "advance" || finalPaymentMethod == "cash") finalPaidAmount else null
            )
        } else {
            onSubmitNewInvoice(
                saleType,
                source,
                dateStr.trim(),
                cust,
                finalLines,
                finalPaymentMethod,
                finalPaidAmount,
                notesStr.trim(),
                paymentMethodType
            )
        }
    }

    fun buildCurrentPreviewHtml(): String {
        val previewId = invoiceToEdit?.id?.takeIf { it.isNotBlank() } ?: "__preview__"
        val previewInternalNumber = if (isEditMode) {
            invoiceToEdit?.internalNumber.orEmpty()
        } else {
            "—"
        }
        val previewLines = lineItems
            .filterNot {
                it.productId.isBlank() && it.productName.isBlank() && it.quantity <= 0.0 && it.unitPrice <= 0.0
            }
            .map { line ->
                line.copy(
                    quantity = AgroFormatter.roundTo2(line.quantity),
                    unitPrice = AgroFormatter.roundTo2(line.unitPrice),
                    lineTotal = AgroFormatter.roundTo2(line.quantity * line.unitPrice)
                )
            }
        val finalPaymentMethod = if (saleStatus == "cash") "cash" else (if (payNowChoice == "partial") "advance" else "credit")
        val cust = selectedCustomer
        val previewInvoice = Invoice(
            id = previewId,
            internalNumber = previewInternalNumber,
            invoiceSequence = invoiceToEdit?.invoiceSequence ?: 0L,
            customerId = cust?.id ?: invoiceToEdit?.customerId.orEmpty(),
            customerSnapshot = CustomerSnapshot(
                id = cust?.id ?: invoiceToEdit?.customerSnapshot?.id.orEmpty(),
                name = cust?.name ?: invoiceToEdit?.customerSnapshot?.name.orEmpty(),
                phone = cust?.phone ?: invoiceToEdit?.customerSnapshot?.phone.orEmpty(),
                address = cust?.address ?: invoiceToEdit?.customerSnapshot?.address.orEmpty()
            ),
            saleType = saleType,
            source = source,
            date = dateStr.trim(),
            items = previewLines,
            total = totalAmount,
            paymentMethod = finalPaymentMethod,
            paidAmount = computedPaid,
            remaining = computedRemaining,
            status = invoiceToEdit?.status ?: "active",
            notes = notesStr.trim()
        )

        val previewInvoices = if (isEditMode) {
            invoices.map { if (it.id == previewId) previewInvoice else it }.ifEmpty { listOf(previewInvoice) }
        } else {
            invoices + previewInvoice
        }
        val previewPayments = if (!isEditMode && computedPaid > 0.0) {
            payments + PaymentRecord(
                id = "__preview_payment__",
                invoiceId = previewId,
                customerId = cust?.id.orEmpty(),
                customerNameSnapshot = cust?.name.orEmpty(),
                invoiceInternalNumberSnapshot = previewInternalNumber,
                amount = computedPaid,
                date = dateStr.trim(),
                method = paymentMethodType,
                kind = "initial",
                voided = false
            )
        } else {
            payments
        }

        // مسار التصدير/الطباعة الفعلي (مطابق لـ buildInvoiceHtmlForExport في MainActivity.kt)
        val src = if (previewInvoices.isNotEmpty()) previewInvoices else listOf(previewInvoice)
        val invReturns = salesReturns.filter { it.invoiceId == previewInvoice.id }
        val invAllocations = AgroFormatter.invoiceAllocations(src, previewPayments, customers, salesReturns)
        val invEffectivePaid = AgroFormatter.effectivePaid(previewInvoice, invAllocations)
        val invEffectiveRemaining = AgroFormatter.effectiveRemaining(previewInvoice, invAllocations)
        val activeCustomers = customers.filter { !it.isDeleted }
        val matchedCustomer = activeCustomers.firstOrNull { c ->
            AgroFormatter.invoiceBelongsToCustomer(previewInvoice, c, customers)
        }
        val customerOpeningBalance = if (matchedCustomer == null) {
            0.0
        } else {
            AgroBusinessLogic.openingRemainingAfterAccountPool(
                matchedCustomer,
                previewPayments.filter { !it.isVoided() && it.customerId == matchedCustomer.id }
            )
        }
        val targetKey = matchedCustomer?.id?.takeIf { it.isNotBlank() }
            ?: previewInvoice.customerId.ifBlank { previewInvoice.customerSnapshot.id }
        val invPooledParts = if (!previewInvoice.isActive() || targetKey.isBlank()) {
            emptyList()
        } else {
            val activeInvoices = src.filter { it.isActive() }
            fun groupKeyOf(inv: Invoice): String {
                val matched = activeCustomers.firstOrNull { c ->
                    AgroFormatter.invoiceBelongsToCustomer(inv, c, customers)
                }
                return matched?.id?.takeIf { it.isNotBlank() }
                    ?: inv.customerId.ifBlank { inv.customerSnapshot.id }
            }
            val groupInvoices = activeInvoices.filter { groupKeyOf(it) == targetKey }
            val groupPayments = previewPayments.filter { !it.isVoided() && it.customerId == targetKey }
            AgroBusinessLogic.paymentPartsForInvoices(
                groupInvoices,
                groupPayments,
                matchedCustomer?.let { AgroBusinessLogic.openingRemainingAfterAccountPool(it, groupPayments) },
                salesReturns
            )[previewInvoice.id]
                .orEmpty()
                .filter { it.fromAccountPool }
                .map { part ->
                    Triple(
                        part.payment.effectiveDate().ifBlank { previewInvoice.date },
                        part.amount,
                        part.payment.methodLabelAr()
                    )
                }
        }
        return AgroExportAndPrintHelper.buildInvoiceHtml(
            previewInvoice,
            settings,
            previewPayments,
            products,
            effectivePaid = invEffectivePaid,
            effectiveRemaining = invEffectiveRemaining,
            allocatedAccountParts = invPooledParts,
            customerOpeningBalance = customerOpeningBalance,
            returns = invReturns
        )
    }

    var newLinePending by remember { mutableStateOf(false) }

    fun addNewLineItem() {
        focusManager.clearFocus()
        val newIndex = lineItems.size
        lineItems = (lineItems + InvoiceLineItem()).toMutableList()
        coroutineScope.launch {
            lineItemsListState.animateScrollToItem(newIndex)
        }
    }

    Scaffold(
        modifier = Modifier.onGloballyPositioned { coords ->
            val rootBottomPx = localView.rootView.height
            val consumed = (rootBottomPx - coords.boundsInWindow().bottom).roundToInt().coerceAtLeast(0)
            if (consumed != alreadyConsumedBottomPx) {
                alreadyConsumedBottomPx = consumed
            }
        },
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .background(AgroDarkGreen)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                Text(
                    text = if (isEditMode) "تعديل الفاتورة (${invoiceToEdit?.internalNumber})" else "فاتورة بيع جديدة",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .consumeWindowInsets(
                        PaddingValues(bottom = with(density) { alreadyConsumedBottomPx.toDp() })
                    )
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { addNewLineItem() },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B5E20), CircleShape)
                            .testTag("bottom_bar_add_line_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "إضافة صنف آخر",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = { showPreview = true },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(48.dp)
                            .testTag("preview_invoice_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF1B5E20)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1B5E20)),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = Color(0xFF1B5E20),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "معاينة الفاتورة",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = { performSubmit() },
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("save_invoice_button"),
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isEditMode) "تأكيد وحفظ تعديلات الفاتورة" else "حفظ وإصدار الفاتورة",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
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
                    .verticalScroll(scrollState)
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 0.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            if (startWithNewLine && isEditMode) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_items_info_banner"),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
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
                            text = "إضافة أصناف على الفاتورة ${invoiceToEdit?.internalNumber.orEmpty()} - الأصناف الجديدة ستضاف إلى إجمالي الفاتورة",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1E40AF)
                        )
                    }
                }
            }

            formError?.let { err ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEE2E2)
                ) {
                    Text(
                        text = err,
                        color = Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // (أ) كارت "نوع المبيعات": مبيعات عملاء | مبيعات مزارعين
            if (!isEditMode) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sale_type_card"),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE6EDE8)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "نوع المبيعات:",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B5E20)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple("customer", "مبيعات عملاء", Icons.Default.People),
                                Triple("farmer", "مبيعات مزارعين", Icons.Default.Person)
                            ).forEach { (typeKey, typeLabel, typeIcon) ->
                                val isSelected = saleType == typeKey
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            saleType = typeKey
                                            if (typeKey == "customer") {
                                                lineItems = lineItems.map { line ->
                                                    val prod = products.find { it.id == line.productId || it.id == AgroBusinessLogic.resolveProductId(line.productId, products) }
                                                    if (prod != null) line.copy(unitPrice = prod.customerPrice) else line
                                                }.toMutableList()
                                            } else {
                                                source = "warehouse" // Farmer sales are always warehouse
                                                lineItems = lineItems.map { line ->
                                                    val prod = products.find { it.id == line.productId || it.id == AgroBusinessLogic.resolveProductId(line.productId, products) }
                                                    if (prod != null) line.copy(unitPrice = prod.farmerPrice) else line
                                                }.toMutableList()
                                            }
                                        }
                                        .testTag("sale_type_$typeKey"),
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) Color(0xFF1B5E20) else Color(0xFFF2F4F3)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = typeIcon,
                                            contentDescription = null,
                                            tint = if (isSelected) Color.White else Color.Black,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = typeLabel,
                                            color = if (isSelected) Color.White else Color.Black,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // (ب) كارت "مصدر البيع": من المخزن vs من المصنع
            if (saleType == "customer") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sale_source_card"),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE6EDE8)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "مصدر البيع:",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B5E20)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple("warehouse", "من المخزن", Icons.Default.Home),
                                Triple("factory", "من المصنع", Icons.Default.Factory)
                            ).forEach { (srcKey, srcLabel, srcIcon) ->
                                val isSelected = source == srcKey
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable { source = srcKey }
                                        .testTag("source_$srcKey"),
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) Color(0xFF1B5E20) else Color(0xFFF2F4F3)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = srcIcon,
                                            contentDescription = null,
                                            tint = if (isSelected) Color.White else Color.Black,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = srcLabel,
                                            color = if (isSelected) Color.White else Color.Black,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AgroMintSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "مبيعات المزارعين يتم صرفها دائماً من المخزن ويتم فحص الرصيد وخصمه تلقائياً.",
                        fontSize = 12.sp,
                        color = AgroDarkGreen,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // (ج) صف واحد فوق كارت الأصناف فيه شريطين جنب بعض: التاريخ + العميل/المزارع
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoice_date_customer_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { invoiceDatePicker.show() }
                        .testTag("invoice_date_input"),
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE6EDE8))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "تاريخ الفاتورة",
                            tint = Color(0xFF1B5E20),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "تاريخ الفاتورة: $dateStr",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    val customerPrefix = if (saleType == "farmer") "المزارع: " else "العميل: "
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !lockCustomer) { showCustomerDropdown = true }
                            .testTag("invoice_customer_selector"),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE6EDE8))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = if (saleType == "farmer") "إضافة أو اختيار مزارع" else "إضافة أو اختيار عميل",
                                tint = Color(0xFF1B5E20),
                                modifier = Modifier
                                    .size(15.dp)
                                    .then(
                                        if (!lockCustomer) {
                                            Modifier.clickable { showInlineCustomerDialog = true }
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                            Text(
                                text = customerPrefix + (selectedCustomer?.name?.ifBlank { "اختر..." } ?: "اختر..."),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (!lockCustomer) {
                        DropdownMenu(
                            expanded = showCustomerDropdown,
                            onDismissRequest = { showCustomerDropdown = false }
                        ) {
                            val matchingCustomers = customers.filter {
                                if (saleType == "farmer") it.type == "مزارع" else true
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (saleType == "farmer") "+ إضافة مزارع جديد" else "+ إضافة عميل جديد",
                                        color = Color(0xFF1B5E20),
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color(0xFF1B5E20))
                                },
                                onClick = {
                                    showCustomerDropdown = false
                                    showInlineCustomerDialog = true
                                }
                            )
                            HorizontalDivider()
                            if (matchingCustomers.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("لا يوجد عملاء متاحين") },
                                    onClick = { showCustomerDropdown = false }
                                )
                            } else {
                                matchingCustomers.forEach { cust ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(cust.name, fontWeight = FontWeight.Bold)
                                                Text("${cust.type} • ${cust.phone}", fontSize = 11.sp, color = Color.Gray)
                                            }
                                        },
                                        onClick = {
                                            selectedCustomer = cust
                                            showCustomerDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Line items table / cards
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoice_items_card"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE6EDE8)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = Color(0xFF1B5E20),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "الأصناف المباعة",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B5E20)
                        )
                    }

                    HorizontalDivider(color = Color(0xFFE6EDE8), thickness = 1.dp)

                    // منطقة الصفوف: Column بارتفاع ثابت 300.dp وفيها LazyColumn بتمرر لوحدها
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    ) {
                        LazyColumn(
                            state = lineItemsListState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(lineItems) { index, line ->
                                InvoiceLineItemCard(
                                    index = index,
                                    line = line,
                                    alreadyAddedIds = lineItems.filterIndexed { i, l -> i != index && l.productId.isNotBlank() }.mapNotNull { it.productId }.toSet(),
                                    products = products,
                                    saleType = saleType,
                                    source = source,
                                    shouldFocusQty = pendingFocusLineIndex == index,
                                    focusToken = focusRequestToken,
                                    onFocusConsumed = {
                                        if (pendingFocusLineIndex == index) {
                                            pendingFocusLineIndex = null
                                        }
                                    },
                                    onProductSelectedFocus = {
                                        coroutineScope.launch {
                                            val lastIdx = (lineItems.size - 1).coerceAtLeast(0)
                                            lineItemsListState.animateScrollToItem(index.coerceAtMost(lastIdx))
                                        }
                                    },
                                    onUpdate = { updatedLine ->
                                        val updated = lineItems.toMutableList()
                                        if (index < updated.size) {
                                            updated[index] = updatedLine
                                            lineItems = updated
                                            if (updatedLine.productId.isNotBlank()) newLinePending = false
                                        }
                                    },
                                    onRemove = {
                                        if (lineItems.size > 1) {
                                            val updated = lineItems.toMutableList()
                                            updated.removeAt(index)
                                            lineItems = updated
                                        } else {
                                            formError = "يجب أن تحتوي الفاتورة على صنف واحد على الأقل"
                                        }
                                    }
                                )
                            }
                        }
                    }

                }
            }

            // (د) كارت "حالة البيع": كاش / نقدًا | آجل
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sale_status_card"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE6EDE8)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "حالة البيع:",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B5E20)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("cash", "كاش / نقدًا", Icons.Default.Payments),
                            Triple("credit", "آجل", Icons.Default.Schedule)
                        ).forEach { (statusKey, statusTitle, statusIcon) ->
                            val isSelected = saleStatus == statusKey
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        saleStatus = statusKey
                                        if (statusKey == "cash") {
                                            partialPaidStr = ""
                                        }
                                    }
                                    .testTag("sale_status_$statusKey"),
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) Color(0xFF1B5E20) else Color(0xFFF2F4F3)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else Color.Black,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = statusTitle,
                                        color = if (isSelected) Color.White else Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (saleStatus == "credit") {
                        // السطر الأول تحت آجل: پيلّين "الفاتورة كلها آجل" و"دفع جزء"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isNoneSelected = payNowChoice == "none"
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        payNowChoice = "none"
                                        partialPaidStr = ""
                                    }
                                    .testTag("pay_choice_none"),
                                shape = RoundedCornerShape(50),
                                color = if (isNoneSelected) Color(0xFF1B5E20) else Color(0xFFF2F4F3)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "الفاتورة كلها آجل",
                                        color = if (isNoneSelected) Color.White else Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val isPartialSelected = payNowChoice == "partial"
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { payNowChoice = "partial" }
                                    .testTag("pay_choice_partial"),
                                shape = RoundedCornerShape(50),
                                color = if (isPartialSelected) Color(0xFF1B5E20) else Color(0xFFF2F4F3)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Payments,
                                        contentDescription = null,
                                        tint = if (isPartialSelected) Color.White else Color.Black,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "دفع جزء",
                                        color = if (isPartialSelected) Color.White else Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // السطر الثاني تحت آجل: "المبلغ المدفوع" يظهر فقط عند اختيار "دفع جزء"
                        if (saleStatus == "credit" && payNowChoice == "partial") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "المبلغ المدفوع",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F172A)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE6EDE8)),
                                        modifier = Modifier
                                            .width(100.dp)
                                            .height(32.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (partialPaidStr.isEmpty()) {
                                                Text(
                                                    text = "0",
                                                    fontSize = 11.5.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }
                                            BasicTextField(
                                                value = partialPaidStr,
                                                onValueChange = { typed ->
                                                    val cleaned = typed.filter { c -> c.isDigit() || c == '.' }
                                                    val dotIdx = cleaned.indexOf('.')
                                                    val singleDot = if (dotIdx >= 0) {
                                                        cleaned.substring(0, dotIdx + 1) + cleaned.substring(dotIdx + 1).replace(".", "")
                                                    } else {
                                                        cleaned
                                                    }
                                                    val num = singleDot.toDoubleOrNull()
                                                    val clamped = when {
                                                        num == null -> singleDot
                                                        num < 0.0 -> "0"
                                                        num > totalAmount -> AgroFormatter.formatQuantity(totalAmount)
                                                        else -> singleDot
                                                    }
                                                    partialPaidStr = clamped
                                                    if ((clamped.toDoubleOrNull() ?: 0.0) > 0.0) {
                                                        payNowChoice = "partial"
                                                    }
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                textStyle = TextStyle(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF0F172A)
                                                ),
                                                cursorBrush = SolidColor(Color(0xFF1B5E20)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("partial_paid_input")
                                            )
                                        }
                                    }
                                    Text(
                                        text = "جنيه",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1B5E20)
                                    )
                                }
                            }
                        }
                    }

                }
            }

            // (هـ) كارت "ملخص الفاتورة": تلات أعمدة بخلفية Color(0xFFF1F8F2) وزوايا 9dp
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoice_summary_card"),
                shape = RoundedCornerShape(9.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8F2)),
                border = BorderStroke(1.dp, Color(0xFFE6EDE8))
            ) {
                Column(
                    modifier = Modifier.padding(7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "ملخص الفاتورة",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B5E20)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "إجمالي الفاتورة",
                                fontSize = 10.sp,
                                color = Color(0xFF475569),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = AgroFormatter.formatMoney(totalAmount),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B5E20),
                                textAlign = TextAlign.Center
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "المبلغ المدفوع",
                                fontSize = 10.sp,
                                color = Color(0xFF475569),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = AgroFormatter.formatMoney(computedPaid),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B5E20),
                                textAlign = TextAlign.Center
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "المتبقي",
                                fontSize = 10.sp,
                                color = Color(0xFF475569),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = AgroFormatter.formatMoney(computedRemaining),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (computedRemaining > 0.0) Color(0xFFDC2626) else Color(0xFF1B5E20),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // (و) كارت "حساب المديونية بعد العملية": تلات أعمدة
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_after_operation_card"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE6EDE8)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "حساب المديونية بعد العملية",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B5E20)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "الرصيد السابق",
                                fontSize = 10.sp,
                                color = Color(0xFF475569),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = AgroFormatter.formatMoney(prevBalance),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (prevBalance > 0.01) Color(0xFFDC2626) else Color(0xFF1B5E20),
                                textAlign = TextAlign.Center
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "قيمة البيع",
                                fontSize = 10.sp,
                                color = Color(0xFF475569),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = AgroFormatter.formatMoney(totalAmount),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B5E20),
                                textAlign = TextAlign.Center
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "الرصيد بعد العملية",
                                fontSize = 10.sp,
                                color = Color(0xFF475569),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = AgroFormatter.formatMoney(balanceAfterOp),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (balanceAfterOp > 0.01) Color(0xFFDC2626) else Color(0xFF1B5E20),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

        }
    }
}

    if (showInlineCustomerDialog) {
        CustomerDialog(
            customer = Customer(type = if (saleType == "farmer") "مزارع" else "عميل"),
            isNew = true,
            allowOpeningBalance = true,
            currencyLabel = settings.currencyLabel,
            onDismiss = { showInlineCustomerDialog = false },
            onConfirm = { newCust ->
                onSaveNewCustomerInline(newCust)
                selectedCustomer = newCust
                showInlineCustomerDialog = false
            }
        )
    }

    if (showLowerTotalWarningDialog && isEditMode) {
        val prevPaid = invoiceToEdit!!.paidAmount
        val diff = AgroFormatter.roundTo2(prevPaid - totalAmount)
        AlertDialog(
            onDismissRequest = { showLowerTotalWarningDialog = false },
            title = {
                Text(
                    text = "تنبيه: إجمالي الفاتورة أقل من المسدد",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB45309)
                )
            },
            text = {
                Text(
                    text = "إجمالي الفاتورة الجديد (${AgroFormatter.formatMoney(totalAmount)} ${settings.currencyLabel}) أقل من المبلغ المسدد سابقاً (${AgroFormatter.formatMoney(prevPaid)} ${settings.currencyLabel}).\n\nسيتم حفظ التعديل واحتساب الفائض بقيمة (${AgroFormatter.formatMoney(diff)} ${settings.currencyLabel}) كرصيد دائن لصالح العميل في حسابه الجاري.",
                    fontSize = 13.sp,
                    color = Color.DarkGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLowerTotalWarningDialog = false
                        val todayStr = AgroFormatter.currentDateString()
                        val originalItems = invoiceToEdit!!.items
                        val linesToSave = lineItems.filterNot {
                            it.productId.isBlank() && it.productName.isBlank() && it.quantity <= 0.0 && it.unitPrice <= 0.0
                        }.mapIndexed { index, line ->
                            val origAtPos = originalItems.getOrNull(index)
                            val isSameOriginalLine = origAtPos != null && origAtPos.productId == line.productId
                            val resolvedSaleDate = when {
                                isSameOriginalLine -> line.saleDate.ifBlank { origAtPos!!.saleDate }
                                line.saleDate.isNotBlank() -> line.saleDate
                                else -> todayStr
                            }
                            line.copy(saleDate = resolvedSaleDate)
                        }
                        val finalPaymentMethod = if (saleStatus == "cash") "cash" else (if (payNowChoice == "partial") "advance" else "credit")
                        val finalPaidAmount = if (saleStatus == "cash") totalAmount else (if (payNowChoice == "partial") (partialPaidStr.toDoubleOrNull() ?: 0.0) else 0.0)
                        onSubmitEditInvoice(
                            invoiceToEdit!!,
                            selectedCustomer!!,
                            source,
                            dateStr.trim(),
                            linesToSave,
                            notesStr.trim(),
                            if (finalPaymentMethod == "advance" || finalPaymentMethod == "cash") finalPaidAmount else null
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                    modifier = Modifier.testTag("confirm_lower_total_edit_btn")
                ) {
                    Text("تأكيد وحفظ التعديل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLowerTotalWarningDialog = false }) {
                    Text("مراجعة الأصناف")
                }
            }
        )
    }

    if (showPreview) {
        val previewHtml = remember(
            invoiceToEdit,
            selectedCustomer,
            saleType,
            source,
            dateStr,
            lineItems,
            totalAmount,
            saleStatus,
            payNowChoice,
            partialPaidStr,
            computedPaid,
            computedRemaining,
            notesStr,
            paymentMethodType,
            customers,
            invoices,
            payments,
            salesReturns,
            settings,
            products
        ) {
            buildCurrentPreviewHtml()
        }
        InvoicePreviewDialog(
            html = previewHtml,
            isSubmitting = isSubmitting,
            onBackToEdit = { showPreview = false },
            onIssueInvoice = {
                performSubmit()
                showPreview = false
            }
        )
    }
}

@Composable
fun InvoicePreviewDialog(
    html: String,
    isSubmitting: Boolean,
    onBackToEdit: () -> Unit,
    onIssueInvoice: () -> Unit
) {
    Dialog(
        onDismissRequest = onBackToEdit,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .testTag("invoice_preview_dialog"),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
            ) {
                Surface(
                    color = AgroDarkGreen,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "معاينة الفاتورة",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        IconButton(
                            onClick = onBackToEdit,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("preview_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "إغلاق المعاينة",
                                tint = Color.White
                            )
                        }
                    }
                }

                val htmlWithViewport = remember(html) {
                    val viewportRegex = Regex("""<meta\s+name=["']viewport["'][^>]*>""", RegexOption.IGNORE_CASE)
                    val viewportTag = """<meta name="viewport" content="width=794">"""
                    val widthCss = """<style>html, body { width: 100%; max-width: 100%; overflow-x: hidden; background: #ffffff; }</style>"""
                    val withViewport = if (viewportRegex.containsMatchIn(html)) {
                        viewportRegex.replace(html, viewportTag)
                    } else {
                        "$viewportTag$html"
                    }
                    if (withViewport.contains("</head>", ignoreCase = true)) {
                        withViewport.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$widthCss</head>")
                    } else {
                        "$widthCss$withViewport"
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(android.graphics.Color.WHITE)
                            isVerticalScrollBarEnabled = true
                            isHorizontalScrollBarEnabled = false
                            settings.apply {
                                javaScriptEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                textZoom = 100
                                builtInZoomControls = true
                                displayZoomControls = false
                                defaultTextEncodingName = "UTF-8"
                            }
                            tag = htmlWithViewport
                            loadDataWithBaseURL("file:///android_asset/", htmlWithViewport, "text/html", "UTF-8", null)
                        }
                    },
                    update = { webView ->
                        webView.setBackgroundColor(android.graphics.Color.WHITE)
                        if (webView.tag != htmlWithViewport) {
                            webView.tag = htmlWithViewport
                            webView.loadDataWithBaseURL("file:///android_asset/", htmlWithViewport, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.White)
                        .testTag("invoice_preview_webview")
                )

                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = onIssueInvoice,
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("preview_issue_invoice_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "إصدار الفاتورة",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onBackToEdit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .testTag("preview_back_to_edit_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF1B5E20)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1B5E20)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "رجوع للتعديل",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceLineItemCard(
    index: Int,
    line: InvoiceLineItem,
    products: List<ProductVariant>,
    saleType: String,
    source: String,
    alreadyAddedIds: Set<String> = emptySet(),
    shouldFocusQty: Boolean = false,
    focusToken: Int = 0,
    onFocusConsumed: () -> Unit = {},
    onProductSelectedFocus: () -> Unit = {},
    onUpdate: (InvoiceLineItem) -> Unit,
    onRemove: () -> Unit
) {
    var qtyStr by remember(line.quantity) { mutableStateOf(if (line.quantity > 0) AgroFormatter.formatQuantity(line.quantity) else "") }
    var priceStr by remember { mutableStateOf(if (line.unitPrice > 0) AgroFormatter.formatQuantity(line.unitPrice) else "") }
    LaunchedEffect(line.unitPrice) {
        val parsed = priceStr.toDoubleOrNull() ?: 0.0
        if (parsed != line.unitPrice) {
            priceStr = if (line.unitPrice > 0) AgroFormatter.formatQuantity(line.unitPrice) else ""
        }
    }
    var showPicker by remember { mutableStateOf(false) }
    val qtyFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(showPicker) {
        if (showPicker) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    val resolvedProductId = remember(line.productId, products) {
        products.find { it.id == line.productId }?.id
            ?: AgroBusinessLogic.resolveProductId(line.productId, products)
    }
    val selectedProd = remember(resolvedProductId, products) {
        products.find { it.id == resolvedProductId || it.id == line.productId }
    }

    val namePart = remember(selectedProd, line.productName) {
        when {
            selectedProd != null -> AgroFormatter.displayVariantLabel(selectedProd.effectiveBaseName(), selectedProd.sizeValue, selectedProd.sizeUnit)
            line.productName.isNotBlank() -> {
                val prod = products.find { it.id == line.productId || it.id == AgroBusinessLogic.resolveProductId(line.productId, products) }
                if (prod != null) {
                    AgroFormatter.displayVariantLabel(prod.effectiveBaseName(), prod.sizeValue, prod.sizeUnit)
                } else {
                    AgroFormatter.displayVariantLabelFromSnapshot(line.productName, line.sizeLabel)
                }
            }
            else -> "اختر الصنف"
        }
    }

    val rowTotal = AgroFormatter.roundTo2(line.quantity * line.unitPrice)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invoice_line_row_$index"),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFFBFDFB),
        border = BorderStroke(1.dp, Color(0xFFE6EDE8))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // فوق: اختيار الصنف (نص اسم الصنف + سهم لتحت) + زرار الحذف الأحمر
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                            showPicker = true
                        }
                        .testTag("line_product_selector_$index"),
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE6EDE8))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = namePart,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (selectedProd != null || line.productName.isNotBlank()) Color(0xFF0F172A) else Color(0xFF94A3B8),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "اختيار الصنف",
                            tint = Color(0xFF1B5E20),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // زرار الحذف الأحمر
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEF2F2),
                    modifier = Modifier.size(36.dp)
                ) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("line_remove_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف الصنف",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // تحته: سطر نص واحد ثابت بارتفاع 20.dp بدون لف وبدون ellipsis على الأرقام
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1) الكمية
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    var qtyFontSp by remember(qtyStr, maxWidth) { mutableStateOf(11.5f) }
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الكمية: ",
                            fontSize = qtyFontSp.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = { result ->
                                if ((result.hasVisualOverflow || result.didOverflowWidth) && qtyFontSp > 8f) {
                                    qtyFontSp = (qtyFontSp - 0.5f).coerceAtLeast(8f)
                                }
                            }
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(min = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (qtyStr.isEmpty()) {
                                Text(
                                    text = "0",
                                    fontSize = qtyFontSp.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            BasicTextField(
                                value = qtyStr,
                                onValueChange = {
                                    qtyStr = it
                                    val q = it.toDoubleOrNull() ?: 0.0
                                    onUpdate(line.copy(quantity = q, lineTotal = AgroFormatter.roundTo2(q * line.unitPrice)))
                                },
                                singleLine = true,
                                maxLines = 1,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(
                                    fontSize = qtyFontSp.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    textAlign = TextAlign.Center
                                ),
                                onTextLayout = { result ->
                                    if ((result.hasVisualOverflow || result.didOverflowWidth) && qtyFontSp > 8f) {
                                        qtyFontSp = (qtyFontSp - 0.5f).coerceAtLeast(8f)
                                    }
                                },
                                cursorBrush = SolidColor(Color(0xFF1B5E20)),
                                modifier = Modifier
                                    .widthIn(min = 18.dp)
                                    .focusRequester(qtyFocusRequester)
                                    .testTag("line_qty_$index")
                            )
                        }
                        Text(
                            text = " عبوه",
                            fontSize = qtyFontSp.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = { result ->
                                if ((result.hasVisualOverflow || result.didOverflowWidth) && qtyFontSp > 8f) {
                                    qtyFontSp = (qtyFontSp - 0.5f).coerceAtLeast(8f)
                                }
                            }
                        )
                    }
                }

                // 2) سعر الوحدة
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    var priceFontSp by remember(priceStr, maxWidth) { mutableStateOf(11f) }
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سعر الوحدة: ",
                            fontSize = priceFontSp.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = { result ->
                                if ((result.hasVisualOverflow || result.didOverflowWidth) && priceFontSp > 8f) {
                                    priceFontSp = (priceFontSp - 0.5f).coerceAtLeast(8f)
                                }
                            }
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(min = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (priceStr.isEmpty()) {
                                Text(
                                    text = "0",
                                    fontSize = priceFontSp.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            BasicTextField(
                                value = priceStr,
                                onValueChange = {
                                    priceStr = it
                                    val p = it.toDoubleOrNull() ?: 0.0
                                    onUpdate(line.copy(unitPrice = p, lineTotal = AgroFormatter.roundTo2(line.quantity * p)))
                                },
                                singleLine = true,
                                maxLines = 1,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(
                                    fontSize = priceFontSp.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    textAlign = TextAlign.Center
                                ),
                                onTextLayout = { result ->
                                    if ((result.hasVisualOverflow || result.didOverflowWidth) && priceFontSp > 8f) {
                                        priceFontSp = (priceFontSp - 0.5f).coerceAtLeast(8f)
                                    }
                                },
                                cursorBrush = SolidColor(Color(0xFF1B5E20)),
                                modifier = Modifier
                                    .widthIn(min = 18.dp)
                                    .testTag("line_price_$index")
                            )
                        }
                        Text(
                            text = " جنيه",
                            fontSize = priceFontSp.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = { result ->
                                if ((result.hasVisualOverflow || result.didOverflowWidth) && priceFontSp > 8f) {
                                    priceFontSp = (priceFontSp - 0.5f).coerceAtLeast(8f)
                                }
                            }
                        )
                    }
                }

                // 3) الإجمالي
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val totalText = AgroFormatter.formatMoney(rowTotal)
                    var totalFontSp by remember(totalText, maxWidth) { mutableStateOf(11f) }
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.Gray, fontWeight = FontWeight.Normal)) {
                                append("الإجمالي: ")
                            }
                            withStyle(SpanStyle(color = Color(0xFF0F172A), fontWeight = FontWeight.Bold)) {
                                append(totalText)
                            }
                            withStyle(SpanStyle(color = Color.Gray, fontWeight = FontWeight.Normal)) {
                                append(" جنيه")
                            }
                        },
                        fontSize = totalFontSp.sp,
                        maxLines = 1,
                        softWrap = false,
                        onTextLayout = { result ->
                            if ((result.hasVisualOverflow || result.didOverflowWidth) && totalFontSp > 8f) {
                                totalFontSp = (totalFontSp - 0.5f).coerceAtLeast(8f)
                            }
                        },
                        modifier = Modifier.testTag("line_total_$index")
                    )
                }
            }
        }
    }

    if (showPicker) {
        ProductGroupPickerSheet(
            products = products,
            alreadyAddedIds = alreadyAddedIds,
            onSelectProduct = { prod ->
                val defaultPrice = if (saleType == "farmer") prod.farmerPrice else prod.customerPrice
                val formattedLabel = AgroFormatter.formatVariantLabel(prod)
                onUpdate(
                    line.copy(
                        productId = prod.id,
                        productName = formattedLabel,
                        sizeLabel = prod.sizeLabel(),
                        unitPrice = defaultPrice,
                        lineTotal = line.quantity * defaultPrice
                    )
                )
                priceStr = AgroFormatter.formatQuantity(defaultPrice)
                showPicker = false
                onProductSelectedFocus()
            },
            onDismiss = { showPicker = false },
            variantContent = { prod ->
                val price = if (saleType == "farmer") prod.farmerPrice else prod.customerPrice
                val label = if (saleType == "farmer") "سعر المزارع: " else "سعر العميل: "
                Text(
                    text = label + AgroFormatter.formatQuantity(price),
                    fontSize = 10.5.sp,
                    color = Color.Gray
                )
            }
        )
    }
}


