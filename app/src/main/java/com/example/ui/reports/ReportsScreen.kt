package com.example.ui.reports

import android.widget.Toast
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Customer
import com.example.data.model.Experiment
import com.example.data.model.Invoice
import com.example.data.model.OutgoingVoucher
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RawIncoming
import com.example.data.model.RawMaterial
import com.example.data.model.SalesReturn
import com.example.data.model.StockMovement
import com.example.data.model.StocktakeRecord
import com.example.data.model.Supplier
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

enum class ReportCategory(val title: String) {
    SALES("المبيعات العامة"),
    CUSTOMER_SALES("مبيعات العملاء"),
    FARMER_SALES("مبيعات المزارعين"),
    WAREHOUSE_SALES("مبيعات من المخزن"),
    FACTORY_SALES("مبيعات من المصنع"),
    INVENTORY("أرصدة المخزون"),
    INCOMING("سجل الوارد"),
    OUTGOING("سجل الصادر"),
    PAYMENTS("المدفوعات والتحصيلات"),
    CUSTOMER_DEBTS("مديونيات العملاء"),
    CUSTOMER_ACCOUNT_STATEMENT("كشف حساب عميل"),
    CANCELLED_INVOICES("الفواتير الملغاة"),
    MOVEMENTS("حركات المخزن الشاملة"),
    STOCKTAKING("الجرد الفعلي"),
    EXPERIMENTS("التجارب الحقلية")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    invoices: List<Invoice>,
    products: List<ProductVariant>,
    customers: List<Customer>,
    payments: List<PaymentRecord>,
    movements: List<StockMovement>,
    stocktakes: List<StocktakeRecord>,
    experiments: List<Experiment> = emptyList(),
    rawMaterials: List<RawMaterial> = emptyList(),
    suppliers: List<Supplier> = emptyList(),
    rawIncoming: List<RawIncoming> = emptyList(),
    outgoingVouchers: List<OutgoingVoucher> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    settings: UserSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    var selectedCategory by remember { mutableStateOf(ReportCategory.SALES) }

    // Global Filter Bar states
    var startDateFilter by remember { mutableStateOf("") }
    var endDateFilter by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var selectedProduct by remember { mutableStateOf<ProductVariant?>(null) }
    var selectedPackageSize by remember { mutableStateOf<String?>(null) }
    var selectedSaleType by remember { mutableStateOf<String?>(null) } // null, "customer", "farmer"
    var selectedSource by remember { mutableStateOf<String?>(null) } // null, "warehouse", "factory"
    var selectedPaymentMethod by remember { mutableStateOf<String?>(null) } // null, "cash", "credit", "down_payment"

    var showAdvancedFilters by remember { mutableStateOf(false) }

    var custDropdownExpanded by remember { mutableStateOf(false) }
    var prodDropdownExpanded by remember { mutableStateOf(false) }
    var sizeDropdownExpanded by remember { mutableStateOf(false) }
    var saleTypeDropdownExpanded by remember { mutableStateOf(false) }
    var sourceDropdownExpanded by remember { mutableStateOf(false) }
    var paymentMethodDropdownExpanded by remember { mutableStateOf(false) }

    // All available package sizes
    val allPackageSizes = remember(settings.packageSizes, products) {
        val fromSettings = settings.parsedPackageSizes().map { it.label() }
        val fromProducts = products.map { it.sizeLabel() }
        (fromSettings + fromProducts).distinct().filter { it.isNotBlank() }
    }

    // Compute report table data based on selected category & filters
    val reportData = remember(
        selectedCategory, startDateFilter, endDateFilter,
        selectedCustomer, selectedProduct, selectedPackageSize,
        selectedSaleType, selectedSource, selectedPaymentMethod,
        invoices, products, customers, payments, movements, stocktakes, experiments, salesReturns
    ) {
        buildReportDataSet(
            category = selectedCategory,
            startDate = startDateFilter.trim(),
            endDate = endDateFilter.trim(),
            customer = selectedCustomer,
            product = selectedProduct,
            packageSize = selectedPackageSize,
            saleTypeFilter = selectedSaleType,
            sourceFilter = selectedSource,
            paymentMethodFilter = selectedPaymentMethod,
            invoices = invoices,
            products = products,
            customers = customers,
            payments = payments,
            movements = movements,
            stocktakes = stocktakes,
            experiments = experiments,
            salesReturns = salesReturns,
            currencyLabel = if (settings.currencyLabel.isNotBlank()) settings.currencyLabel else "جنيه"
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("التقارير وتصدير Excel", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                actions = {
                    // Print A4 Report
                    IconButton(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildReportHtml(
                                reportTitle = selectedCategory.title,
                                filterSummary = reportData.filtersSummary,
                                headers = reportData.headers,
                                rows = reportData.rows,
                                totalsSummary = reportData.totalsSummary,
                                settings = settings
                            )
                            AgroExportAndPrintHelper.printHtml(context, html, "تقرير_${selectedCategory.title}")
                        },
                        modifier = Modifier.testTag("report_print_btn")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = "طباعة التقرير A4", tint = Color.White)
                    }

                    // Share Report HTML/PDF
                    IconButton(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildReportHtml(
                                reportTitle = selectedCategory.title,
                                filterSummary = reportData.filtersSummary,
                                headers = reportData.headers,
                                rows = reportData.rows,
                                totalsSummary = reportData.totalsSummary,
                                settings = settings
                            )
                            AgroExportAndPrintHelper.shareDocument(context, html, "تقرير_${selectedCategory.title}")
                        },
                        modifier = Modifier.testTag("report_share_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "مشاركة المستند", tint = Color.White)
                    }

                    // Excel Export (Current Report)
                    IconButton(
                        onClick = {
                            val uri = AgroExportAndPrintHelper.exportToExcelCsv(
                                context = context,
                                fileName = "تقرير_${selectedCategory.name}",
                                headers = reportData.headers,
                                rows = reportData.rows
                            )
                            AgroExportAndPrintHelper.shareExportedFile(context, uri, "تصدير ${selectedCategory.title} Excel")
                        },
                        modifier = Modifier.testTag("report_excel_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "تصدير التقرير الحالي Excel", tint = Color.White)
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
            Spacer(modifier = Modifier.height(8.dp))

            // Quick all-in-one workbook export banner button
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val uri = AgroExportAndPrintHelper.exportComprehensiveExcelWorkbook(
                            context = context,
                            products = products,
                            invoices = invoices,
                            customers = customers,
                            payments = payments,
                            movements = movements,
                            settings = settings,
                            experiments = experiments,
                            rawMaterials = rawMaterials,
                            suppliers = suppliers,
                            rawIncoming = rawIncoming,
                            outgoingVouchers = outgoingVouchers
                        )
                        AgroExportAndPrintHelper.shareExportedFile(context, uri, "تصدير شامل لكل البيانات Excel")
                    }
                    .testTag("export_all_excel_workbook_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                border = androidx.compose.foundation.BorderStroke(1.dp, AgroEmerald)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("تصدير شامل لجميع السجلات إلى Excel (.XLS RTL)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                            Text("8 صفحات RTL: الأصناف، المخزون، المبيعات، العملاء، المدفوعات، المديونيات، الوارد، الصادر", fontSize = 10.sp, color = Color.DarkGray)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Categories horizontal selector
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(ReportCategory.values()) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.title, fontSize = 12.sp, fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AgroDarkGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Comprehensive Filter Bar Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FilterList, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("شريط التصفية والفلترة", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                        }

                        TextButton(onClick = { showAdvancedFilters = !showAdvancedFilters }) {
                            Text(if (showAdvancedFilters) "إخفاء الفلاتر المتقدمة" else "فلاتر إضافية (النوع، المصدر، السداد)", fontSize = 11.sp, color = AgroForestGreen)
                        }
                    }

                    // Date range
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startDateFilter,
                            onValueChange = { startDateFilter = it },
                            label = { Text("من تاريخ (dd/MM/yyyy)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("filter_start_date"),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = endDateFilter,
                            onValueChange = { endDateFilter = it },
                            label = { Text("إلى تاريخ (dd/MM/yyyy)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("filter_end_date"),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }

                    // Customer & Product Filters row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Customer dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            ExposedDropdownMenuBox(
                                expanded = custDropdownExpanded,
                                onExpandedChange = { custDropdownExpanded = !custDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedCustomer?.name ?: "العميل: الكل",
                                    onValueChange = {},
                                    readOnly = true,
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = custDropdownExpanded) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth().testTag("filter_cust_select"),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = custDropdownExpanded,
                                    onDismissRequest = { custDropdownExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("جميع العملاء والمزارعين") },
                                        onClick = {
                                            selectedCustomer = null
                                            custDropdownExpanded = false
                                        }
                                    )
                                    customers.forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text(c.name) },
                                            onClick = {
                                                selectedCustomer = c
                                                custDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Product dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            ExposedDropdownMenuBox(
                                expanded = prodDropdownExpanded,
                                onExpandedChange = { prodDropdownExpanded = !prodDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedProduct?.displayName() ?: "الصنف: الكل",
                                    onValueChange = {},
                                    readOnly = true,
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = prodDropdownExpanded) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth().testTag("filter_prod_select"),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = prodDropdownExpanded,
                                    onDismissRequest = { prodDropdownExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("جميع الأصناف") },
                                        onClick = {
                                            selectedProduct = null
                                            prodDropdownExpanded = false
                                        }
                                    )
                                    products.forEach { p ->
                                        DropdownMenuItem(
                                            text = { Text(p.displayName()) },
                                            onClick = {
                                                selectedProduct = p
                                                prodDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Advanced filters row: Package Size, Sale Type, Source, Payment Method
                    if (showAdvancedFilters) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Package size dropdown
                            Box(modifier = Modifier.weight(1f)) {
                                ExposedDropdownMenuBox(
                                    expanded = sizeDropdownExpanded,
                                    onExpandedChange = { sizeDropdownExpanded = !sizeDropdownExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = selectedPackageSize ?: "الحجم: الكل",
                                        onValueChange = {},
                                        readOnly = true,
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sizeDropdownExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = sizeDropdownExpanded,
                                        onDismissRequest = { sizeDropdownExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("جميع الأحجام") },
                                            onClick = {
                                                selectedPackageSize = null
                                                sizeDropdownExpanded = false
                                            }
                                        )
                                        allPackageSizes.forEach { s ->
                                            DropdownMenuItem(
                                                text = { Text(s) },
                                                onClick = {
                                                    selectedPackageSize = s
                                                    sizeDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Payment method dropdown
                            Box(modifier = Modifier.weight(1f)) {
                                ExposedDropdownMenuBox(
                                    expanded = paymentMethodDropdownExpanded,
                                    onExpandedChange = { paymentMethodDropdownExpanded = !paymentMethodDropdownExpanded }
                                ) {
                                    val label = when (selectedPaymentMethod) {
                                        "cash" -> "كاش"
                                        "credit" -> "آجل"
                                        "down_payment" -> "دفع مقدم"
                                        else -> "السداد: الكل"
                                    }
                                    OutlinedTextField(
                                        value = label,
                                        onValueChange = {},
                                        readOnly = true,
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentMethodDropdownExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = paymentMethodDropdownExpanded,
                                        onDismissRequest = { paymentMethodDropdownExpanded = false }
                                    ) {
                                        DropdownMenuItem(text = { Text("جميع طرق السداد") }, onClick = { selectedPaymentMethod = null; paymentMethodDropdownExpanded = false })
                                        DropdownMenuItem(text = { Text("كاش") }, onClick = { selectedPaymentMethod = "cash"; paymentMethodDropdownExpanded = false })
                                        DropdownMenuItem(text = { Text("آجل") }, onClick = { selectedPaymentMethod = "credit"; paymentMethodDropdownExpanded = false })
                                        DropdownMenuItem(text = { Text("دفع مقدم") }, onClick = { selectedPaymentMethod = "down_payment"; paymentMethodDropdownExpanded = false })
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Sale type
                            Box(modifier = Modifier.weight(1f)) {
                                ExposedDropdownMenuBox(
                                    expanded = saleTypeDropdownExpanded,
                                    onExpandedChange = { saleTypeDropdownExpanded = !saleTypeDropdownExpanded }
                                ) {
                                    val label = when (selectedSaleType) {
                                        "customer" -> "مبيعات عملاء"
                                        "farmer" -> "مبيعات مزارعين"
                                        else -> "نوع البيع: الكل"
                                    }
                                    OutlinedTextField(
                                        value = label,
                                        onValueChange = {},
                                        readOnly = true,
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = saleTypeDropdownExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = saleTypeDropdownExpanded,
                                        onDismissRequest = { saleTypeDropdownExpanded = false }
                                    ) {
                                        DropdownMenuItem(text = { Text("جميع أنواع البيع") }, onClick = { selectedSaleType = null; saleTypeDropdownExpanded = false })
                                        DropdownMenuItem(text = { Text("مبيعات عملاء") }, onClick = { selectedSaleType = "customer"; saleTypeDropdownExpanded = false })
                                        DropdownMenuItem(text = { Text("مبيعات مزارعين") }, onClick = { selectedSaleType = "farmer"; saleTypeDropdownExpanded = false })
                                    }
                                }
                            }

                            // Source
                            Box(modifier = Modifier.weight(1f)) {
                                ExposedDropdownMenuBox(
                                    expanded = sourceDropdownExpanded,
                                    onExpandedChange = { sourceDropdownExpanded = !sourceDropdownExpanded }
                                ) {
                                    val label = when (selectedSource) {
                                        "warehouse" -> "من المخزن"
                                        "factory" -> "من المصنع"
                                        else -> "المصدر: الكل"
                                    }
                                    OutlinedTextField(
                                        value = label,
                                        onValueChange = {},
                                        readOnly = true,
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceDropdownExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = sourceDropdownExpanded,
                                        onDismissRequest = { sourceDropdownExpanded = false }
                                    ) {
                                        DropdownMenuItem(text = { Text("جميع المصادر") }, onClick = { selectedSource = null; sourceDropdownExpanded = false })
                                        DropdownMenuItem(text = { Text("من المخزن") }, onClick = { selectedSource = "warehouse"; sourceDropdownExpanded = false })
                                        DropdownMenuItem(text = { Text("من المصنع") }, onClick = { selectedSource = "factory"; sourceDropdownExpanded = false })
                                    }
                                }
                            }
                        }
                    }

                    // Reset Filters button if any filter is active
                    val hasActiveFilters = startDateFilter.isNotBlank() || endDateFilter.isNotBlank() ||
                            selectedCustomer != null || selectedProduct != null || selectedPackageSize != null ||
                            selectedSaleType != null || selectedSource != null || selectedPaymentMethod != null

                    if (hasActiveFilters) {
                        TextButton(
                            onClick = {
                                startDateFilter = ""
                                endDateFilter = ""
                                selectedCustomer = null
                                selectedProduct = null
                                selectedPackageSize = null
                                selectedSaleType = null
                                selectedSource = null
                                selectedPaymentMethod = null
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = null, tint = Color.Red, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إعادة تعيين جميع الفلاتر", color = Color.Red, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Totals and Results Count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedCategory.title} (${reportData.rows.size} سجل)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
                if (reportData.totalsSummary.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AgroMintSoft
                    ) {
                        Text(
                            text = reportData.totalsSummary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Report Table View
            if (reportData.rows.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("لا توجد بيانات مطابقة لمعايير الفلترة المحددة", color = Color.Gray, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(reportData.rows) { row ->
                        ReportRowCard(headers = reportData.headers, rowData = row)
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
fun ReportRowCard(headers: List<String>, rowData: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header: first column (often name or ID)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${headers.firstOrNull() ?: ""}: ${rowData.firstOrNull() ?: ""}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
                if (rowData.size > 1) {
                    Text(
                        text = rowData[1],
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Other fields in key-value pairs
            val remainingHeaders = headers.drop(2)
            val remainingData = rowData.drop(2)

            remainingHeaders.forEachIndexed { i, h ->
                if (i < remainingData.size) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "$h:", fontSize = 11.sp, color = Color.Gray)
                        Text(
                            text = remainingData[i],
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.DarkGray
                        )
                    }
                }
            }
        }
    }
}

data class ReportDataSet(
    val headers: List<String>,
    val rows: List<List<String>>,
    val totalsSummary: String,
    val filtersSummary: String
)

private fun buildReportDataSet(
    category: ReportCategory,
    startDate: String,
    endDate: String,
    customer: Customer?,
    product: ProductVariant?,
    packageSize: String?,
    saleTypeFilter: String?,
    sourceFilter: String?,
    paymentMethodFilter: String?,
    invoices: List<Invoice>,
    products: List<ProductVariant>,
    customers: List<Customer>,
    payments: List<PaymentRecord>,
    movements: List<StockMovement>,
    stocktakes: List<StocktakeRecord>,
    experiments: List<Experiment> = emptyList(),
    salesReturns: List<SalesReturn> = emptyList(),
    currencyLabel: String
): ReportDataSet {
    val filtersDesc = buildList {
        if (startDate.isNotBlank()) add("من: $startDate")
        if (endDate.isNotBlank()) add("إلى: $endDate")
        if (customer != null) add("العميل: ${customer.name}")
        if (product != null) add("الصنف: ${product.displayName()}")
        if (packageSize != null) add("الحجم: $packageSize")
        if (saleTypeFilter != null) add("النوع: ${if (saleTypeFilter == "customer") "عملاء" else "مزارعين"}")
        if (sourceFilter != null) add("المصدر: ${if (sourceFilter == "warehouse") "المخزن" else "المصنع"}")
        if (paymentMethodFilter != null) add("السداد: $paymentMethodFilter")
    }.joinToString(" • ")

    when (category) {
        ReportCategory.SALES, ReportCategory.CUSTOMER_SALES, ReportCategory.FARMER_SALES,
        ReportCategory.WAREHOUSE_SALES, ReportCategory.FACTORY_SALES -> {
            val filtered = invoices.filter { inv ->
                inv.isActive() &&
                        (category != ReportCategory.CUSTOMER_SALES || inv.saleType == "customer") &&
                        (category != ReportCategory.FARMER_SALES || inv.saleType == "farmer") &&
                        (category != ReportCategory.WAREHOUSE_SALES || inv.source == "warehouse") &&
                        (category != ReportCategory.FACTORY_SALES || inv.source == "factory") &&
                        (customer == null || inv.customerId == customer.id) &&
                        (startDate.isBlank() || inv.date >= startDate) &&
                        (endDate.isBlank() || inv.date <= endDate) &&
                        (product == null || inv.items.any { it.productId == product.id }) &&
                        (packageSize == null || inv.items.any { it.sizeLabel == packageSize }) &&
                        (saleTypeFilter == null || inv.saleType == saleTypeFilter) &&
                        (sourceFilter == null || inv.source == sourceFilter) &&
                        (paymentMethodFilter == null || inv.paymentMethod == paymentMethodFilter)
            }

            val totalSum = filtered.sumOf { it.total }
            val paidSum = filtered.sumOf { it.paidAmount }
            val remainingSum = filtered.sumOf { it.remaining }

            val headers = listOf("رقم الفاتورة", "التاريخ", "العميل", "النوع", "المصدر", "الإجمالي", "المدفوع", "المتبقي", "طريقة السداد")
            val rows = filtered.map { inv ->
                listOf(
                    inv.internalNumber,
                    inv.date,
                    inv.customerSnapshot.name,
                    inv.saleTypeLabelAr(),
                    inv.sourceLabelAr(),
                    "${AgroFormatter.formatMoney(inv.total)} $currencyLabel",
                    "${AgroFormatter.formatMoney(inv.paidAmount)} $currencyLabel",
                    "${AgroFormatter.formatMoney(inv.remaining)} $currencyLabel",
                    inv.paymentMethodLabelAr()
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "الإجمالي: ${AgroFormatter.formatMoney(totalSum)} | المتبقي: ${AgroFormatter.formatMoney(remainingSum)} $currencyLabel",
                filtersSummary = filtersDesc
            )
        }

        ReportCategory.INVENTORY -> {
            val filtered = products.filter { p ->
                (product == null || p.id == product.id) &&
                        (packageSize == null || p.sizeLabel() == packageSize)
            }
            val totalQty = filtered.sumOf { it.quantity }
            val totalValue = filtered.sumOf { it.quantity * it.customerPrice }
            val headers = listOf("الصنف", "الحجم", "التصنيف", "الرصيد بالمخزن", "الحد الأدنى", "الحالة", "سعر العميل", "سعر المزارع")
            val rows = filtered.map { p ->
                listOf(
                    p.name,
                    p.sizeLabel(),
                    p.category,
                    "${AgroFormatter.formatQuantity(p.quantity)} عبوة",
                    "${AgroFormatter.formatQuantity(p.minStock)} عبوة",
                    p.stockStatus().labelAr,
                    "${AgroFormatter.formatMoney(p.customerPrice)} $currencyLabel",
                    "${AgroFormatter.formatMoney(p.farmerPrice)} $currencyLabel"
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "الكميات: ${AgroFormatter.formatQuantity(totalQty)} عبوة | القيمة: ${AgroFormatter.formatMoney(totalValue)} $currencyLabel",
                filtersSummary = filtersDesc
            )
        }

        ReportCategory.INCOMING, ReportCategory.OUTGOING, ReportCategory.MOVEMENTS -> {
            val filtered = movements.filter { m ->
                (category != ReportCategory.INCOMING || m.type == "incoming") &&
                        (category != ReportCategory.OUTGOING || m.type == "outgoing") &&
                        (product == null || m.productId == product.id) &&
                        (packageSize == null || m.sizeLabel == packageSize) &&
                        (startDate.isBlank() || m.date >= startDate) &&
                        (endDate.isBlank() || m.date <= endDate)
            }
            val headers = listOf("الصنف", "التاريخ", "النوع", "الكمية", "قبل", "بعد", "الجهة/السبب", "ملاحظات")
            val rows = filtered.map { m ->
                listOf(
                    AgroFormatter.formatVariantLabelFromSnapshot(m.productName, m.sizeLabel),
                    m.date,
                    m.typeLabelAr(),
                    AgroFormatter.formatQuantity(m.quantityChange),
                    AgroFormatter.formatQuantity(m.quantityBefore),
                    AgroFormatter.formatQuantity(m.quantityAfter),
                    m.party,
                    m.notes
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "إجمالي الحركات: ${filtered.size} حركة",
                filtersSummary = filtersDesc
            )
        }

        ReportCategory.PAYMENTS -> {
            val filtered = payments.filter { p ->
                !p.isVoided() &&
                        (customer == null || p.customerId == customer.id) &&
                        (startDate.isBlank() || p.date >= startDate) &&
                        (endDate.isBlank() || p.date <= endDate)
            }
            val totalAmount = filtered.sumOf { it.amount }
            val headers = listOf("العميل", "التاريخ", "رقم الفاتورة", "المبلغ", "النوع", "ملاحظات السداد")
            val rows = filtered.map { p ->
                listOf(
                    p.customerNameSnapshot,
                    p.date,
                    p.invoiceInternalNumberSnapshot,
                    "${AgroFormatter.formatMoney(p.amount)} $currencyLabel",
                    p.kindLabelAr(),
                    p.methodNote
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "إجمالي المحصل: ${AgroFormatter.formatMoney(totalAmount)} $currencyLabel",
                filtersSummary = filtersDesc
            )
        }

        ReportCategory.CUSTOMER_DEBTS -> {
            val debtsMap = mutableMapOf<String, Triple<Customer, Double, Double>>()

            // Active customers
            customers.forEach { c ->
                val comp = AgroBusinessLogic.computeAccount(
                    customerId = c.id,
                    invoices = invoices,
                    payments = payments,
                    fromDate = startDate.trim().ifBlank { null },
                    toDate = endDate.trim().ifBlank { null },
                    salesReturns = salesReturns
                )
                val sales = comp.totalSales
                val debt = comp.currentBalance
                if (debt > 0 || customer?.id == c.id) {
                    debtsMap[c.id] = Triple(c, sales, debt)
                }
            }

            // Deleted customers who have historical invoices/payments and still owe a balance
            val activeCustIds = customers.map { it.id }.toSet()
            val orphanCustIds = (invoices.map { it.customerId } + payments.map { it.customerId })
                .filter { it.isNotBlank() && !activeCustIds.contains(it) }
                .distinct()

            orphanCustIds.forEach { cid ->
                val comp = AgroBusinessLogic.computeAccount(
                    customerId = cid,
                    invoices = invoices,
                    payments = payments,
                    fromDate = startDate.trim().ifBlank { null },
                    toDate = endDate.trim().ifBlank { null },
                    salesReturns = salesReturns
                )
                val sales = comp.totalSales
                val debt = comp.currentBalance
                if (debt > 0 || customer?.id == cid) {
                    val matchingInv = invoices.firstOrNull { it.customerId == cid }
                    val rawName = matchingInv?.customerSnapshot?.name?.ifBlank { null }
                        ?: payments.firstOrNull { it.customerId == cid }?.customerNameSnapshot?.ifBlank { null }
                        ?: "عميل غير مسجل"
                    val displayName = if (rawName.contains("(محذوف)")) rawName else "$rawName (محذوف)"
                    val snapPhone = matchingInv?.customerSnapshot?.phone ?: ""
                    val snapAddress = matchingInv?.customerSnapshot?.address ?: ""
                    val snapType = matchingInv?.customerSnapshot?.type ?: "عميل"
                    val placeholderCust = Customer(
                        id = cid,
                        name = displayName,
                        phone = snapPhone,
                        address = snapAddress,
                        type = snapType,
                        isDeleted = true
                    )
                    debtsMap[cid] = Triple(placeholderCust, sales, debt)
                }
            }

            val filteredList = debtsMap.values.filter { (c, _, _) ->
                customer == null || c.id == customer.id
            }

            val grandDebt = filteredList.sumOf { it.third }

            val headers = listOf("الاسم", "النوع", "الهاتف", "العنوان", "إجمالي المبيعات", "المديونية المتبقية")
            val rows = filteredList.map { (c, sales, debt) ->
                listOf(
                    c.name,
                    c.type,
                    c.phone,
                    c.address,
                    "${AgroFormatter.formatMoney(sales)} $currencyLabel",
                    "${AgroFormatter.formatMoney(debt)} $currencyLabel"
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "إجمالي المديونيات المستحقة: ${AgroFormatter.formatMoney(grandDebt)} $currencyLabel",
                filtersSummary = filtersDesc
            )
        }

        ReportCategory.CUSTOMER_ACCOUNT_STATEMENT -> {
            if (customer != null) {
                val comp = AgroBusinessLogic.computeAccount(
                    customerId = customer.id,
                    invoices = invoices,
                    payments = payments,
                    fromDate = startDate.trim().ifBlank { null },
                    toDate = endDate.trim().ifBlank { null },
                    salesReturns = salesReturns
                )

                val headers = listOf("م", "التاريخ", "البيان والعملية", "نوع الحركة", "مدين (فاتورة)", "دائن (سداد)", "الرصيد بعد الحركة")
                val rows = mutableListOf<List<String>>()

                if (startDate.isNotBlank() && comp.previousBalance != 0.0) {
                    rows.add(listOf("-", "--", "رصيد سابق ما قبل الفترة", "--", "--", "--", "${AgroFormatter.formatMoney(comp.previousBalance)} $currencyLabel"))
                }

                comp.ledgerEntries.forEachIndexed { idx, entry ->
                    rows.add(
                        listOf(
                            (idx + 1).toString(),
                            entry.date,
                            if (entry.description.isNotBlank()) "${entry.title} (${entry.description})" else entry.title,
                            entry.type.labelAr,
                            if (entry.debit > 0) "${AgroFormatter.formatMoney(entry.debit)} $currencyLabel" else "--",
                            if (entry.credit > 0) "${AgroFormatter.formatMoney(entry.credit)} $currencyLabel" else "--",
                            "${AgroFormatter.formatMoney(entry.runningBalance)} $currencyLabel"
                        )
                    )
                }

                return ReportDataSet(
                    headers = headers,
                    rows = rows,
                    totalsSummary = "المبيعات: ${AgroFormatter.formatMoney(comp.totalSales)} | المسدد: ${AgroFormatter.formatMoney(comp.totalPayments)} | الرصيد المستحق: ${AgroFormatter.formatMoney(comp.currentBalance)} $currencyLabel",
                    filtersSummary = "كشف حساب جاري: ${customer.name} (${customer.type}) • ${customer.phone.ifBlank { "بدون هاتف" }}"
                )
            } else {
                val activeInvoices = invoices.filter { inv ->
                    inv.isActive() &&
                            (startDate.isBlank() || inv.date >= startDate) &&
                            (endDate.isBlank() || inv.date <= endDate)
                }

                val totalSales = activeInvoices.sumOf { it.total }
                val totalPaid = activeInvoices.sumOf { it.paidAmount }
                val totalDebt = activeInvoices.sumOf { it.remaining }

                val headers = listOf("العميل", "رقم الفاتورة", "التاريخ", "النوع", "المصدر", "الإجمالي", "المدفوع", "المتبقي")
                val rows = activeInvoices.map { inv ->
                    listOf(
                        inv.customerSnapshot.name,
                        inv.internalNumber,
                        inv.date,
                        inv.saleTypeLabelAr(),
                        inv.sourceLabelAr(),
                        "${AgroFormatter.formatMoney(inv.total)} $currencyLabel",
                        "${AgroFormatter.formatMoney(inv.paidAmount)} $currencyLabel",
                        "${AgroFormatter.formatMoney(inv.remaining)} $currencyLabel"
                    )
                }

                return ReportDataSet(
                    headers = headers,
                    rows = rows,
                    totalsSummary = "المبيعات: ${AgroFormatter.formatMoney(totalSales)} | المسدد: ${AgroFormatter.formatMoney(totalPaid)} | الرصيد المدين: ${AgroFormatter.formatMoney(totalDebt)} $currencyLabel",
                    filtersSummary = filtersDesc
                )
            }
        }

        ReportCategory.CANCELLED_INVOICES -> {
            val filtered = invoices.filter { inv ->
                inv.isCancelled() &&
                        (customer == null || inv.customerId == customer.id) &&
                        (startDate.isBlank() || inv.date >= startDate) &&
                        (endDate.isBlank() || inv.date <= endDate)
            }
            val headers = listOf("رقم الفاتورة", "التاريخ", "العميل", "الإجمالي", "تاريخ الإلغاء", "فترة الاحتفاظ المتبقية")
            val rows = filtered.map { inv ->
                listOf(
                    inv.internalNumber,
                    inv.date,
                    inv.customerSnapshot.name,
                    "${AgroFormatter.formatMoney(inv.total)} $currencyLabel",
                    AgroFormatter.formatTimestamp(inv.cancelledAt),
                    AgroFormatter.formatRemainingRetention(inv.cancelledAt)
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "عدد الفواتير الملغاة: ${filtered.size}",
                filtersSummary = filtersDesc
            )
        }

        ReportCategory.STOCKTAKING -> {
            val filtered = stocktakes.filter { st ->
                (product == null || st.productId == product.id) &&
                        (startDate.isBlank() || st.date >= startDate) &&
                        (endDate.isBlank() || st.date <= endDate)
            }
            val headers = listOf("الصنف", "التاريخ", "الرصيد الدفتري", "الرصيد الفعلي", "الفارق", "ملاحظات الجرد")
            val rows = filtered.map { st ->
                listOf(
                    "${st.name} - ${st.size}",
                    st.date,
                    "${AgroFormatter.formatQuantity(st.previousQuantity)} عبوة",
                    "${AgroFormatter.formatQuantity(st.actualQuantity)} عبوة",
                    "${AgroFormatter.formatQuantity(st.difference)} عبوة",
                    st.note
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "إجمالي عمليات الجرد: ${filtered.size}",
                filtersSummary = filtersDesc
            )
        }

        ReportCategory.EXPERIMENTS -> {
            val filtered = experiments.filter { exp ->
                val matchesDate = when {
                    startDate.isNotBlank() && exp.date < startDate -> false
                    endDate.isNotBlank() && exp.date > endDate -> false
                    else -> true
                }
                val matchesSource = when (sourceFilter) {
                    "warehouse" -> exp.isWarehouse()
                    "factory" -> !exp.isWarehouse()
                    else -> true
                }
                matchesDate && matchesSource
            }
            val headers = listOf("رقم التجربة", "النوع", "المصدر", "صاحب التجربة", "المحصول", "المكان", "المساحة", "التاريخ", "العينات")
            val rows = filtered.map { exp ->
                listOf(
                    exp.internalNumber,
                    exp.type,
                    exp.source,
                    exp.ownerName,
                    exp.cropType,
                    exp.location,
                    exp.areaLabel(),
                    exp.date,
                    exp.samples.joinToString("، ") { "${AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel)} (${AgroFormatter.formatQuantity(it.quantity)} عبوة)" }
                )
            }
            return ReportDataSet(
                headers = headers,
                rows = rows,
                totalsSummary = "إجمالي التجارب: ${filtered.size}",
                filtersSummary = filtersDesc
            )
        }
    }
}
