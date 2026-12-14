package com.example.ui.backup

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.model.AuditLogEntry
import com.example.data.model.Customer
import com.example.data.model.Experiment
import com.example.data.model.Invoice
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.StockMovement
import com.example.data.model.StocktakeRecord
import com.example.data.model.UserSettings
import com.example.data.util.AgroBackupHelper
import com.example.data.util.AgroBackupPayload
import com.example.data.util.BackupValidationResult
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    currentUid: String,
    userEmail: String,
    settings: UserSettings,
    products: List<ProductVariant>,
    movements: List<StockMovement>,
    customers: List<Customer>,
    invoices: List<Invoice>,
    payments: List<PaymentRecord>,
    stocktakes: List<StocktakeRecord>,
    auditLog: List<AuditLogEntry>,
    experiments: List<Experiment> = emptyList(),
    isProcessing: Boolean,
    onRestore: (AgroBackupPayload) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    var pendingRestorePayload by remember { mutableStateOf<AgroBackupPayload?>(null) }
    var pendingCountsSummary by remember { mutableStateOf("") }
    var showConfirmDialog by remember { mutableStateOf(false) }

    var errorMessageDialog by remember { mutableStateOf<String?>(null) }

    // File picker launcher for JSON backup files
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: ""

            when (val result = AgroBackupHelper.validateAndParseBackup(content, currentUid)) {
                is BackupValidationResult.Success -> {
                    pendingRestorePayload = result.backupData
                    pendingCountsSummary = result.countsSummary
                    showConfirmDialog = true
                }
                is BackupValidationResult.MismatchedUid -> {
                    errorMessageDialog = "لا يمكن استعادة النسخة الاحتياطية:\n\nهذا الملف مسجل لمستخدم آخر (معرف مختلف).\n\nلحماية أمان وعزل بيانات حسابك، يُسمح فقط باستعادة نسخ هذا الحساب."
                }
                is BackupValidationResult.InvalidFormat -> {
                    errorMessageDialog = result.reason
                }
            }
        } catch (e: Exception) {
            errorMessageDialog = "تعذر قراءة ملف النسخة الاحتياطية: ${e.localizedMessage}"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("النسخ الاحتياطي والاستعادة", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
            // Security & Isolation Notice Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = AgroMintSoft
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "حماية وعزل البيانات (Security & Privacy)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "النسخة الاحتياطية تشمل فقط بيانات الحساب الحالي ($userEmail)، ومحمية برقم التعريف الخاص بك. لن يقبل النظام استعادة نسخة مستخدم آخر على هذا الحساب مطلقاً.",
                            fontSize = 11.sp,
                            color = AgroForestGreen,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // Section 1: Backup / Export
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "إنشاء نسخة احتياطية (تصدير JSON)",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "يتم تصدير ملف JSON متكامل يحتوي على: الإعدادات، الأصناف والمخزون، حركات الوارد والصادر، العملاء والمزارعين، الفواتير، المدفوعات، الجرد، وسجل العمليات.",
                        fontSize = 12.sp,
                        color = Color.DarkGray,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Current data summary badge
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF8FAFC)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("السجلات الجاهزة للتصدير حالياً:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                            Text("• الأصناف: ${products.size} | العملاء: ${customers.size} | الفواتير: ${invoices.size}", fontSize = 11.sp, color = Color.Gray)
                            Text("• المدفوعات: ${payments.size} | الحركات: ${movements.size} | التجارب: ${experiments.size} | سجل العمليات: ${auditLog.size}", fontSize = 11.sp, color = Color.Gray)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val uri = AgroBackupHelper.exportBackup(
                                context = context,
                                uid = currentUid,
                                userEmail = userEmail,
                                settings = settings,
                                products = products,
                                stockMovements = movements,
                                customers = customers,
                                invoices = invoices,
                                payments = payments,
                                stocktakes = stocktakes,
                                experiments = experiments,
                                auditLog = auditLog
                            )
                            AgroBackupHelper.shareBackupFile(context, uri)
                            Toast.makeText(context, "تم تجهيز النسخة الاحتياطية بنجاح", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("backup_export_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تصدير وحفظ النسخة الاحتياطية", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Section 2: Restore / Import
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "استعادة النسخة الاحتياطية (استيراد)",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "اختر ملف نسخة احتياطية (.json) محفوظ مسبقاً. سيقوم النظام بفحص هوية الحساب والتأكد من مطابقتها قبل إظهار نافذة تأكيد الاستبدال الآمن.",
                        fontSize = 12.sp,
                        color = Color.DarkGray,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isProcessing) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AgroDarkGreen)
                        }
                    } else {
                        Button(
                            onClick = {
                                filePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_restore_pick_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("اختيار ملف النسخة الاحتياطية (.json)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Confirmation Dialog before replacing current data
    if (showConfirmDialog && pendingRestorePayload != null) {
        val payload = pendingRestorePayload!!
        AlertDialog(
            onDismissRequest = {
                showConfirmDialog = false
                pendingRestorePayload = null
            },
            icon = {
                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(32.dp))
            },
            title = {
                Text("تأكيد استبدال واستعادة البيانات", fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "تحذير: سيتم استبدال البيانات الحالية بالكامل بالبيانات الموجودة في ملف النسخة الاحتياطية.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB91C1C)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• تاريخ تصدير النسخة: ${payload.exportDate}", fontSize = 12.sp, color = Color.DarkGray)
                    Text("• السجلات المتضمنة:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AgroDarkGreen)
                    Text(pendingCountsSummary, fontSize = 12.sp, color = Color.DarkGray, lineHeight = 18.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("هل أنت متأكد تماماً من رغبتك في استعادة هذه النسخة واستبدال السجلات؟", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onRestore(payload)
                        pendingRestorePayload = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("backup_confirm_restore_btn")
                ) {
                    Text("تأكيد الاستبدال والاستعادة", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showConfirmDialog = false
                        pendingRestorePayload = null
                    }
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Error / Validation Dialog
    if (errorMessageDialog != null) {
        AlertDialog(
            onDismissRequest = { errorMessageDialog = null },
            icon = {
                Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(30.dp))
            },
            title = {
                Text("تنبيه أمان وعزل البيانات", fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
            },
            text = {
                Text(errorMessageDialog ?: "", fontSize = 13.sp, color = Color.DarkGray, lineHeight = 20.sp)
            },
            confirmButton = {
                Button(
                    onClick = { errorMessageDialog = null },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                ) {
                    Text("حسناً")
                }
            }
        )
    }
}
