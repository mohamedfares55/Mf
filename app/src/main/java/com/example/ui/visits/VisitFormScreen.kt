package com.example.ui.visits

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.PaymentRecord
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.model.Visit
import com.example.data.util.AgroFormatter
import com.example.ui.common.AgroSegmentedControl
import com.example.ui.common.AgroSegmentedLayoutMode
import com.example.ui.common.CompactProductSearchField
import com.example.ui.common.SegmentOptionItem
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val VisitThemeGreen = Color(0xFF145735)
private val VisitTargetBlue = Color(0xFF2875B8)
private val VisitCategoryGreen = Color(0xFF15803D)
private val VisitCategoryGray = Color(0xFF64748B)
private val VisitCategoryRed = Color(0xFFDC2626)

@Composable
fun VisitFormScreen(
    customers: List<Customer>,
    visits: List<Visit>,
    invoices: List<Invoice>,
    payments: List<PaymentRecord>,
    refunds: List<RefundRecord>,
    salesReturns: List<SalesReturn> = emptyList(),
    visitToEdit: Visit? = null,
    isSaving: Boolean,
    onSave: (Visit) -> Unit,
    onDelete: (Visit) -> Unit = {},
    onConvertToCustomer: (Visit) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isEditing = visitToEdit != null
    val liveCustomerId = remember(visits, visitToEdit?.id, visitToEdit?.customerId) {
        if (visitToEdit == null) ""
        else visits.find { it.id == visitToEdit.id }?.customerId ?: visitToEdit.customerId
    }

    var isNewCustomerMode by remember(visitToEdit?.id) {
        mutableStateOf(visitToEdit?.firstVisit ?: true)
    }
    var customerName by remember(visitToEdit?.id) {
        mutableStateOf(visitToEdit?.customerName ?: "")
    }
    var phone by remember(visitToEdit?.id) {
        mutableStateOf(visitToEdit?.phone ?: "")
    }
    var area by remember(visitToEdit?.id) {
        mutableStateOf(visitToEdit?.area ?: "")
    }

    var selectedCustomer by remember(visitToEdit?.id, customers) {
        mutableStateOf(
            if (visitToEdit != null && !visitToEdit.firstVisit && visitToEdit.customerId.isNotBlank()) {
                customers.find { it.id == visitToEdit.customerId }
            } else {
                null
            }
        )
    }

    var visitDate by remember(visitToEdit?.id) {
        mutableStateOf(
            visitToEdit?.visitDate?.takeIf { it.isNotBlank() } ?: AgroFormatter.currentDateString()
        )
    }
    var category by remember(visitToEdit?.id) {
        mutableStateOf(
            visitToEdit?.category?.takeIf { it.isNotBlank() }
                ?: if (visitToEdit?.firstVisit != false) "target" else "current"
        )
    }
    var categoryTouched by remember(visitToEdit?.id) { mutableStateOf(visitToEdit != null) }
    var notes by remember(visitToEdit?.id) { mutableStateOf(visitToEdit?.notes ?: "") }
    var nextVisitDate by remember(visitToEdit?.id) { mutableStateOf(visitToEdit?.nextVisitDate ?: "") }

    var latitude by remember(visitToEdit?.id) { mutableStateOf(visitToEdit?.latitude) }
    var longitude by remember(visitToEdit?.id) { mutableStateOf(visitToEdit?.longitude) }
    var isFetchingLocation by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf<String?>(null) }
    var locationGpsDisabled by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    var showCustomerPicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showConvertCustomerDialog by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun fetchCurrentGpsLocation() {
        locationError = null
        locationGpsDisabled = false
        if (!LocationHelper.isLocationEnabled(context)) {
            locationGpsDisabled = true
            return
        }
        isFetchingLocation = true
        coroutineScope.launch {
            try {
                val loc = LocationHelper.getCurrentLocation(context)
                if (loc != null) {
                    latitude = loc.latitude
                    longitude = loc.longitude
                    locationError = null
                    locationGpsDisabled = false
                } else {
                    locationError = "تعذر تحديد الموقع، تأكد من الإنترنت والـGPS وجرب خارج المبنى"
                }
            } finally {
                isFetchingLocation = false
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentGpsLocation()
        } else {
            locationError = "لم يتم السماح بالموقع"
            locationGpsDisabled = false
        }
    }

    val activeCustomers = remember(customers) {
        customers.filter { !it.isDeleted }.sortedBy { it.name }
    }

    fun openDatePicker(initialDateStr: String, onPicked: (String) -> Unit) {
        val cal = Calendar.getInstance(Locale.US)
        val parsed = parseVisitDateToCalendar(initialDateStr)
        if (parsed != null) {
            cal.time = parsed.time
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val pickedCal = Calendar.getInstance(Locale.US).apply {
                    set(year, month, dayOfMonth)
                }
                onPicked(SimpleDateFormat("dd/MM/yyyy", Locale.US).format(pickedCal.time))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Surface(
                color = VisitThemeGreen,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("visit_form_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = if (isEditing) "تعديل الزيارة" else "تسجيل زيارة جديدة",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            color = VisitCategoryRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(bottom = 6.dp)
                                .testTag("visit_form_error")
                        )
                    }
                    Button(
                        onClick = {
                            validationError = null
                            val cleanDate = toWesternDigits(visitDate.trim())
                                .ifBlank { AgroFormatter.currentDateString() }
                            val cleanNextDate = toWesternDigits(nextVisitDate.trim())

                            if (category.isBlank()) {
                                validationError = "يرجى اختيار تصنيف العميل"
                                return@Button
                            }

                            if (isNewCustomerMode) {
                                val cleanName = customerName.trim()
                                if (cleanName.isBlank()) {
                                    validationError = "يرجى إدخال اسم العميل"
                                    return@Button
                                }
                                val timeNow = if (isEditing && visitToEdit?.visitTime?.isNotBlank() == true) {
                                    visitToEdit.visitTime
                                } else {
                                    SimpleDateFormat("HH:mm", Locale.US).format(Date())
                                }
                                onSave(
                                    Visit(
                                        id = visitToEdit?.id ?: "",
                                        visitDate = cleanDate,
                                        visitTime = timeNow,
                                        customerId = liveCustomerId,
                                        customerName = cleanName,
                                        phone = toWesternDigits(phone.trim()),
                                        area = area.trim(),
                                        category = category,
                                        firstVisit = true,
                                        notes = notes.trim(),
                                        nextVisitDate = cleanNextDate,
                                        latitude = latitude,
                                        longitude = longitude,
                                        createdBy = visitToEdit?.createdBy ?: "",
                                        createdAt = visitToEdit?.createdAt,
                                        updatedAt = visitToEdit?.updatedAt
                                    )
                                )
                            } else {
                                val chosen = selectedCustomer
                                val fallbackCustId = visitToEdit?.customerId?.takeIf { !visitToEdit.firstVisit } ?: ""
                                if (chosen == null && fallbackCustId.isBlank()) {
                                    validationError = "يرجى اختيار العميل من القائمة"
                                    return@Button
                                }
                                val finalCustId = chosen?.id ?: fallbackCustId
                                val finalName = chosen?.name ?: (visitToEdit?.customerName ?: "")
                                val finalPhone = chosen?.phone ?: (visitToEdit?.phone ?: "")
                                val finalArea = chosen?.address ?: (visitToEdit?.area ?: "")
                                val timeNow = if (isEditing && visitToEdit?.visitTime?.isNotBlank() == true) {
                                    visitToEdit.visitTime
                                } else {
                                    SimpleDateFormat("HH:mm", Locale.US).format(Date())
                                }
                                onSave(
                                    Visit(
                                        id = visitToEdit?.id ?: "",
                                        visitDate = cleanDate,
                                        visitTime = timeNow,
                                        customerId = finalCustId,
                                        customerName = finalName,
                                        phone = toWesternDigits(finalPhone.trim()),
                                        area = finalArea.trim(),
                                        category = category,
                                        firstVisit = false,
                                        notes = notes.trim(),
                                        nextVisitDate = cleanNextDate,
                                        latitude = latitude,
                                        longitude = longitude,
                                        createdBy = visitToEdit?.createdBy ?: "",
                                        createdAt = visitToEdit?.createdAt,
                                        updatedAt = visitToEdit?.updatedAt
                                    )
                                )
                            }
                        },
                        enabled = !isSaving && !isFetchingLocation,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VisitThemeGreen,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("visit_save_btn")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري الحفظ...", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        } else {
                            Text("حفظ الزيارة", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFFF3F4F6))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // a) Two-option segmented control at top
            AgroSegmentedControl(
                items = listOf(
                    SegmentOptionItem(
                        value = true,
                        label = "عميل جديد (أول زيارة)",
                        testTag = "visit_mode_new"
                    ),
                    SegmentOptionItem(
                        value = false,
                        label = "عميل موجود",
                        testTag = "visit_mode_existing"
                    )
                ),
                selectedValue = isNewCustomerMode,
                onItemSelected = { newMode ->
                    isNewCustomerMode = newMode
                    validationError = null
                    if (!categoryTouched) {
                        category = if (newMode) "target" else "current"
                    }
                },
                layoutMode = AgroSegmentedLayoutMode.EQUAL_ROW,
                defaultSelectedColor = VisitThemeGreen,
                minHeight = 42.dp,
                cornerRadius = 10.dp,
                fontSize = 12.5.sp
            )

            // b) NEW customer fields OR c) EXISTING customer selector & info card
            if (isNewCustomerMode) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "بيانات العميل الجديد",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = VisitThemeGreen
                        )
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = {
                                customerName = it
                                validationError = null
                            },
                            label = { Text("اسم العميل *") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = VisitThemeGreen) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = visitFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("visit_customer_name_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = toWesternDigits(it) },
                            label = { Text("رقم الهاتف") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = VisitThemeGreen) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = visitFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("visit_phone_input")
                        )
                        OutlinedTextField(
                            value = area,
                            onValueChange = { area = it },
                            label = { Text("المنطقة / المكان") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = VisitThemeGreen) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = visitFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("visit_area_input")
                        )
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "العميل",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = VisitThemeGreen
                        )

                        val displayChosenName = selectedCustomer?.name
                            ?: visitToEdit?.takeIf { !it.firstVisit && it.customerId.isNotBlank() }?.customerName
                            ?: ""

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showCustomerPicker = true }
                                .testTag("visit_pick_customer_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = VisitThemeGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = displayChosenName.ifBlank { "اختيار العميل" },
                                        fontSize = 14.sp,
                                        fontWeight = if (displayChosenName.isNotBlank()) FontWeight.Bold else FontWeight.Normal,
                                        color = if (displayChosenName.isNotBlank()) Color(0xFF0F172A) else Color(0xFF64748B),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "فتح قائمة العملاء",
                                    tint = Color(0xFF475569)
                                )
                            }
                        }

                        val activeCustomerObj = selectedCustomer ?: visitToEdit?.takeIf { !it.firstVisit && it.customerId.isNotBlank() }?.let { v ->
                            Customer(
                                id = v.customerId,
                                name = v.customerName,
                                phone = v.phone,
                                address = v.area
                            )
                        }

                        if (activeCustomerObj != null) {
                            val balance = remember(activeCustomerObj.id, customers, invoices, payments, refunds, salesReturns) {
                                AgroFormatter.customerBalance(activeCustomerObj, customers, invoices, payments, refunds, salesReturns)
                            }
                            val previousVisits = remember(activeCustomerObj.id, visits, visitToEdit?.id) {
                                visits.filter {
                                    it.customerId == activeCustomerObj.id && it.id != visitToEdit?.id
                                }
                            }
                            val lastVisitDate = remember(previousVisits) {
                                previousVisits.maxWithOrNull(
                                    compareBy<Visit>({ dateSortKey(it.visitDate) }, { it.visitTime })
                                )?.visitDate?.takeIf { it.isNotBlank() } ?: "لا توجد زيارات سابقة"
                            }
                            val lastVisitWithLocation = remember(previousVisits) {
                                previousVisits
                                    .filter { it.latitude != null && it.longitude != null }
                                    .maxWithOrNull(
                                        compareBy<Visit>(
                                            { it.createdAt?.seconds ?: 0L },
                                            { it.createdAt?.nanoseconds ?: 0 },
                                            { dateSortKey(it.visitDate) },
                                            { it.visitTime }
                                        )
                                    )
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("visit_existing_customer_info_card"),
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF0FDF4),
                                border = BorderStroke(1.dp, Color(0xFFBBF7D0))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = activeCustomerObj.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = VisitThemeGreen
                                    )
                                    if (activeCustomerObj.phone.isNotBlank()) {
                                        Text(
                                            text = "الهاتف: ${activeCustomerObj.phone}",
                                            fontSize = 12.sp,
                                            color = Color(0xFF334155)
                                        )
                                    }
                                    if (activeCustomerObj.address.isNotBlank()) {
                                        Text(
                                            text = "المنطقة / العنوان: ${activeCustomerObj.address}",
                                            fontSize = 12.sp,
                                            color = Color(0xFF334155)
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 2.dp),
                                        color = Color(0xFFD1FAE5)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "الرصيد الحالي:",
                                            fontSize = 12.sp,
                                            color = Color(0xFF475569)
                                        )
                                        Text(
                                            text = when {
                                                balance > 0.01 -> "عليه ${AgroFormatter.formatMoney(balance)}"
                                                balance < -0.01 -> "له ${AgroFormatter.formatMoney(-balance)}"
                                                else -> "لا يوجد رصيد"
                                            },
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                balance > 0.01 -> VisitCategoryRed
                                                balance < -0.01 -> VisitCategoryGreen
                                                else -> Color(0xFF475569)
                                            }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "الزيارات السابقة: ${previousVisits.size}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF334155)
                                        )
                                        Text(
                                            text = "آخر زيارة: $lastVisitDate",
                                            fontSize = 12.sp,
                                            color = Color(0xFF475569)
                                        )
                                    }
                                    if (lastVisitWithLocation != null &&
                                        lastVisitWithLocation.latitude != null &&
                                        lastVisitWithLocation.longitude != null
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "آخر موقع مسجل",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = VisitThemeGreen
                                            )
                                            TextButton(
                                                onClick = {
                                                    LocationHelper.openInMaps(
                                                        context = context,
                                                        lat = lastVisitWithLocation.latitude,
                                                        lng = lastVisitWithLocation.longitude,
                                                        label = activeCustomerObj.name
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier
                                                    .height(32.dp)
                                                    .testTag("visit_existing_last_location_map_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = VisitThemeGreen,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "فتح على الخريطة",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = VisitThemeGreen
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // d) Common fields card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Visit Date (dd/MM/yyyy + date picker)
                    OutlinedTextField(
                        value = visitDate,
                        onValueChange = { visitDate = toWesternDigits(it) },
                        label = { Text("تاريخ الزيارة (يوم/شهر/سنة)") },
                        leadingIcon = {
                            IconButton(
                                onClick = { openDatePicker(visitDate) { visitDate = it } },
                                modifier = Modifier.testTag("visit_date_picker_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "اختر تاريخ الزيارة",
                                    tint = VisitThemeGreen
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = visitFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("visit_date_input")
                    )

                    // Category chips
                    Text(
                        text = "تصنيف العميل *",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = VisitThemeGreen
                    )
                    AgroSegmentedControl(
                        items = listOf(
                            SegmentOptionItem(
                                value = "current",
                                label = "عميل حالي",
                                testTag = "visit_cat_current",
                                selectedColor = VisitCategoryGreen
                            ),
                            SegmentOptionItem(
                                value = "target",
                                label = "عميل مستهدف",
                                testTag = "visit_cat_target",
                                selectedColor = VisitTargetBlue
                            ),
                            SegmentOptionItem(
                                value = "not_target",
                                label = "عميل غير مستهدف",
                                testTag = "visit_cat_not_target",
                                selectedColor = VisitCategoryGray
                            ),
                            SegmentOptionItem(
                                value = "not_possible",
                                label = "لا يمكن التعامل معه",
                                testTag = "visit_cat_not_possible",
                                selectedColor = VisitCategoryRed
                            )
                        ),
                        selectedValue = category,
                        onItemSelected = {
                            category = it
                            categoryTouched = true
                            validationError = null
                        },
                        layoutMode = AgroSegmentedLayoutMode.AUTO_GRID_WRAP,
                        minBoxWidth = 132.dp,
                        minHeight = 40.dp,
                        cornerRadius = 10.dp,
                        fontSize = 12.sp,
                        gap = 8.dp
                    )
                }
            }

            // Location card above the notes field
            val effectiveCustomerLabel = remember(isNewCustomerMode, customerName, selectedCustomer, visitToEdit) {
                if (isNewCustomerMode) {
                    customerName.trim().ifBlank { "موقع العميل" }
                } else {
                    selectedCustomer?.name?.ifBlank { null }
                        ?: visitToEdit?.customerName?.ifBlank { null }
                        ?: "موقع العميل"
                }
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("visit_location_card"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "الموقع",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = VisitThemeGreen
                    )

                    Button(
                        onClick = {
                            if (!LocationHelper.hasPermission(context)) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else {
                                fetchCurrentGpsLocation()
                            }
                        },
                        enabled = !isFetchingLocation && !isSaving,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDCFCE7),
                            contentColor = VisitThemeGreen
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .testTag("visit_capture_location_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تحديد موقعي الحالي",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (isNewCustomerMode) {
                        Text(
                            text = "يفضل تحديد الموقع وأنت عند العميل",
                            fontSize = 11.5.sp,
                            color = Color(0xFF64748B)
                        )
                    }

                    if (isFetchingLocation) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("visit_location_loading")
                        ) {
                            CircularProgressIndicator(
                                color = VisitThemeGreen,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "جاري تحديد الموقع...",
                                fontSize = 12.sp,
                                color = VisitThemeGreen,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (locationGpsDisabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "خدمة الموقع (GPS) مقفولة",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = VisitCategoryRed,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val settingsIntent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    try {
                                        context.startActivity(settingsIntent)
                                    } catch (_: Exception) {
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("visit_open_location_settings_btn")
                            ) {
                                Text(
                                    text = "فتح الإعدادات",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = VisitThemeGreen
                                )
                            }
                        }
                    }

                    if (locationError != null) {
                        Text(
                            text = locationError!!,
                            fontSize = 12.sp,
                            color = VisitCategoryRed,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("visit_location_error")
                        )
                    }

                    if (latitude != null && longitude != null) {
                        val latVal = latitude!!
                        val lngVal = longitude!!
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "تم تحديد الموقع: ${LocationHelper.formatCoordinates(latVal, lngVal)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = VisitCategoryGreen,
                                modifier = Modifier.testTag("visit_location_saved_text")
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        LocationHelper.openInMaps(
                                            context = context,
                                            lat = latVal,
                                            lng = lngVal,
                                            label = effectiveCustomerLabel
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("visit_open_map_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = VisitThemeGreen,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "فتح على الخريطة",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = VisitThemeGreen
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        latitude = null
                                        longitude = null
                                        locationError = null
                                        locationGpsDisabled = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("visit_clear_location_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = null,
                                        tint = VisitCategoryRed,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "مسح",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = VisitCategoryRed
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Visit notes
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات الزيارة") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(10.dp),
                        colors = visitFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("visit_notes_input")
                    )

                    // Optional Next Visit Date with clear button
                    OutlinedTextField(
                        value = nextVisitDate,
                        onValueChange = { nextVisitDate = toWesternDigits(it) },
                        label = { Text("ميعاد الزيارة القادمة (اختياري)") },
                        placeholder = { Text("اضغط على الأيقونة لاختيار التاريخ", fontSize = 12.sp) },
                        leadingIcon = {
                            IconButton(
                                onClick = {
                                    openDatePicker(
                                        nextVisitDate.ifBlank { AgroFormatter.currentDateString() }
                                    ) { nextVisitDate = it }
                                },
                                modifier = Modifier.testTag("visit_next_date_picker_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "اختر ميعاد الزيارة القادمة",
                                    tint = VisitThemeGreen
                                )
                            }
                        },
                        trailingIcon = {
                            if (nextVisitDate.isNotBlank()) {
                                IconButton(
                                    onClick = { nextVisitDate = "" },
                                    modifier = Modifier.testTag("visit_clear_next_date_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "مسح التاريخ",
                                        tint = Color(0xFF64748B)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = visitFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("visit_next_date_input")
                    )
                }
            }

            if (visitToEdit != null && isNewCustomerMode && liveCustomerId.isBlank() && customerName.trim().isNotBlank()) {
                OutlinedButton(
                    onClick = { showConvertCustomerDialog = true },
                    enabled = !isSaving && !isFetchingLocation,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VisitThemeGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VisitThemeGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("visit_convert_customer_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "إضافة كعميل في قائمة العملاء",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (visitToEdit != null) {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    enabled = !isSaving && !isFetchingLocation,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VisitCategoryRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VisitCategoryRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("visit_delete_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "حذف الزيارة",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showCustomerPicker) {
        CustomerPickerDialog(
            customers = activeCustomers,
            onSelect = { cust ->
                selectedCustomer = cust
                validationError = null
                showCustomerPicker = false
            },
            onDismiss = { showCustomerPicker = false }
        )
    }

    if (showConvertCustomerDialog && visitToEdit != null) {
        val previewName = customerName.trim().ifBlank { visitToEdit.customerName }
        AlertDialog(
            onDismissRequest = { showConvertCustomerDialog = false },
            title = {
                Text(
                    text = "إضافة كعميل في قائمة العملاء",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = VisitThemeGreen
                )
            },
            text = {
                Text(
                    text = "هل تريد إضافة \"$previewName\" إلى قائمة العملاء الدائمة؟",
                    fontSize = 14.sp,
                    color = Color(0xFF334155)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConvertCustomerDialog = false
                        onConvertToCustomer(
                            visitToEdit.copy(
                                customerName = previewName,
                                phone = toWesternDigits(phone.trim()),
                                area = area.trim()
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VisitThemeGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("visit_convert_customer_confirm_btn")
                ) {
                    Text("إضافة", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConvertCustomerDialog = false },
                    modifier = Modifier.testTag("visit_convert_customer_cancel_btn")
                ) {
                    Text("إلغاء", color = Color(0xFF64748B))
                }
            }
        )
    }

    if (showDeleteDialog && visitToEdit != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = {
                Text(
                    text = "حذف الزيارة",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = VisitCategoryRed
                )
            },
            text = {
                Text(
                    text = "هل تريد نقل هذه الزيارة إلى سلة المهملات؟",
                    fontSize = 14.sp,
                    color = Color(0xFF334155)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(visitToEdit)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VisitCategoryRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("visit_delete_confirm_btn")
                ) {
                    Text("نقل للسلة", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.testTag("visit_delete_cancel_btn")
                ) {
                    Text("إلغاء", color = Color(0xFF64748B))
                }
            }
        )
    }
}

@Composable
private fun CustomerPickerDialog(
    customers: List<Customer>,
    onSelect: (Customer) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    val filtered = remember(customers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) customers
        else customers.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.phone.contains(q, ignoreCase = true) ||
                it.address.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختيار العميل",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = VisitThemeGreen
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactProductSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    focusRequester = searchFocusRequester,
                    placeholder = "ابحث عن عميل",
                    testTag = "visit_customer_search_input"
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "لا يوجد عملاء مطابقون",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { cust ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(cust) }
                                    .testTag("visit_customer_option_${cust.id}"),
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = cust.name,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = VisitThemeGreen
                                    )
                                    val meta = listOf(cust.phone, cust.address)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF64748B),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = VisitThemeGreen)
            }
        }
    )
}

@Composable
private fun visitFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VisitThemeGreen,
    unfocusedBorderColor = Color(0xFFCBD5E1),
    focusedLabelColor = VisitThemeGreen,
    cursorColor = VisitThemeGreen
)

private fun parseVisitDateToCalendar(dateStr: String): Calendar? {
    val clean = toWesternDigits(dateStr.trim())
    if (clean.isBlank()) return null
    return try {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false }
        val date = sdf.parse(clean) ?: return null
        Calendar.getInstance(Locale.US).apply { time = date }
    } catch (_: Exception) {
        null
    }
}

private fun dateSortKey(dateStr: String): Long {
    return parseVisitDateToCalendar(dateStr)?.timeInMillis ?: 0L
}

private fun toWesternDigits(input: String): String {
    if (input.isEmpty()) return input
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
            in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}
