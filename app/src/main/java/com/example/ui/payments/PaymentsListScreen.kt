package com.example.ui.payments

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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.CompactProductSearchField
import com.example.ui.common.SegmentOptionItem
import com.example.data.model.PaymentRecord
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsListScreen(
    payments: List<PaymentRecord>,
    currencyLabel: String,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("") }
    var selectedKindFilter by remember { mutableStateOf<String?>(null) } // "initial" | "later" | null

    val validPayments = payments.filter { !it.voided }

    val filteredList = validPayments.filter { pay ->
        val matchesSearch = pay.customerNameSnapshot.contains(searchQuery, ignoreCase = true) ||
                pay.invoiceInternalNumberSnapshot.contains(searchQuery, ignoreCase = true) ||
                pay.methodNote.contains(searchQuery, ignoreCase = true)
        val matchesDate = dateFilter.isBlank() || pay.date.contains(dateFilter.trim())
        val matchesKind = selectedKindFilter == null || pay.kind == selectedKindFilter

        matchesSearch && matchesDate && matchesKind
    }

    val totalPaidSum = filteredList.sumOf { it.amount }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("سجل المدفوعات والتحصيلات", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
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
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Total collections banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("إجمالي المتحصلات النشطة:", fontSize = 11.sp, color = Color.Gray)
                        Text(
                            text = "${AgroFormatter.formatMoney(totalPaidSum)} $currencyLabel",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroForestGreen
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AgroMintSoft
                    ) {
                        Text(
                            text = "${filteredList.size} عملية سداد",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Search row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactProductSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    focusRequester = remember { FocusRequester() },
                    placeholder = "بحث برقم الفاتورة أو العميل...",
                    testTag = "payments_search_input",
                    modifier = Modifier.weight(1.5f)
                )

                OutlinedTextField(
                    value = dateFilter,
                    onValueChange = { dateFilter = it },
                    modifier = Modifier.weight(1f).testTag("payments_date_input"),
                    placeholder = { Text("التاريخ", fontSize = 12.5.sp) },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = AgroEmerald) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Filter segmented row: الكل | دفعات أولى | سداد لاحق
            val paymentKindItems = listOf(
                SegmentOptionItem(
                    value = "all",
                    label = "الكل",
                    testTag = "payment_kind_all"
                ),
                SegmentOptionItem(
                    value = "initial",
                    label = "دفعات أولى",
                    testTag = "payment_kind_initial"
                ),
                SegmentOptionItem(
                    value = "later",
                    label = "سداد لاحق",
                    testTag = "payment_kind_later"
                )
            )

            AgroSegmentedControl(
                items = paymentKindItems,
                selectedValue = selectedKindFilter ?: "all",
                onItemSelected = { selected ->
                    selectedKindFilter = if (selected == "all") null else selected
                },
                layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                minBoxWidth = 85.dp,
                minHeight = 32.dp,
                fontSize = 11.sp,
                gap = 4.dp,
                cornerRadius = 6.dp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "قائمة المدفوعات (${filteredList.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Payments, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(54.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("لا توجد مدفوعات مسجلة", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList, key = { it.id }) { pay ->
                        PaymentRecordCard(payment = pay, currencyLabel = currencyLabel)
                    }
                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentRecordCard(payment: PaymentRecord, currencyLabel: String) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("payment_row_${payment.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = payment.customerNameSnapshot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = AgroDarkGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = payment.invoiceInternalNumberSnapshot,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.DarkGray,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${payment.date} • ${payment.kindLabelAr()}",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
                if (payment.methodNote.isNotBlank()) {
                    Text(
                        text = payment.methodNote,
                        fontSize = 12.sp,
                        color = Color.DarkGray,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFDCFCE7)
            ) {
                Text(
                    text = "+${AgroFormatter.formatMoney(payment.amount)} $currencyLabel",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroForestGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
