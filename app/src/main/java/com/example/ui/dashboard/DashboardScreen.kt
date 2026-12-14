package com.example.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.model.StockStatus
import com.example.data.model.UserSettings
import com.example.data.util.AgroFormatter
import com.example.ui.common.StockBadge
import com.example.ui.common.CompactProductSearchField
import com.example.ui.invoices.ExistingCustomerRow
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.StockLow

@Composable
fun DashboardScreen(
    settings: UserSettings,
    products: List<ProductVariant>,
    customers: List<Customer> = emptyList(),
    invoices: List<Invoice> = emptyList(),
    payments: List<PaymentRecord> = emptyList(),
    refunds: List<RefundRecord> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    totalSales: Double = 0.0,
    totalPayments: Double = 0.0,
    totalDebts: Double = 0.0,
    experimentsCount: Int = 0,
    onNavigateToProducts: () -> Unit,
    onNavigateToWarehouse: () -> Unit,
    onNavigateToInvoices: () -> Unit = {},
    onNavigateToPayments: () -> Unit = {},
    onNavigateToReports: () -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onNewIncoming: () -> Unit,
    onNewOutgoing: () -> Unit,
    onNewSale: () -> Unit = {},
    onAddCustomer: () -> Unit = {},
    onNavigateToMovements: () -> Unit = {},
    onCollectPayment: () -> Unit = {},
    onNavigateToVisits: () -> Unit = {},
    onCustomerSelectedForRefund: (Customer) -> Unit = {},
    onProductClick: (ProductVariant) -> Unit
) {
    val activeProducts = remember(products) { products.filter { it.mergedInto.isNullOrBlank() } }
    val totalVariants = activeProducts.size
    var showRefundCustomerPicker by remember { mutableStateOf(false) }

    val lowStockList = remember(activeProducts) {
        activeProducts.filter { it.stockStatus() != StockStatus.IN_STOCK }
            .sortedBy { if (it.stockStatus() == StockStatus.OUT_OF_STOCK) 0 else 1 }
    }
    var isExpanded by remember { mutableStateOf(false) }
    val displayedLowStock = if (isExpanded) lowStockList else lowStockList.take(3)

    // Customer Picker Dialog for Refund flow
    if (showRefundCustomerPicker) {
        var refundSearchQuery by remember { mutableStateOf("") }
        val refundSearchFocusRequester = remember { FocusRequester() }

        val customerBalances = remember(customers, invoices, payments, refunds, salesReturns) {
            customers.associate { c ->
                c.id to AgroFormatter.customerBalance(c, customers, invoices, payments, refunds, salesReturns)
            }
        }

        val filteredCustomers = remember(customers, refundSearchQuery) {
            val q = refundSearchQuery.trim()
            customers.filter { !it.isDeleted }
                .filter { cust ->
                    if (q.isEmpty()) true
                    else cust.name.contains(q, ignoreCase = true) ||
                            cust.phone.contains(q, ignoreCase = true) ||
                            cust.address.contains(q, ignoreCase = true)
                }
                .sortedBy { it.name }
        }

        AlertDialog(
            onDismissRequest = { showRefundCustomerPicker = false },
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("refund_customer_picker_dialog"),
            shape = RoundedCornerShape(16.dp),
            containerColor = Color.White,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AssignmentReturn,
                            contentDescription = null,
                            tint = Color(0xFFE65100),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "اختيار عميل للمرتجع",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }
                    IconButton(
                        onClick = { showRefundCustomerPicker = false },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "إغلاق",
                            tint = Color.Gray
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    CompactProductSearchField(
                        query = refundSearchQuery,
                        onQueryChange = { refundSearchQuery = it },
                        focusRequester = refundSearchFocusRequester,
                        placeholder = "ابحث عن عميل",
                        testTag = "refund_customer_search_input",
                        modifier = Modifier.testTag("refund_customer_search_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "العملاء (${filteredCustomers.size}) - اضغط على العميل لفتح حسابه وإجراء المرتجع:",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    if (filteredCustomers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (refundSearchQuery.isNotBlank()) "لا توجد نتائج مطابقة للبحث" else "لا يوجد عملاء مسجلين",
                                color = Color.Gray,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredCustomers, key = { it.id }) { cust ->
                                val balance = customerBalances[cust.id] ?: 0.0
                                ExistingCustomerRow(
                                    customer = cust,
                                    balance = balance,
                                    currencyLabel = settings.currencyLabel,
                                    onClick = {
                                        showRefundCustomerPicker = false
                                        onCustomerSelectedForRefund(cust)
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showRefundCustomerPicker = false },
                    modifier = Modifier.testTag("refund_dialog_dismiss_btn")
                ) {
                    Text("إلغاء", color = Color.Gray, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Quick Actions Row 1: وارد جديد, بيع جديد
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "وارد جديد",
                    description = "إضافة منتجات للمخزن",
                    icon = Icons.Default.Download,
                    bgColor = Color(0xFFE4F2EA),
                    accentColor = Color(0xFF15803D),
                    testTag = "quick_action_incoming",
                    onClick = onNewIncoming
                )
                QuickActionCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "بيع وإضافة عميل",
                    description = "عملية بيع جديدة أو تسجيل عميل",
                    titleSize = 10.5.sp,
                    descSize = 10.sp,
                    icon = Icons.Default.ShoppingCart,
                    bgColor = Color(0xFFE5EFFA),
                    accentColor = Color(0xFF1D4ED8),
                    testTag = "quick_action_sale",
                    onClick = onNewSale
                )
            }
        }

        // Quick Actions Row 2: صادر جديد, حركة المخزون
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "صادر جديد",
                    description = "تسجيل حركة خروج",
                    icon = Icons.Default.Upload,
                    bgColor = Color(0xFFFDF0DC),
                    accentColor = Color(0xFFD97706),
                    testTag = "quick_action_outgoing",
                    onClick = onNewOutgoing
                )
                QuickActionCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "حركة المخزون",
                    description = "مراجعة كل الحركات",
                    icon = Icons.Default.Sync,
                    bgColor = Color(0xFFFBE9EA),
                    accentColor = Color(0xFFDC2626),
                    testTag = "quick_action_movements",
                    onClick = onNavigateToMovements
                )
            }
        }

        // Quick Actions Row 3: الفواتير والعملاء, مرتجع
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "الفواتير والعملاء",
                    description = "فواتير ودفعات العملاء",
                    icon = Icons.Default.Receipt,
                    bgColor = Color(0xFFE0F2F1),
                    accentColor = Color(0xFF0F766E),
                    testTag = "quick_action_invoices",
                    onClick = onNavigateToInvoices
                )
                QuickActionCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "مرتجع",
                    description = "تسجيل مرتجع",
                    icon = Icons.Default.AssignmentReturn,
                    bgColor = Color(0xFFFFF3E0),
                    accentColor = Color(0xFFBE185D),
                    testTag = "quick_action_return",
                    onClick = {
                        showRefundCustomerPicker = true
                    }
                )
            }
        }

        // Quick Actions Row 4: الزيارات
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "الزيارات",
                    description = "تسجيل ومتابعة زيارات العملاء",
                    icon = Icons.Default.Place,
                    bgColor = Color(0xFFE3F2FD),
                    accentColor = Color(0xFF0369A1),
                    testTag = "quick_action_visits",
                    onClick = onNavigateToVisits
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        // 3. KPI CARDS: smaller height ~80dp, 2 per row
        item {
            Text(
                text = "مؤشرات المستودع والنشاط",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // KPI Row 1: عدد الأصناف, عدد التجارب
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToProducts() }
                        .testTag("stat_card_variants"),
                    title = "عدد الأصناف",
                    value = "$totalVariants صنف",
                    icon = Icons.Default.Category,
                    tintColor = AgroForestGreen
                )

                StatCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToExperiments() }
                        .testTag("stat_card_experiments"),
                    title = "عدد التجارب",
                    value = "$experimentsCount تجربة",
                    icon = Icons.Default.Science,
                    tintColor = Color(0xFF7C3AED)
                )
            }
        }

        // KPI Row 2: إجمالي المبيعات, إجمالي المدفوعات
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToInvoices() }
                        .testTag("stat_card_sales"),
                    title = "إجمالي المبيعات",
                    value = "${AgroFormatter.formatMoney(totalSales)} ${settings.currencyLabel}",
                    icon = Icons.Default.PointOfSale,
                    tintColor = Color(0xFF0284C7)
                )

                StatCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToPayments() }
                        .testTag("stat_card_payments"),
                    title = "إجمالي المدفوعات",
                    value = "${AgroFormatter.formatMoney(totalPayments)} ${settings.currencyLabel}",
                    icon = Icons.Default.Payments,
                    tintColor = Color(0xFF0D9488)
                )
            }
        }

        // KPI Row 3: إجمالي المديونيات
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToReports() }
                        .testTag("stat_card_debts"),
                    title = "إجمالي المديونيات",
                    value = "${AgroFormatter.formatMoney(totalDebts)} ${settings.currencyLabel}",
                    icon = Icons.Default.AccountBalanceWallet,
                    tintColor = Color(0xFFEA580C)
                )

                Spacer(modifier = Modifier.weight(1f))
            }
        }

        // 4. LOW-STOCK LIST: Sorted out_of_stock first, take 3 default, expand toggle, compact 56dp rows
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "أصناف منخفضة المخزون (${lowStockList.size})",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (lowStockList.isNotEmpty()) StockLow else AgroDarkGreen
                )

                if (lowStockList.size > 3) {
                    TextButton(
                        onClick = { isExpanded = !isExpanded },
                        modifier = Modifier.testTag("dashboard_toggle_low_stock")
                    ) {
                        Text(
                            text = if (isExpanded) "عرض أقل" else "عرض الكل (${lowStockList.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }
                }
            }
        }

        if (lowStockList.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = AgroEmerald,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "لا توجد أي نواقص أو أصناف منخفضة المخزون حالياً",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else {
            items(displayedLowStock, key = { it.id }) { variant ->
                val displayName = AgroFormatter.displayVariantLabel(variant).ifBlank { variant.displayName() }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable { onProductClick(variant) }
                        .testTag("dashboard_low_stock_item_${variant.id}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = displayName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = AgroDarkGreen,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "الرصيد: ${AgroFormatter.formatQuantity(variant.quantity)} | الحد: ${AgroFormatter.formatQuantity(variant.minStock)}",
                                fontSize = 11.sp,
                                color = Color.Gray,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StockBadge(status = variant.stockStatus())
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun QuickActionCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    titleSize: TextUnit = 14.sp,
    descSize: TextUnit = 11.sp,
    icon: ImageVector,
    @Suppress("UNUSED_PARAMETER") bgColor: Color,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val darkenedTitleColor = lerp(accentColor, Color.Black, 0.25f)
    Card(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(accentColor.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = accentColor
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = titleSize,
                        fontWeight = FontWeight.Bold,
                        color = darkenedTitleColor,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = description,
                        fontSize = descSize,
                        color = Color(0xFF475569),
                        maxLines = 2,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: ImageVector,
    tintColor: Color
) {
    Card(
        modifier = modifier.height(80.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                color = tintColor.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tintColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen,
                    maxLines = 1
                )
            }
        }
    }
}
