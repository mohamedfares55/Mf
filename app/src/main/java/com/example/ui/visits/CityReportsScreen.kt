package com.example.ui.visits

import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.UserSettings
import com.example.data.model.Visit
import com.example.ui.AppScreen
import com.example.ui.common.AgroLogoBadge
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val CityReportGreen = Color(0xFF145735)
private val CityReportMuted = Color(0xFF64748B)
private val CityReportBorder = Color(0xFFE6EAE7)
private val CityReportBg = Color(0xFFF3F4F6)

// المدن اللي الشغل فيها — بتتستخدم عشان نعرف المدينة من خانة «المنطقة أو المكان» المسجلة
// في الزيارة، والمحافظة اللي المدينة دي تبعها.
private val CityReportKnownCities: List<Pair<String, String>> = listOf(
    "النوبارية" to "محافظة البحيرة",
    "إيتاي البارود" to "محافظة البحيرة",
    "ايتاي البارود" to "محافظة البحيرة",
    "كفر الدوار" to "محافظة البحيرة",
    "أبو المطامير" to "محافظة البحيرة",
    "ابو المطامير" to "محافظة البحيرة",
    "دمنهور" to "محافظة البحيرة",
    "رشيد" to "محافظة البحيرة",
    "إدكو" to "محافظة البحيرة",
    "ادكو" to "محافظة البحيرة",
    "كفر الزيات" to "محافظة الغربية",
    "حوش عيسى" to "محافظة البحيرة",
    "الدلنجات" to "محافظة البحيرة",
    "المحمودية" to "محافظة البحيرة",
    "الرحمانية" to "محافظة البحيرة",
    "شبراخيت" to "محافظة البحيرة",
    "بدر" to "محافظة البحيرة",
    "كوم حمادة" to "محافظة البحيرة",
    "وادي النطرون" to "محافظة البحيرة",
    "العلمين" to "محافظة مطروح",
    "الحمام" to "محافظة مطروح",
    "أبو حمص" to "محافظة البحيرة",
    "ابو حمص" to "محافظة البحيرة"
)

private const val CITY_NO_CITY = "غير محدد"
private val CitySubSeparators: List<String> = listOf(" - ", " – ", " / ", " ، ", "،", "/", "-")

private data class CityCustomer(
    val key: String,
    val name: String,
    val village: String,
    val lastDate: String,
    val lastTime: String,
    val note: String,
    val count: Int,
    val lastVisit: Visit
)

private data class CityGroup(
    val name: String,
    val governorate: String,
    val visits: List<Visit>,
    val villages: List<Pair<String, Int>>,
    val customers: List<CityCustomer>
) {
    val totalVisits: Int get() = visits.size
    val uniqueCustomers: Int get() = customers.size
    val areasCount: Int get() = if (villages.isEmpty()) 1 else villages.size
}

private fun cityNormalize(text: String): String = text.trim().replace(Regex("\\s+"), " ")

private fun citySplitArea(area: String): Pair<String, String> {
    val a = cityNormalize(area)
    if (a.isBlank()) return CITY_NO_CITY to ""
    for (sep in CitySubSeparators) {
        val idx = a.indexOf(sep)
        if (idx > 0) {
            val head = a.substring(0, idx).trim()
            val tail = a.substring(idx + sep.length).trim()
            if (head.isNotBlank() && tail.isNotBlank()) return head to tail
        }
    }
    return a to ""
}

private fun cityOf(area: String): String = citySplitArea(area).first

private fun subAreaOf(area: String): String = citySplitArea(area).second

private fun governorateOf(city: String): String {
    val hit = CityReportKnownCities.firstOrNull { city.contains(it.first) }
    return hit?.second ?: "غير محددة"
}

private fun customerKeyOf(v: Visit): String =
    if (v.customerId.isNotBlank()) "id:" + v.customerId
    else "name:" + cityNormalize(v.customerName) + "|" + cityNormalize(v.phone)

private fun visitMillis(v: Visit): Long = cityDateToMillis(v.visitDate) ?: 0L

private fun buildCityGroups(list: List<Visit>): List<CityGroup> {
    val byCity = list.groupBy { cityOf(it.area) }
    return byCity.map { (city, cityVisits) ->
        val villages = cityVisits
            .map { subAreaOf(it.area) }
            .filter { it.isNotBlank() }
            .groupBy { it }
            .map { (name, vs) -> name to vs.size }
            .sortedByDescending { it.second }
        val customers = cityVisits
            .groupBy { customerKeyOf(it) }
            .map { (key, vs) ->
                val sorted = vs.sortedByDescending { visitMillis(it) }
                val last = sorted.first()
                CityCustomer(
                    key = key,
                    name = last.customerName.ifBlank { "بدون اسم" },
                    village = subAreaOf(last.area).ifBlank { city },
                    lastDate = last.visitDate,
                    lastTime = last.visitTime,
                    note = sorted.firstOrNull { it.notes.isNotBlank() }?.notes ?: "",
                    count = vs.size,
                    lastVisit = last
                )
            }
            .sortedByDescending { it.lastVisit.visitDate }
        CityGroup(
            name = city,
            governorate = governorateOf(city),
            visits = cityVisits.sortedByDescending { visitMillis(it) },
            villages = villages,
            customers = customers
        )
    }.sortedByDescending { it.totalVisits }
}

@Composable
fun CityReportsScreen(
    visits: List<Visit>,
    settings: UserSettings = UserSettings(),
    onOpenVisit: (Visit) -> Unit,
    onApplyAreaFix: (List<Visit>) -> Unit = {},
    onNavigate: (AppScreen) -> Unit = {},
    onBack: () -> Unit
) {
    val todayStr = remember { cityTodayString() }
    var period by remember { mutableStateOf("month") }
    var selectedDay by remember { mutableStateOf(todayStr) }
    var customFrom by remember { mutableStateOf(cityFirstDayOfMonth(todayStr)) }
    var customTo by remember { mutableStateOf(todayStr) }
    var selectedCity by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showFixDialog by remember { mutableStateOf(false) }

    val rangeStart = when (period) {
        "day" -> selectedDay
        "week" -> cityShiftDays(todayStr, -6)
        "month" -> cityFirstDayOfMonth(todayStr)
        "custom" -> customFrom
        else -> selectedDay
    }
    val rangeEnd = when (period) {
        "day" -> selectedDay
        "custom" -> customTo
        else -> todayStr
    }
    val startMs = cityDateToMillis(rangeStart) ?: 0L
    val endMs = cityDateToMillis(rangeEnd) ?: startMs
    val lo = minOf(startMs, endMs)
    val hi = maxOf(startMs, endMs)

    val periodVisits = remember(visits, lo, hi) {
        visits.filter { v ->
            val ms = cityDateToMillis(v.visitDate)
            ms != null && ms in lo..hi
        }
    }

    val groups = remember(periodVisits) { buildCityGroups(periodVisits) }
    val activeGroup = groups.firstOrNull { it.name == selectedCity } ?: groups.firstOrNull()

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                    .background(CityReportGreen)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(34.dp).testTag("city_report_menu_btn")
                    ) {
                        Icon(imageVector = Icons.Default.Menu, contentDescription = "القائمة", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "تقارير المدن والمناطق",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Place,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) { AgroLogoBadge(32.dp) }
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("رجوع", fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                tint = Color(0xFF475569)
                            )
                        },
                        onClick = {
                            showMenu = false
                            onBack()
                        }
                    )
                }
            }
        },
        bottomBar = { CityReportBottomBar(onNavigate = onNavigate) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(CityReportBg)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("city_reports_screen"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item {
                    CityReportPeriodSelector(
                        period = period,
                        label = cityRangeLabel(rangeStart, rangeEnd),
                        onSelect = { period = it },
                        onOpenCustom = { showCustomDialog = true }
                    )
                }

                if (groups.isEmpty()) {
                    item { CityReportEmptyState() }
                } else {
                    item {
                        Text(
                            text = "المدينة",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CityReportGreen,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            groups.take(4).forEach { g ->
                                CityPill(
                                    label = g.name + " · " + g.totalVisits.toString(),
                                    selected = g.name == activeGroup?.name,
                                    tag = "city_pill_" + g.name,
                                    onClick = { selectedCity = g.name }
                                )
                            }
                        }
                    }
                    if (groups.size > 4) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                groups.drop(4).take(4).forEach { g ->
                                    CityPill(
                                        label = g.name + " · " + g.totalVisits.toString(),
                                        selected = g.name == activeGroup?.name,
                                        tag = "city_pill_more_" + g.name,
                                        onClick = { selectedCity = g.name }
                                    )
                                }
                            }
                        }
                    }

                    val group = activeGroup
                    if (group != null) {
                        item {
                            CitySummaryCard(
                                group = group,
                                onFixName = { showFixDialog = true }
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "العملاء والزيارات",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CityReportGreen
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = "الأحدث أولًا",
                                    fontSize = 12.sp,
                                    color = CityReportMuted
                                )
                            }
                        }
                        items(group.customers, key = { it.key }) { c ->
                            CityCustomerCard(customer = c, onClick = { onOpenVisit(c.lastVisit) })
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CityCustomRangeDialog(
            from = customFrom,
            to = customTo,
            onDismiss = { showCustomDialog = false },
            onConfirm = { f, t ->
                customFrom = f
                customTo = t
                period = "custom"
                showCustomDialog = false
            }
        )
    }

    if (showFixDialog && activeGroup != null) {
        CityFixNameDialog(
            currentName = activeGroup.name,
            onDismiss = { showFixDialog = false },
            onConfirm = { newName ->
                val fixed = activeGroup.visits.map { v ->
                    v.copy(area = cityRenameArea(v.area, activeGroup.name, newName))
                }
                selectedCity = newName
                showFixDialog = false
                onApplyAreaFix(fixed)
            }
        )
    }
}

private fun cityRenameArea(area: String, oldCity: String, newCity: String): String {
    val a = cityNormalize(area)
    if (a.isBlank() || a == oldCity) return newCity
    return a.replace(oldCity, newCity)
}

@Composable
private fun CityReportPeriodSelector(
    period: String,
    label: String,
    onSelect: (String) -> Unit,
    onOpenCustom: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "اختيار الفترة",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = CityReportGreen
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onOpenCustom,
                modifier = Modifier.size(28.dp).testTag("city_report_calendar_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = "فترة مخصصة",
                    tint = CityReportGreen,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(text = label, fontSize = 12.sp, color = CityReportMuted)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CityPeriodChip("اليوم", period == "day", "city_period_day", Modifier.weight(1f)) { onSelect("day") }
            CityPeriodChip("الأسبوع", period == "week", "city_period_week", Modifier.weight(1f)) { onSelect("week") }
            CityPeriodChip("الشهر", period == "month", "city_period_month", Modifier.weight(1f)) { onSelect("month") }
            CityPeriodChip("فترة مخصصة", period == "custom", "city_period_custom", Modifier.weight(1f)) { onOpenCustom() }
        }
    }
}

@Composable
private fun CityPeriodChip(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.height(30.dp).clickable { onClick() }.testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CityReportGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) CityReportGreen else CityReportBorder)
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
private fun CityPill(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.height(30.dp).clickable { onClick() }.testTag(tag),
        shape = RoundedCornerShape(15.dp),
        color = if (selected) Color(0xFFE8F5E9) else Color.White,
        border = BorderStroke(1.dp, if (selected) CityReportGreen else Color(0xFFD9E1DA))
    ) {
        Box(modifier = Modifier.padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CityReportGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CitySummaryCard(
    group: CityGroup,
    onFixName: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("city_summary_card"),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CityReportBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF12261B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(text = group.governorate, fontSize = 11.sp, color = CityReportMuted)
                }
                Surface(
                    modifier = Modifier.clickable { onFixName() }.testTag("city_fix_name_btn"),
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFFF3FAF5),
                    border = BorderStroke(1.dp, Color(0xFFCDE3D3))
                ) {
                    Text(
                        text = "تصحيح الاسم",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CityReportGreen,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CityStatBox(group.totalVisits.toString(), "إجمالي الزيارات", "city_stat_total", Modifier.weight(1f))
                CityStatBox(group.uniqueCustomers.toString(), "عملاء فريدين", "city_stat_customers", Modifier.weight(1f))
                CityStatBox(group.areasCount.toString(), "قرى ومناطق", "city_stat_villages", Modifier.weight(1f))
            }
            if (group.villages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    group.villages.take(4).forEach { (name, count) ->
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = Color(0xFFE8F5E9)
                        ) {
                            Text(
                                text = name + " · " + count.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CityReportGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            CityMiniMap(points = group.visits.mapNotNull { v ->
                val lat = v.latitude
                val lon = v.longitude
                if (lat != null && lon != null) lat to lon else null
            })
        }
    }
}

@Composable
private fun CityStatBox(value: String, label: String, tag: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF6F9F7),
        border = BorderStroke(1.dp, CityReportBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CityReportGreen)
            Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF5B6B60))
        }
    }
}

@Composable
private fun CityMiniMap(points: List<Pair<Double, Double>>) {
    if (points.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(91.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF1F5F2)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "لا توجد مواقع مسجلة لهذه المدينة", fontSize = 11.sp, color = CityReportMuted)
        }
        return
    }
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(91.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag("city_report_map"),
        factory = { ctx ->
            Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            Configuration.getInstance().userAgentValue = ctx.packageName
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(false)
                setBuiltInZoomControls(false)
                zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                isClickable = false
                isFocusable = false
            }
        },
        update = { mv ->
            try {
                mv.overlays.clear()
                val pin = cityPinDrawable(mv.context)
                points.forEach { p ->
                    val marker = Marker(mv)
                    marker.position = GeoPoint(p.first, p.second)
                    marker.icon = pin
                    marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    mv.overlays.add(marker)
                }
                val lats = points.map { it.first }
                val lons = points.map { it.second }
                mv.post {
                    try {
                        if (points.size == 1) {
                            mv.controller.setZoom(14.0)
                            mv.controller.setCenter(GeoPoint(points[0].first, points[0].second))
                        } else {
                            val box = BoundingBox(lats.maxOrNull() ?: 0.0, lons.maxOrNull() ?: 0.0, lats.minOrNull() ?: 0.0, lons.minOrNull() ?: 0.0)
                            mv.zoomToBoundingBox(box, false, 40)
                        }
                    } catch (e: Exception) {
                    }
                }
                mv.invalidate()
            } catch (e: Exception) {
            }
        }
    )
}

private fun cityPinDrawable(ctx: Context): android.graphics.drawable.Drawable {
    val density = ctx.resources.displayMetrics.density
    val size = (18 * density).toInt().coerceAtLeast(18)
    val drawable = android.graphics.drawable.GradientDrawable()
    drawable.shape = android.graphics.drawable.GradientDrawable.OVAL
    drawable.setColor(android.graphics.Color.parseColor("#1F8A4C"))
    drawable.setStroke((2 * density).toInt().coerceAtLeast(1), android.graphics.Color.WHITE)
    drawable.setSize(size, size)
    return drawable
}

@Composable
private fun CityCustomerCard(customer: CityCustomer, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.testTag("city_customer_row"),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CityReportBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFFE8F5E9)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = null,
                    tint = CityReportGreen,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer.name,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF12261B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = customer.village + " · " + customer.lastDate +
                        (if (customer.lastTime.isBlank()) "" else " · " + customer.lastTime),
                    fontSize = 11.sp,
                    color = CityReportMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (customer.note.isNotBlank()) {
                    Text(
                        text = customer.note,
                        fontSize = 11.sp,
                        color = Color(0xFF475569),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(shape = RoundedCornerShape(15.dp), color = Color(0xFFE8F5E9)) {
                Text(
                    text = customer.count.toString() + " زيارات",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CityReportGreen,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CityReportEmptyState() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CityReportBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Place,
                contentDescription = null,
                tint = CityReportMuted,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "لا توجد زيارات في الفترة المختارة", fontSize = 13.sp, color = CityReportMuted)
        }
    }
}

@Composable
private fun CityCustomRangeDialog(
    from: String,
    to: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var fromText by remember { mutableStateOf(from) }
    var toText by remember { mutableStateOf(to) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("فترة مخصصة", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = fromText,
                    onValueChange = { fromText = it },
                    label = { Text("من (يوم/شهر/سنة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("city_custom_from")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = toText,
                    onValueChange = { toText = it },
                    label = { Text("إلى (يوم/شهر/سنة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("city_custom_to")
                )
                if (error.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = error, fontSize = 12.sp, color = Color(0xFFB91C1C))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val f = cityNormalizeDate(fromText)
                val t = cityNormalizeDate(toText)
                if (cityDateToMillis(f) == null || cityDateToMillis(t) == null) {
                    error = "اكتب التاريخ بالشكل 15/12/2026"
                } else {
                    onConfirm(f, t)
                }
            }) { Text("تأكيد") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun CityFixNameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(if (currentName == CITY_NO_CITY) "" else currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصحيح اسم المدينة", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    text = "هيتغيّر اسم المدينة في كل الزيارات المسجلة باسم «$currentName».",
                    fontSize = 12.sp,
                    color = CityReportMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المدينة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("city_fix_name_field")
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val clean = cityNormalize(name)
                if (clean.isNotBlank()) onConfirm(clean)
            }) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun CityReportBottomBar(onNavigate: (AppScreen) -> Unit) {
    Surface(color = Color.White, shadowElevation = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("city_reports_bottom_bar"),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CityNavItem("الرئيسية", Icons.Default.Home, false) { onNavigate(AppScreen.Dashboard) }
            CityNavItem("الأصناف", Icons.Default.Science, false) { onNavigate(AppScreen.Products) }
            CityNavItem("المخزن", Icons.Default.Inventory, false) { onNavigate(AppScreen.Warehouse) }
            CityNavItem("الزيارات", Icons.Default.Place, true) { }
            CityNavItem("المزيد", Icons.Default.MoreHoriz, false) { onNavigate(AppScreen.More) }
        }
    }
}

@Composable
private fun CityNavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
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
                tint = if (selected) CityReportGreen else CityReportMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) CityReportGreen else CityReportMuted
        )
    }
}

private fun cityNormalizeDate(input: String): String {
    val western = input.map { ch ->
        when (ch) {
            in '\u0660'..'\u0669' -> ('0' + (ch - '\u0660'))
            in '\u06F0'..'\u06F9' -> ('0' + (ch - '\u06F0'))
            else -> ch
        }
    }.joinToString("").trim().replace('-', '/').replace('.', '/')
    return western
}

private fun cityParseDate(dateStr: String): Calendar? {
    val clean = cityNormalizeDate(dateStr)
    return try {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        sdf.isLenient = false
        val d = sdf.parse(clean) ?: return null
        Calendar.getInstance().apply { time = d }
    } catch (e: Exception) {
        null
    }
}

private fun cityDateToMillis(dateStr: String): Long? = cityParseDate(dateStr)?.timeInMillis

private fun cityTodayString(): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Calendar.getInstance().time)

private fun cityShiftDays(dateStr: String, deltaDays: Int): String {
    val cal = cityParseDate(dateStr) ?: Calendar.getInstance()
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(cal.time)
}

private fun cityFirstDayOfMonth(dateStr: String): String {
    val cal = cityParseDate(dateStr) ?: Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(cal.time)
}

private fun cityMonthName(month: Int): String = when (month) {
    1 -> "يناير"
    2 -> "فبراير"
    3 -> "مارس"
    4 -> "أبريل"
    5 -> "مايو"
    6 -> "يونيو"
    7 -> "يوليو"
    8 -> "أغسطس"
    9 -> "سبتمبر"
    10 -> "أكتوبر"
    11 -> "نوفمبر"
    12 -> "ديسمبر"
    else -> ""
}

private fun cityRangeLabel(startStr: String, endStr: String): String {
    val start = cityParseDate(startStr) ?: return startStr + " – " + endStr
    val end = cityParseDate(endStr) ?: return startStr + " – " + endStr
    val sd = start.get(Calendar.DAY_OF_MONTH)
    val ed = end.get(Calendar.DAY_OF_MONTH)
    val sm = cityMonthName(start.get(Calendar.MONTH) + 1)
    val em = cityMonthName(end.get(Calendar.MONTH) + 1)
    val sy = start.get(Calendar.YEAR)
    val ey = end.get(Calendar.YEAR)
    return if (sy == ey && start.get(Calendar.MONTH) == end.get(Calendar.MONTH)) {
        sd.toString() + " – " + ed.toString() + " " + em + " " + ey
    } else {
        sd.toString() + " " + sm + " – " + ed.toString() + " " + em + " " + ey
    }
}
