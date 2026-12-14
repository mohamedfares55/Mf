package com.example.ui.customers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Customer
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.imePadding
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn

private val NADarkGreen = Color(0xFF0A4322)
private val NAPaleGreen = Color(0xFFE1F1E6)
private val NAFieldBg = Color(0xFFF1F1F3)
private val NAPageBg = Color(0xFFF9F9F9)
private val NAGrey = Color(0xFF8A8A8E)
private val NATextDark = Color(0xFF1B1B1B)
private val NARed = Color(0xFFE0342C)
private val NALine = Color(0xFFE4E7E4)
private val NABorder = Color(0xFFD9DDD9)

@Composable
fun NewAccountFullScreen(
    customer: Customer? = null,
    isNew: Boolean = true,
    allowOpeningBalance: Boolean = true,
    currencyLabel: String = "ج.م",
    onDismiss: () -> Unit = {},
    onConfirm: (Customer) -> Unit = {}
) {
    var name by remember { mutableStateOf(customer?.name ?: "") }
    var phone by remember { mutableStateOf(customer?.phone ?: "") }
    var phoneAlt by remember { mutableStateOf("") }
    var address by remember { mutableStateOf(customer?.address ?: "") }
    var type by remember { mutableStateOf(if ((customer?.type ?: "").isBlank()) "عميل" else customer!!.type) }
    var notes by remember { mutableStateOf(customer?.notes ?: "") }
    var hasDebt by remember { mutableStateOf((customer?.openingBalance ?: 0.0) != 0.0) }
    var openingBalanceStr by remember { mutableStateOf(if ((customer?.openingBalance ?: 0.0) != 0.0) customer!!.openingBalance.toString() else "") }
    var errorMsg by remember { mutableStateOf("") }

    fun submit() {
        if (name.trim().isEmpty()) {
            errorMsg = "من فضلك أدخل اسم العميل أو المزارع"
            return
        }
        val resolvedOpening = if (isNew && allowOpeningBalance && hasDebt) (openingBalanceStr.toDoubleOrNull() ?: 0.0) else (customer?.openingBalance ?: 0.0)
        val base = customer ?: Customer()
        onConfirm(
            base.copy(
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                type = type,
                phone2 = phoneAlt.trim(),
notes = notes.trim(),
                openingBalance = resolvedOpening
            )
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
val dialogView = LocalView.current
LaunchedEffect(Unit) {
    val dw = (dialogView.parent as? DialogWindowProvider)?.window
    if (dw != null) {
        WindowCompat.setDecorFitsSystemWindows(dw, false)
        WindowCompat.getInsetsController(dw, dialogView).isAppearanceLightStatusBars = false
    }
}
        val listState = rememberLazyListState()
val fScope = rememberCoroutineScope()
val naScroll = rememberScrollState()
LaunchedEffect(Unit) { naScroll.scrollTo(0) }
    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
Box(Modifier.fillMaxSize().background(NAPageBg).imePadding()) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)).background(NADarkGreen)
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        drawCircle(Color(0x1AFFFFFF), radius = size.width * 0.40f, center = Offset(size.width * 0.03f, size.height * 0.10f))
                    }
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.ArrowForward,
                            contentDescription = "رجوع",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp).clickable { onDismiss() }.testTag("new_account_back")
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("بدء عملية بيع", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(26.dp).background(Color(0x66FFFFFF)))
                        Spacer(Modifier.width(12.dp))
                        Icon(Icons.Filled.Eco, contentDescription = null, tint = Color(0xFFCDEFD8), modifier = Modifier.size(30.dp))
                    }
                }
Box(
Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp, vertical = 12.dp).clip(RoundedCornerShape(26.dp)).background(Color.White)
) {
LazyColumn(
state = listState,
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = navBottomPad + 16.dp)
) {
item {
Column(Modifier.fillMaxWidth()) {
Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
Box(Modifier.weight(1f).height(1.dp).background(NALine))
Box(
Modifier.padding(horizontal = 12.dp).size(58.dp).clip(CircleShape).background(NAPaleGreen),
contentAlignment = Alignment.Center
) {
Icon(Icons.Filled.Person, contentDescription = null, tint = NADarkGreen, modifier = Modifier.size(28.dp))
}
Box(Modifier.weight(1f).height(1.dp).background(NALine))
}
Spacer(Modifier.height(10.dp))
Text("إضافة حساب جديد", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = NADarkGreen)
Spacer(Modifier.height(4.dp))
Text("أدخل بيانات العميل أو المزارع", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 13.sp, color = NAGrey)
Spacer(Modifier.height(16.dp))
Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
TypePill("عميل", type == "عميل", Icons.Filled.Person, Modifier.weight(1f).testTag("new_account_type_customer")) { type = "عميل" }
TypePill("مزارع", type == "مزارع", Icons.Filled.Eco, Modifier.weight(1f).testTag("new_account_type_farmer")) { type = "مزارع" }
}
Spacer(Modifier.height(14.dp))
Box(Modifier.fillMaxWidth().height(1.dp).background(NALine))
Spacer(Modifier.height(14.dp))
}
}
item { FieldRow("الاسم بالكامل", true, "أدخل اسم العميل أو المزارع", Icons.Filled.Person, name, { name = it; errorMsg = "" }, "new_account_name_input", onFocused = { fScope.launch { delay(150); listState.animateScrollToItem(1) } }) }
item { Spacer(Modifier.height(10.dp)); FieldRow("رقم الهاتف الأساسي", true, "أدخل رقم الهاتف الأساسي", Icons.Filled.Phone, phone, { phone = it }, "new_account_phone_input", KeyboardType.Phone, onFocused = { fScope.launch { delay(150); listState.animateScrollToItem(2) } }) }
item { Spacer(Modifier.height(10.dp)); FieldRow("رقم الهاتف الاختياري", false, "أدخل رقم الهاتف الاختياري (اختياري)", Icons.Filled.Smartphone, phoneAlt, { phoneAlt = it }, "new_account_phone2_input", KeyboardType.Phone, onFocused = { fScope.launch { delay(150); listState.animateScrollToItem(3) } }) }
item { Spacer(Modifier.height(10.dp)); FieldRow("العنوان / القرية / المزارعة", true, "أدخل العنوان بالتفصيل", Icons.Filled.Place, address, { address = it }, "new_account_address_input", onFocused = { fScope.launch { delay(150); listState.animateScrollToItem(4) } }) }
item { Spacer(Modifier.height(10.dp)); FieldRow("ملاحظات (اختياري)", false, "أي ملاحظات إضافية", Icons.Filled.Notes, notes, { notes = it }, "new_account_notes_input", KeyboardType.Text, false, onFocused = { fScope.launch { delay(150); listState.animateScrollToItem(5) } }) }
if (isNew && allowOpeningBalance) {
item {
Spacer(Modifier.height(12.dp))
Row(
Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NAPaleGreen).padding(horizontal = 12.dp, vertical = 8.dp),
verticalAlignment = Alignment.CenterVertically
) {
Text("هل توجد مديونية سابقة؟", modifier = Modifier.weight(1f), textAlign = TextAlign.Start, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NADarkGreen)
Text(if (hasDebt) "نعم" else "لا", fontSize = 12.sp, color = NAGrey)
Spacer(Modifier.width(6.dp))
Switch(
checked = hasDebt,
onCheckedChange = { hasDebt = it },
modifier = Modifier.testTag("new_account_balance_switch"),
colors = SwitchDefaults.colors(
checkedThumbColor = Color.White,
checkedTrackColor = NADarkGreen,
uncheckedThumbColor = Color.White,
uncheckedTrackColor = Color(0xFFC9CDCB)
)
)
}
}
if (hasDebt) {
item {
Spacer(Modifier.height(10.dp))
FieldRow("مبلغ المديونية السابقة", false, "أدخل المبلغ (" + currencyLabel + ")", Icons.Filled.Notes, openingBalanceStr, { openingBalanceStr = it }, "new_account_balance_input", KeyboardType.Number, onFocused = { fScope.launch { delay(150); listState.animateScrollToItem(6) } })
}
}
}
if (errorMsg.isNotEmpty()) {
item {
Spacer(Modifier.height(10.dp))
Text(errorMsg, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start, fontSize = 12.sp, color = NARed)
}
}
    item {
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).background(NADarkGreen)
                .clickable { submit() }.testTag("save_btn_v47"),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("حفظ الحساب", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Filled.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
}
            }
        }
    }
}

@Composable
private fun TypePill(label: String, selected: Boolean, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg = if (selected) NADarkGreen else Color.White
    val fg = if (selected) Color.White else NADarkGreen
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(bg)
            .then(if (selected) Modifier else Modifier.border(1.dp, NABorder, RoundedCornerShape(24.dp)))
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FieldRow(
    label: String,
    required: Boolean,
    placeholder: String,
    icon: ImageVector,
    value: String,
    onValueChange: (String) -> Unit,
    tag: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onFocused: () -> Unit = {}
) {
    val req = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    append(label)
                    if (required) {
                        withStyle(SpanStyle(color = NARed)) { append(" *") }
                    }
                },
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = NATextDark
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(34.dp).clip(CircleShape).background(NAPaleGreen), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = NADarkGreen, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.fillMaxWidth().height(if (singleLine) 46.dp else 62.dp).clip(RoundedCornerShape(10.dp))

                .bringIntoViewRequester(req)

                .onFocusChanged { st -> if (st.isFocused) { scope.launch { delay(120); req.bringIntoView() }; onFocused() } }

                .background(NAFieldBg).padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().testTag(tag),
                singleLine = singleLine,
                textStyle = TextStyle(fontSize = 13.sp, color = NATextDark, textAlign = TextAlign.Start),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth()) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Start,
                                fontSize = 13.sp,
                                color = NAGrey,
                                maxLines = 1
                            )
                        }
                        inner()
                    }
                }
            )
        }
    }
}
