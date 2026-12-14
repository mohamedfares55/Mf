package com.example.ui.more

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroMintSoft

data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun MoreScreen(
    userEmail: String,
    onNavigateToCustomers: () -> Unit,
    onNavigateToVisits: () -> Unit = {},
    onNavigateToInvoices: () -> Unit,
    onNavigateToExperiments: () -> Unit = {},
    onNavigateToPayments: () -> Unit,
    onNavigateToCancelledInvoices: () -> Unit,
    onNavigateToIncoming: () -> Unit,
    onNavigateToOutgoing: () -> Unit,
    onNavigateToRawMaterials: () -> Unit = {},
    onNavigateToHistory: () -> Unit,
    onNavigateToAuditLog: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToTrash: () -> Unit = {},
    onNavigateToBackupRestore: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAccount: () -> Unit = {},
    onPlaceholderSection: (String) -> Unit,
    onLogout: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val menuItems = listOf(
        MoreMenuItem(
            title = "التجارب الحقلية",
            subtitle = "سجل تجارب المزارع والمزارعين، صرف العينات، وتقارير النتائج",
            icon = Icons.Default.Science,
            tag = "more_nav_experiments",
            onClick = onNavigateToExperiments
        ),
        MoreMenuItem(
            title = "العملاء والمزارعين",
            subtitle = "إدارة العملاء، أرقام الهواتف، كشوف الحسابات والمديونيات",
            icon = Icons.Default.People,
            tag = "more_nav_customers",
            onClick = onNavigateToCustomers
        ),
        MoreMenuItem(
            title = "الزيارات",
            subtitle = "تسجيل زيارات العملاء الجدد والحاليين ومتابعتها",
            icon = Icons.Default.Place,
            tag = "more_nav_visits",
            onClick = onNavigateToVisits
        ),
        MoreMenuItem(
            title = "فواتير المبيعات",
            subtitle = "سجل الفواتير الصادرة والآجلة وتعديلها",
            icon = Icons.Default.Receipt,
            tag = "more_nav_invoices",
            onClick = onNavigateToInvoices
        ),
        MoreMenuItem(
            title = "المدفوعات والتحصيلات",
            subtitle = "سجل الدفعات النقدية والمقدمة وسداد المديونيات",
            icon = Icons.Default.Payments,
            tag = "more_nav_payments",
            onClick = onNavigateToPayments
        ),
        MoreMenuItem(
            title = "الفواتير الملغاة",
            subtitle = "الفواتير الملغاة المحفوظة بنظامية لمدة 14 يوماً قبل الحذف",
            icon = Icons.Default.Cancel,
            tag = "more_nav_cancelled_invoices",
            onClick = onNavigateToCancelledInvoices
        ),
        MoreMenuItem(
            title = "الوارد",
            subtitle = "سجل الشحنات والكميات الموردة للمخزن بالتاريخ والمورد",
            icon = Icons.Default.ArrowDownward,
            tag = "more_nav_incoming",
            onClick = onNavigateToIncoming
        ),
        MoreMenuItem(
            title = "الصادر",
            subtitle = "سجل الكميات المنصرفة من المخزن والوجهات",
            icon = Icons.Default.ArrowUpward,
            tag = "more_nav_outgoing",
            onClick = onNavigateToOutgoing
        ),
        MoreMenuItem(
            title = "المواد الخام والموردين",
            subtitle = "إدارة المواد الخام، رصيد الخام، الموردين، وواردات الخام المنفصلة",
            icon = Icons.Default.Inventory2,
            tag = "more_nav_raw_materials",
            onClick = onNavigateToRawMaterials
        ),
        MoreMenuItem(
            title = "سجل الحركات الشامل",
            subtitle = "تتبع كل الحركات المخزنية (وارد، صادر، جرد، مبيعات)",
            icon = Icons.Default.History,
            tag = "more_nav_history",
            onClick = onNavigateToHistory
        ),
        MoreMenuItem(
            title = "سجل العمليات (Audit Log)",
            subtitle = "سجل موثق بالكامل وغير قابل للحذف لكل العمليات والمستخدمين",
            icon = Icons.Default.Assessment,
            tag = "more_nav_audit_log",
            onClick = onNavigateToAuditLog
        ),
        MoreMenuItem(
            title = "التقارير وتصدير Excel",
            subtitle = "تقارير المبيعات الشاملة، كشوف الحساب، المخزون، وتصدير جداول Excel",
            icon = Icons.Default.Description,
            tag = "more_nav_reports",
            onClick = onNavigateToReports
        ),
        MoreMenuItem(
            title = "سلة المهملات",
            subtitle = "استعراض السجلات المحذوفة (عملاء، أصناف، مواد خام، موردين، تجارب) واستعادتها أو تفريغها نهائياً",
            icon = Icons.Default.Delete,
            tag = "more_nav_trash",
            onClick = onNavigateToTrash
        ),
        MoreMenuItem(
            title = "النسخ الاحتياطي والاستعادة",
            subtitle = "تصدير نسخة احتياطية من كافة البيانات واستعادتها بأمان تام",
            icon = Icons.Default.Backup,
            tag = "more_nav_backup",
            onClick = onNavigateToBackupRestore
        ),
        MoreMenuItem(
            title = "الإعدادات وبيانات الشركة",
            subtitle = "تعديل اسم الشركة، الهاتف، العملة، أحجام العبوات",
            icon = Icons.Default.Settings,
            tag = "more_nav_settings",
            onClick = onNavigateToSettings
        ),
        MoreMenuItem(
            title = "حسابي",
            subtitle = "طرق الدخول وكلمة المرور وربط البريد",
            icon = Icons.Default.AccountCircle,
            tag = "more_nav_account",
            onClick = onNavigateToAccount
        ),
        MoreMenuItem(
            title = "تسجيل الخروج",
            subtitle = "إنهاء الجلسة الحالية بأمان",
            icon = Icons.AutoMirrored.Filled.Logout,
            tag = "more_nav_logout",
            isDestructive = true,
            onClick = onLogout
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // User info banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = AgroMintSoft
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = userEmail.take(1).uppercase(),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = AgroDarkGreen
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = "المستخدم الحالي:", fontSize = 11.sp, color = Color.Gray)
                    Text(
                        text = userEmail,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen
                    )
                    Text(
                        text = "قاعدة بيانات معزولة ومحمية بالكامل",
                        fontSize = 11.sp,
                        color = AgroEmerald
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(menuItems) { item ->
                MoreMenuCard(item = item)
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun MoreMenuCard(item: MoreMenuItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { item.onClick() }
            .testTag(item.tag),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (item.isDestructive) Color(0xFFFEE2E2) else AgroMintSoft
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (item.isDestructive) Color(0xFFDC2626) else AgroDarkGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = item.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (item.isDestructive) Color(0xFFDC2626) else AgroDarkGreen
                    )
                    Text(
                        text = item.subtitle,
                        fontSize = 11.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
