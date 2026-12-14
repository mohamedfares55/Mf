package com.example.ui.experiments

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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Experiment
import com.example.data.model.UserSettings
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.common.CompactProductSearchField
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentsScreen(
    experiments: List<Experiment>,
    settings: UserSettings,
    onNewExperiment: () -> Unit,
    onEditExperiment: (Experiment) -> Unit,
    onDeleteExperiment: (Experiment) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("الكل") }
    var selectedSourceFilter by remember { mutableStateOf("الكل") }
    var selectedCropFilter by remember { mutableStateOf("الكل") }

    var selectedExperimentForDetails by remember { mutableStateOf<Experiment?>(null) }
    var experimentToDelete by remember { mutableStateOf<Experiment?>(null) }

    val crops = remember(experiments) {
        listOf("الكل") + experiments.map { it.cropType.trim() }.filter { it.isNotBlank() }.distinct()
    }

    val filteredList = experiments.filter { exp ->
        val matchesQuery = searchQuery.isBlank() ||
                exp.internalNumber.contains(searchQuery, ignoreCase = true) ||
                exp.ownerName.contains(searchQuery, ignoreCase = true) ||
                exp.location.contains(searchQuery, ignoreCase = true) ||
                exp.cropType.contains(searchQuery, ignoreCase = true) ||
                exp.treatmentNumber.contains(searchQuery, ignoreCase = true)

        val matchesType = selectedTypeFilter == "الكل" || exp.type == selectedTypeFilter
        val matchesSource = selectedSourceFilter == "الكل" || exp.source == selectedSourceFilter
        val matchesCrop = selectedCropFilter == "الكل" || exp.cropType.trim() == selectedCropFilter

        matchesQuery && matchesType && matchesSource && matchesCrop
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("سجل التجارب الحقلية", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            text = "${filteredList.size} من أصل ${experiments.size} تجربة",
                            fontSize = 12.sp,
                            color = Color(0xFFC8E6C9)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("experiments_back_btn")) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val uri = AgroExportAndPrintHelper.exportExperimentsExcel(context, filteredList)
                            AgroExportAndPrintHelper.shareExportedFile(context, uri, "تصدير التجارب الحقلية")
                        },
                        modifier = Modifier.testTag("export_experiments_excel_topbar_btn")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = "تصدير Excel", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AgroDarkGreen,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewExperiment,
                containerColor = AgroDarkGreen,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_experiment")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة تجربة")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تجربة جديدة", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Search Bar & Excel Export Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactProductSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    focusRequester = remember { FocusRequester() },
                    placeholder = "بحث برقم التجربة، المالك، المحصول، المكان...",
                    testTag = "search_experiments_input",
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = {
                        val uri = AgroExportAndPrintHelper.exportExperimentsExcel(context, filteredList)
                        AgroExportAndPrintHelper.shareExportedFile(context, uri, "تصدير التجارب الحقلية")
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AgroDarkGreen),
                    modifier = Modifier.testTag("export_experiments_excel_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Excel", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filters Rows
            Text("تصفية بحسب النوع والمصدر:", fontSize = 12.sp, color = Color(0xFF374151), fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val types = listOf("الكل", "تجربة مزرعة", "تجربة مزارع")
                items(types) { t ->
                    val isSelected = selectedTypeFilter == t
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) AgroDarkGreen else Color.White,
                        shadowElevation = if (isSelected) 2.dp else 1.dp,
                        modifier = Modifier.clickable { selectedTypeFilter = t }
                    ) {
                        Text(
                            text = t,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = if (isSelected) Color.White else Color(0xFF374151),
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                val sources = listOf("من المخزن", "من المصنع")
                items(sources) { s ->
                    val isSelected = selectedSourceFilter == s
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) AgroForestGreen else Color.White,
                        shadowElevation = if (isSelected) 2.dp else 1.dp,
                        modifier = Modifier.clickable {
                            selectedSourceFilter = if (selectedSourceFilter == s) "الكل" else s
                        }
                    ) {
                        Text(
                            text = s,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = if (isSelected) Color.White else Color(0xFF374151),
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            if (crops.size > 2) {
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(crops) { crop ->
                        val isSelected = selectedCropFilter == crop
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) AgroEmerald else Color(0xFFF3F4F6),
                            modifier = Modifier.clickable { selectedCropFilter = crop }
                        ) {
                            Text(
                                text = if (crop == "الكل") "كل المحاصيل" else crop,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                color = if (isSelected) Color.White else Color(0xFF4B5563),
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Experiments List
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.size(72.dp),
                            color = AgroMintSoft
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Science,
                                    contentDescription = null,
                                    tint = AgroDarkGreen,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (experiments.isEmpty()) "لم يتم تسجيل أي تجارب حقلية حتى الآن" else "لا توجد نتائج مطابقة لشروط البحث",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF374151)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "انقر على زر (+ تجربة جديدة) لبدء تسجيل تجربة مزرعة أو مزارع وصرف العينات",
                            fontSize = 12.sp,
                            color = Color(0xFF6B7280)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredList, key = { it.id }) { exp ->
                        ExperimentCard(
                            experiment = exp,
                            onClick = { selectedExperimentForDetails = exp }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }

    // Details Modal Dialog
    selectedExperimentForDetails?.let { exp ->
        AlertDialog(
            onDismissRequest = { selectedExperimentForDetails = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "تفاصيل ${exp.internalNumber}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "${exp.type} • ${exp.source}",
                            fontSize = 12.sp,
                            color = Color(0xFF6B7280)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (exp.isWarehouse()) Color(0xFFE0F2FE) else Color(0xFFFEF3C7)
                    ) {
                        Text(
                            text = exp.source,
                            color = if (exp.isWarehouse()) Color(0xFF0369A1) else Color(0xFFB45309),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFFE5E7EB))

                    // Info grid
                    DetailRow(label = "صاحب التجربة", value = exp.ownerName)
                    DetailRow(label = "المكان والمساحة", value = "${exp.location} (${exp.areaLabel()})")
                    DetailRow(label = "نوع المحصول", value = exp.cropType)
                    DetailRow(label = "تاريخ التنفيذ", value = exp.date)
                    if (exp.treatmentNumber.isNotBlank()) {
                        DetailRow(label = "رقم المعاملة", value = exp.treatmentNumber)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "العينات المستخدمة (${exp.samples.size}):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = AgroDarkGreen
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF9FAFB),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            exp.samples.forEachIndexed { idx, s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}. " + AgroFormatter.bidiIsolate(AgroFormatter.formatVariantLabelFromSnapshot(s.productName, s.sizeLabel)),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF111827),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${AgroFormatter.formatQuantity(s.quantity)} عبوة",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AgroForestGreen
                                    )
                                }
                                if (idx < exp.samples.size - 1) {
                                    HorizontalDivider(color = Color(0xFFF3F4F6))
                                }
                            }
                        }
                    }

                    if (exp.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "ملاحظات:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF4B5563)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF3F4F6),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            Text(
                                text = exp.notes,
                                fontSize = 12.sp,
                                color = Color(0xFF374151),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Print Sheet
                    OutlinedButton(
                        onClick = {
                            val html = AgroExportAndPrintHelper.buildExperimentSheetHtml(exp, settings)
                            AgroExportAndPrintHelper.printHtml(context, html, "استمارة_${exp.internalNumber}")
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AgroDarkGreen)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("طباعة الاستمارة (A4)", fontSize = 12.sp)
                    }

                    // Edit Button
                    Button(
                        onClick = {
                            selectedExperimentForDetails = null
                            onEditExperiment(exp)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعديل", fontSize = 12.sp)
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            experimentToDelete = exp
                            selectedExperimentForDetails = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFDC2626))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حذف التجربة", fontSize = 12.sp)
                    }

                    TextButton(onClick = { selectedExperimentForDetails = null }) {
                        Text("إغلاق", fontSize = 12.sp)
                    }
                }
            }
        )
    }

    // Delete Confirmation Dialog
    experimentToDelete?.let { exp ->
        AlertDialog(
            onDismissRequest = { experimentToDelete = null },
            title = {
                Text(
                    text = "تأكيد حذف التجربة (${exp.internalNumber})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Column {
                    Text(
                        text = "هل أنت متأكد من رغبتك في حذف التجربة رقم ${exp.internalNumber} لصاحبها ${exp.ownerName}؟",
                        fontSize = 13.sp,
                        color = Color(0xFF374151)
                    )
                    if (exp.isWarehouse()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = "⚠️ تنبيه: نظراً لأن مصدر العينات كان (من المخزن)، سيتم استرجاع كميات العينات تلقائياً إلى رصيد المخزن وتسجيل حركة استرجاع في سجل العمليات.",
                                color = Color(0xFF92400E),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDel = exp
                        experimentToDelete = null
                        onDeleteExperiment(toDel)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("نعم، تأكيد الحذف", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { experimentToDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = Color(0xFF6B7280))
        Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF111827))
    }
}

@Composable
fun ExperimentCard(
    experiment: Experiment,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("experiment_card_${experiment.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row: EXP Number & Type & Source Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AgroDarkGreen.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = experiment.internalNumber,
                            color = AgroDarkGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = experiment.type,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFF1F2937)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (experiment.isWarehouse()) Color(0xFFE0F2FE) else Color(0xFFFEF3C7)
                ) {
                    Text(
                        text = experiment.source,
                        color = if (experiment.isWarehouse()) Color(0xFF0369A1) else Color(0xFFB45309),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Details Grid
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = AgroEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = experiment.ownerName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF111827))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF6B7280), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "${experiment.location} (${experiment.areaLabel()})", fontSize = 12.sp, color = Color(0xFF4B5563))
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Science, contentDescription = null, tint = AgroForestGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "المحصول: ${experiment.cropType}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF111827))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFF6B7280), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = experiment.date, fontSize = 12.sp, color = Color(0xFF4B5563))
                    }
                }
            }

            if (experiment.samples.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF9FAFB),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "العينات (${experiment.samples.size}): " + experiment.samples.joinToString("، ") { "${AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel)} (${AgroFormatter.formatQuantity(it.quantity)} عبوة)" },
                        fontSize = 11.sp,
                        color = Color(0xFF4B5563),
                        maxLines = 2,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
