package com.example.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PackageSize
import com.example.data.model.InvoiceRenumberPreview
import com.example.data.model.UserSettings
import com.example.data.util.AgroInvoiceNumbering
import com.example.ui.products.NewPackageSizeDialog
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentSettings: UserSettings,
    isSaving: Boolean,
    onSaveSettings: (UserSettings) -> Unit,
    onAddPackageSize: (PackageSize) -> Unit,
    onBack: () -> Unit,
    invoiceNumberingApplied: Boolean = false,
    invoiceNumberingBusy: Boolean = false,
    renumberPreview: InvoiceRenumberPreview? = null,
    onPreviewRenumber: () -> Unit = {},
    onApplyRenumber: () -> Unit = {},
    onDismissRenumberPreview: () -> Unit = {}
) {
    var companyNameAr by remember(currentSettings) { mutableStateOf(currentSettings.companyNameAr) }
    var companyNameEn by remember(currentSettings) { mutableStateOf(currentSettings.companyNameEn) }
    var tagline by remember(currentSettings) { mutableStateOf(currentSettings.tagline) }
    var phone1 by remember(currentSettings) { mutableStateOf(currentSettings.phone1) }
    var phone2 by remember(currentSettings) { mutableStateOf(currentSettings.phone2) }
    var currencyLabel by remember(currentSettings) { mutableStateOf(currentSettings.currencyLabel) }
    var allowNegativeStock by remember(currentSettings) { mutableStateOf(currentSettings.allowNegativeStock) }

    var showAddSizeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "إعدادات النظام والشركة",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Company Data Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Business, contentDescription = null, tint = AgroDarkGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "بيانات الشركة (تظهر في المطبوعات والفواتير)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }

                    OutlinedTextField(
                        value = companyNameAr,
                        onValueChange = { companyNameAr = it },
                        label = { Text("اسم الشركة بالعربي") },
                        modifier = Modifier.fillMaxWidth().testTag("settings_company_ar_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = companyNameEn,
                        onValueChange = { companyNameEn = it },
                        label = { Text("اسم الشركة بالإنجليزي (AGRO CORTEX)") },
                        modifier = Modifier.fillMaxWidth().testTag("settings_company_en_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it },
                        label = { Text("الشعار / النشاط (الأسمدة والمخصبات الزراعية)") },
                        modifier = Modifier.fillMaxWidth().testTag("settings_tagline_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = phone1,
                            onValueChange = { phone1 = it },
                            label = { Text("هاتف 1") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = AgroEmerald) },
                            modifier = Modifier.weight(1f).testTag("settings_phone1_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = phone2,
                            onValueChange = { phone2 = it },
                            label = { Text("هاتف 2") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = AgroEmerald) },
                            modifier = Modifier.weight(1f).testTag("settings_phone2_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = currencyLabel,
                        onValueChange = { currencyLabel = it },
                        label = { Text("اسم العملة (جنيه / ج.م)") },
                        modifier = Modifier.fillMaxWidth().testTag("settings_currency_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            // Inventory & Stock Controls Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = AgroDarkGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "قواعد المخزون والأرصدة",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "السماح بالرصيد السالب للمخزن",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AgroDarkGreen
                            )
                            Text(
                                text = if (allowNegativeStock) "مفعل: يمكن صرف بضاعة أو فواتير حتى لو نفد الرصيد الدفتري."
                                else "معطل (افتراضي): يمنع النظام صرف أي بضاعة تتجاوز الرصيد المتاح بالمخزن.",
                                fontSize = 12.sp,
                                color = Color.Gray,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        Switch(
                            checked = allowNegativeStock,
                            onCheckedChange = { allowNegativeStock = it },
                            modifier = Modifier.testTag("settings_negative_stock_switch"),
                            colors = SwitchDefaults.colors(checkedThumbColor = AgroDarkGreen, checkedTrackColor = AgroMintSoft)
                        )
                    }
                }
            }

            // Package sizes management
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Straighten, contentDescription = null, tint = AgroDarkGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "أحجام العبوات المتاحة",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .clickable { showAddSizeDialog = true }
                                .testTag("settings_add_size_button"),
                            shape = RoundedCornerShape(8.dp),
                            color = AgroMintSoft
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+ حجم جديد", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val sizes = currentSettings.parsedPackageSizes()
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sizes) { sz ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF1F5F9)
                            ) {
                                Text(
                                    text = sz.label(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.DarkGray,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Invoice numbering card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = AgroDarkGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "أرقام الفواتير",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }
                    Text(
                        text = "كل فاتورة تحمل رقماً متسلسلاً حسب تاريخها: " +
                                "${AgroInvoiceNumbering.format(1L)}, ${AgroInvoiceNumbering.format(2L)}, ${AgroInvoiceNumbering.format(3L)} ...",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                    Text(
                        text = if (invoiceNumberingApplied) "الترقيم التسلسلي مطبق بالفعل" else "لم يتم ترقيم الفواتير القديمة بعد",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (invoiceNumberingApplied) AgroDarkGreen else Color(0xFFB45309)
                    )
                    Button(
                        onClick = onPreviewRenumber,
                        enabled = !invoiceNumberingBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("preview_invoice_numbering_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen)
                    ) {
                        if (invoiceNumberingBusy) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text(
                                text = if (invoiceNumberingApplied) "إعادة تطبيق صيغة الترقيم" else "معاينة الترقيم",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Save settings button
            Button(
                onClick = {
                    val updated = currentSettings.copy(
                        companyNameAr = companyNameAr.trim(),
                        companyNameEn = companyNameEn.trim(),
                        tagline = tagline.trim(),
                        phone1 = phone1.trim(),
                        phone2 = phone2.trim(),
                        currencyLabel = currencyLabel.trim(),
                        allowNegativeStock = allowNegativeStock
                    )
                    onSaveSettings(updated)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_settings_button"),
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("حفظ التغييرات", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (renumberPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissRenumberPreview,
            title = {
                Text(
                    text = "ترقيم الفواتير تسلسلياً",
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "إجمالي الفواتير: ${renumberPreview.totalInvoices}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "سارية: ${renumberPreview.activeCount}  |  ملغاة: ${renumberPreview.cancelledCount}",
                        fontSize = 12.sp
                    )
                    Text(
                        text = "تواريخ مكررة: ${renumberPreview.duplicateDateCount}",
                        fontSize = 12.sp
                    )
                    if (renumberPreview.undatedCount > 0) {
                        Text(
                            text = "فواتير بدون تاريخ (تأخذ الأرقام الأخيرة): ${renumberPreview.undatedCount}",
                            fontSize = 12.sp,
                            color = Color(0xFFB45309)
                        )
                    }
                    if (renumberPreview.firstDate.isNotBlank() || renumberPreview.lastDate.isNotBlank()) {
                        Text(
                            text = "من ${renumberPreview.firstDate.ifBlank { "—" }} إلى ${renumberPreview.lastDate.ifBlank { "—" }}",
                            fontSize = 12.sp,
                            color = Color.DarkGray
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "أول 30 فاتورة في الترتيب:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(renumberPreview.assignments.take(30)) { assignment ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = assignment.date.ifBlank { "بدون تاريخ" },
                                    fontSize = 11.sp,
                                    color = Color.DarkGray
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = assignment.customerName.ifBlank { "—" },
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${assignment.oldNumber.ifBlank { "—" }} → ${assignment.newNumber}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AgroDarkGreen
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onApplyRenumber,
                    enabled = !invoiceNumberingBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                ) {
                    if (invoiceNumberingBusy) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                    } else {
                        Text(if (invoiceNumberingApplied) "إعادة التطبيق" else "تنفيذ الترقيم")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRenumberPreview) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showAddSizeDialog) {
        NewPackageSizeDialog(
            onDismiss = { showAddSizeDialog = false },
            onConfirm = { newSize ->
                onAddPackageSize(newSize)
                showAddSizeDialog = false
            }
        )
    }
}
