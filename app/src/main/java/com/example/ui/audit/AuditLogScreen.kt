package com.example.ui.audit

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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.data.model.AuditLogEntry
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

enum class AuditFilterType(val label: String, val matches: (AuditLogEntry) -> Boolean) {
    ALL("الكل", { true }),
    INVOICES("الفواتير", { it.actionType.contains("INVOICE", ignoreCase = true) }),
    PAYMENTS("المدفوعات", { it.actionType.contains("PAYMENT", ignoreCase = true) }),
    INCOMING("الوارد", { it.actionType.contains("INCOMING", ignoreCase = true) }),
    OUTGOING("الصادر", { it.actionType.contains("OUTGOING", ignoreCase = true) }),
    STOCKTAKE("الجرد", { it.actionType.contains("STOCKTAKE", ignoreCase = true) }),
    PRODUCTS("الأصناف", { it.actionType.contains("PRODUCT", ignoreCase = true) }),
    SETTINGS("الإعدادات", { it.actionType.contains("SETTINGS", ignoreCase = true) }),
    RESTORE("النسخ والاستعادة", { it.actionType.contains("BACKUP", ignoreCase = true) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogScreen(
    entries: List<AuditLogEntry>,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("") }
    var selectedActionType by remember { mutableStateOf(AuditFilterType.ALL) }

    val filteredList = entries.filter { entry ->
        val matchesSearch = searchQuery.isBlank() ||
                entry.description.contains(searchQuery, ignoreCase = true) ||
                entry.actionType.contains(searchQuery, ignoreCase = true) ||
                entry.relatedLabel.contains(searchQuery, ignoreCase = true) ||
                entry.userEmail.contains(searchQuery, ignoreCase = true)

        val matchesAction = selectedActionType.matches(entry)

        val formattedDate = AgroFormatter.formatTimestamp(entry.createdAt)
        val matchesDate = dateFilter.isBlank() || formattedDate.contains(dateFilter.trim())

        matchesSearch && matchesAction && matchesDate
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "سجل العمليات الموثق (Audit Log)",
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
                .padding(horizontal = 14.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Notice Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = AgroMintSoft
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "سجل إلحاقي دائم (Append-Only) لا يقبل الحذف، يوثق كل عمليات الفواتير، المدفوعات، حركات المخزن، وتعديل الأسعار والنسخ الاحتياطي بالتاريخ والوقت والمستخدم.",
                        fontSize = 11.sp,
                        color = AgroDarkGreen,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filters: Action Types Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(AuditFilterType.values()) { filter ->
                    FilterChip(
                        selected = selectedActionType == filter,
                        onClick = { selectedActionType = filter },
                        label = { Text(filter.label, fontSize = 11.sp, fontWeight = if (selectedActionType == filter) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AgroDarkGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Search & Date Filter Inputs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactProductSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    focusRequester = remember { FocusRequester() },
                    placeholder = "بحث بالوصف أو المستخدم...",
                    testTag = "audit_search_input",
                    modifier = Modifier.weight(1.3f)
                )

                OutlinedTextField(
                    value = dateFilter,
                    onValueChange = { dateFilter = it },
                    modifier = Modifier.weight(0.9f).testTag("audit_date_filter_input"),
                    placeholder = { Text("تاريخ (dd/MM)", fontSize = 11.sp) },
                    leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null, tint = AgroEmerald, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (dateFilter.isNotEmpty()) {
                            IconButton(onClick = { dateFilter = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سجل العمليات (${filteredList.size} عملية)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgroDarkGreen
                )

                if (searchQuery.isNotEmpty() || dateFilter.isNotEmpty() || selectedActionType != AuditFilterType.ALL) {
                    TextButton(
                        onClick = {
                            searchQuery = ""
                            dateFilter = ""
                            selectedActionType = AuditFilterType.ALL
                        }
                    ) {
                        Text("إعادة ضبط الفلاتر", fontSize = 11.sp, color = Color.Red)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("لا توجد عمليات مطابقة لمعايير البحث والفلترة", color = Color.Gray, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList, key = { it.id }) { entry ->
                        AuditLogItemCard(entry = entry)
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
fun AuditLogItemCard(entry: AuditLogEntry) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("audit_log_card_${entry.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Top row: Action Type badge and Date/Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeColor = when {
                    entry.actionType.contains("CANCEL") -> Color(0xFFFEE2E2)
                    entry.actionType.contains("PAYMENT") -> Color(0xFFE0F2FE)
                    entry.actionType.contains("INVOICE") -> Color(0xFFDCFCE7)
                    entry.actionType.contains("BACKUP") -> Color(0xFFFEF3C7)
                    else -> Color(0xFFF1F5F9)
                }
                val textColor = when {
                    entry.actionType.contains("CANCEL") -> Color(0xFFB91C1C)
                    entry.actionType.contains("PAYMENT") -> Color(0xFF0369A1)
                    entry.actionType.contains("INVOICE") -> Color(0xFF15803D)
                    entry.actionType.contains("BACKUP") -> Color(0xFFB45309)
                    else -> AgroDarkGreen
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor
                ) {
                    Text(
                        text = formatActionTypeArabic(entry.actionType),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = AgroFormatter.formatTimestamp(entry.createdAt),
                        fontSize = 11.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Description text
            Text(
                text = entry.description,
                fontSize = 13.sp,
                color = Color(0xFF1E293B),
                lineHeight = 19.sp,
                fontWeight = FontWeight.Normal
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom row: User and Related Label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = AgroEmerald, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = entry.userEmail.ifBlank { "مستخدم النظام" },
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                }

                if (entry.relatedLabel.isNotBlank()) {
                    Text(
                        text = "المرجع: ${entry.relatedLabel}",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun formatActionTypeArabic(actionType: String): String = when (actionType) {
    "CREATE_INVOICE" -> "فاتورة جديدة"
    "EDIT_INVOICE" -> "تعديل فاتورة"
    "CANCEL_INVOICE" -> "إلغاء فاتورة"
    "PAYMENT_RECEIVED" -> "تحصيل دفعة"
    "INCOMING" -> "شحنة واردة"
    "OUTGOING" -> "صرف صادر"
    "STOCKTAKE" -> "جرد فعلي"
    "CREATE_PRODUCT" -> "إضافة صنف"
    "UPDATE_PRODUCT" -> "تعديل صنف"
    "DELETE_PRODUCT" -> "حذف صنف"
    "UPDATE_SETTINGS" -> "تعديل إعدادات"
    "BACKUP_RESTORE" -> "استعادة نسخة احتياطية"
    "AUTO_DELETE_CANCELLED_INVOICE" -> "حذف آلي لفاتورة منتهية"
    else -> actionType
}
