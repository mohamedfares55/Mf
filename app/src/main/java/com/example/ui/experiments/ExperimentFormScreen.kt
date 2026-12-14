package com.example.ui.experiments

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Experiment
import com.example.data.model.ExperimentSample
import com.example.data.model.ProductVariant
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentFormScreen(
    initialExperiment: Experiment?,
    products: List<ProductVariant>,
    existingExperiments: List<Experiment>,
    isLoading: Boolean,
    onSave: (Experiment, isNew: Boolean) -> Unit,
    onDelete: ((Experiment) -> Unit)? = null,
    onBack: () -> Unit
) {
    val isNew = initialExperiment == null
    val todayStr = remember { SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH).format(Date()) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    // Multi-step state for new experiments:
    // Step 0: Choose Type ("تجربة مزرعة" | "تجربة مزارع")
    // Step 1: Choose Source ("من المخزن" | "من المصنع")
    // Step 2: Fill experiment details
    var step by remember { mutableStateOf(if (isNew) 0 else 2) }

    var selectedType by remember { mutableStateOf(initialExperiment?.type ?: "") }
    var selectedSource by remember { mutableStateOf(initialExperiment?.source ?: "") }

    var location by remember { mutableStateOf(initialExperiment?.location ?: "") }
    var areaValueText by remember { mutableStateOf(initialExperiment?.let { if (it.areaValue % 1.0 == 0.0) it.areaValue.toInt().toString() else it.areaValue.toString() } ?: "1") }
    var areaUnit by remember { mutableStateOf(initialExperiment?.areaUnit ?: "فدان") }
    var dateText by remember { mutableStateOf(initialExperiment?.date ?: todayStr) }
    var cropType by remember { mutableStateOf(initialExperiment?.cropType ?: "") }
    var ownerName by remember { mutableStateOf(initialExperiment?.ownerName ?: "") }
    var treatmentNumber by remember { mutableStateOf(initialExperiment?.treatmentNumber ?: "") }
    var notes by remember { mutableStateOf(initialExperiment?.notes ?: "") }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Samples list
    val samples = remember {
        mutableStateListOf<ExperimentSample>().apply {
            if (initialExperiment != null && initialExperiment.samples.isNotEmpty()) {
                addAll(initialExperiment.samples)
            } else if (products.isNotEmpty()) {
                val firstP = products.first()
                add(
                    ExperimentSample(
                        productId = firstP.id,
                        productName = firstP.name,
                        sizeLabel = firstP.sizeLabel(),
                        quantity = 1.0
                    )
                )
            }
        }
    }

    // Autocomplete crops
    val pastCrops = remember(existingExperiments) {
        existingExperiments.map { it.cropType.trim() }.filter { it.isNotBlank() }.distinct()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isNew) "إضافة تجربة حقلية جديدة" else "تعديل التجربة ${initialExperiment?.internalNumber}",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("experiment_form_back_button")) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AgroDarkGreen)
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFFF3F4F6))
        ) {
            when (step) {
                // STEP 0: Select Experiment Type
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(80.dp),
                            shape = RoundedCornerShape(20.dp),
                            color = AgroMintSoft
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Science, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(40.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = "الخطوة 1: اختر نوع التجربة",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "يرجى تحديد ما إذا كانت التجربة خاصة بمزرعة نموذجية أو مزارع مستقل",
                            fontSize = 13.sp,
                            color = Color(0xFF4B5563),
                            modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
                        )

                        // Option 1: تجربة مزرعة
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedType = "تجربة مزرعة"
                                    step = 1
                                }
                                .testTag("type_option_farm"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = AgroEmerald.copy(alpha = 0.15f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Place, contentDescription = null, tint = AgroEmerald, modifier = Modifier.size(28.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text("تجربة مزرعة", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                                    Text("تطبيق وتجربة المعاملات الحقلية داخل مزرعة أو شركة زراعية", fontSize = 12.sp, color = Color(0xFF6B7280))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Option 2: تجربة مزارع
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedType = "تجربة مزارع"
                                    step = 1
                                }
                                .testTag("type_option_farmer"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = AgroDarkGreen.copy(alpha = 0.15f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = AgroDarkGreen, modifier = Modifier.size(28.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text("تجربة مزارع", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                                    Text("تطبيق وتجربة المعاملات بالتعاون مع مزارع محدد", fontSize = 12.sp, color = Color(0xFF6B7280))
                                }
                            }
                        }
                    }
                }

                // STEP 1: Select Sample Source
                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(80.dp),
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFFE0F2FE)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Warehouse, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(40.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = "الخطوة 2: اختر مصدر العينات",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                        Text(
                            text = "نوع التجربة المختار: $selectedType",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AgroEmerald,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = "حدد مصدر العينات المستخدمة لضبط حركة المخزون آلياً",
                            fontSize = 13.sp,
                            color = Color(0xFF4B5563),
                            modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
                        )

                        // Option 1: من المخزن
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSource = "من المخزن"
                                    step = 2
                                }
                                .testTag("source_option_warehouse"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE0F2FE)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Warehouse, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(28.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text("من المخزن", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                                    Text("يتم فحص الرصيد المتاح وخصم كميات العينات من المخزن آلياً", fontSize = 12.sp, color = Color(0xFF6B7280))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Option 2: من المصنع
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSource = "من المصنع"
                                    step = 2
                                }
                                .testTag("source_option_factory"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFFEF3C7)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Factory, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(28.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text("من المصنع", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                                    Text("عينات خارجية مباشرة من المصنع، بدون تأثير على رصيد المخزن", fontSize = 12.sp, color = Color(0xFF6B7280))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedButton(
                            onClick = { step = 0 },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("رجوع لتعديل نوع التجربة")
                        }
                    }
                }

                // STEP 2: Fill All Experiment Data
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Type & Source banner
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("النوع والمصدر المحددان:", fontSize = 11.sp, color = Color(0xFF6B7280))
                                        Row(modifier = Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(selectedType, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AgroDarkGreen)
                                            Text(" • ", color = Color.Gray)
                                            Text(selectedSource, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AgroEmerald)
                                        }
                                    }

                                    if (isNew) {
                                        TextButton(onClick = { step = 0 }) {
                                            Text("تغيير", fontSize = 12.sp, color = AgroEmerald, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFEE2E2)
                                ) {
                                    Text(
                                        text = errorMessage!!,
                                        color = Color(0xFFB91C1C),
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        // Basic Details Card
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("بيانات التجربة الأساسية", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)

                                    // Owner Name
                                    OutlinedTextField(
                                        value = ownerName,
                                        onValueChange = { ownerName = it; errorMessage = null },
                                        modifier = Modifier.fillMaxWidth().testTag("exp_owner_name_input"),
                                        label = { Text("اسم صاحب التجربة *", color = Color(0xFF374151)) },
                                        placeholder = { Text("مثال: م. أحمد عبد العزيز / مزرعة الوادي", color = Color(0xFF6B7280)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = formTextFieldColors()
                                    )

                                    // Location
                                    OutlinedTextField(
                                        value = location,
                                        onValueChange = { location = it; errorMessage = null },
                                        modifier = Modifier.fillMaxWidth().testTag("exp_location_input"),
                                        label = { Text("المكان / الموقع *", color = Color(0xFF374151)) },
                                        placeholder = { Text("مثال: وادي النطرون - قطاع 4", color = Color(0xFF6B7280)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = formTextFieldColors()
                                    )

                                    // Area value + Area unit selector
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = areaValueText,
                                            onValueChange = { areaValueText = it; errorMessage = null },
                                            modifier = Modifier.weight(1.2f).testTag("exp_area_value_input"),
                                            label = { Text("المساحة *", color = Color(0xFF374151)) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = formTextFieldColors()
                                        )

                                        var unitDropdownExpanded by remember { mutableStateOf(false) }
                                        val units = listOf("فدان", "قيراط", "سهم", "متر مربع")

                                        Box(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                                            OutlinedButton(
                                                onClick = { unitDropdownExpanded = true },
                                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("exp_area_unit_select"),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF111827))
                                            ) {
                                                Text(areaUnit, fontWeight = FontWeight.Bold)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                            }

                                            DropdownMenu(
                                                expanded = unitDropdownExpanded,
                                                onDismissRequest = { unitDropdownExpanded = false }
                                            ) {
                                                units.forEach { u ->
                                                    DropdownMenuItem(
                                                        text = { Text(u, fontWeight = if (u == areaUnit) FontWeight.Bold else FontWeight.Normal) },
                                                        onClick = {
                                                            areaUnit = u
                                                            unitDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Date
                                    OutlinedTextField(
                                        value = dateText,
                                        onValueChange = { dateText = it; errorMessage = null },
                                        modifier = Modifier.fillMaxWidth().testTag("exp_date_input"),
                                        label = { Text("التاريخ (يوم/شهر/سنة) *", color = Color(0xFF374151)) },
                                        placeholder = { Text("dd/MM/yyyy", color = Color(0xFF6B7280)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = formTextFieldColors()
                                    )

                                    // Crop Type with autocomplete
                                    var cropDropdownExpanded by remember { mutableStateOf(false) }
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = cropType,
                                            onValueChange = {
                                                cropType = it
                                                errorMessage = null
                                                cropDropdownExpanded = it.isNotBlank() && pastCrops.any { c -> c.contains(it, ignoreCase = true) && c != it }
                                            },
                                            modifier = Modifier.fillMaxWidth().testTag("exp_crop_type_input"),
                                            label = { Text("نوع المحصول *", color = Color(0xFF374151)) },
                                            placeholder = { Text("مثال: طماطم، عنب، بنجر، بطاطس...", color = Color(0xFF6B7280)) },
                                            trailingIcon = {
                                                if (pastCrops.isNotEmpty()) {
                                                    IconButton(onClick = { cropDropdownExpanded = !cropDropdownExpanded }) {
                                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "اقتراحات المحاصيل")
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = formTextFieldColors()
                                        )

                                        DropdownMenu(
                                            expanded = cropDropdownExpanded,
                                            onDismissRequest = { cropDropdownExpanded = false }
                                        ) {
                                            pastCrops.forEach { crop ->
                                                DropdownMenuItem(
                                                    text = { Text(crop) },
                                                    onClick = {
                                                        cropType = crop
                                                        cropDropdownExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Treatment Number
                                    OutlinedTextField(
                                        value = treatmentNumber,
                                        onValueChange = { treatmentNumber = it; errorMessage = null },
                                        modifier = Modifier.fillMaxWidth().testTag("exp_treatment_num_input"),
                                        label = { Text("رقم المعاملة (اختياري)", color = Color(0xFF374151)) },
                                        placeholder = { Text("مثال: T-1 / معاملة أولى", color = Color(0xFF6B7280)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = formTextFieldColors()
                                    )
                                }
                            }
                        }

                        // Samples Section
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("العينات المستخدمة في التجربة", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                                    if (selectedSource == "من المخزن") {
                                        Text("يتم فخص وخصم كميات الأصناف من رصيد المخزن الفعلي", fontSize = 11.sp, color = Color(0xFF0369A1))
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (products.isNotEmpty()) {
                                            val firstP = products.first()
                                            samples.add(
                                                ExperimentSample(
                                                    productId = firstP.id,
                                                    productName = firstP.name,
                                                    sizeLabel = firstP.sizeLabel(),
                                                    quantity = 1.0
                                                )
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("add_sample_line_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("+ عينة أخرى", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Sample Lines
                        itemsIndexed(samples) { index, sample ->
                            SampleLineItemCard(
                                index = index,
                                sample = sample,
                                products = products,
                                isWarehouseSource = selectedSource == "من المخزن",
                                onUpdate = { updatedSample ->
                                    samples[index] = updatedSample
                                    errorMessage = null
                                },
                                onRemove = {
                                    if (samples.size > 1) {
                                        samples.removeAt(index)
                                    } else {
                                        errorMessage = "يجب إبقاء عينة واحدة على الأقل"
                                    }
                                }
                            )
                        }

                        // Notes Card
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("ملاحظات إضافية (اختياري)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF374151))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = notes,
                                        onValueChange = { notes = it },
                                        modifier = Modifier.fillMaxWidth().height(100.dp).testTag("exp_notes_input"),
                                        placeholder = { Text("أي تفاصيل فنية، موعد الري، طريقة الإضافة...", color = Color(0xFF6B7280)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = formTextFieldColors()
                                    )
                                }
                            }
                        }

                        // Save Button
                        item {
                            Button(
                                onClick = {
                                    if (ownerName.isBlank()) {
                                        errorMessage = "يرجى إدخال اسم صاحب التجربة"
                                        return@Button
                                    }
                                    if (location.isBlank()) {
                                        errorMessage = "يرجى إدخال مكان التجربة"
                                        return@Button
                                    }
                                    val parsedArea = areaValueText.toDoubleOrNull()
                                    if (parsedArea == null || parsedArea <= 0) {
                                        errorMessage = "يرجى إدخال مساحة صحيحة أكبر من الصفر"
                                        return@Button
                                    }
                                    if (cropType.isBlank()) {
                                        errorMessage = "يرجى تحديد نوع المحصول"
                                        return@Button
                                    }
                                    if (samples.isEmpty()) {
                                        errorMessage = "يجب إضافة عينة واحدة على الأقل"
                                        return@Button
                                    }
                                    if (samples.any { it.quantity <= 0 }) {
                                        errorMessage = "يجب أن تكون كميات جميع العينات أكبر من الصفر"
                                        return@Button
                                    }

                                    val expToSave = Experiment(
                                        id = initialExperiment?.id ?: "",
                                        internalNumber = initialExperiment?.internalNumber ?: "",
                                        type = selectedType,
                                        source = selectedSource,
                                        location = location.trim(),
                                        areaValue = parsedArea,
                                        areaUnit = areaUnit,
                                        date = dateText.trim(),
                                        cropType = cropType.trim(),
                                        samples = samples.toList(),
                                        ownerName = ownerName.trim(),
                                        treatmentNumber = treatmentNumber.trim(),
                                        notes = notes.trim()
                                    )
                                    onSave(expToSave, isNew)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_experiment_button"),
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AgroDarkGreen)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(if (isNew) "حفظ وتسجيل التجربة" else "تحديث بيانات التجربة", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (!isNew && onDelete != null && initialExperiment != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { showDeleteConfirmDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("delete_experiment_button"),
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626))
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("حذف هذه التجربة واسترجاع العينات", fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                                }
                            }

                            Spacer(modifier = Modifier.height(40.dp))
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmDialog && initialExperiment != null && onDelete != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = {
                Text("تأكيد حذف التجربة (${initialExperiment.internalNumber})", fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
            },
            text = {
                Column {
                    Text("هل أنت متأكد من رغبتك في حذف التجربة رقم ${initialExperiment.internalNumber}؟", fontSize = 13.sp)
                    if (initialExperiment.isWarehouse()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFEF3C7)) {
                            Text(
                                "⚠️ نظراً لأن مصدر التجربة (من المخزن)، سيتم استرجاع كميات جميع العينات إلى رصيد المخزن وتسجيل حركة استرجاع في سجل الحركات.",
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
                        showDeleteConfirmDialog = false
                        onDelete(initialExperiment)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("تأكيد الحذف", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
fun SampleLineItemCard(
    index: Int,
    sample: ExperimentSample,
    products: List<ProductVariant>,
    isWarehouseSource: Boolean,
    onUpdate: (ExperimentSample) -> Unit,
    onRemove: () -> Unit
) {
    var productPickerExpanded by remember { mutableStateOf(false) }
    var quantityText by remember(sample.quantity) {
        mutableStateOf(if (sample.quantity % 1.0 == 0.0) sample.quantity.toInt().toString() else sample.quantity.toString())
    }

    val resolvedId = remember(sample.productId, products) {
        products.find { it.id == sample.productId }?.id
            ?: AgroBusinessLogic.resolveProductId(sample.productId, products)
    }
    val selectedProduct = remember(resolvedId, products) {
        products.find { it.id == resolvedId || it.id == sample.productId }
    }

    val pickableProducts = remember(products) {
        products.filter { it.mergedInto.isNullOrBlank() }
            .distinctBy { it.id }
            .distinctBy { AgroBusinessLogic.duplicateKey(it) }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("sample_line_$index")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "عينة رقم ${index + 1}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AgroDarkGreen)
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFFFDEDED))
                        .border(BorderStroke(1.dp, Color(0xFFF5CFCF)), RoundedCornerShape(9.dp))
                        .clickable(onClick = onRemove)
                        .testTag("remove_sample_line_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف",
                        tint = Color(0xFFC0392B),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Product Variant Selector
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { productPickerExpanded = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sample_product_select_$index"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF111827))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                selectedProduct != null -> AgroFormatter.formatVariantLabel(selectedProduct)
                                sample.productName.isNotBlank() -> sample.productName
                                else -> "اختر الصنف والعبوة..."
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                    }
                }

                DropdownMenu(
                    expanded = productPickerExpanded,
                    onDismissRequest = { productPickerExpanded = false },
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    pickableProducts.forEach { p ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(AgroFormatter.formatVariantLabel(p), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (isWarehouseSource) {
                                        Text("الرصيد المتاح بالمخزن: ${AgroFormatter.formatQuantity(p.quantity)}", fontSize = 11.sp, color = Color(0xFF0369A1))
                                    }
                                }
                            },
                            onClick = {
                                onUpdate(
                                    sample.copy(
                                        productId = p.id,
                                        productName = AgroFormatter.formatVariantLabel(p),
                                        sizeLabel = p.sizeLabel()
                                    )
                                )
                                productPickerExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quantity Field
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = {
                        quantityText = it
                        val parsed = it.toDoubleOrNull()
                        if (parsed != null && parsed >= 0) {
                            onUpdate(sample.copy(quantity = parsed))
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("sample_quantity_input_$index"),
                    label = { Text("كمية العينة المنصرفة *", color = Color(0xFF374151)) },
                    placeholder = { Text("1.0", color = Color(0xFF6B7280)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = formTextFieldColors()
                )

                if (selectedProduct != null && isWarehouseSource) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF0FDF4),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("رصيد المخزن", fontSize = 10.sp, color = Color(0xFF15803D))
                            Text(AgroFormatter.formatQuantity(selectedProduct.quantity), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun formTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color(0xFF000000),
    unfocusedTextColor = Color(0xFF000000),
    focusedContainerColor = Color(0xFFFFFFFF),
    unfocusedContainerColor = Color(0xFFFFFFFF),
    focusedBorderColor = AgroEmerald,
    unfocusedBorderColor = Color(0xFFD1D5DB),
    focusedLabelColor = Color(0xFF374151),
    unfocusedLabelColor = Color(0xFF374151)
)
