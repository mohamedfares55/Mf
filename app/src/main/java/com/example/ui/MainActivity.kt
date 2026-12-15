package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.content.FileProvider
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.PackageSize
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductGroup
import com.example.data.model.ProductVariant
import com.example.data.model.SalesReturn
import com.example.data.model.toProductGroups
import com.example.data.model.StockMovement
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.example.ui.account.AccountScreen
import com.example.ui.audit.AuditLogScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.backup.BackupRestoreScreen
import com.example.ui.common.OfflineBanner
import com.example.ui.common.PlaceholderScreen
import com.example.ui.common.rememberIsOnlineState
import com.example.ui.customers.CustomerAccountScreen
import com.example.ui.customers.CustomersScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.inventory.MovementsListScreen
import com.example.ui.inventory.StockMovementFormScreen
import com.example.ui.inventory.StocktakeScreen
import com.example.ui.inventory.WarehouseScreen
import com.example.ui.invoices.CancelledInvoicesScreen
import com.example.ui.invoices.InvoiceDetailsScreen
import com.example.ui.invoices.InvoiceFormScreen
import com.example.ui.invoices.InvoicesListScreen
import com.example.ui.invoices.SaleCustomerChoiceScreen
import com.example.ui.invoices.SalesReturnScreen
import com.example.ui.more.MoreScreen
import com.example.ui.payments.PaymentsListScreen
import com.example.ui.products.ProductFormScreen
import com.example.ui.products.ProductsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.splash.SplashScreen
import com.example.ui.trash.TrashScreen
import com.example.ui.theme.AgroCortexTheme
import com.example.ui.theme.AgroDarkGreen
import com.example.ui.theme.AgroForestGreen
import com.example.ui.theme.AgroLightGreen
import com.example.ui.theme.AgroMintSoft
import com.example.viewmodel.AgroViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

// Screen routes / states
sealed class AppScreen {
    object Splash : AppScreen()
    object Auth : AppScreen()
    object Dashboard : AppScreen() // الرئيسية
    object Products : AppScreen() // الأصناف
    object Warehouse : AppScreen() // المخزن
    data class NewSale(
        val preSelectedCustomer: Customer? = null,
        val lockCustomer: Boolean = false,
        val returnToCustomer: Boolean = false,
        val initialStep: String = "choice",
        val initialCustomer: Customer? = null
    ) : AppScreen() // البيعة (شاشة إصدار الفاتورة المباشرة)
    object More : AppScreen() // المزيد

    // Invoices & Customers screens
    object Customers : AppScreen()
    data class CustomerAccount(val customer: Customer) : AppScreen()
    object Invoices : AppScreen()
    data class InvoiceDetails(val invoice: Invoice) : AppScreen()
    data class SalesReturn(val invoice: Invoice) : AppScreen()
    data class InvoiceEdit(val invoice: Invoice, val addItems: Boolean = false) : AppScreen()
    object CancelledInvoices : AppScreen()
    object Payments : AppScreen()
    object Reports : AppScreen()
    object Experiments : AppScreen()
    data class ExperimentForm(val experiment: com.example.data.model.Experiment?) : AppScreen()
    object Visits : AppScreen()
    object VisitsMap : AppScreen()
    object CityReports : AppScreen()
    data class VisitForm(val visit: com.example.data.model.Visit?) : AppScreen()
    object BackupRestore : AppScreen()
    object Trash : AppScreen()

    // Sub-screens
    data class ProductForm(val product: ProductVariant? = null, val group: ProductGroup? = null) : AppScreen()
    data class MovementForm(val isIncoming: Boolean, val preSelectedProduct: ProductVariant?) : AppScreen()
    data class MovementsList(val title: String, val filterType: String?, val focusProduct: ProductVariant?) : AppScreen()
    object RawMaterialsAndSuppliers : AppScreen()
    object Stocktake : AppScreen()
    object AuditLog : AppScreen()
    object Settings : AppScreen()
    object Account : AppScreen()
    data class Placeholder(val title: String, val phase: Int) : AppScreen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(this)
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Firebase init error: ${e.message}")
        }
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, true)
        setContent {
            AgroCortexTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AgroAppRoot()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgroAppRoot(
    viewModel: AgroViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isAuthenticated by viewModel.isAuthenticated.collectAsState()
    val authLoading by viewModel.authLoading.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val userEmail by viewModel.userEmail.collectAsState()

    val settings by viewModel.settings.collectAsState()
    val products by viewModel.products.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val invoices by viewModel.invoices.collectAsState()
    val payments by viewModel.payments.collectAsState()
    val refunds by viewModel.refunds.collectAsState()
    val salesReturns by viewModel.salesReturns.collectAsState()
    val movements by viewModel.movements.collectAsState()
    val stocktakes by viewModel.stocktakes.collectAsState()
    val experiments by viewModel.experiments.collectAsState()
    val visits by viewModel.visits.collectAsState()
    val auditLog by viewModel.auditLog.collectAsState()
    val rawMaterials by viewModel.rawMaterials.collectAsState()
    val suppliers by viewModel.suppliers.collectAsState()
    val rawIncoming by viewModel.rawIncoming.collectAsState()
    val outgoingVouchers by viewModel.outgoingVouchers.collectAsState()
    val incomingVouchers by viewModel.incomingVouchers.collectAsState()
    val trashItems by viewModel.trashItems.collectAsState()

    val totalActiveSales by viewModel.totalActiveSales.collectAsState()
    val totalActivePayments by viewModel.totalActivePayments.collectAsState()
    val totalActiveDebts by viewModel.totalActiveDebts.collectAsState()

    val operationInProgress by viewModel.operationInProgress.collectAsState()
    val operationError by viewModel.operationError.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val invoiceRenumberPreview by viewModel.invoiceRenumberPreview.collectAsState()
    val invoiceNumberingBusy by viewModel.invoiceNumberingBusy.collectAsState()

    val isOnline = rememberIsOnlineState()

    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Splash) }
    var screenStack by remember { mutableStateOf(listOf<AppScreen>()) }
    var invoicePickerAction by remember { mutableStateOf<String?>(null) }

    val moreListState = rememberLazyListState()
    val productsListState = rememberLazyListState()
    val customersListState = rememberLazyListState()
    val invoicesListState = rememberLazyListState()

    fun navigateTo(screen: AppScreen, clearStack: Boolean = false) {
        if (clearStack) {
            screenStack = emptyList()
        } else {
            screenStack = screenStack + currentScreen
        }
        currentScreen = screen
    }

    fun navigateBack() {
        if (screenStack.isNotEmpty()) {
            val last = screenStack.last()
            screenStack = screenStack.dropLast(1)
            currentScreen = last
        } else {
            currentScreen = AppScreen.Dashboard
        }
    }

    BackHandler(enabled = currentScreen !is AppScreen.Dashboard && currentScreen !is AppScreen.Auth && currentScreen !is AppScreen.Splash) {
        navigateBack()
    }

    LaunchedEffect(operationError) {
        operationError?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearOperationError()
        }
    }

    when (val screen = currentScreen) {
        is AppScreen.Splash -> {
            SplashScreen(
                onFinished = {
                    if (isAuthenticated) {
                        currentScreen = AppScreen.Dashboard
                    } else {
                        currentScreen = AppScreen.Auth
                    }
                }
            )
            return
        }

        is AppScreen.Auth -> {
            AuthScreen(
                isLoading = authLoading,
                errorMessage = authError,
                onEmailSignIn = { email, pass ->
                    viewModel.signInWithEmail(email, pass) { success, _ ->
                        if (success) {
                            currentScreen = AppScreen.Dashboard
                        }
                    }
                },
                onEmailRegister = { email, pass ->
                    viewModel.registerWithEmail(email, pass) { success, _ ->
                        if (success) {
                            currentScreen = AppScreen.Dashboard
                        }
                    }
                },
                onForgotPassword = { email ->
                    viewModel.sendPasswordReset(email) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                onAuthSuccess = { email ->
                    viewModel.onGoogleSignInSuccess(email)
                    currentScreen = AppScreen.Dashboard
                },
                onDismissError = { viewModel.clearAuthError() }
            )
            return
        }

        else -> {
            val configuration = LocalConfiguration.current
            val isExpanded = configuration.screenWidthDp >= 840

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (screen is AppScreen.Dashboard) {
                        Surface(
                            color = AgroDarkGreen,
                            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = "أجرو كورتكس",
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Serif,
                                        color = Color.White,
                                        letterSpacing = 0.5.sp,
                                        lineHeight = 38.sp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 6.dp)
                                            .width(56.dp)
                                            .height(2.dp)
                                            .background(Color(0xFFF2D58A), RoundedCornerShape(1.dp))
                                    )
                                    Text(
                                        text = "للأسمدة والمخصبات الزراعية",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.90f),
                                        maxLines = 2
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White,
                                        modifier = Modifier.size(84.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.app_icon_launcher),
                                            contentDescription = "شعار أجرو كورتكس",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(6.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "AGRO CORTEX",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Serif,
                                        letterSpacing = 3.sp,
                                        color = Color(0xFFF2D58A),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    } else if (screen is AppScreen.Warehouse || screen is AppScreen.More) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = when (screen) {
                                        is AppScreen.Warehouse -> "المستودع والمخزن"
                                        is AppScreen.More -> "المزيد من الخدمات"
                                        else -> "أجرو كورتكس"
                                    },
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = AgroDarkGreen)
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && (screen is AppScreen.Dashboard || screen is AppScreen.Products || screen is AppScreen.Warehouse || screen is AppScreen.NewSale || screen is AppScreen.More)) {
                        AgroBottomNavigation(
                            currentScreen = screen,
                            onSelect = { dest ->
                                currentScreen = dest
                                screenStack = emptyList()
                            }
                        )
                    }
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    OfflineBanner(isOnline = isOnline)

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                    if (isExpanded && (screen is AppScreen.Dashboard || screen is AppScreen.Products || screen is AppScreen.Warehouse || screen is AppScreen.NewSale || screen is AppScreen.More)) {
                        AgroNavigationRail(
                            currentScreen = screen,
                            onSelect = { dest ->
                                currentScreen = dest
                                screenStack = emptyList()
                            }
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (screen) {
                            is AppScreen.Dashboard -> {
                                DashboardScreen(
                                    settings = settings,
                                    products = products,
                                    customers = customers,
                                    invoices = invoices,
                                    payments = payments,
                                    refunds = refunds,
                                    salesReturns = salesReturns,
                                    totalSales = totalActiveSales,
                                    totalPayments = totalActivePayments,
                                    totalDebts = totalActiveDebts,
                                    experimentsCount = experiments.size,
                                    onNavigateToProducts = { navigateTo(AppScreen.Products) },
                                    onNavigateToWarehouse = { navigateTo(AppScreen.Warehouse) },
                                    onNavigateToInvoices = { navigateTo(AppScreen.Invoices) },
                                    onNavigateToPayments = { navigateTo(AppScreen.Invoices) },
                                    onNavigateToReports = { navigateTo(AppScreen.Reports) },
                                    onNavigateToExperiments = { navigateTo(AppScreen.Experiments) },
                                    onNewIncoming = { navigateTo(AppScreen.MovementForm(isIncoming = true, preSelectedProduct = null)) },
                                    onNewOutgoing = { navigateTo(AppScreen.MovementForm(isIncoming = false, preSelectedProduct = null)) },
                                    onNewSale = { navigateTo(AppScreen.NewSale()) },
                                    onAddCustomer = { navigateTo(AppScreen.Customers) },
                                    onNavigateToMovements = { navigateTo(AppScreen.MovementsList(title = "سجل الحركات الشامل", filterType = null, focusProduct = null)) },
                                    onCollectPayment = { navigateTo(AppScreen.Customers) },
                                    onNavigateToVisits = { navigateTo(AppScreen.Visits) },
                                    onCustomerSelectedForRefund = { cust -> navigateTo(AppScreen.CustomerAccount(cust)) },
                                    onProductClick = { variant ->
                                        navigateTo(AppScreen.MovementsList(title = "حركات صنف: ${variant.displayName()}", filterType = null, focusProduct = variant))
                                    }
                                )
                            }

                            is AppScreen.Products -> {
                                val duplicateGroups = remember(products, invoices, movements, experiments, outgoingVouchers) {
                                    viewModel.detectDuplicateGroups()
                                }
                                ProductsScreen(
                                    products = products,
                                    settings = settings,
                                    duplicateGroups = duplicateGroups,
                                    onMergeDuplicates = { groups ->
                                        viewModel.mergeDuplicateVariants(groups) { success, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onAddProduct = { navigateTo(AppScreen.ProductForm()) },
                                    onEditProductGroup = { group -> navigateTo(AppScreen.ProductForm(group = group)) },
                                    onEditProduct = { variant ->
                                        val grp = products.toProductGroups().firstOrNull { it.groupId == variant.effectiveGroupId() }
                                        navigateTo(AppScreen.ProductForm(product = variant, group = grp))
                                    },
                                    onDeleteProduct = { variant ->
                                        viewModel.deleteProduct(variant) { success, msg ->
                                            if (success) {
                                                Toast.makeText(context, "تم حذف الصنف بنجاح", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    listState = productsListState
                                )
                            }

                            is AppScreen.Warehouse -> {
                                WarehouseScreen(
                                    products = products,
                                    onNewIncoming = { variant ->
                                        navigateTo(AppScreen.MovementForm(isIncoming = true, preSelectedProduct = variant))
                                    },
                                    onNewOutgoing = { variant ->
                                        navigateTo(AppScreen.MovementForm(isIncoming = false, preSelectedProduct = variant))
                                    },
                                    onStocktake = { navigateTo(AppScreen.Stocktake) },
                                    onViewMovementsHistory = { variant ->
                                        val title = if (variant != null) "سجل حركات: ${variant.displayName()}" else "سجل حركات المخزن"
                                        navigateTo(AppScreen.MovementsList(title = title, filterType = null, focusProduct = variant))
                                    }
                                )
                            }

                            is AppScreen.NewSale -> {
                                if (screen.preSelectedCustomer == null) {
                                    SaleCustomerChoiceScreen(
                                        customers = customers,
                                        invoices = invoices,
                                        payments = payments,
                                        refunds = refunds,
                                        salesReturns = salesReturns,
                                        currencyLabel = settings.currencyLabel,
                                        initialStep = screen.initialStep,
                                        initialCustomer = screen.initialCustomer,
                                        onCustomerSelectedForNewInvoice = { cust, step ->
                                            screenStack = screenStack + AppScreen.NewSale(
                                                initialStep = step,
                                                initialCustomer = null
                                            )
                                            currentScreen = AppScreen.NewSale(
                                                preSelectedCustomer = cust,
                                                lockCustomer = false,
                                                returnToCustomer = true
                                            )
                                        },
                                        onSaveNewCustomer = { newCust ->
                                            viewModel.saveCustomer(newCust, isNew = true)
                                        },
                                        onInvoiceClick = { inv, cust ->
                                            screenStack = screenStack + AppScreen.NewSale(
                                                initialStep = "unpaid_invoices",
                                                initialCustomer = cust
                                            )
                                            currentScreen = AppScreen.InvoiceDetails(inv)
                                        },
                                        onAddItemsToInvoice = { inv, cust ->
                                            screenStack = screenStack + AppScreen.NewSale(
                                                initialStep = "unpaid_invoices",
                                                initialCustomer = cust
                                            )
                                            currentScreen = AppScreen.InvoiceEdit(inv, addItems = true)
                                        },
                                        onBack = {
                                            navigateBack()
                                        }
                                    )
                                } else {
                                    InvoiceFormScreen(
                                        invoiceToEdit = null,
                                        preSelectedCustomer = screen.preSelectedCustomer,
                                        lockCustomer = screen.lockCustomer,
                                        customers = customers,
                                        products = products,
                                        settings = settings,
                                        invoices = invoices,
                                        payments = payments,
                                        refunds = refunds,
                                        salesReturns = salesReturns,
                                        isSubmitting = operationInProgress,
                                        onSubmitNewInvoice = { saleType, source, date, customer, items, paymentMethod, advancePaid, notes, paymentMethodType ->
                                            viewModel.createInvoice(
                                                saleType, source, date, customer, items, paymentMethod, advancePaid, notes, paymentMethodType
                                            ) { success, internalNum ->
                                                if (success) {
                                                    Toast.makeText(context, "تم إصدار الفاتورة ($internalNum) بنجاح", Toast.LENGTH_SHORT).show()
                                                    if (screen.returnToCustomer) {
                                                        navigateBack()
                                                    } else {
                                                        currentScreen = AppScreen.Invoices
                                                    }
                                                }
                                            }
                                        },
                                        onSubmitEditInvoice = { _, _, _, _, _, _, _ -> },
                                        onSaveNewCustomerInline = { newCust ->
                                            viewModel.saveCustomer(newCust, isNew = true)
                                        },
                                        onBack = {
                                            navigateBack()
                                        }
                                    )
                                }
                            }

                            is AppScreen.More -> {
                                MoreScreen(
                                    userEmail = userEmail,
                                    onNavigateToCustomers = { navigateTo(AppScreen.Customers) },
                                    onNavigateToVisits = { navigateTo(AppScreen.Visits) },
                                    onNavigateToInvoices = { navigateTo(AppScreen.Invoices) },
                                    onNavigateToExperiments = { navigateTo(AppScreen.Experiments) },
                                    onNavigateToPayments = { navigateTo(AppScreen.Invoices) },
                                    onNavigateToCancelledInvoices = {
                                        viewModel.runCleanup()
                                        navigateTo(AppScreen.CancelledInvoices)
                                    },
                                    onNavigateToIncoming = {
                                        navigateTo(AppScreen.MovementsList(title = "سجل الوارد للمخزن", filterType = "incoming", focusProduct = null))
                                    },
                                    onNavigateToOutgoing = {
                                        navigateTo(AppScreen.MovementsList(title = "سجل الصادر من المخزن", filterType = "outgoing", focusProduct = null))
                                    },
                                    onNavigateToRawMaterials = {
                                        navigateTo(AppScreen.RawMaterialsAndSuppliers)
                                    },
                                    onNavigateToHistory = {
                                        navigateTo(AppScreen.MovementsList(title = "سجل الحركات الشامل", filterType = null, focusProduct = null))
                                    },
                                    onNavigateToAuditLog = { navigateTo(AppScreen.AuditLog) },
                                    onNavigateToReports = { navigateTo(AppScreen.Reports) },
                                    onNavigateToTrash = { navigateTo(AppScreen.Trash) },
                                    onNavigateToBackupRestore = { navigateTo(AppScreen.BackupRestore) },
                                    onNavigateToSettings = { navigateTo(AppScreen.Settings) },
                                    onNavigateToAccount = { navigateTo(AppScreen.Account) },
                                    onPlaceholderSection = { title ->
                                        if (title.contains("التقارير")) {
                                            navigateTo(AppScreen.Reports)
                                        } else {
                                            navigateTo(AppScreen.Placeholder(title = title, phase = 5))
                                        }
                                    },
                                    onLogout = {
                                        scope.launch {
                                            runCatching {
                                                CredentialManager.create(context)
                                                    .clearCredentialState(ClearCredentialStateRequest())
                                            }
                                            viewModel.logout()
                                            currentScreen = AppScreen.Auth
                                            screenStack = emptyList()
                                        }
                                    },
                                    listState = moreListState
                                )
                            }

                            is AppScreen.Customers -> {
                                CustomersScreen(
                                    customers = customers,
                                    invoices = invoices,
                                    payments = payments,
                                    refunds = refunds,
                                    salesReturns = salesReturns,
                                    currencyLabel = settings.currencyLabel,
                                    onCustomerClick = { cust -> navigateTo(AppScreen.CustomerAccount(cust)) },
                                    onSaveCustomer = { cust, isNew ->
                                        viewModel.saveCustomer(cust, isNew) {
                                            Toast.makeText(context, "تم حفظ بيانات العميل بنجاح", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onMergeCustomers = { groups ->
                                        viewModel.mergeCustomers(groups) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onBack = { navigateBack() },
                                    listState = customersListState
                                )
                            }

                            is AppScreen.CustomerAccount -> {
                                CustomerAccountScreen(
                                    customer = screen.customer,
                                    initialAction = invoicePickerAction,
                                    invoices = invoices,
                                    payments = payments,
                                    refunds = refunds,
                                    salesReturns = salesReturns,
                                    allCustomers = customers,
                                    currencyLabel = settings.currencyLabel,
                                    onInvoiceClick = { inv -> navigateTo(AppScreen.InvoiceDetails(inv)) },
                                    onSalesReturn = { inv -> navigateTo(AppScreen.SalesReturn(inv)) },
                                    onMoveCancelledInvoiceToTrash = { inv ->
                                        viewModel.moveCancelledInvoiceToTrash(inv) { _, msg ->
                                            Toast.makeText(context, msg ?: "", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onAddSale = {
                                        navigateTo(
                                            AppScreen.NewSale(
                                                preSelectedCustomer = screen.customer,
                                                lockCustomer = true,
                                                returnToCustomer = true
                                            )
                                        )
                                    },
                                    onAddPayment = { amount, date, method, notes, invId, allocMode ->
                                        var paymentMessage: String? = null
                                        viewModel.recordCustomerPayment(
                                            customerId = screen.customer.id,
                                            amount = amount,
                                            date = date,
                                            methodNote = method,
                                            notes = notes,
                                            invoiceId = invId,
                                            allocationMode = allocMode,
                                            onResult = { success ->
                                                if (success) {
                                                    val msg = paymentMessage
                                                    Toast.makeText(
                                                        context,
                                                        msg ?: "تم تسجيل الدفعة بنجاح وتحديث الحساب",
                                                        if (msg != null) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
                                                    ).show()
                                                } else if (!paymentMessage.isNullOrBlank()) {
                                                    Toast.makeText(context, paymentMessage, Toast.LENGTH_LONG).show()
                                                }
                                            },
                                            onMessage = { m -> paymentMessage = m }
                                        )
                                    },
                                    onEditPayment = { id, amt, date, method, notes, invId, allocMode ->
                                        viewModel.editPayment(id, amt, date, method, notes, invId, allocMode) { ok, msg ->
                                            Toast.makeText(context, msg ?: "", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onVoidPayment = { id ->
                                        viewModel.voidPayment(id) { ok, msg ->
                                            Toast.makeText(context, msg ?: "", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onRestorePayment = { id ->
                                        viewModel.restorePayment(id) { _, msg ->
                                            Toast.makeText(context, msg ?: "", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onEditCustomer = { updated, _ ->
                                        viewModel.saveCustomer(updated, isNew = false) { success ->
                                            if (success) {
                                                Toast.makeText(context, "تم تعديل بيانات العميل بنجاح", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onDeleteCustomer = { cust ->
                                        viewModel.deleteCustomer(cust) { success, _ ->
                                            if (success) {
                                                Toast.makeText(context, "تم حذف العميل بنجاح", Toast.LENGTH_SHORT).show()
                                                navigateBack()
                                            }
                                        }
                                    },
                                    onPrintAccountStatementWithFilter = { fromD, toD ->
                                        val html = AgroExportAndPrintHelper.buildCustomerAccountStatementHtml(
                                            customer = screen.customer,
                                            invoices = invoices,
                                            payments = payments,
                                            settings = settings,
                                            refunds = refunds,
                                            salesReturns = salesReturns,
                                            products = products,
                                            fromDate = fromD,
                                            toDate = toD,
                                            allCustomers = customers
                                        )
                                        AgroExportAndPrintHelper.printHtml(context, html, "كشف_حساب_${screen.customer.name}")
                                    },
                                    onShareAccountStatementWithFilter = { fromD, toD ->
                                        val html = AgroExportAndPrintHelper.buildCustomerAccountStatementHtml(
                                            customer = screen.customer,
                                            invoices = invoices,
                                            payments = payments,
                                            settings = settings,
                                            refunds = refunds,
                                            salesReturns = salesReturns,
                                            products = products,
                                            fromDate = fromD,
                                            toDate = toD,
                                            allCustomers = customers
                                        )
                                        AgroExportAndPrintHelper.shareDocument(context, html, "كشف_حساب_${screen.customer.name}")
                                    },
                                    onSaveAccountStatementImage = {
                                        val html = AgroExportAndPrintHelper.buildCustomerAccountStatementHtml(
                                            customer = screen.customer,
                                            invoices = invoices,
                                            payments = payments,
                                            settings = settings,
                                            refunds = refunds,
                                            salesReturns = salesReturns,
                                            products = products,
                                            allCustomers = customers
                                        )
                                        Toast.makeText(context, "جاري تحضير وحفظ كشف الحساب كصورة...", Toast.LENGTH_SHORT).show()
                                        AgroExportAndPrintHelper.saveStatementAsImage(context, html, screen.customer.name) { success, msg ->
                                            Toast.makeText(context, if (success) "تم حفظ كشف الحساب كصورة بنجاح" else (msg ?: "فشل حفظ الصورة"), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onExportAccountStatementExcelWithFilter = { fromD, toD ->
                                        val computation = AgroBusinessLogic.computeAccount(
                                            customerId = screen.customer.id,
                                            invoices = invoices,
                                            payments = payments,
                                            refunds = refunds,
                                            salesReturns = salesReturns,
                                            fromDate = fromD,
                                            toDate = toD,
                                            allCustomers = customers
                                        )
                                        val headers = listOf("م", "التاريخ", "البيان والعملية", "نوع الحركة", "مدين (فاتورة)", "دائن (سداد)", "الرصيد بعد الحركة")
                                        val rows = mutableListOf<List<String>>()

                                        if (!fromD.isNullOrBlank() && computation.previousBalance != 0.0) {
                                            rows.add(listOf("-", "--", "رصيد سابق ما قبل الفترة", "--", "--", "--", AgroFormatter.formatMoney(computation.previousBalance)))
                                        }

                                        computation.ledgerEntries.forEachIndexed { idx, entry ->
                                            rows.add(
                                                listOf(
                                                    (idx + 1).toString(),
                                                    entry.date,
                                                    if (entry.description.isNotBlank()) "${entry.title} (${entry.description})" else entry.title,
                                                    entry.type.labelAr,
                                                    if (entry.debit > 0) AgroFormatter.formatMoney(entry.debit) else "--",
                                                    if (entry.credit > 0) AgroFormatter.formatMoney(entry.credit) else "--",
                                                    AgroFormatter.formatMoney(entry.runningBalance)
                                                )
                                            )
                                        }

                                        rows.add(listOf("", "", "إجمالي المبيعات", "", AgroFormatter.formatMoney(computation.totalSales), "", ""))
                                        rows.add(listOf("", "", "إجمالي المسدد", "", "", AgroFormatter.formatMoney(computation.totalPayments), ""))
                                        rows.add(listOf("", "", "الرصيد النهائي المستحق", "", "", "", AgroFormatter.formatMoney(computation.currentBalance)))

                                        val uri = AgroExportAndPrintHelper.exportToExcelCsv(
                                            context = context,
                                            fileName = "كشف_حساب_${screen.customer.name}",
                                            headers = headers,
                                            rows = rows
                                        )
                                        AgroExportAndPrintHelper.shareExportedFile(context, uri, "تصدير كشف حساب ${screen.customer.name} Excel")
                                    },
                                    onPrintInvoice = { selectedList ->
                                        if (selectedList.size == 1) {
                                            val inv = selectedList.first()
                                            val html = buildInvoiceHtmlForExport(
                                                invoice = inv,
                                                invoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                salesReturns = salesReturns
                                            )
                                            AgroExportAndPrintHelper.printHtml(context, html, "فاتورة_${inv.internalNumber}")
                                        } else if (selectedList.size >= 2) {
                                            val html = buildMergedInvoicesHtmlForExport(
                                                selectedInvoices = selectedList,
                                                allInvoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                fallbackCustomer = screen.customer,
                                                salesReturns = salesReturns
                                            )
                                            AgroExportAndPrintHelper.printHtml(context, html, "فواتير_${screen.customer.name}")
                                        }
                                    },
                                    onShareInvoicePdf = { selectedList ->
                                        if (selectedList.size == 1) {
                                            val inv = selectedList.first()
                                            val html = buildInvoiceHtmlForExport(
                                                invoice = inv,
                                                invoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                salesReturns = salesReturns
                                            )
                                            AgroExportAndPrintHelper.shareDocument(context, html, "فاتورة_${inv.internalNumber}")
                                        } else if (selectedList.size >= 2) {
                                            val html = buildMergedInvoicesHtmlForExport(
                                                selectedInvoices = selectedList,
                                                allInvoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                fallbackCustomer = screen.customer,
                                                salesReturns = salesReturns
                                            )
                                            AgroExportAndPrintHelper.shareDocument(context, html, "فواتير_${screen.customer.name}")
                                        }
                                    },
                                    onShareInvoiceImage = { selectedList ->
                                        if (selectedList.size == 1) {
                                            val inv = selectedList.first()
                                            val html = buildInvoiceHtmlForExport(
                                                invoice = inv,
                                                invoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                salesReturns = salesReturns
                                            )
                                            val safeNum = inv.internalNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "inv" }
                                            shareInvoiceHtmlAsImage(
                                                context = context,
                                                html = html,
                                                fileBaseName = "invoice_${safeNum}",
                                                chooserTitle = "فاتورة ${inv.internalNumber}"
                                            )
                                        } else if (selectedList.size >= 2) {
                                            val html = buildMergedInvoicesHtmlForExport(
                                                selectedInvoices = selectedList,
                                                allInvoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                fallbackCustomer = screen.customer,
                                                salesReturns = salesReturns
                                            )
                                            val safeCust = screen.customer.name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "customer" }
                                            shareInvoiceHtmlAsImage(
                                                context = context,
                                                html = html,
                                                fileBaseName = "فواتير_${safeCust}",
                                                chooserTitle = "فواتير_${screen.customer.name}"
                                            )
                                        }
                                    },
                                    onSaveInvoiceImage = { selectedList ->
                                        if (selectedList.size == 1) {
                                            val inv = selectedList.first()
                                            val html = buildInvoiceHtmlForExport(
                                                invoice = inv,
                                                invoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                salesReturns = salesReturns
                                            )
                                            Toast.makeText(context, "جاري تحضير وحفظ الفاتورة كصورة...", Toast.LENGTH_SHORT).show()
                                            AgroExportAndPrintHelper.saveInvoiceAsImage(context, html, inv.internalNumber) { success, msg ->
                                                Toast.makeText(context, if (success) "تم حفظ الفاتورة كصورة" else (msg ?: "فشل حفظ الصورة"), Toast.LENGTH_SHORT).show()
                                            }
                                        } else if (selectedList.size >= 2) {
                                            val html = buildMergedInvoicesHtmlForExport(
                                                selectedInvoices = selectedList,
                                                allInvoices = invoices,
                                                payments = payments,
                                                customers = customers,
                                                products = products,
                                                settings = settings,
                                                fallbackCustomer = screen.customer,
                                                salesReturns = salesReturns
                                            )
                                            Toast.makeText(context, "جاري تحضير وحفظ الفواتير كصورة...", Toast.LENGTH_SHORT).show()
                                            AgroExportAndPrintHelper.saveMergedInvoicesAsImage(context, html, screen.customer.name) { success, msg ->
                                                Toast.makeText(context, if (success) "تم حفظ الفاتورة كصورة" else (msg ?: "فشل حفظ الصورة"), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onBack = {
                                        invoicePickerAction = null
                                        navigateBack()
                                    }
                                )
                            }

                            is AppScreen.Invoices -> {
                                InvoicesListScreen(
                                    invoices = invoices,
                                    payments = payments,
                                    customers = customers,
                                    currencyLabel = settings.currencyLabel,
                                    onInvoiceClick = { inv ->
                                        val cust = customers.firstOrNull { AgroFormatter.invoiceBelongsToCustomer(inv, it, customers) }
                                        if (cust != null) navigateTo(AppScreen.CustomerAccount(cust))
                                        else navigateTo(AppScreen.InvoiceDetails(inv))
                                    },
                                    onNewInvoice = { navigateTo(AppScreen.NewSale()) },
                                    onBack = { navigateBack() },
                                    listState = invoicesListState,
                                    onCollectPayment = { c ->
                                        invoicePickerAction = "payment"
                                        navigateTo(AppScreen.CustomerAccount(c))
                                    },
                                    onCustomerClick = { cust -> navigateTo(AppScreen.CustomerAccount(cust)) },
                                    refunds = refunds,
                                    salesReturns = salesReturns,
                                )
                            }

                            is AppScreen.InvoiceDetails -> {
                                // Keep live reference of invoice from state if it gets updated
                                val currentInv = invoices.find { it.id == screen.invoice.id } ?: screen.invoice
                                val invReturns = remember(salesReturns, currentInv.id) {
                                    salesReturns.filter { it.invoiceId == currentInv.id }
                                }
                                val invAllocations = remember(invoices, payments, salesReturns, customers, currentInv) {
                                    val src = if (invoices.isNotEmpty()) invoices else listOf(currentInv)
                                    AgroFormatter.invoiceAllocations(src, payments, customers, salesReturns)
                                }
                                val invEffectivePaid = AgroFormatter.effectivePaid(currentInv, invAllocations)
                                val invEffectiveRemaining = AgroFormatter.effectiveRemaining(currentInv, invAllocations)
                                val activeCustomers = remember(customers) {
                                    customers.filter { !it.isDeleted }
                                }
                                val matchedCustomer = remember(activeCustomers, customers, currentInv) {
                                    activeCustomers.firstOrNull { c ->
                                        AgroFormatter.invoiceBelongsToCustomer(currentInv, c, customers)
                                    }
                                }
                                val customerOpeningBalance = remember(matchedCustomer, payments) {
                                    val mc = matchedCustomer
                                    if (mc == null) 0.0 else AgroBusinessLogic.openingRemainingAfterAccountPool(mc, payments.filter { !it.isVoided() && it.customerId == mc.id })
                                }
                                val invPooledParts = remember(invoices, payments, salesReturns, customers, activeCustomers, matchedCustomer, currentInv) {
                                    if (!currentInv.isActive()) {
                                        emptyList()
                                    } else {
                                        val src = if (invoices.isNotEmpty()) invoices else listOf(currentInv)
                                        val activeInvoices = src.filter { it.isActive() }
                                        fun groupKeyOf(inv: Invoice): String {
                                            val matched = activeCustomers.firstOrNull { c ->
                                                AgroFormatter.invoiceBelongsToCustomer(inv, c, customers)
                                            }
                                            return matched?.id?.takeIf { it.isNotBlank() }
                                                ?: inv.customerId.ifBlank { inv.customerSnapshot.id }
                                        }
                                        val targetKey = matchedCustomer?.id?.takeIf { it.isNotBlank() }
                                            ?: currentInv.customerId.ifBlank { currentInv.customerSnapshot.id }
                                        val groupInvoices = activeInvoices.filter { groupKeyOf(it) == targetKey }
                                        val groupPayments = payments.filter { !it.isVoided() && it.customerId == targetKey }
                                        AgroBusinessLogic.paymentPartsForInvoices(
                                            groupInvoices,
                                            groupPayments,
                                            matchedCustomer?.let { AgroBusinessLogic.openingRemainingAfterAccountPool(it, groupPayments) },
                                            salesReturns
                                        )[currentInv.id]
                                            .orEmpty()
                                            .filter { it.fromAccountPool }
                                            .map { part ->
                                                Triple(
                                                    part.payment.effectiveDate().ifBlank { currentInv.date },
                                                    part.amount,
                                                    part.payment.methodLabelAr()
                                                )
                                            }
                                    }
                                }
                                InvoiceDetailsScreen(
                                    invoice = currentInv,
                                    allInvoices = invoices,
                                    payments = payments,
                                    returns = invReturns,
                                    customers = customers,
                                    currencyLabel = settings.currencyLabel,
                                    onEdit = { navigateTo(AppScreen.InvoiceEdit(currentInv)) },
                                    onSalesReturn = { navigateTo(AppScreen.SalesReturn(currentInv)) },
                                    onCancelInvoice = { reason ->
                                        viewModel.cancelInvoice(currentInv, reason) { success ->
                                            if (success) {
                                                Toast.makeText(context, "تم إلغاء الفاتورة وإعادة المخزون بنجاح", Toast.LENGTH_SHORT).show()
                                                navigateBack()
                                            }
                                        }
                                    },
                                    onMoveToTrash = {
                                        viewModel.moveCancelledInvoiceToTrash(currentInv) { success, msg ->
                                            Toast.makeText(context, msg ?: "", Toast.LENGTH_LONG).show()
                                            if (success) {
                                                navigateBack()
                                            }
                                        }
                                    },
                                    onAddPayment = { amount, date, method ->
                                        viewModel.recordLaterPayment(currentInv.id, amount, date, method) { success ->
                                            if (success) {
                                                Toast.makeText(context, "تم تسجيل الدفعة بنجاح", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onPrint = {
                                        val html = AgroExportAndPrintHelper.buildInvoiceHtml(
                                            currentInv,
                                            settings,
                                            payments,
                                            products,
                                            effectivePaid = invEffectivePaid,
                                            effectiveRemaining = invEffectiveRemaining,
                                            allocatedAccountParts = invPooledParts,
                                            customerOpeningBalance = customerOpeningBalance,
                                            returns = invReturns
                                        )
                                        AgroExportAndPrintHelper.printHtml(context, html, "فاتورة_${currentInv.internalNumber}")
                                    },
                                    onSharePdf = {
                                        val html = AgroExportAndPrintHelper.buildInvoiceHtml(
                                            currentInv,
                                            settings,
                                            payments,
                                            products,
                                            effectivePaid = invEffectivePaid,
                                            effectiveRemaining = invEffectiveRemaining,
                                            allocatedAccountParts = invPooledParts,
                                            customerOpeningBalance = customerOpeningBalance,
                                            returns = invReturns
                                        )
                                        AgroExportAndPrintHelper.shareDocument(context, html, "فاتورة_${currentInv.internalNumber}")
                                    },
                                    onSaveImage = {
                                        val html = AgroExportAndPrintHelper.buildInvoiceHtml(
                                            currentInv,
                                            settings,
                                            payments,
                                            products,
                                            effectivePaid = invEffectivePaid,
                                            effectiveRemaining = invEffectiveRemaining,
                                            allocatedAccountParts = invPooledParts,
                                            customerOpeningBalance = customerOpeningBalance,
                                            returns = invReturns
                                        )
                                        Toast.makeText(context, "جاري تحضير وحفظ الفاتورة كصورة...", Toast.LENGTH_SHORT).show()
                                        AgroExportAndPrintHelper.saveInvoiceAsImage(context, html, currentInv.internalNumber) { success, msg ->
                                            Toast.makeText(context, if (success) "تم حفظ الفاتورة كصورة" else (msg ?: "فشل حفظ الصورة"), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.SalesReturn -> {
                                val targetInv = invoices.find { it.id == screen.invoice.id } ?: screen.invoice
                                SalesReturnScreen(
                                    invoice = targetInv,
                                    existingReturns = salesReturns,
                                    currencyLabel = settings.currencyLabel,
                                    isSubmitting = operationInProgress,
                                    onConfirmReturn = { sr ->
                                        viewModel.recordSalesReturn(sr) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) {
                                                navigateBack()
                                            }
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.InvoiceEdit -> {
                                InvoiceFormScreen(
                                    invoiceToEdit = screen.invoice,
                                    startWithNewLine = screen.addItems,
                                    customers = customers,
                                    products = products,
                                    settings = settings,
                                    invoices = invoices,
                                    payments = payments,
                                    refunds = refunds,
                                    salesReturns = salesReturns,
                                    isSubmitting = operationInProgress,
                                    onSubmitNewInvoice = { _, _, _, _, _, _, _, _, _ -> },
                                    onSubmitEditInvoice = { originalInv, updatedCustomer, newSource, newDate, newItems, newNotes, adjustedInitialPayment ->
                                        viewModel.editInvoice(
                                            originalInv, updatedCustomer, newSource, newDate, newItems, newNotes, adjustedInitialPayment
                                        ) { success, _ ->
                                            if (success) {
                                                Toast.makeText(context, "تم تعديل الفاتورة بنجاح", Toast.LENGTH_SHORT).show()
                                                navigateBack()
                                            }
                                        }
                                    },
                                    onSaveNewCustomerInline = { newCust ->
                                        viewModel.saveCustomer(newCust, isNew = true)
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.CancelledInvoices -> {
                                CancelledInvoicesScreen(
                                    cancelledInvoices = invoices.filter { it.isCancelled() },
                                    currencyLabel = settings.currencyLabel,
                                    onInvoiceClick = { inv -> navigateTo(AppScreen.InvoiceDetails(inv)) },
                                    onRestoreInvoice = { inv ->
                                        viewModel.restoreInvoice(inv) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Payments -> {
                                PaymentsListScreen(
                                    payments = payments,
                                    currencyLabel = settings.currencyLabel,
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.ProductForm -> {
                                val group = screen.group ?: screen.product?.let { p ->
                                    products.toProductGroups().firstOrNull { it.groupId == p.effectiveGroupId() }
                                }
                                ProductFormScreen(
                                    groupToEdit = group,
                                    productToEdit = screen.product,
                                    settings = settings,
                                    isSaving = operationInProgress,
                                    onSaveGroup = { grpId, baseName, cat, catOther, sizes, deletedIds ->
                                        viewModel.saveProductGroup(
                                            existingGroupId = grpId,
                                            baseName = baseName,
                                            category = cat,
                                            categoryOther = catOther,
                                            sizeRows = sizes,
                                            deletedVariantIds = deletedIds
                                        ) { success, msg ->
                                            if (success) {
                                                Toast.makeText(context, "تم حفظ بيانات الصنف بنجاح", Toast.LENGTH_SHORT).show()
                                                navigateBack()
                                            } else if (msg != null) {
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    onCheckCanDelete = { variantId ->
                                        viewModel.checkCanDeleteVariant(variantId)
                                    },
                                    onAddNewPackageSize = { newSize ->
                                        viewModel.addPackageSize(newSize)
                                    },
                                    onDeleteProductGroup = if (group != null) {
                                        {
                                            viewModel.deleteProductGroup(group.groupId, group.variants) { success, msg ->
                                                if (success) {
                                                    Toast.makeText(context, "تم حذف الصنف بنجاح", Toast.LENGTH_SHORT).show()
                                                    navigateBack()
                                                } else if (msg != null) {
                                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    } else null,
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.MovementForm -> {
                                if (screen.isIncoming) {
                                    com.example.ui.inventory.IncomingFormScreen(
                                        products = products,
                                        rawMaterials = rawMaterials,
                                        suppliers = suppliers,
                                        settings = settings,
                                        preSelectedProduct = screen.preSelectedProduct,
                                        isSubmitting = operationInProgress,
                                        errorMessage = operationError,
                                        onSubmitCompoundVoucher = { date, source, notes, lines, onComplete ->
                                            viewModel.recordIncomingCompoundVoucher(
                                                date = date,
                                                source = source,
                                                notes = notes,
                                                lines = lines
                                            ) { success, msg, voucher ->
                                                if (success && voucher != null) {
                                                    Toast.makeText(context, "تم تسجيل وارد المركبات بنجاح (${voucher.internalNumber})", Toast.LENGTH_SHORT).show()
                                                    onComplete(true, voucher)
                                                } else {
                                                    Toast.makeText(context, msg ?: "فشل تسجيل الوارد", Toast.LENGTH_SHORT).show()
                                                    onComplete(false, null)
                                                }
                                            }
                                        },
                                        onSubmitCompoundIncoming = { productId, qty, date, supplier, notes, purchaseCost ->
                                            viewModel.recordIncoming(productId, qty, date, supplier, notes, purchaseCost) { success ->
                                                if (success) {
                                                    Toast.makeText(context, "تم إضافة الوارد للمخزن وتحديث الرصيد", Toast.LENGTH_SHORT).show()
                                                    navigateBack()
                                                }
                                            }
                                        },
                                        onSubmitRawIncoming = { mat, sup, qty, unitPrice, date, method, notes ->
                                            viewModel.recordRawIncoming(mat, sup, qty, unitPrice, date, method, notes) { success, _ ->
                                                if (success) {
                                                    Toast.makeText(context, "تم تسجيل وارد المادة الخام بنجاح", Toast.LENGTH_SHORT).show()
                                                    navigateBack()
                                                }
                                            }
                                        },
                                        onSaveNewRawMaterialInline = { newMat ->
                                            viewModel.saveRawMaterial(newMat, isNew = true) { _, _ -> }
                                        },
                                        onSaveNewSupplierInline = { newSup ->
                                            viewModel.saveSupplier(newSup, isNew = true) { _, _ -> }
                                        },
                                        onBack = { navigateBack() }
                                    )
                                } else {
                                    com.example.ui.inventory.OutgoingFormScreen(
                                        products = products,
                                        settings = settings,
                                        preSelectedProduct = screen.preSelectedProduct,
                                        isSubmitting = operationInProgress,
                                        errorMessage = operationError,
                                        onSubmit = { officer, category, catOther, date, dest, custName, custPhone, recv, totalVal, notes, items ->
                                            viewModel.recordOutgoingWithVoucher(
                                                officerInCharge = officer,
                                                category = category,
                                                categoryOther = catOther,
                                                date = date,
                                                destinationReason = dest,
                                                customerName = custName,
                                                customerPhone = custPhone,
                                                receiverName = recv,
                                                totalValue = totalVal,
                                                notes = notes,
                                                items = items
                                            ) { success, voucherNum ->
                                                if (success) {
                                                    Toast.makeText(context, "تم صرف الصادر بنجاح وإصدار إذن الصرف ($voucherNum)", Toast.LENGTH_SHORT).show()
                                                    navigateBack()
                                                }
                                            }
                                        },
                                        onBack = { navigateBack() }
                                    )
                                }
                            }

                            is AppScreen.RawMaterialsAndSuppliers -> {
                                com.example.ui.inventory.RawMaterialsAndSuppliersScreen(
                                    rawMaterials = rawMaterials,
                                    suppliers = suppliers,
                                    rawIncoming = rawIncoming,
                                    settings = settings,
                                    onSaveRawMaterial = { rm ->
                                        viewModel.saveRawMaterial(rm, isNew = true) { success, _ ->
                                            if (success) Toast.makeText(context, "تم حفظ المادة الخام", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onSaveSupplier = { sup ->
                                        viewModel.saveSupplier(sup, isNew = true) { success, _ ->
                                            if (success) Toast.makeText(context, "تم حفظ المورد", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onDeleteRawMaterial = { rm ->
                                        viewModel.deleteRawMaterial(rm) { ok, msg ->
                                            Toast.makeText(context, msg ?: if (ok) "تم النقل إلى سلة المهملات" else "فشل الحذف", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onDeleteSupplier = { sup ->
                                        viewModel.deleteSupplier(sup) { ok, msg ->
                                            Toast.makeText(context, msg ?: if (ok) "تم النقل إلى سلة المهملات" else "فشل الحذف", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onDeleteRawIncoming = { r ->
                                        viewModel.deleteRawIncoming(r) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onNewIncoming = {
                                        navigateTo(AppScreen.MovementForm(isIncoming = true, preSelectedProduct = null))
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.MovementsList -> {
                                MovementsListScreen(
                                    title = screen.title,
                                    movements = movements,
                                    outgoingVouchers = outgoingVouchers,
                                    incomingVouchers = incomingVouchers,
                                    products = products,
                                    settings = settings,
                                    filterType = screen.filterType,
                                    focusVariant = screen.focusProduct,
                                    onNewMovement = when (screen.filterType) {
                                        "incoming" -> { { navigateTo(AppScreen.MovementForm(isIncoming = true, preSelectedProduct = screen.focusProduct)) } }
                                        "outgoing" -> { { navigateTo(AppScreen.MovementForm(isIncoming = false, preSelectedProduct = screen.focusProduct)) } }
                                        else -> null
                                    },
                                    onDeleteIncomingVoucher = { v ->
                                        viewModel.deleteIncomingVoucher(v) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onDeleteOutgoingVoucher = { v ->
                                        viewModel.deleteOutgoingVoucher(v) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onDeleteMovement = { m ->
                                        viewModel.deleteStockMovement(m) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Stocktake -> {
                                StocktakeScreen(
                                    products = products,
                                    isSubmitting = operationInProgress,
                                    onSaveStocktake = { productId, actualQty, date, note ->
                                        viewModel.recordStocktake(productId, actualQty, date, note) { success ->
                                            if (success) {
                                                Toast.makeText(context, "تم تسجيل الجرد الفعلي وتحديث رصيد المخزن", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.AuditLog -> {
                                AuditLogScreen(
                                    entries = auditLog,
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Settings -> {
                                SettingsScreen(
                                    currentSettings = settings,
                                    isSaving = operationInProgress,
                                    onSaveSettings = { updated ->
                                        viewModel.updateSettings(updated) { success ->
                                            if (success) {
                                                Toast.makeText(context, "تم حفظ الإعدادات بنجاح", Toast.LENGTH_SHORT).show()
                                                navigateBack()
                                            }
                                        }
                                    },
                                    onAddPackageSize = { newSize -> viewModel.addPackageSize(newSize) },
                                    onBack = { navigateBack() },
                                    invoiceNumberingApplied = settings.sequentialInvoiceNumbers,
                                    invoiceNumberingBusy = invoiceNumberingBusy,
                                    renumberPreview = invoiceRenumberPreview,
                                    onPreviewRenumber = { viewModel.previewInvoiceRenumbering() },
                                    onApplyRenumber = {
                                        viewModel.applyInvoiceNumbering { result ->
                                            val message = if (result.alreadyApplied) {
                                                "تم تطبيق الصيغة على ${result.invoicesUpdated} فاتورة"
                                            } else {
                                                "تم ترقيم ${result.invoicesUpdated} فاتورة، ${result.paymentsUpdated} دفعة، ${result.returnsUpdated} مرتجع"
                                            }
                                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                            viewModel.clearInvoiceRenumberPreview()
                                        }
                                    },
                                    onDismissRenumberPreview = { viewModel.clearInvoiceRenumberPreview() }
                                )
                            }

                            is AppScreen.Reports -> {
                                com.example.ui.reports.ReportsScreen(
                                    invoices = invoices,
                                    products = products,
                                    customers = customers,
                                    payments = payments,
                                    movements = movements,
                                    stocktakes = stocktakes,
                                    experiments = experiments,
                                    rawMaterials = rawMaterials,
                                    suppliers = suppliers,
                                    rawIncoming = rawIncoming,
                                    outgoingVouchers = outgoingVouchers,
                                    salesReturns = salesReturns,
                                    settings = settings,
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Experiments -> {
                                com.example.ui.experiments.ExperimentsScreen(
                                    experiments = experiments,
                                    settings = settings,
                                    onNewExperiment = { navigateTo(AppScreen.ExperimentForm(null)) },
                                    onEditExperiment = { exp -> navigateTo(AppScreen.ExperimentForm(exp)) },
                                    onDeleteExperiment = { exp ->
                                        viewModel.deleteExperiment(exp) { success, msg ->
                                            if (success) {
                                                Toast.makeText(context, "تم حذف التجربة واسترجاع العينات إن وجدت", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.ExperimentForm -> {
                                com.example.ui.experiments.ExperimentFormScreen(
                                    initialExperiment = screen.experiment,
                                    products = products,
                                    existingExperiments = experiments,
                                    isLoading = operationInProgress,
                                    onSave = { exp, isNew ->
                                        viewModel.saveExperiment(exp, isNew) { success, msg ->
                                            if (success) {
                                                Toast.makeText(context, if (isNew) "تم تسجيل التجربة بنجاح ($msg)" else "تم تحديث التجربة بنجاح ($msg)", Toast.LENGTH_SHORT).show()
                                                navigateBack()
                                            } else {
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    onDelete = if (screen.experiment != null) {
                                        { exp ->
                                            viewModel.deleteExperiment(exp) { success, msg ->
                                                if (success) {
                                                    Toast.makeText(context, "تم حذف التجربة واسترجاع العينات إن وجدت", Toast.LENGTH_SHORT).show()
                                                    navigateBack()
                                                } else {
                                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    } else null,
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Visits -> {
                                com.example.crash.ScreenGuard(fallback = { navigateTo(AppScreen.Dashboard) }) {
                                    com.example.ui.visits.VisitsScreen(
                                        visits = visits,
                                        settings = settings,
                                        onAddVisit = { navigateTo(AppScreen.VisitForm(null)) },
                                        onOpenVisit = { visit -> navigateTo(AppScreen.VisitForm(visit)) },
                                        onNavigate = { target -> navigateTo(target) },
                                        onOpenMap = { navigateTo(AppScreen.VisitsMap) },
                                        onBack = { navigateBack() }
                                    )
                                }
                            }

                            is AppScreen.VisitsMap -> {
                                com.example.ui.visits.VisitsMapScreen(
                                    visits = visits,
                                    onOpenVisit = { visit -> navigateTo(AppScreen.VisitForm(visit)) },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.CityReports -> {
                                com.example.crash.ScreenGuard(fallback = { navigateTo(AppScreen.Dashboard) }) {
                                    com.example.ui.visits.CityReportsScreen(
                                        visits = visits,
                                        settings = settings,
                                        onOpenVisit = { visit -> navigateTo(AppScreen.VisitForm(visit)) },
                                        onApplyAreaFix = { fixed ->
                                            fixed.forEach { v -> viewModel.saveVisit(v) { _, _ -> } }
                                            Toast.makeText(context, "تم تصحيح اسم المدينة في " + fixed.size.toString() + " زيارة", Toast.LENGTH_SHORT).show()
                                        },
                                        onNavigate = { target -> navigateTo(target) },
                                        onBack = { navigateBack() }
                                    )
                                }
                            }

                            is AppScreen.VisitForm -> {
                                com.example.ui.visits.VisitFormScreen(
                                    customers = customers,
                                    visits = visits,
                                    invoices = invoices,
                                    payments = payments,
                                    refunds = refunds,
                                    salesReturns = salesReturns,
                                    visitToEdit = screen.visit,
                                    isSaving = operationInProgress,
                                    onSave = { v ->
                                        viewModel.saveVisit(v) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) navigateBack()
                                        }
                                    },
                                    onDelete = { v ->
                                        viewModel.deleteVisit(v) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) navigateBack()
                                        }
                                    },
                                    onConvertToCustomer = { v ->
                                        viewModel.convertVisitToCustomer(v) { _, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.BackupRestore -> {
                                BackupRestoreScreen(
                                    currentUid = viewModel.getCurrentUserId(),
                                    userEmail = userEmail,
                                    settings = settings,
                                    products = products,
                                    movements = movements,
                                    customers = customers,
                                    invoices = invoices,
                                    payments = payments,
                                    stocktakes = stocktakes,
                                    auditLog = auditLog,
                                    experiments = experiments,
                                    isProcessing = operationInProgress,
                                    onRestore = { payload ->
                                        viewModel.restoreBackup(payload) { success, msg ->
                                            if (success) {
                                                Toast.makeText(context, "تمت استعادة البيانات بنجاح واستبدال السجلات", Toast.LENGTH_LONG).show()
                                                navigateTo(AppScreen.Dashboard, clearStack = true)
                                            } else {
                                                Toast.makeText(context, msg ?: "فشلت الاستعادة", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Trash -> {
                                TrashScreen(
                                    trashItems = trashItems,
                                    onRestoreItem = { item ->
                                        viewModel.restoreTrashItem(item) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onPermanentDeleteItem = { item ->
                                        viewModel.permanentDeleteTrashItem(item) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onEmptyTrash = {
                                        viewModel.emptyTrash { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Account -> {
                                var refreshKey by remember { mutableIntStateOf(0) }
                                val providers = remember(refreshKey) { viewModel.linkedProviders() }
                                AccountScreen(
                                    userEmail = userEmail,
                                    providers = providers,
                                    isBusy = operationInProgress,
                                    onLinkEmailPassword = { email, password ->
                                        viewModel.linkEmailPassword(email, password) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            if (ok) refreshKey++
                                        }
                                    },
                                    onLinkGoogle = { idToken ->
                                        viewModel.linkGoogle(idToken) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            if (ok) refreshKey++
                                        }
                                    },
                                    onChangePassword = { newPassword ->
                                        viewModel.changePassword(newPassword) { ok, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            if (ok) refreshKey++
                                        }
                                    },
                                    onBack = { navigateBack() }
                                )
                            }

                            is AppScreen.Placeholder -> {
                                PlaceholderScreen(
                                    title = screen.title,
                                    phaseNumber = screen.phase,
                                    onBack = { navigateBack() }
                                )
                            }

                            else -> {}
                        }
                    }
                }
                }
            }
        }
    }
}

// Bottom navigation: الرئيسية | الأصناف | المخزن | البيعة | المزيد
@Composable
fun AgroBottomNavigation(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit
) {
    NavigationBar(
        containerColor = Color.White,
        contentColor = AgroDarkGreen
    ) {
        NavigationBarItem(
            selected = currentScreen is AppScreen.Dashboard,
            onClick = { onSelect(AppScreen.Dashboard) },
            icon = { Icon(Icons.Default.Dashboard, contentDescription = "الرئيسية") },
            label = { Text("الرئيسية", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AgroDarkGreen,
                selectedTextColor = AgroDarkGreen,
                indicatorColor = AgroMintSoft
            ),
            modifier = Modifier.testTag("nav_bottom_dashboard")
        )

        NavigationBarItem(
            selected = currentScreen is AppScreen.Products,
            onClick = { onSelect(AppScreen.Products) },
            icon = { Icon(Icons.Default.Category, contentDescription = "الأصناف") },
            label = { Text("الأصناف", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AgroDarkGreen,
                selectedTextColor = AgroDarkGreen,
                indicatorColor = AgroMintSoft
            ),
            modifier = Modifier.testTag("nav_bottom_products")
        )

        NavigationBarItem(
            selected = currentScreen is AppScreen.Warehouse,
            onClick = { onSelect(AppScreen.Warehouse) },
            icon = { Icon(Icons.Default.Inventory, contentDescription = "المخزن") },
            label = { Text("المخزن", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AgroDarkGreen,
                selectedTextColor = AgroDarkGreen,
                indicatorColor = AgroMintSoft
            ),
            modifier = Modifier.testTag("nav_bottom_warehouse")
        )

        NavigationBarItem(
            selected = currentScreen is AppScreen.NewSale,
            onClick = { onSelect(AppScreen.NewSale()) },
            icon = { Icon(Icons.Default.PointOfSale, contentDescription = "البيعة") },
            label = { Text("البيعة", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AgroDarkGreen,
                selectedTextColor = AgroDarkGreen,
                indicatorColor = AgroMintSoft
            ),
            modifier = Modifier.testTag("nav_bottom_sales")
        )

        NavigationBarItem(
            selected = currentScreen is AppScreen.More,
            onClick = { onSelect(AppScreen.More) },
            icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "المزيد") },
            label = { Text("المزيد", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AgroDarkGreen,
                selectedTextColor = AgroDarkGreen,
                indicatorColor = AgroMintSoft
            ),
            modifier = Modifier.testTag("nav_bottom_more")
        )
    }
}

// Side Navigation Rail for desktop and tablet screens
@Composable
fun AgroNavigationRail(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit
) {
    NavigationRail(
        containerColor = Color.White,
        contentColor = AgroDarkGreen
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        NavigationRailItem(
            selected = currentScreen is AppScreen.Dashboard,
            onClick = { onSelect(AppScreen.Dashboard) },
            icon = { Icon(Icons.Default.Dashboard, contentDescription = "الرئيسية") },
            label = { Text("الرئيسية", fontSize = 11.sp) }
        )

        NavigationRailItem(
            selected = currentScreen is AppScreen.Products,
            onClick = { onSelect(AppScreen.Products) },
            icon = { Icon(Icons.Default.Category, contentDescription = "الأصناف") },
            label = { Text("الأصناف", fontSize = 11.sp) }
        )

        NavigationRailItem(
            selected = currentScreen is AppScreen.Warehouse,
            onClick = { onSelect(AppScreen.Warehouse) },
            icon = { Icon(Icons.Default.Inventory, contentDescription = "المخزن") },
            label = { Text("المخزن", fontSize = 11.sp) }
        )

        NavigationRailItem(
            selected = currentScreen is AppScreen.NewSale,
            onClick = { onSelect(AppScreen.NewSale()) },
            icon = { Icon(Icons.Default.PointOfSale, contentDescription = "البيعة") },
            label = { Text("البيعة", fontSize = 11.sp) }
        )

        NavigationRailItem(
            selected = currentScreen is AppScreen.More,
            onClick = { onSelect(AppScreen.More) },
            icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "المزيد") },
            label = { Text("المزيد", fontSize = 11.sp) }
        )
    }
}

private fun buildInvoiceHtmlForExport(
    invoice: Invoice,
    invoices: List<Invoice>,
    payments: List<PaymentRecord>,
    customers: List<Customer>,
    products: List<ProductVariant>,
    settings: UserSettings,
    salesReturns: List<SalesReturn> = emptyList()
): String {
    val src = if (invoices.isNotEmpty()) invoices else listOf(invoice)
    val invReturns = salesReturns.filter { it.invoiceId == invoice.id }
    val invAllocations = AgroFormatter.invoiceAllocations(src, payments, customers, salesReturns)
    val invEffectivePaid = AgroFormatter.effectivePaid(invoice, invAllocations)
    val invEffectiveRemaining = AgroFormatter.effectiveRemaining(invoice, invAllocations)
    val activeCustomers = customers.filter { !it.isDeleted }
    val matchedCustomer = activeCustomers.firstOrNull { c ->
        AgroFormatter.invoiceBelongsToCustomer(invoice, c, customers)
    }
    val customerOpeningBalance = if (matchedCustomer == null) {
        0.0
    } else {
        AgroBusinessLogic.openingRemainingAfterAccountPool(
            matchedCustomer,
            payments.filter { !it.isVoided() && it.customerId == matchedCustomer.id }
        )
    }
    val invPooledParts = if (!invoice.isActive()) {
        emptyList()
    } else {
        val activeInvoices = src.filter { it.isActive() }
        fun groupKeyOf(inv: Invoice): String {
            val matched = activeCustomers.firstOrNull { c ->
                AgroFormatter.invoiceBelongsToCustomer(inv, c, customers)
            }
            return matched?.id?.takeIf { it.isNotBlank() }
                ?: inv.customerId.ifBlank { inv.customerSnapshot.id }
        }
        val targetKey = matchedCustomer?.id?.takeIf { it.isNotBlank() }
            ?: invoice.customerId.ifBlank { invoice.customerSnapshot.id }
        val groupInvoices = activeInvoices.filter { groupKeyOf(it) == targetKey }
        val groupPayments = payments.filter { !it.isVoided() && it.customerId == targetKey }
        AgroBusinessLogic.paymentPartsForInvoices(
            groupInvoices,
            groupPayments,
            matchedCustomer?.let { AgroBusinessLogic.openingRemainingAfterAccountPool(it, groupPayments) },
            salesReturns
        )[invoice.id]
            .orEmpty()
            .filter { it.fromAccountPool }
            .map { part ->
                Triple(
                    part.payment.effectiveDate().ifBlank { invoice.date },
                    part.amount,
                    part.payment.methodLabelAr()
                )
            }
    }
    return AgroExportAndPrintHelper.buildInvoiceHtml(
        invoice,
        settings,
        payments,
        products,
        effectivePaid = invEffectivePaid,
        effectiveRemaining = invEffectiveRemaining,
        allocatedAccountParts = invPooledParts,
        customerOpeningBalance = customerOpeningBalance,
        returns = invReturns
    )
}

private fun buildMergedInvoicesHtmlForExport(
    selectedInvoices: List<Invoice>,
    allInvoices: List<Invoice>,
    payments: List<PaymentRecord>,
    customers: List<Customer>,
    products: List<ProductVariant>,
    settings: UserSettings,
    fallbackCustomer: Customer,
    salesReturns: List<SalesReturn> = emptyList()
): String {
    val activeCustomers = customers.filter { !it.isDeleted }
    val matchedCustomer = activeCustomers.firstOrNull { c ->
        selectedInvoices.any { inv -> AgroFormatter.invoiceBelongsToCustomer(inv, c, customers) }
    } ?: fallbackCustomer
    val firstInv = selectedInvoices.firstOrNull()
    val targetKey = matchedCustomer.id.takeIf { it.isNotBlank() }
        ?: firstInv?.customerId?.ifBlank { firstInv.customerSnapshot.id }.orEmpty()
    val groupPayments = payments.filter { !it.isVoided() && it.customerId == targetKey }
    val customerOpeningBalance = AgroBusinessLogic.openingRemainingAfterAccountPool(
        matchedCustomer,
        groupPayments
    )
    val src = if (allInvoices.isNotEmpty()) allInvoices else selectedInvoices
    val activeInvoices = src.filter { it.isActive() }
    fun groupKeyOf(inv: Invoice): String {
        val matched = activeCustomers.firstOrNull { c ->
            AgroFormatter.invoiceBelongsToCustomer(inv, c, customers)
        }
        return matched?.id?.takeIf { it.isNotBlank() }
            ?: inv.customerId.ifBlank { inv.customerSnapshot.id }
    }
    val groupInvoices = activeInvoices.filter { groupKeyOf(it) == targetKey }
    val partsByInv = AgroBusinessLogic.paymentPartsForInvoices(
        groupInvoices,
        groupPayments,
        customerOpeningBalance,
        salesReturns
    )
    val selectedIds = selectedInvoices.map { it.id }.filter { it.isNotBlank() }.toSet()
    val mergedReturns = salesReturns.filter { it.invoiceId in selectedIds }
    val mergedPooledParts = selectedIds
        .flatMap { invId -> partsByInv[invId].orEmpty().filter { it.fromAccountPool } }
        .groupBy { part ->
            part.payment.id.ifBlank { "${part.payment.effectiveDate()}_${part.payment.amount}_${part.payment.methodLabelAr()}" }
        }
        .values
        .map { partsForPayment ->
            val firstPart = partsForPayment.first()
            Triple(
                firstPart.payment.effectiveDate().ifBlank { firstInv?.date.orEmpty() },
                AgroFormatter.roundTo2(partsForPayment.sumOf { it.amount }),
                firstPart.payment.methodLabelAr()
            )
        }
    return AgroExportAndPrintHelper.buildMergedInvoicesHtml(
        invoices = selectedInvoices,
        settings = settings,
        payments = payments,
        products = products,
        customerOpeningBalance = customerOpeningBalance,
        allocatedAccountParts = mergedPooledParts,
        returns = mergedReturns
    )
}

private fun shareInvoiceHtmlAsImage(
    context: Context,
    html: String,
    fileBaseName: String,
    chooserTitle: String
) {
    val handler = Handler(Looper.getMainLooper())
    fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            handler.post(block)
        }
    }

    val safeBase = fileBaseName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "invoice" }
    val outFile = File(context.cacheDir, "${safeBase}.png")

    runOnMain {
        Toast.makeText(context, "جاري تجهيز صورة الفاتورة...", Toast.LENGTH_SHORT).show()
    }

    val finished = AtomicBoolean(false)
    var activeWebView: WebView? = null

    fun finishWithBitmap(bitmap: Bitmap?) {
        handler.post {
            try {
                activeWebView?.destroy()
            } catch (_: Throwable) {
            }
            activeWebView = null
        }
        if (!finished.compareAndSet(false, true)) {
            try {
                bitmap?.recycle()
            } catch (_: Throwable) {
            }
            return
        }
        if (bitmap == null) {
            runOnMain {
                Toast.makeText(context, "تعذر تجهيز صورة الفاتورة", Toast.LENGTH_SHORT).show()
            }
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val saved = try {
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
                outFile.exists() && outFile.length() > 0L
            } catch (_: Throwable) {
                false
            } finally {
                try {
                    bitmap.recycle()
                } catch (_: Throwable) {
                }
            }
            withContext(Dispatchers.Main) {
                if (saved) {
                    try {
                        val uri: Uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            outFile
                        )
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chooser)
                    } catch (_: Throwable) {
                        Toast.makeText(context, "تعذر مشاركة صورة الفاتورة", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "تعذر حفظ صورة الفاتورة للمشاركة", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    runOnMain {
        try {
            val width = 794
            val minHeight = 1123
            val imageHtml = html
                .replace(
                    Regex("""<meta\s+name=["']viewport["'][^>]*>""", RegexOption.IGNORE_CASE),
                    """<meta name="viewport" content="width=794, initial-scale=1">"""
                )
                .replaceFirst(
                    "</head>",
                    """<style>
                        html, body {
                            width: 794px !important;
                            min-width: 794px !important;
                            max-width: 794px !important;
                            margin: 0 !important;
                            padding: 24px 32px !important;
                            background: #ffffff !important;
                            box-sizing: border-box !important;
                        }
                        * {
                            box-sizing: border-box !important;
                        }
                    </style></head>"""
                )

            val webView = WebView(context)
            activeWebView = webView
            webView.settings.javaScriptEnabled = true
            webView.settings.useWideViewPort = true
            webView.settings.loadWithOverviewMode = false
            webView.setInitialScale(100)
            webView.setBackgroundColor(android.graphics.Color.WHITE)

            webView.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            webView.layout(0, 0, width, minHeight)

            var pageFinishedHandled = false
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (pageFinishedHandled) return
                    pageFinishedHandled = true
                    handler.postDelayed({
                        val currentView = view ?: activeWebView ?: run {
                            finishWithBitmap(null)
                            return@postDelayed
                        }
                        currentView.evaluateJavascript("Math.max(document.body.scrollHeight, document.documentElement.scrollHeight)") { heightStr ->
                            try {
                                val parsedHeight = heightStr?.replace("\"", "")?.toDoubleOrNull()?.toInt()
                                val measuredHeight = currentView.measuredHeight
                                val contentHeight = max(minHeight, max(parsedHeight ?: 0, measuredHeight))

                                currentView.measure(
                                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                    View.MeasureSpec.makeMeasureSpec(contentHeight, View.MeasureSpec.EXACTLY)
                                )
                                currentView.layout(0, 0, width, contentHeight)

                                val rawPixelsAt2x = (width * 2L) * (contentHeight * 2L)
                                val scale = if (rawPixelsAt2x > 16_000_000L) 1.5f else 2.0f
                                val bmpWidth = (width * scale).toInt()
                                val bmpHeight = (contentHeight * scale).toInt()

                                val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
                                val canvas = Canvas(bitmap)
                                canvas.drawColor(android.graphics.Color.WHITE)
                                canvas.scale(scale, scale)
                                currentView.draw(canvas)

                                finishWithBitmap(bitmap)
                            } catch (_: Throwable) {
                                finishWithBitmap(null)
                            }
                        }
                    }, 500L)
                }
            }

            webView.loadDataWithBaseURL("file:///android_asset/", imageHtml, "text/html", "UTF-8", null)
        } catch (_: Throwable) {
            finishWithBitmap(null)
        }
    }
}
