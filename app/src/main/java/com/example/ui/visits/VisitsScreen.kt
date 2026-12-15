package com.example.ui.visits

import android.widget.Toast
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserSettings
import com.example.data.model.Visit
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.AppScreen
import com.example.ui.common.AgroLogoBadge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val AgroDarkGreen = Color(0xFF145735)
private val VisitsHeaderGreen = AgroDarkGreen
private val VisitsBlue = Color(0xFF2875B8)

@Composable
fun VisitsScreen(
    visits: List<Visit>,
    settings: UserSettings = UserSettings(),
    onAddVisit: () -> Unit,
    onOpenVisit: (Visit) -> Unit,
    onBack: () -> Unit,
    onNavigate: (AppScreen) -> Unit = {},
    onOpenMap: () -> Unit = {}
) {
    val context = LocalContext.current
    val todayStr = remember { AgroFormatter.currentDateString() }
    var period by remember { mutableStateOf("day") }
    var selectedDateStr by remember { mutableStateOf(todayStr) }
    var customFrom by remember { mutableStateOf(todayStr) }
    var customTo by remember { mutableStateOf(todayStr) }
    var searchQuery by remember { mutableStateOf("") }
    var showReportMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val rangeStartStr = when (period) {
        "week" -> shiftDateDays(todayStr, -6)
        "month" -> firstDayOfMonth(todayStr)
        "custom" -> customFrom
        else -> selectedDateStr
    }
    val rangeEndStr = when (period) {
        "week" -> todayStr
        "month" -> todayStr
        "custom" -> customTo
        else -> selectedDateStr
    }
    val startMs = dateToMillis(rangeStartStr) ?: 0L
    val endMs = dateToMillis(rangeEndStr) ?: startMs

    val periodVisits = remember(visits, startMs, endMs) {
        visits.filter { v ->
            val t = dateToMillis(v.visitDate)
            t != null && t >= startMs && t <= endMs
        }
    }
    val dayVisits = remember(periodVisits, searchQuery) {
        periodVisits.filter { v ->
            searchQuery.isBlank() ||
                v.customerName.contains(searchQuery, true) ||
                v.area.contains(searchQuery, true) ||
                v.phone.contains(searchQuery, true)
        }.sortedWith(
            compareByDescending<Visit> { dateToMillis(it.visitDate) ?: 0L }
                .thenByDescending { it.visitTime }
        )
    }

    val allCustomerNameCounts = remember(visits) {
        visits.groupingBy { it.customerName.trim() }.eachCount()
    }
    val newCount = remember(dayVisits, allCustomerNameCounts) {
        dayVisits.count { (allCustomerNameCounts[it.customerName.trim()] ?: 0) <= 1 }
    }
    val existingCount = dayVisits.size - newCount

    val formattedDayLabel = when (period) {
        "week" -> "آخر 7 أيام"
        "month" -> "هذا الشهر"
        "custom" -> arabicDateLabel(rangeStartStr) + " - " + arabicDateLabel(rangeEndStr)
        else -> arabicDateLabel(selectedDateStr)
    }
    val groupedVisits = remember(dayVisits) {
        dayVisits.groupBy { normalizeDateDigits(it.visitDate.trim()) }
    }
    val groupDates = remember(groupedVisits) {
        groupedVisits.keys.sortedByDescending { dateToMillis(it) ?: 0L }
    }
    val notReady = { Toast.makeText(context, "هيتبني في المرحلة الجاية", Toast.LENGTH_SHORT).show() }

    if (showDatePicker) {
        AgroCalendarDialog(
            initialDate = selectedDateStr,
            title = "اختر اليوم",
            onDismiss = { showDatePicker = false },
            onPick = { picked ->
                selectedDateStr = picked
                period = "day"
                showDatePicker = false
            }
        )
    }
    if (showCustomDialog) {
        CustomRangeDialog(
            from = customFrom,
            to = customTo,
            onFromChange = { customFrom = it },
            onToChange = { customTo = it },
            onDismiss = { showCustomDialog = false },
            onApply = {
                period = "custom"
                showCustomDialog = false
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                    .background(VisitsHeaderGreen)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showReportMenu = true },
                        modifier = Modifier.size(34.dp).testTag("visits_menu_btn")
                    ) {
                        Icon(imageVector = Icons.Default.Menu, contentDescription = "القائمة", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = "الزيارات", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(imageVector = Icons.Default.Place, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) { AgroLogoBadge(32.dp) }
                }
                DropdownMenu(expanded = showReportMenu, onDismissRequest = { showReportMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("طباعة", fontSize = 14.sp) },
                        leadingIcon = { Icon(imageVector = Icons.Default.Print, contentDescription = null, tint = AgroDarkGreen) },
                        onClick = {
                            showReportMenu = false
                            val html = AgroExportAndPrintHelper.buildVisitsReportHtml(visits = dayVisits, dayLabel = formattedDayLabel, settings = settings)
                            AgroExportAndPrintHelper.printHtml(context = context, htmlContent = html, jobName = "كشف_زيارات_$selectedDateStr")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("مشاركة PDF", fontSize = 14.sp) },
                        leadingIcon = { Icon(imageVector = Icons.Default.PictureAsPdf, contentDescription = null, tint = Color(0xFFB91C1C)) },
                        onClick = {
                            showReportMenu = false
                            val html = AgroExportAndPrintHelper.buildVisitsReportHtml(visits = dayVisits, dayLabel = formattedDayLabel, settings = settings)
                            AgroExportAndPrintHelper.shareDocument(context = context, htmlContent = html, title = "كشف_زيارات_$selectedDateStr")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("حفظ كصورة", fontSize = 14.sp) },
                        leadingIcon = { Icon(imageVector = Icons.Default.Image, contentDescription = null, tint = VisitsBlue) },
                        onClick = {
                            showReportMenu = false
                            val html = AgroExportAndPrintHelper.buildVisitsReportHtml(visits = dayVisits, dayLabel = formattedDayLabel, settings = settings)
                            AgroExportAndPrintHelper.saveVisitsReportAsImage(context = context, html = html, dateLabel = selectedDateStr) { ok, err ->
                                Toast.makeText(context, if (ok) "تم حفظ الكشف كصورة" else (err ?: "فشل حفظ الصورة"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("تقارير المدن والمناطق", fontSize = 14.sp) },
                        leadingIcon = { Icon(imageVector = Icons.Default.Assessment, contentDescription = null, tint = AgroDarkGreen) },
                        onClick = {
                            showReportMenu = false
                            onNavigate(AppScreen.CityReports)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("رجوع", fontSize = 14.sp) },
                        leadingIcon = { Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color(0xFF475569)) },
                        onClick = {
                            showReportMenu = false
                            onBack()
                        }
                    )
                }
            }
        },
        bottomBar = { VisitsBottomBar(onNavigate = onNavigate) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFFF3F4F6))
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("visits_dashboard"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    VisitsSummaryRow(
                        total = dayVisits.size,
                        newCount = newCount,
                        existingCount = existingCount
                    )
                }
                item {
                    VisitsPeriodSelector(
                        period = period,
                        label = formattedDayLabel,
                        onSelect = { period = it },
                        onOpenCalendar = { showDatePicker = true },
                        onOpenCustom = { showCustomDialog = true }
                    )
                }
                item {
                    VisitsSearchField(query = searchQuery, onQueryChange = { searchQuery = it })
                }
                item {
                    VisitsPrimaryButton(
                        label = "تسجيل زيارة",
                        icon = Icons.Default.Add,
                        tag = "visits_add_btn",
                        onClick = onAddVisit
                    )
                }
                if (dayVisits.isEmpty()) {
                    item { VisitsEmptyState() }
                } else {
                    groupDates.forEach { dateKey ->
                        item(key = dateKey) {
                            VisitsDayCard(
                                dateKey = dateKey,
                                visitsOfDay = groupedVisits[dateKey].orEmpty(),
                                allCustomerNameCounts = allCustomerNameCounts,
                                onOpenVisit = onOpenVisit
                            )
                        }
                    }
                }
                item {
                    VisitsPrimaryButton(
                        label = "فتح الخريطة",
                        icon = Icons.Default.Map,
                        tag = "visits_map_primary_btn",
                        onClick = onOpenMap
                    )
                }
                item {
                    VisitsSecondaryNav(onOpenMap = onOpenMap, onReports = notReady)
                }
            }
        }
    }
}

@Composable
private fun VisitsSummaryRow(
    total: Int,
    newCount: Int,
    existingCount: Int
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VisitsSummaryCard(
                label = "إجمالي الزيارات",
                value = total.toString(),
                icon = Icons.Default.Assignment,
                tag = "visits_stat_total",
                modifier = Modifier.weight(1f)
            )
            VisitsSummaryCard(
                label = "عملاء جدد",
                value = newCount.toString(),
                icon = Icons.Default.Person,
                tag = "visits_stat_new",
                modifier = Modifier.weight(1f)
            )
            VisitsSummaryCard(
                label = "عملاء موجودون",
                value = existingCount.toString(),
                icon = Icons.Default.Group,
                tag = "visits_stat_existing",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun VisitsSummaryCard(
    label: String,
    value: String,
    icon: ImageVector,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE6EAE7))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AgroDarkGreen,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AgroDarkGreen
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF5B6B60),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VisitsPeriodSelector(
    period: String,
    label: String,
    onSelect: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenCustom: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "اختيار الفترة",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onOpenCalendar,
                modifier = Modifier.size(28.dp).testTag("visits_calendar_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = "اختيار يوم",
                    tint = AgroDarkGreen,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = label,
                fontSize = 12.sp,
                color = Color(0xFF64748B),
                modifier = Modifier.testTag("visits_period_label")
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VisitsPeriodChip("اليوم", period == "day", "visits_period_day", Modifier.weight(1f)) { onSelect("day") }
            VisitsPeriodChip("الأسبوع", period == "week", "visits_period_week", Modifier.weight(1f)) { onSelect("week") }
            VisitsPeriodChip("الشهر", period == "month", "visits_period_month", Modifier.weight(1f)) { onSelect("month") }
            VisitsPeriodChip("فترة مخصصة", period == "custom", "visits_period_custom", Modifier.weight(1f)) { onOpenCustom() }
        }
    }
}

@Composable
private fun VisitsPeriodChip(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.height(30.dp).clickable { onClick() }.testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) AgroDarkGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) AgroDarkGreen else Color(0xFFE6EAE7))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else Color(0xFF3C4A40),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VisitsSearchField(query: String, onQueryChange: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = Color(0xFF64748B),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = Color(0xFF334155)),
                modifier = Modifier.weight(1f).testTag("visits_search_input"),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "ابحث بالاسم أو المدينة أو المنطقة",
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
}

@Composable
private fun VisitsPrimaryButton(label: String, icon: ImageVector, tag: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clickable { onClick() }
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = AgroDarkGreen
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun VisitsSecondaryNav(
    onReports: () -> Unit,
    onOpenMap: () -> Unit = {},
    onPlan: () -> Unit = {}
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clickable { onReports() }
            .testTag("visits_reports_btn"),
        shape = RoundedCornerShape(13.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFD9E1DA))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Assessment,
                contentDescription = null,
                tint = AgroDarkGreen,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "تقارير الزيارات",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AgroDarkGreen
            )
        }
    }
}

@Composable
private fun VisitsDayCard(
    dateKey: String,
    visitsOfDay: List<Visit>,
    allCustomerNameCounts: Map<String, Int>,
    onOpenVisit: (Visit) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE6EAE7))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = arabicDateLabel(dateKey),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF12261B)
                )
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFE8F5E9)
                ) {
                    Text(
                        text = "${visitsOfDay.size} زيارات",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            visitsOfDay.forEachIndexed { idx, v ->
                if (idx > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
                val isNew = (allCustomerNameCounts[v.customerName.trim()] ?: 0) <= 1
                VisitsRow(
                    visit = v,
                    isNewCustomer = isNew,
                    onClick = { onOpenVisit(v) }
                )
            }
        }
    }
}

@Composable
private fun VisitsRow(
    visit: Visit,
    isNewCustomer: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp)
            .testTag("visit_row_" + visit.id)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (visit.customerName.isBlank()) "زيارة" else visit.customerName,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF12261B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isNewCustomer) Color(0xFFE8F5E9) else Color(0xFFEAF1FB)
            ) {
                Text(
                    text = if (isNewCustomer) "عميل جديد" else "عميل موجود",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isNewCustomer) AgroDarkGreen else Color(0xFF1D4ED8),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val detailsText = buildString {
                append(visit.visitDate)
                if (visit.visitTime.isNotBlank()) {
                    append(" · ")
                    append(visit.visitTime)
                }
                if (visit.area.isNotBlank()) {
                    append(" · ")
                    append(visit.area)
                }
            }
            Text(
                text = detailsText,
                fontSize = 12.sp,
                color = Color(0xFF64748B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (visit.latitude != null && visit.longitude != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "موقع الزيارة",
                    tint = AgroDarkGreen.copy(alpha = 0.6f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun VisitsEmptyState() {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 170.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7EAEE))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = Icons.Default.Place, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "لا توجد زيارات في هذه الفترة", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = "سجّل زيارة جديدة أو غيّر الفترة", fontSize = 11.sp, color = Color(0xFF94A3B8))
        }
    }
}

@Composable
private fun AgroCalendarDialog(initialDate: String, title: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val initialCal = parseDateString(normalizeDateDigits(initialDate)) ?: Calendar.getInstance(Locale.US)
    var year by remember { mutableStateOf(initialCal.get(Calendar.YEAR)) }
    var month by remember { mutableStateOf(initialCal.get(Calendar.MONTH)) }
    val selectedKey = normalizeDateDigits(initialDate)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = "إلغاء", fontSize = 13.sp) }
        },
        title = {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { if (month == 0) { month = 11; year -= 1 } else { month -= 1 } }) {
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "الشهر السابق", tint = AgroDarkGreen)
                    }
                    Text(
                        text = arabicMonthName(month) + " " + year.toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    IconButton(onClick = { if (month == 11) { month = 0; year += 1 } else { month += 1 } }) {
                        Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = "الشهر التالي", tint = AgroDarkGreen)
                    }
                }
                val cells = ArrayList<String>()
                repeat(firstWeekdayOffset(year, month)) { cells.add("") }
                for (d in 1..daysInMonth(year, month)) { cells.add(d.toString()) }
                cells.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { cell ->
                            Box(modifier = Modifier.weight(1f).height(32.dp), contentAlignment = Alignment.Center) {
                                if (cell.isNotEmpty()) {
                                    val dayStr = pad2(cell.toInt()) + "/" + pad2(month + 1) + "/" + year.toString()
                                    val isSel = dayStr == selectedKey
                                    Text(
                                        text = cell,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSel) Color.White else Color(0xFF0F172A),
                                        modifier = Modifier
                                            .clickable { onPick(dayStr) }
                                            .background(if (isSel) AgroDarkGreen else Color.Transparent, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    )
}

@Composable
private fun CustomRangeDialog(
    from: String,
    to: String,
    onFromChange: (String) -> Unit,
    onToChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    var picking by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onApply) { Text(text = "تطبيق", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "إلغاء", fontSize = 13.sp) }
        },
        title = {
            Text(text = "فترة مخصصة", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { picking = "from" }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "من", fontSize = 12.5.sp, color = Color(0xFF475569))
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = arabicDateLabel(from), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { picking = "to" }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "إلى", fontSize = 12.5.sp, color = Color(0xFF475569))
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = arabicDateLabel(to), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                }
            }
        }
    )
    if (picking.isNotEmpty()) {
        AgroCalendarDialog(
            initialDate = if (picking == "from") from else to,
            title = if (picking == "from") "من تاريخ" else "إلى تاريخ",
            onDismiss = { picking = "" },
            onPick = { picked ->
                if (picking == "from") onFromChange(picked) else onToChange(picked)
                picking = ""
            }
        )
    }
}

private fun parseDateString(dateStr: String): Calendar? {
    val clean = normalizeDateDigits(dateStr.trim())
    return try {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false }
        val d = sdf.parse(clean) ?: return null
        Calendar.getInstance(Locale.US).apply { time = d }
    } catch (_: Exception) {
        null
    }
}

private fun shiftDateDays(dateStr: String, deltaDays: Int): String {
    val cal = parseDateString(dateStr) ?: Calendar.getInstance(Locale.US)
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(cal.time)
}

private fun arabicWeekdayName(dayOfWeek: Int): String = when (dayOfWeek) {
    Calendar.SATURDAY -> "السبت"
    Calendar.SUNDAY -> "الأحد"
    Calendar.MONDAY -> "الاثنين"
    Calendar.TUESDAY -> "الثلاثاء"
    Calendar.WEDNESDAY -> "الأربعاء"
    Calendar.THURSDAY -> "الخميس"
    Calendar.FRIDAY -> "الجمعة"
    else -> ""
}

private fun normalizeDateDigits(input: String): String {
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

private fun dateToMillis(dateStr: String): Long? {
    val cal = parseDateString(normalizeDateDigits(dateStr.trim())) ?: return null
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun firstDayOfMonth(dateStr: String): String {
    val cal = parseDateString(normalizeDateDigits(dateStr)) ?: Calendar.getInstance(Locale.US)
    return pad2(1) + "/" + pad2(cal.get(Calendar.MONTH) + 1) + "/" + cal.get(Calendar.YEAR)
}

private fun pad2(v: Int): String = if (v < 10) "0" + v.toString() else v.toString()

private fun arabicMonthName(month: Int): String = when (month) {
    0 -> "يناير"
    1 -> "فبراير"
    2 -> "مارس"
    3 -> "أبريل"
    4 -> "مايو"
    5 -> "يونيو"
    6 -> "يوليو"
    7 -> "أغسطس"
    8 -> "سبتمبر"
    9 -> "أكتوبر"
    10 -> "نوفمبر"
    else -> "ديسمبر"
}

private fun arabicDateLabel(dateStr: String): String {
    val cal = parseDateString(normalizeDateDigits(dateStr)) ?: return dateStr
    return cal.get(Calendar.DAY_OF_MONTH).toString() + " " + arabicMonthName(cal.get(Calendar.MONTH)) + " " + cal.get(Calendar.YEAR).toString()
}

private fun daysInMonth(year: Int, month: Int): Int {
    val c = Calendar.getInstance(Locale.US)
    c.set(year, month, 1)
    return c.getActualMaximum(Calendar.DAY_OF_MONTH)
}

private fun firstWeekdayOffset(year: Int, month: Int): Int {
    val c = Calendar.getInstance(Locale.US)
    c.set(year, month, 1)
    return c.get(Calendar.DAY_OF_WEEK) - 1
}

@Composable
private fun VisitsBottomBar(onNavigate: (AppScreen) -> Unit) {
    Surface(color = Color.White, shadowElevation = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("visits_bottom_bar"),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VisitsNavItem("الرئيسية", Icons.Default.Home, false) { onNavigate(AppScreen.Dashboard) }
            VisitsNavItem("الأصناف", Icons.Default.Science, false) { onNavigate(AppScreen.Products) }
            VisitsNavItem("المخزن", Icons.Default.Inventory, false) { onNavigate(AppScreen.Warehouse) }
            VisitsNavItem("الزيارات", Icons.Default.Place, true) { }
            VisitsNavItem("المزيد", Icons.Default.MoreHoriz, false) { onNavigate(AppScreen.More) }
        }
    }
}

@Composable
private fun VisitsNavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .background(if (selected) Color(0xFFDCFCE7) else Color.Transparent, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) AgroDarkGreen else Color(0xFF64748B),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) AgroDarkGreen else Color(0xFF64748B)
        )
    }
}
