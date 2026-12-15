package com.example.ui.visits

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import org.osmdroid.views.overlay.Overlay
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.Visit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

private val MapGreen = Color(0xFF145735)

private class OsmStandardSource : XYTileSource(
    "OSMStandard",
    0,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors"
)

private class EsriStreetSource : OnlineTileSourceBase(
    "EsriWorldStreet",
    0,
    19,
    256,
    ".png",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"),
    "Esri, HERE, Garmin, © OpenStreetMap contributors"
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        return baseUrl + z + "/" + y + "/" + x
    }
}

private fun greenPin(): Drawable {
    val d = GradientDrawable()
    d.shape = GradientDrawable.OVAL
    d.setColor(0xFF1F8A4C.toInt())
    d.setStroke(4, 0xFFFFFFFF.toInt())
    d.setSize(46, 46)
    return d
}

private fun isOnline(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (e: Exception) {
        true
    }
}


private fun osmTileWorks(userAgent: String): Boolean {
    var conn: java.net.HttpURLConnection? = null
    return try {
        val url = java.net.URL("https://tile.openstreetmap.org/11/1180/860.png")
        conn = url.openConnection() as java.net.HttpURLConnection
        conn.setRequestProperty("User-Agent", userAgent)
        conn.connectTimeout = 6000
        conn.readTimeout = 6000
        conn.responseCode == 200
    } catch (e: Exception) {
        false
    } finally {
        try { conn?.disconnect() } catch (e: Exception) { }
    }
}

private fun visitSortKey(v: Visit): String {
    val parts = v.visitDate.split("/")
    val y = parts.getOrNull(2)?.trim() ?: ""
    val m = parts.getOrNull(1)?.trim()?.padStart(2, '0') ?: ""
    val d = parts.getOrNull(0)?.trim()?.padStart(2, '0') ?: ""
    return y + m + d + " " + v.visitTime
}

private fun customerKey(v: Visit): String =
    if (v.customerId.isNotBlank()) v.customerId else v.customerName.trim()

private class LabelsOverlay(
    private val points: List<Pair<GeoPoint, String>>,
    initiallyShow: Boolean = false
) : Overlay() {
    private val textPaint = Paint().apply {
        color = 0xFF0F172A.toInt()
        textSize = 28f
        isAntiAlias = true
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val bgPaint = Paint().apply {
        color = 0xF2FFFFFF.toInt()
        isAntiAlias = true
    }
    var show: Boolean = initiallyShow

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (!show) return
        val projection = mapView.projection ?: return
        points.forEach { pair ->
            try {
                val label = pair.second
                if (label.isBlank()) return@forEach
                val p = projection.toPixels(pair.first, null)
                val w = textPaint.measureText(label)
                canvas.drawRoundRect(p.x - w / 2f - 6f, p.y - 66f, p.x + w / 2f + 6f, p.y - 26f, 8f, 8f, bgPaint)
                canvas.drawText(label, p.x.toFloat(), p.y - 38f, textPaint)
            } catch (e: Exception) { }
        }
    }
}
private fun applyLabels(mapView: MapView, show: Boolean) {
    try {
        mapView.overlays.toList().forEach { o ->
            if (o is LabelsOverlay) o.show = show
        }
        mapView.invalidate()
    } catch (e: Exception) { }
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

private fun navigateTo(context: Context, v: Visit) {
    val lat = v.latitude
    val lng = v.longitude
    if (lat == null || lng == null) return
    val label = Uri.encode(v.customerName.ifBlank { "زيارة" })
    val uri = Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng + "(" + label + ")")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (e: Exception) {
        Toast.makeText(context, "مفيش تطبيق خرائط على الجهاز", Toast.LENGTH_SHORT).show()
    }
}
private fun drawMarkers(mapView: MapView, list: List<Visit>, onPick: (Int) -> Unit) {
    try {
        val shouldShowLabels = mapView.zoomLevelDouble >= 13.0
        mapView.overlays.removeAll { it is Marker }
        mapView.overlays.removeAll { it is LabelsOverlay }
        mapView.overlays.add(LabelsOverlay(
            points = list.map {
                GeoPoint(it.latitude ?: 0.0, it.longitude ?: 0.0) to it.customerName.ifBlank { "زيارة" }
            },
            initiallyShow = shouldShowLabels
        ))
        list.forEachIndexed { idx, v ->
            val m = Marker(mapView)
            m.position = GeoPoint(v.latitude ?: 0.0, v.longitude ?: 0.0)
            m.icon = greenPin()
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            m.title = v.customerName
            m.setOnMarkerClickListener { _, _ ->
                onPick(idx)
                true
            }
            mapView.overlays.add(m)
        }
        applyLabels(mapView, shouldShowLabels)
        mapView.invalidate()
    } catch (e: Exception) { }
}

@Composable
fun VisitsMapScreen(
    visits: List<Visit>,
    onOpenVisit: (Visit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedIndex by remember { mutableStateOf(-1) }
    var tab by remember { mutableStateOf("visits") }
    var online by remember { mutableStateOf(isOnline(context)) }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var credit by remember { mutableStateOf("© OpenStreetMap contributors") }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            scope.launch {
                try {
                    val loc = LocationHelper.getCurrentLocation(context)
                    if (loc != null) {
                        mapView?.controller?.animateTo(GeoPoint(loc.latitude, loc.longitude), 15.0, 600L)
                    }
                } catch (e: Exception) { }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { mapView?.onPause() } catch (e: Exception) { }
            try { mapView?.onDetach() } catch (e: Exception) { }
            mapView = null
        }
    }

    LaunchedEffect(Unit) {
        delay(400)
        try {
            if (!hasLocationPermission(context)) {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        } catch (e: Exception) { }
    }

    val pinnedVisits = remember(visits) {
        val best = LinkedHashMap<String, Visit>()
        visits.filter { it.latitude != null && it.longitude != null }.forEach { v ->
            val k = customerKey(v).ifBlank { v.id }
            val cur = best[k]
            if (cur == null || visitSortKey(v) > visitSortKey(cur)) best[k] = v
        }
        best.values.toList()
    }
    val pinnedCustomers = pinnedVisits
    val items: List<Visit> = if (tab == "customers") pinnedCustomers else pinnedVisits

    LaunchedEffect(Unit) {
        while (true) {
            online = isOnline(context)
            delay(4000)
        }
    }

    LaunchedEffect(Unit) {
        val ua = context.packageName
        val ok = withContext(Dispatchers.IO) { osmTileWorks(ua) }
        if (!ok) {
            credit = "Esri, HERE, Garmin, © OpenStreetMap contributors"
            mapView?.let { mv ->
                mv.setTileSource(EsriStreetSource())
                mv.invalidate()
            }
        }
    }

    LaunchedEffect(tab, items, mapView) {
        selectedIndex = -1
        mapView?.let { mv ->
            drawMarkers(mv, items) { idx -> selectedIndex = idx }
            applyLabels(mv, mv.zoomLevelDouble >= 13.0)
            if (items.isNotEmpty() && mv.width > 0 && mv.height > 0) {
                try {
                    mv.controller.setCenter(GeoPoint(items[0].latitude ?: 0.0, items[0].longitude ?: 0.0))
                } catch (e: Exception) { }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(Color(0xFFF3F4F6))
    ) {
        Surface(color = MapGreen) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("visits_map_back_btn")) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(text = "خريطة الزيارات", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(40.dp))
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize().testTag("visits_map_view"),
                factory = { ctx ->
                    Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
                    Configuration.getInstance().userAgentValue = ctx.packageName
                    MapView(ctx).apply {
                        setTileSource(OsmStandardSource())
                        setMultiTouchControls(true)
                        maxZoomLevel = 17.0
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                        post {
                            try {
                                controller.setZoom(11.0)
                                applyLabels(this@apply, zoomLevelDouble >= 13.0)
                                controller.setCenter(GeoPoint(31.2001, 29.9187))
                            } catch (e: Exception) { }
                        }
                        addMapListener(DelayedMapListener(object : MapListener {
                            override fun onScroll(event: ScrollEvent?): Boolean = false
                            override fun onZoom(event: ZoomEvent?): Boolean {
                                applyLabels(this@apply, zoomLevelDouble >= 13.0)
                                return false
                            }
                        }, 150))
                        mapView = this
                        try {
                            this.onResume()
                        } catch (e: Exception) { }
                    }
                },
                update = { mv ->
                    mapView = mv
                }
            )

            Column(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MapRoundButton(icon = Icons.Default.Add, tag = "visits_map_zoom_in") {
                    mapView?.controller?.zoomIn()
                }
                MapRoundButton(icon = Icons.Default.Remove, tag = "visits_map_zoom_out") {
                    mapView?.controller?.zoomOut()
                }
                MapRoundButton(icon = Icons.Default.Place, tag = "visits_map_locate") {
                    if (LocationHelper.hasPermission(context)) {
                        scope.launch {
                            try {
                                val loc = LocationHelper.getCurrentLocation(context)
                                if (loc != null) {
                                    mapView?.controller?.animateTo(GeoPoint(loc.latitude, loc.longitude), 15.0, 600L)
                                } else {
                                    Toast.makeText(context, "تعذّر تحديد الموقع", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "تعذّر تحديد الموقع", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            }

            if (!online) {
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp).testTag("visits_map_offline"),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFEBEE)
                ) {
                    Text(
                        text = "الخريطة محتاجة إنترنت",
                        fontSize = 11.5.sp,
                        color = Color(0xFFB71C1C),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else if (items.isEmpty()) {
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White
                ) {
                    Text(
                        text = if (tab == "customers") "مفيش عملاء مسجلين بموقع" else "مفيش زيارات مسجلة بموقع",
                        fontSize = 11.5.sp,
                        color = Color(0xFF475569),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (items.isNotEmpty()) {
                val v = items[if (selectedIndex >= 0 && selectedIndex < items.size) selectedIndex else 0]
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .fillMaxWidth()
                        .clickable { onOpenVisit(v) }
                        .testTag("visits_map_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    shadowElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(34.dp).background(Color(0xFFE8F5E9), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.Place, contentDescription = null, tint = MapGreen, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (v.area.isBlank()) "بدون منطقة" else v.area,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "عميل: " + v.customerName + " · " + v.visitDate,
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                modifier = Modifier
                                    .clickable { navigateTo(context, v) }
                                    .testTag("visits_map_navigate"),
                                shape = RoundedCornerShape(10.dp),
                                color = MapGreen
                            ) {
                                Text(
                                    text = "توصّلني",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            MapTab("الزيارات", tab == "visits", "visits_map_tab_visits") { tab = "visits" }
            MapTab("العملاء", tab == "customers", "visits_map_tab_customers") { tab = "customers" }
        }

        Text(
            text = credit,
            fontSize = 8.sp,
            color = Color(0xFF94A3B8),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(bottom = 3.dp)
        )
    }
}

@Composable
private fun MapRoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, tag: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(40.dp).clickable { onClick() }.testTag(tag),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = null, tint = MapGreen, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun MapTab(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable { onClick() }.testTag(tag).padding(horizontal = 18.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MapGreen else Color(0xFF64748B)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(3.dp)
                .background(if (selected) MapGreen else Color.Transparent, RoundedCornerShape(2.dp))
        )
    }
}
