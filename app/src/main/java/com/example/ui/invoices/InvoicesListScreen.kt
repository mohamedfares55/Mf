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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.InvoiceAllocationResult
import com.example.data.model.PaymentRecord
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.SegmentOptionItem
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicesListScreen(
    invoices: List<Invoice>,
    payments: List<PaymentRecord> = emptyList(),
    customers: List<Customer> = emptyList(),
    currencyLabel: String,
    onInvoiceClick: (Invoice) -> Unit,
    onNewInvoice: () -> Unit,
    onBack: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    onCollectPayment: (Customer) -> Unit = {},
    onRefundRequest: (Customer) -> Unit = {},
    onExportPrint: () -> Unit = {},
    onExportImage: () -> Unit = {},
    onExportFile: () -> Unit = {},
    refunds: List<RefundRecord> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    onCustomerClick: (Customer) -> Unit = {}
) {
    var selectedSaleTypeFilter by remember { mutableStateOf<String?>(null) } // "customer" | "farmer" | null
    var selectedSourceFilter by remember { mutableStateOf<String?>(null) } // "warehouse" | "factory" | null
    var selectedStatusFilter by remember { mutableStateOf<String?>("active") } // "active" | "cancelled" | null
    var selectedPaymentStatusFilter by remember { mutableStateOf<String?>(null) } // "paid" | "partial" | "unpaid" | null
    var dateFilter by remember { mutableStateOf("") }
    var pickerMode by remember { mutableStateOf<String?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }

    val allocations = remember(invoices, payments, customers, salesReturns) {
        AgroFormatter.invoiceAllocations(invoices, payments, customers, salesReturns)
    }

    val filteredInvoices = invoices.filter { inv ->
        val matchesSaleType = selectedSaleTypeFilter == null || inv.saleType == selectedSaleTypeFilter
        val matchesSource = selectedSourceFilter == null || inv.source == selectedSourceFilter
        val matchesStatus = selectedStatusFilter == null || inv.status == selectedStatusFilter
        val matchesDate = dateFilter.isBlank() || inv.date.contains(dateFilter.trim())

        val currentStatus = AgroFormatter.effectiveStatus(inv, allocations)
        val matchesPaymentStatus = selectedPaymentStatusFilter == null || currentStatus == selectedPaymentStatusFilter

        matchesSaleType && matchesSource && matchesStatus && matchesDate && matchesPaymentStatus
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الفواتير والتحصيل", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AgroDarkGreen)
            )
        },
        floatingActionButton = {
            SmallFloatingActionButton(
                onClick = onNewInvoice,
                containerColor = AgroDarkGreen,
                contentColor = Color.White,
                modifier = Modifier.testTag("invoices_new_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "فاتورة جديدة")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(3.dp))



            Text(
                text = "الفواتير (${filteredInvoices.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen,
                modifier = Modifier.padding(vertical = 2.dp)
            )

            if (filteredInvoices.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Receipt, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(54.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("لا توجد فواتير مطابقة لخيارات الفلترة", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredInvoices, key = { it.id }) { invoice ->
                        InvoiceItemCard(
                            invoice = invoice,
                            currencyLabel = currencyLabel,
                            dynamicPaid = AgroFormatter.effectivePaid(invoice, allocations),
                            dynamicRemaining = AgroFormatter.effectiveRemaining(invoice, allocations),
                            dynamicStatus = AgroFormatter.effectiveStatus(invoice, allocations),
                            onClick = { onInvoiceClick(invoice) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InvSummaryStat(modifier: Modifier = Modifier, title: String, value: String, valueColor: Color) {
    Column(modifier = modifier.background(Color(0xFFF6F8F6), RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 4.dp)) {
        Text(title, fontSize = 9.5.sp, color = Color(0xFF6B7D70), maxLines = 1)
        Text(value, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
    }
}
