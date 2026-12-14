package com.example.ui.inventory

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.ui.common.AgroAddFab
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RawIncoming
import com.example.data.model.RawMaterial
import com.example.data.model.Supplier
import com.example.data.model.UserSettings
import com.example.data.util.AgroFormatter
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroMintSoft

/**
 * Screen to manage raw materials, suppliers, and view raw material balance list separate from product stock.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RawMaterialsAndSuppliersScreen(
    rawMaterials: List<RawMaterial>,
    suppliers: List<Supplier>,
    rawIncoming: List<RawIncoming>,
    settings: UserSettings,
    onSaveRawMaterial: (RawMaterial) -> Unit,
    onSaveSupplier: (Supplier) -> Unit,
    onDeleteRawMaterial: (RawMaterial) -> Unit = {},
    onDeleteSupplier: (Supplier) -> Unit = {},
    onDeleteRawIncoming: (RawIncoming) -> Unit = {},
    onNewIncoming: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) } // 0: أرصدة المواد الخام, 1: الموردين, 2: سجل وارد الخام
    var showAddMaterialDialog by remember { mutableStateOf(false) }
    var showAddSupplierDialog by remember { mutableStateOf(false) }
    var materialToDelete by remember { mutableStateOf<RawMaterial?>(null) }
    var supplierToDelete by remember { mutableStateOf<Supplier?>(null) }
    var rawIncomingToDelete by remember { mutableStateOf<RawIncoming?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "المواد الخام والموردين",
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
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.White,
                contentColor = AgroDarkGreen
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("أرصدة المواد الخام", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("سجل الموردين", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("وارد الخام (${rawIncoming.size})", fontWeight = FontWeight.Bold) }
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    0 -> {
                    // Raw materials list & running balance (separate from product stock)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "أرصدة وواردات المواد الخام (${rawMaterials.size})",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (rawMaterials.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Inventory2, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("لا توجد مواد خام مسجلة حتى الآن", color = Color.Gray, fontSize = 14.sp)
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 90.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(rawMaterials, key = { it.id }) { rm ->
                                    val totalIn = rawIncoming.filter { it.rawMaterialId == rm.id }.sumOf { it.quantity }
                                    val totalCost = rawIncoming.filter { it.rawMaterialId == rm.id }.sumOf { it.totalCost }

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(rm.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = AgroMintSoft
                                                    ) {
                                                        Text(
                                                            text = "الوحدة: ${rm.unit}",
                                                            color = AgroDarkGreen,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(Color(0xFFFDEDED))
                                                        .border(BorderStroke(1.dp, Color(0xFFF5CFCF)), RoundedCornerShape(9.dp))
                                                        .clickable { materialToDelete = rm }
                                                        .testTag("btn_delete_raw_material_${rm.id}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "حذف",
                                                        tint = Color(0xFFC0392B),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("إجمالي الوارد المسجل:", fontSize = 13.sp, color = Color.Gray)
                                                Text(
                                                    "${AgroFormatter.formatQuantity(totalIn)} ${rm.unit}",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AgroForestGreen
                                                )
                                            }

                                            if (totalCost > 0) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("إجمالي تكلفة المشتريات:", fontSize = 13.sp, color = Color.Gray)
                                                    Text(
                                                        "${AgroFormatter.formatMoney(totalCost)} ${settings.currencyLabel}",
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF1E293B)
                                                    )
                                                }
                                            }

                                            if (rm.notes.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text("ملاحظات: ${rm.notes}", fontSize = 12.sp, color = Color.Gray)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Suppliers List
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "سجل الموردين (${suppliers.size})",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (suppliers.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.People, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("لا يوجد موردين مسجلين", color = Color.Gray, fontSize = 14.sp)
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 90.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(suppliers, key = { it.id }) { sup ->
                                    val totalPurchases = sup.totalPurchases(rawIncoming)
                                    val totalCredit = sup.totalCredit(rawIncoming)

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(sup.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AgroDarkGreen)
                                                    if (sup.phone.isNotBlank()) {
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(Icons.Default.Phone, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(sup.phone, fontSize = 13.sp, color = Color.DarkGray)
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(Color(0xFFFDEDED))
                                                        .border(BorderStroke(1.dp, Color(0xFFF5CFCF)), RoundedCornerShape(9.dp))
                                                        .clickable { supplierToDelete = sup }
                                                        .testTag("btn_delete_supplier_${sup.id}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "حذف",
                                                        tint = Color(0xFFC0392B),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("إجمالي التوريدات:", fontSize = 13.sp, color = Color.Gray)
                                                Text(
                                                    "${AgroFormatter.formatMoney(totalPurchases)} ${settings.currencyLabel}",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AgroDarkGreen
                                                )
                                            }

                                            if (totalCredit > 0) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("الآجل غير المسدد للمورد:", fontSize = 13.sp, color = Color(0xFFB91C1C))
                                                    Text(
                                                        "${AgroFormatter.formatMoney(totalCredit)} ${settings.currencyLabel}",
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFB91C1C)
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

                2 -> {
                    // Raw incoming transactions
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "حركات وارد المواد الخام",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = AgroDarkGreen
                            )
                            Button(
                                onClick = onNewIncoming,
                                colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("وارد جديد", fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (rawIncoming.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("لا توجد حركات وارد للمواد الخام", color = Color.Gray, fontSize = 14.sp)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(rawIncoming, key = { it.id }) { r ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = r.rawMaterialNameSnapshot,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AgroDarkGreen,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(r.date, fontSize = 12.sp, color = Color.Gray)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(Color(0xFFFDEDED))
                                                            .border(BorderStroke(1.dp, Color(0xFFF5CFCF)), RoundedCornerShape(9.dp))
                                                            .clickable { rawIncomingToDelete = r }
                                                            .testTag("btn_delete_raw_incoming_${r.id}"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "حذف",
                                                            tint = Color(0xFFC0392B),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text("المورد: ${r.supplierNameSnapshot}${if (r.supplierPhoneSnapshot.isNotBlank()) " (${r.supplierPhoneSnapshot})" else ""}", fontSize = 13.sp, color = Color.DarkGray)

                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("الكمية: ${AgroFormatter.formatQuantity(r.quantity)} x ${AgroFormatter.formatMoney(r.unitPrice)}", fontSize = 12.sp, color = Color.Gray)
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = if (r.paymentMethod == "آجل") Color(0xFFFEF3C7) else Color(0xFFDCFCE7)
                                                ) {
                                                    Text(
                                                        text = "${AgroFormatter.formatMoney(r.totalCost)} ${settings.currencyLabel} (${r.paymentMethod})",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (r.paymentMethod == "آجل") Color(0xFFB45309) else AgroForestGreen,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
            }

            when (selectedTab) {
                0 -> {
                    AgroAddFab(
                        onClick = { showAddMaterialDialog = true },
                        contentDescription = "إضافة مادة خام",
                        testTag = "add_raw_material_fab"
                    )
                }
                1 -> {
                    AgroAddFab(
                        onClick = { showAddSupplierDialog = true },
                        contentDescription = "إضافة مورد",
                        testTag = "add_supplier_fab"
                    )
                }
            }
        }
    }
}

    if (showAddMaterialDialog) {
        var name by remember { mutableStateOf("") }
        var unit by remember { mutableStateOf("كجم") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddMaterialDialog = false },
            title = { Text("إضافة مادة خام جديدة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المادة الخام *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("الوحدة (كجم / لتر / طن...) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات (اختياري)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSaveRawMaterial(RawMaterial(id = "", name = name.trim(), unit = unit.trim().ifBlank { "كجم" }, notes = notes.trim()))
                            showAddMaterialDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen)
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMaterialDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showAddSupplierDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddSupplierDialog = false },
            title = { Text("إضافة مورد جديد", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المورد *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات (اختياري)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSaveSupplier(Supplier(id = "", name = name.trim(), phone = phone.trim(), notes = notes.trim()))
                            showAddSupplierDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AgroForestGreen)
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSupplierDialog = false }) { Text("إلغاء") }
            }
        )
    }

    materialToDelete?.let { mat ->
        val incomingCount = rawIncoming.count { it.rawMaterialId == mat.id }
        AlertDialog(
            onDismissRequest = { materialToDelete = null },
            title = {
                Text(
                    text = "حذف مادة خام",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = AgroDarkGreen
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هل تريد نقل ${mat.name} إلى سلة المهملات؟",
                        fontSize = 14.sp,
                        color = Color.Black
                    )
                    if (incomingCount > 0) {
                        Text(
                            text = "مرتبط بـ $incomingCount عملية وارد - ستظل السجلات محفوظة ويمكن الاسترجاع من السلة",
                            fontSize = 12.sp,
                            color = Color(0xFFD32F2F)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = mat
                        materialToDelete = null
                        onDeleteRawMaterial(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("نقل للسلة", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { materialToDelete = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    supplierToDelete?.let { sup ->
        val incomingCount = rawIncoming.count { it.supplierId == sup.id }
        AlertDialog(
            onDismissRequest = { supplierToDelete = null },
            title = {
                Text(
                    text = "حذف مورد",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = AgroDarkGreen
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هل تريد نقل ${sup.name} إلى سلة المهملات؟",
                        fontSize = 14.sp,
                        color = Color.Black
                    )
                    if (incomingCount > 0) {
                        Text(
                            text = "مرتبط بـ $incomingCount عملية وارد - ستظل السجلات محفوظة ويمكن الاسترجاع من السلة",
                            fontSize = 12.sp,
                            color = Color(0xFFD32F2F)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = sup
                        supplierToDelete = null
                        onDeleteSupplier(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("نقل للسلة", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { supplierToDelete = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }

    rawIncomingToDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { rawIncomingToDelete = null },
            title = {
                Text(
                    text = "حذف وارد مادة خام",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = AgroDarkGreen
                )
            },
            text = {
                Text(
                    text = "هل تريد نقل هذا الوارد إلى سلة المهملات؟",
                    fontSize = 14.sp,
                    color = Color.Black
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = record
                        rawIncomingToDelete = null
                        onDeleteRawIncoming(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("نقل للسلة", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { rawIncomingToDelete = null }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }
}
