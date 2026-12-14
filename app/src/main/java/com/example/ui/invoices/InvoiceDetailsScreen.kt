package com.example.ui.invoices

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.SalesReturn
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.data.util.AllocatedPaymentPart
import com.example.ui.customers.CustomerPaymentCard
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailsScreen(
    invoice: Invoice,
    allInvoices: List<Invoice> = emptyList(),
    payments: List<PaymentRecord>,
    customers: List<Customer> = emptyList(),
    returns: List<SalesReturn> = emptyList(),
    currencyLabel: String,
    onEdit: () -> Unit,
    onSalesReturn: () -> Unit = {},
    onCancelInvoice: (reason: String) -> Unit,
    onMoveToTrash: () -> Unit = {},
    onAddPayment: (amount: Double, date: String, methodNote: String) -> Unit,
    onPrint: () -> Unit,
    onSharePdf: () -> Unit,
    onSaveImage: () -> Unit = {},
    onBack: () -> Unit
) {
    val isCancelled = invoice.isCancelled()
    val invoiceReturns = remember(returns, invoice.id) {
        returns.filter { it.invoiceId == invoice.id }
    }
    val returnsTotal = remember(invoiceReturns) {
        AgroFormatter.roundTo2(invoiceReturns.sumOf { it.total })
    }

    val allocations = remember(invoice, allInvoices, payments, customers, returns) {
        val sourceInvoices = if (allInvoices.isNotEmpty()) allInvoices else listOf(invoice)
        AgroFormatter.invoiceAllocations(sourceInvoices, payments, customers, returns)
    }
    val gc = remember(invoice, allInvoices, payments, customers) {
        val src = if (allInvoices.isNotEmpty()) allInvoices else listOf(invoice)
        val active = src.filter { it.isActive() }
        val custs = customers.filter { !it.isDeleted }
        fun keyOf(inv: Invoice): String {
            val m = custs.firstOrNull { c -> AgroFormatter.invoiceBelongsToCustomer(inv, c, customers) }
            return m?.id?.takeIf { it.isNotBlank() } ?: inv.customerId.ifBlank { inv.customerSnapshot.id }
        }
        val k = keyOf(invoice)
        val gInv = active.filter { keyOf(it) == k }
        val ids = gInv.map { it.id.trim() }.filter { it.isNotEmpty() }.toSet()
        val gPay = payments.filter { p -> !p.isVoided() && (p.customerId == k || (p.invoiceId.isNotBlank() && p.invoiceId.trim() in ids)) }
        Triple(gInv, gPay, custs.firstOrNull { c -> AgroFormatter.invoiceBelongsToCustomer(invoice, c, customers) })
    }
    val groupInvoices = gc.first
    val groupPayments = gc.second
    val custCustomer = gc.third
    val openingRemaining = remember(custCustomer, groupPayments) {
        AgroBusinessLogic.openingRemainingAfterAccountPool(custCustomer, groupPayments)
    }
    val pooledAllocations = remember(groupInvoices, groupPayments, openingRemaining, returns) {
        AgroBusinessLogic.allocatePaymentsToInvoices(groupInvoices, groupPayments, openingRemaining, returns)
    }
    val invoiceParts = remember(invoice, groupInvoices, groupPayments, openingRemaining, returns) {
        if (!invoice.isActive()) emptyList()
        else AgroBusinessLogic.paymentPartsForInvoices(groupInvoices, groupPayments, openingRemaining, returns)[invoice.id].orEmpty()
    }
    val invoiceAlloc = pooledAllocations[invoice.id]
    val effectivePaid = invoiceAlloc?.allocatedPaid ?: AgroFormatter.effectivePaid(invoice, allocations)
    val effectiveRemaining = invoiceAlloc?.remaining ?: AgroFormatter.effectiveRemaining(invoice, allocations)
    val effectiveStatus = invoiceAlloc?.status ?: AgroFormatter.effectiveStatus(invoice, allocations)

    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf("") }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showMoveToTrashDialog by remember { mutableStateOf(false) }
    var showActiveDeleteNoticeDialog by remember { mutableStateOf(false) }
    var itemsExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val (statusLabel, pillBg, pillText) = when {
                        isCancelled -> Triple("ملغاة", Color(0xFFFEE2E2), Color(0xFFB91C1C))
                        effectiveStatus == "paid" -> Triple("مسددة", Color(0xFFDCFCE7), Color(0xFF166534))
                        effectiveStatus == "partial" -> Triple("سداد جزئي", Color(0xFFFEF3C7), Color(0xFFB45309))
                        else -> Triple("غير مسددة", Color(0xFFFEE2E2), Color(0xFFDC2626))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "فاتورة: ${invoice.internalNumber}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = pillBg
                        ) {
                            Text(
                                text = statusLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = pillText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = onPrint, modifier = Modifier.testTag("invoice_print_btn")) {
                        Icon(Icons.Default.Print, contentDescription = "طباعة الفاتورة A4", tint = Color.White)
                    }
                    IconButton(onClick = onSharePdf, modifier = Modifier.testTag("invoice_share_btn")) {
                        Icon(Icons.Default.Share, contentDescription = "مشاركة PDF", tint = Color.White)
                    }
                    IconButton(onClick = onSaveImage, modifier = Modifier.testTag("invoice_save_image_btn")) {
                        Icon(Icons.Default.Image, contentDescription = "حفظ كصورة", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            if (isCancelled) {
                                showMoveToTrashDialog = true
                            } else {
                                showActiveDeleteNoticeDialog = true
                            }
                        },
                        modifier = Modifier.testTag("invoice_delete_top_btn")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف / نقل لسلة المهملات", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isCancelled) Color(0xFF991B1B) else AgroDarkGreen
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cancelled banner with 14-day retention notice
            if (isCancelled) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEE2E2)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFDC2626))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "هذه الفاتورة ملغاة ومعطلة بالكامل",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color(0xFFB91C1C)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "تاريخ الإلغاء: ${AgroFormatter.formatTimestamp(invoice.cancelledAt)}",
                            fontSize = 12.sp,
                            color = Color(0xFF7F1D1D)
                        )
                        Text(
                            text = "فترة الاحتفاظ المتبقية: ${AgroFormatter.formatRemainingRetention(invoice.cancelledAt)} (سيتم حذفها تلقائياً بعد مرور 14 يوماً)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            // Customer & Invoice Metadata Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("العميل / المشتري:", fontSize = 11.sp, color = Color.Gray)
                            Text(
                                text = invoice.customerSnapshot.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                            if (invoice.customerSnapshot.phone.isNotBlank()) {
                                Text(
                                    text = "الهاتف: ${invoice.customerSnapshot.phone}",
                                    fontSize = 12.sp,
                                    color = Color.DarkGray
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("تاريخ الإصدار:", fontSize = 11.sp, color = Color.Gray)
                            Text(
                                text = invoice.date,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = AgroMintSoft,
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = "${invoice.saleTypeLabelAr()} • ${invoice.sourceLabelAr()}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AgroDarkGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Items Table Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { itemsExpanded = !itemsExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تفاصيل الأصناف المباعة (${invoice.items.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "عرض",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = if (itemsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (itemsExpanded) "إخفاء الأصناف" else "عرض الأصناف",
                                tint = AgroDarkGreen
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (itemsExpanded) {
                        invoice.items.forEachIndexed { idx, item ->
                            val (nameOnly, sizePart) = extractLineItemNameAndSize(item.productName, item.sizeLabel)
                            val subText = buildString {
                                append("${AgroFormatter.formatQuantity(item.quantity)} × ${AgroFormatter.formatMoney(item.unitPrice)} $currencyLabel")
                                if (sizePart.isNotBlank()) {
                                    append(" • ")
                                    append(sizePart)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = nameOnly,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.Black,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = subText,
                                        fontSize = 10.sp,
                                        color = Color.Gray,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "${AgroFormatter.formatMoney(item.lineTotal)} $currencyLabel",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AgroDarkGreen
                                )
                            }
                            if (idx < invoice.items.size - 1) {
                                Divider(color = Color(0xFFF1F5F9))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Divider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    // Totals breakdown
                    InvoiceDetailRow("إجمالي الفاتورة:", "${AgroFormatter.formatMoney(invoice.total)} $currencyLabel", isBold = true)
                    if (returnsTotal > 0.0) {
                        InvoiceDetailRow("المرتجعات:", "${AgroFormatter.formatMoney(returnsTotal)} $currencyLabel", color = Color(0xFF15803D))
                    }
                    InvoiceDetailRow("طريقة السداد:", invoice.paymentMethodLabelAr())
                }
            }

            // Sales Returns Section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoice_returns_section"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "المرتجعات (${invoiceReturns.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "${AgroFormatter.formatMoney(returnsTotal)} $currencyLabel",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF15803D)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (invoiceReturns.isEmpty()) {
                        Text(
                            text = "لا توجد مرتجعات مسجلة على هذه الفاتورة",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    } else {
                        invoiceReturns.forEachIndexed { rIdx, ret ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "مرتجع بتاريخ ${ret.date}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.Black
                                    )
                                    Text(
                                        text = "عدد الأصناف: ${ret.items.size}",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                                Text(
                                    text = "${AgroFormatter.formatMoney(ret.total)} $currencyLabel",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF15803D)
                                )
                            }
                            if (rIdx < invoiceReturns.size - 1) {
                                Divider(color = Color(0xFFF1F5F9))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Divider(color = Color(0xFFE2E8F0))
                        Spacer(modifier = Modifier.height(6.dp))
                        InvoiceDetailRow(
                            label = "إجمالي المرتجعات:",
                            value = "${AgroFormatter.formatMoney(returnsTotal)} $currencyLabel",
                            color = Color(0xFF15803D),
                            isBold = true
                        )
                    }
                }
            }

            // Action Buttons
            if (!isCancelled) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f).height(46.dp).testTag("edit_invoice_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تعديل الفاتورة", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { showCancelDialog = true },
                        modifier = Modifier.weight(1f).height(46.dp).testTag("cancel_invoice_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إلغاء الفاتورة", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { showMoveToTrashDialog = true },
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("move_cancelled_invoice_to_trash_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("نقل إلى سلة المهملات", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Notice dialog when trying to delete active invoice directly
    if (showActiveDeleteNoticeDialog) {
        AlertDialog(
            onDismissRequest = { showActiveDeleteNoticeDialog = false },
            title = {
                Text("لا يمكن حذف الفاتورة النشطة مباشرة", fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
            },
            text = {
                Text(
                    text = "الفواتير النشطة مرتبطة بحساب العميل والمخزون وحركات السداد. لحذف الفاتورة يجب إلغاؤها أولاً لضبط كميات المخزن وتحويل أي مبالغ مسددة إلى رصيد دائن على الحساب، ومن ثم يمكن نقلها لسلة المهملات.",
                    fontSize = 13.sp,
                    color = Color.DarkGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showActiveDeleteNoticeDialog = false
                        showCancelDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("proceed_to_cancel_invoice_btn")
                ) {
                    Text("بدء إلغاء الفاتورة", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showActiveDeleteNoticeDialog = false }) {
                    Text("إغلاق", color = Color.Gray)
                }
            }
        )
    }

    // Move cancelled invoice to trash dialog
    if (showMoveToTrashDialog) {
        AlertDialog(
            onDismissRequest = { showMoveToTrashDialog = false },
            title = {
                Text("نقل الفاتورة إلى سلة المهملات", fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
            },
            text = {
                Text(
                    text = "هل أنت متأكد من نقل الفاتورة الملغاة (${invoice.internalNumber}) إلى سلة المهملات؟ سيتم حفظ نسخة كاملة بأصنافها وعميلها وروابط دفعاتها في السلة واستبعادها من قائمة الفواتير الملغاة دون أي تأثير على المخزون أو الأرصدة.",
                    fontSize = 13.sp,
                    color = Color.DarkGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMoveToTrashDialog = false
                        onMoveToTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                    modifier = Modifier.testTag("confirm_move_invoice_to_trash_btn")
                ) {
                    Text("نعم، نقل إلى السلة", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMoveToTrashDialog = false }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    // Cancel confirmation dialog
    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = {
                Text("تأكيد إلغاء الفاتورة", fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "عند إلغاء الفاتورة (${invoice.internalNumber}):\n• سيتم إعادة الكميات المباعة إلى رصيد المخزن (إذا كان المصدر مخزن).\n• المدفوعات المسددة لن تلغى بل تتحول إلى (دفعة على الحساب) لصالح العميل كرصيد دائن حقيقي.\n• تُحفظ الفاتورة في 'الفواتير الملغاة' لمدة 14 يوماً بنظامية.\n• توثيق العملية في سجل العمليات الدائم.",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("سبب الإلغاء (اختياري)") },
                        modifier = Modifier.fillMaxWidth().testTag("cancel_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelInvoice(cancelReason.trim())
                        showCancelDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("confirm_cancel_invoice_button")
                ) {
                    Text("نعم، إلغاء الفاتورة", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("رجوع", color = Color.Gray)
                }
            }
        )
    }

    // Add Payment dialog
    if (showPaymentDialog) {
        AddPaymentDialog(
            invoice = invoice,
            currencyLabel = currencyLabel,
            onDismiss = { showPaymentDialog = false },
            onConfirm = { amount, date, method ->
                onAddPayment(amount, date, method)
                showPaymentDialog = false
            }
        )
    }
}

@Composable
fun InvoiceDetailRow(
    label: String,
    value: String,
    color: Color = Color.Black,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = Color.Gray)
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = color
        )
    }
}

@Composable
fun AddPaymentDialog(
    invoice: Invoice,
    currencyLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, date: String, methodNote: String) -> Unit
) {
    var amountStr by remember { mutableStateOf(invoice.remaining.toString()) }
    var dateStr by remember { mutableStateOf(AgroFormatter.currentDateString()) }
    var methodNote by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("تسجيل دفعة سداد جديدة", fontWeight = FontWeight.Bold, color = AgroDarkGreen)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                errorMsg?.let { Text(it, color = Color.Red, fontSize = 12.sp) }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "المبلغ المتبقي على الفاتورة: ${AgroFormatter.formatMoney(invoice.remaining)} $currencyLabel",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFFDC2626)
                        )
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it; errorMsg = null },
                    label = { Text("مبلغ الدفعة ($currencyLabel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_payment_amount_input")
                )

                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("تاريخ السداد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_payment_date_input")
                )

                OutlinedTextField(
                    value = methodNote,
                    onValueChange = { methodNote = it },
                    label = { Text("طريقة الاستلام / ملاحظات (مثل: كاش، تحويل بنكي)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("add_payment_method_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    if (amt == null || amt <= 0) {
                        errorMsg = "يرجى إدخال مبلغ صحيح أكبر من الصفر"
                        return@Button
                    }
                    if (amt > invoice.remaining) {
                        errorMsg = "المبلغ المدخل أكبر من المتبقي على الفاتورة (${AgroFormatter.formatMoney(invoice.remaining)})"
                        return@Button
                    }
                    onConfirm(amt, dateStr.trim(), methodNote.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                modifier = Modifier.testTag("confirm_save_payment_btn")
            ) {
                Text("تسجيل الدفعة", color = Color.White)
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
private fun PooledAccountPaymentPartCard(
    part: AllocatedPaymentPart,
    currencyLabel: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pooled_payment_part_${part.payment.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFFE0F2FE)
                ) {
                    Text(
                        text = "على الحساب",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0369A1),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = "دفعة على الحساب موزعة على هذه الفاتورة",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "دفعة بتاريخ ${part.payment.effectiveDate()}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.DarkGray
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "المبلغ: ${AgroFormatter.formatMoney(part.amount)} $currencyLabel - الطريقة: ${part.payment.methodLabelAr()}",
                fontSize = 12.sp,
                color = AgroForestGreen,
                fontWeight = FontWeight.Medium
            )
            if (part.amount < part.payment.amount - 0.005) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "من دفعة أصلية ${AgroFormatter.formatMoney(part.payment.amount)} $currencyLabel",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "لتعديلها افتح حساب العميل",
                fontSize = 11.sp,
                color = Color.Gray
            )
        }
    }
}

private fun extractLineItemNameAndSize(productName: String, sizeLabel: String): Pair<String, String> {
    val cleanSize = sizeLabel
        .replace("\u2067", "")
        .replace("\u2068", "")
        .replace("\u2069", "")
        .trim()
    val sizeMatch = Regex("""^([\d.]+)\s*(.*)$""").find(cleanSize)
    val num = sizeMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val unit = sizeMatch?.groupValues?.getOrNull(2)?.trim() ?: ""

    val cleanName = productName
        .replace("\u2067", "")
        .replace("\u2068", "")
        .replace("\u2069", "")
        .trim()

    var cur = cleanName
    while (true) {
        val next = ProductVariant.deriveBaseName(cur).trim()
        if (next == cur || next.isEmpty()) break
        cur = next
    }
    val base = cur.trimEnd('-', '–', '—', '_', ' ').trim()
    val nameOnly = AgroFormatter.formatBaseName(base.ifBlank { cleanName })

    val sizePart = if (num != null && num > 0.0 && unit.isNotBlank()) {
        AgroFormatter.displaySizePart(num, unit)
    } else if (cleanSize.isNotEmpty()) {
        cleanSize
    } else {
        ""
    }
    return Pair(nameOnly, sizePart)
}
