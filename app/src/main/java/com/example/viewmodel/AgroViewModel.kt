package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AuditLogEntry
import com.example.data.model.Customer
import com.example.data.model.Experiment
import com.example.data.model.ExperimentSample
import com.example.data.model.IncomingVoucher
import com.example.data.model.IncomingVoucherLineItem
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceRenumberPreview
import com.example.data.model.InvoiceRenumberResult
import com.example.data.model.OutgoingLineItem
import com.example.data.model.OutgoingVoucher
import com.example.data.model.PackageSize
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RawIncoming
import com.example.data.model.RawMaterial
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.model.StockMovement
import com.example.data.model.StocktakeRecord
import com.example.data.model.Supplier
import com.example.data.model.TrashItem
import com.example.data.model.UserSettings
import com.example.data.model.Visit
import com.example.data.repository.AgroRepository
import com.example.data.repository.PaymentSplitPart
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroFormatter
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AgroViewModel(
    private val repository: AgroRepository = AgroRepository()
) : ViewModel() {

    private val auth: FirebaseAuth?
        get() = try { FirebaseAuth.getInstance() } catch (e: Exception) { null }

    private val _isAuthenticated = MutableStateFlow(try { auth?.currentUser != null } catch (e: Exception) { false })
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _userEmail = MutableStateFlow(try { auth?.currentUser?.email ?: "" } catch (e: Exception) { "" })
    val userEmail: StateFlow<String> = _userEmail.asStateFlow()

    // Firestore data streams
    private val _settings = MutableStateFlow(UserSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private val _products = MutableStateFlow<List<ProductVariant>>(emptyList())
    val products: StateFlow<List<ProductVariant>> = _products.asStateFlow()

    private val _allProducts = MutableStateFlow<List<ProductVariant>>(emptyList())
    val allProducts: StateFlow<List<ProductVariant>> = _allProducts.asStateFlow()

    private val _customers = MutableStateFlow<List<Customer>>(emptyList())
    val customers: StateFlow<List<Customer>> = _customers.asStateFlow()

    private val _invoices = MutableStateFlow<List<Invoice>>(emptyList())
    val invoices: StateFlow<List<Invoice>> = _invoices.asStateFlow()

    private val _payments = MutableStateFlow<List<PaymentRecord>>(emptyList())
    val payments: StateFlow<List<PaymentRecord>> = _payments.asStateFlow()

    private val _refunds = MutableStateFlow<List<RefundRecord>>(emptyList())
    val refunds: StateFlow<List<RefundRecord>> = _refunds.asStateFlow()

    private val _salesReturns = MutableStateFlow<List<SalesReturn>>(emptyList())
    val salesReturns: StateFlow<List<SalesReturn>> = _salesReturns.asStateFlow()

    private val _movements = MutableStateFlow<List<StockMovement>>(emptyList())
    val movements: StateFlow<List<StockMovement>> = _movements.asStateFlow()

    private val _stocktakes = MutableStateFlow<List<StocktakeRecord>>(emptyList())
    val stocktakes: StateFlow<List<StocktakeRecord>> = _stocktakes.asStateFlow()

    private val _auditLog = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLog: StateFlow<List<AuditLogEntry>> = _auditLog.asStateFlow()

    private val _experiments = MutableStateFlow<List<Experiment>>(emptyList())
    val experiments: StateFlow<List<Experiment>> = _experiments.asStateFlow()

    private val _visits = MutableStateFlow<List<Visit>>(emptyList())
    val visits: StateFlow<List<Visit>> = _visits.asStateFlow()

    private val _rawMaterials = MutableStateFlow<List<RawMaterial>>(emptyList())
    val rawMaterials: StateFlow<List<RawMaterial>> = _rawMaterials.asStateFlow()

    private val _suppliers = MutableStateFlow<List<Supplier>>(emptyList())
    val suppliers: StateFlow<List<Supplier>> = _suppliers.asStateFlow()

    private val _rawIncoming = MutableStateFlow<List<RawIncoming>>(emptyList())
    val rawIncoming: StateFlow<List<RawIncoming>> = _rawIncoming.asStateFlow()

    private val _outgoingVouchers = MutableStateFlow<List<OutgoingVoucher>>(emptyList())
    val outgoingVouchers: StateFlow<List<OutgoingVoucher>> = _outgoingVouchers.asStateFlow()

    private val _incomingVouchers = MutableStateFlow<List<IncomingVoucher>>(emptyList())
    val incomingVouchers: StateFlow<List<IncomingVoucher>> = _incomingVouchers.asStateFlow()

    private val _trashItems = MutableStateFlow<List<TrashItem>>(emptyList())
    val trashItems: StateFlow<List<TrashItem>> = _trashItems.asStateFlow()

    val totalExperimentsCount: StateFlow<Int> = _experiments.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Real computed totals from ACTIVE invoices only
    val totalActiveSales: StateFlow<Double> = _invoices.map { invs ->
        invs.filter { it.isActive() }.sumOf { it.total }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalActivePayments: StateFlow<Double> = _payments.map { pays ->
        pays.filter { !it.isVoided() }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalActiveDebts: StateFlow<Double> = combine(_invoices, _payments, _refunds, _salesReturns, _customers) { invs, pays, refs, rets, custs ->
        val activeIds = custs.map { it.id }.toSet()
        val allCustomerIds = (activeIds + invs.map { it.customerId } + pays.map { it.customerId } + refs.map { it.customerId } + rets.map { it.customerId })
            .filter { it.isNotBlank() }
            .toSet()
        allCustomerIds.sumOf { cid ->
            AgroBusinessLogic.computeAccount(cid, invs, pays, refs, salesReturns = rets).currentBalance.coerceAtLeast(0.0)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // UI async operations status
    private val _operationInProgress = MutableStateFlow(false)
    val operationInProgress: StateFlow<Boolean> = _operationInProgress.asStateFlow()

    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()

    private val _syncStatus = MutableStateFlow("متصل")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    init {
        try {
            auth?.addAuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                _isAuthenticated.value = user != null
                _userEmail.value = user?.email ?: ""
                if (user != null) {
                    startDataSync()
                    runCleanup()
                }
            }
            if (auth?.currentUser != null) {
                startDataSync()
                runCleanup()
            }
        } catch (e: Exception) {
            android.util.Log.e("AgroViewModel", "Firebase auth init: ${e.message}")
        }
    }

    fun runCleanup() {
        viewModelScope.launch {
            try {
                repository.cleanupExpiredCancelledInvoices()
            } catch (e: Exception) {
                // Ignore silent cleanup errors
            }
        }
    }

    private fun startDataSync() {
        viewModelScope.launch {
            repository.lazyMigrateProductsIfMissing()
        }

        viewModelScope.launch {
            repository.getSettingsFlow()
                .catch { /* handle error */ }
                .collect { _settings.value = it }
        }

        viewModelScope.launch {
            repository.getProductsFlow()
                .catch { /* handle error */ }
                .collect { _allProducts.value = it }
        }

        viewModelScope.launch {
            repository.getProductsFlow()
                .catch { /* handle error */ }
                .collect { _products.value = it }
        }

        viewModelScope.launch {
            repository.getCustomersFlow()
                .catch { /* handle error */ }
                .collect { _customers.value = it }
        }

        viewModelScope.launch {
            repository.getInvoicesFlow()
                .catch { /* handle error */ }
                .collect { _invoices.value = it }
        }

        viewModelScope.launch {
            repository.getPaymentsFlow()
                .catch { /* handle error */ }
                .collect { _payments.value = it }
        }

        viewModelScope.launch {
            repository.getRefundsFlow()
                .catch { /* handle error */ }
                .collect { _refunds.value = it }
        }

        viewModelScope.launch {
            repository.getSalesReturnsFlow()
                .catch { /* handle error */ }
                .collect { _salesReturns.value = it }
        }

        viewModelScope.launch {
            repository.getStockMovementsFlow()
                .catch { /* handle error */ }
                .collect { _movements.value = it }
        }

        viewModelScope.launch {
            repository.getStocktakesFlow()
                .catch { /* handle error */ }
                .collect { _stocktakes.value = it }
        }

        viewModelScope.launch {
            repository.getAuditLogFlow()
                .catch { /* handle error */ }
                .collect { _auditLog.value = it }
        }

        viewModelScope.launch {
            repository.getExperimentsFlow()
                .catch { /* handle error */ }
                .collect { _experiments.value = it }
        }

        viewModelScope.launch {
            repository.getVisitsFlow()
                .catch { /* handle error */ }
                .collect { _visits.value = it }
        }

        viewModelScope.launch {
            repository.getRawMaterialsFlow()
                .catch { /* handle error */ }
                .collect { _rawMaterials.value = it }
        }

        viewModelScope.launch {
            repository.getSuppliersFlow()
                .catch { /* handle error */ }
                .collect { _suppliers.value = it }
        }

        viewModelScope.launch {
            repository.getRawIncomingFlow()
                .catch { /* handle error */ }
                .collect { _rawIncoming.value = it }
        }

        viewModelScope.launch {
            repository.getOutgoingVouchersFlow()
                .catch { /* handle error */ }
                .collect { _outgoingVouchers.value = it }
        }

        viewModelScope.launch {
            repository.getIncomingVouchersFlow()
                .catch { /* handle error */ }
                .collect { _incomingVouchers.value = it }
        }

        viewModelScope.launch {
            repository.getTrashFlow()
                .catch { /* handle error */ }
                .collect { _trashItems.value = it }
        }
    }

    // ---------------- Authentication ----------------
    fun onGoogleSignInSuccess(email: String?) {
        _authLoading.value = false
        _authError.value = null
        _isAuthenticated.value = true
        _userEmail.value = email ?: auth?.currentUser?.email ?: "user"
        viewModelScope.launch {
            repository.initDefaultSettings()
            startDataSync()
            runCleanup()
        }
    }

    fun setAuthLoading(loading: Boolean) {
        _authLoading.value = loading
    }

    fun setAuthError(error: String?) {
        _authError.value = error
    }

    fun signInWithEmail(email: String, pass: String, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _syncStatus.value = "جاري المزامنة"
            val res = repository.signInWithEmail(email, pass)
            _authLoading.value = false
            res.onSuccess { emailFound ->
                _isAuthenticated.value = true
                _userEmail.value = emailFound
                _syncStatus.value = "متصل"
                startDataSync()
                onComplete(true, null)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "فشل تسجيل الدخول بالبريد الإلكتروني"
                _authError.value = msg
                _syncStatus.value = "غير متصل"
                onComplete(false, msg)
            }
        }
    }

    fun registerWithEmail(email: String, pass: String, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _syncStatus.value = "جاري المزامنة"
            val res = repository.registerWithEmail(email, pass)
            _authLoading.value = false
            res.onSuccess { emailFound ->
                _isAuthenticated.value = true
                _userEmail.value = emailFound
                _syncStatus.value = "متصل"
                startDataSync()
                onComplete(true, null)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "فشل إنشاء الحساب بالبريد الإلكتروني"
                _authError.value = msg
                _syncStatus.value = "غير متصل"
                onComplete(false, msg)
            }
        }
    }

    fun sendPasswordReset(email: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            val res = repository.sendPasswordReset(email)
            _authLoading.value = false
            res.onSuccess {
                onResult(true, "تم إرسال رابط تعيين كلمة المرور إلى بريدك. تحقق من صندوق الوارد أو الرسائل غير المرغوبة")
            }.onFailure { err ->
                onResult(false, err.localizedMessage ?: "فشلت العملية")
            }
        }
    }

    fun linkedProviders(): List<Pair<String, String>> = repository.linkedProviders()

    fun linkEmailPassword(email: String, password: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            val res = repository.linkEmailPassword(email, password)
            _operationInProgress.value = false
            res.onSuccess {
                onResult(true, "تم ربط البريد بحسابك. يمكنك الدخول به من أي جهاز")
            }.onFailure { err ->
                onResult(false, err.localizedMessage ?: "فشلت العملية")
            }
        }
    }

    fun linkGoogle(idToken: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            val res = repository.linkGoogle(idToken)
            _operationInProgress.value = false
            res.onSuccess {
                onResult(true, "تم ربط حساب Google بحسابك")
            }.onFailure { err ->
                onResult(false, err.localizedMessage ?: "فشلت العملية")
            }
        }
    }

    fun changePassword(newPassword: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            val res = repository.changePassword(newPassword)
            _operationInProgress.value = false
            res.onSuccess {
                onResult(true, "تم تغيير كلمة المرور")
            }.onFailure { err ->
                onResult(false, err.localizedMessage ?: "فشلت العملية")
            }
        }
    }

    fun logout() {
        auth?.signOut()
        _isAuthenticated.value = false
        _userEmail.value = ""
        _products.value = emptyList()
        _customers.value = emptyList()
        _invoices.value = emptyList()
        _payments.value = emptyList()
        _refunds.value = emptyList()
        _salesReturns.value = emptyList()
        _movements.value = emptyList()
        _auditLog.value = emptyList()
        _experiments.value = emptyList()
        _visits.value = emptyList()
    }

    // ---------------- Visits ----------------
    fun saveVisit(visit: Visit, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.saveVisit(visit)
                _operationInProgress.value = false
                onResult(true, "تم حفظ الزيارة")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل حفظ الزيارة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun deleteVisit(visit: Visit, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.deleteVisit(visit)
                _operationInProgress.value = false
                onResult(true, "تم نقل الزيارة إلى سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل حذف الزيارة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun convertVisitToCustomer(visit: Visit, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val normalizedTarget = AgroFormatter.normalizeCustomerName(visit.customerName)
                val exists = _customers.value.any { cust ->
                    !cust.isDeleted && AgroFormatter.normalizeCustomerName(cust.name) == normalizedTarget
                }
                if (exists) {
                    _operationInProgress.value = false
                    onResult(false, "يوجد عميل بنفس الاسم بالفعل")
                    return@launch
                }
                val saved = repository.saveCustomer(
                    Customer(
                        name = visit.customerName,
                        phone = visit.phone,
                        address = visit.area,
                        type = "عميل",
                        notes = "أضيف من زيارة بتاريخ ${visit.visitDate}"
                    ),
                    true
                )
                repository.saveVisit(visit.copy(customerId = saved.id))
                _operationInProgress.value = false
                onResult(true, "تمت إضافة العميل إلى قائمة العملاء")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل إضافة العميل"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    // ---------------- Experiments ----------------
    fun saveExperiment(experiment: Experiment, isNew: Boolean, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                if (isNew) {
                    val expNum = repository.createExperiment(
                        type = experiment.type,
                        source = experiment.source,
                        location = experiment.location,
                        areaValue = experiment.areaValue,
                        areaUnit = experiment.areaUnit,
                        date = experiment.date,
                        cropType = experiment.cropType,
                        samples = experiment.samples,
                        ownerName = experiment.ownerName,
                        treatmentNumber = experiment.treatmentNumber,
                        notes = experiment.notes
                    )
                    _operationInProgress.value = false
                    onResult(true, expNum)
                } else {
                    val original = _experiments.value.find { it.id == experiment.id } ?: experiment
                    repository.editExperiment(original, experiment)
                    _operationInProgress.value = false
                    onResult(true, experiment.internalNumber)
                }
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل حفظ التجربة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun deleteExperiment(experiment: Experiment, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.deleteExperiment(experiment)
                _operationInProgress.value = false
                onResult(true, "")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل حذف التجربة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun clearOperationError() {
        _operationError.value = null
    }

    private fun translateAuthError(msg: String?): String {
        val lower = msg?.lowercase() ?: ""
        return when {
            lower.contains("invalid email") || lower.contains("badly formatted") -> "صيغة البريد الإلكتروني غير صحيحة"
            lower.contains("user-not-found") || lower.contains("no user record") -> "لا يوجد حساب مسجل بهذا البريد الإلكتروني"
            lower.contains("wrong password") || lower.contains("invalid credential") -> "كلمة المرور غير صحيحة"
            lower.contains("email-already-in-use") -> "هذا البريد الإلكتروني مسجل بالفعل"
            lower.contains("weak-password") -> "كلمة المرور ضعيفة (يجب أن تكون 6 أحرف على الأقل)"
            lower.contains("network") -> "خطأ في الاتصال بالإنترنت، يرجى المحاولة لاحقاً"
            else -> msg ?: "حدث خطأ أثناء المصادقة"
        }
    }

    // ---------------- Products CRUD ----------------
    fun saveProductGroup(
        existingGroupId: String?,
        baseName: String,
        category: String,
        categoryOther: String,
        sizeRows: List<ProductVariant>,
        deletedVariantIds: List<String> = emptyList(),
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.saveProductGroup(
                    existingGroupId = existingGroupId,
                    baseName = baseName,
                    category = category,
                    categoryOther = categoryOther,
                    sizeRows = sizeRows,
                    deletedVariantIds = deletedVariantIds
                )
                _operationInProgress.value = false
                onResult(true, null)
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حفظ بيانات الصنف"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    suspend fun checkCanDeleteVariant(variantId: String): Pair<Boolean, String> {
        return repository.canDeleteProduct(variantId)
    }

    fun deleteProductGroup(groupId: String, variants: List<ProductVariant>, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.deleteProductGroup(groupId, variants)
                _operationInProgress.value = false
                onResult(true, null)
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حذف الصنف"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deleteProductVariant(variantId: String, name: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.deleteProductVariant(variantId, name)
                _operationInProgress.value = false
                onResult(true, null)
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حذف الحجم"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun saveProduct(variant: ProductVariant, isNew: Boolean, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.saveProductVariant(variant, isNew)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل حفظ بيانات الصنف"
                onResult(false)
            }
        }
    }

    fun resolveProductId(productId: String): String {
        return AgroBusinessLogic.resolveProductId(productId, _allProducts.value)
    }

    fun detectDuplicateGroups(): List<com.example.data.model.DuplicateMergeGroup> {
        return AgroBusinessLogic.detectDuplicateGroups(
            allVariants = _allProducts.value,
            invoices = _invoices.value,
            movements = _movements.value,
            experiments = _experiments.value,
            outgoingVouchers = _outgoingVouchers.value
        )
    }

    fun mergeDuplicateVariants(
        groups: List<com.example.data.model.DuplicateMergeGroup>,
        onResult: (Boolean, String) -> Unit
    ) {
        if (groups.isEmpty()) {
            onResult(true, "لا توجد أصناف مكررة")
            return
        }
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                var totalMerged = 0
                for (group in groups) {
                    totalMerged += repository.mergeDuplicateGroup(group)
                }
                _operationInProgress.value = false
                onResult(true, "تم دمج $totalMerged صنف مكرر بنجاح")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل دمج الأصناف المكررة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun deleteProduct(variant: ProductVariant, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.deleteProductVariant(variant.id, variant.displayName())
                _operationInProgress.value = false
                onResult(true, "")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل حذف الصنف"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    // ---------------- Customers ----------------
    fun saveCustomer(customer: Customer, isNew: Boolean, updateOldInvoices: Boolean = false, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.saveCustomer(customer, isNew)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل حفظ بيانات العميل"
                onResult(false)
            }
        }
    }

    fun deleteCustomer(customer: Customer, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.deleteCustomer(customer)
                _operationInProgress.value = false
                onResult(true, "تم نقل العميل إلى سلة المهملات وإخفاؤه بنجاح")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حذف العميل"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun mergeCustomers(
        groups: List<List<Customer>>,
        onResult: (Boolean, String) -> Unit
    ) {
        if (groups.isEmpty()) {
            onResult(true, "لا يوجد عملاء مكررين للدمج")
            return
        }
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                var totalMerged = 0
                for (group in groups) {
                    if (group.size < 2) continue
                    val primary = group.first()
                    val duplicates = group.drop(1)
                    totalMerged += repository.mergeCustomers(primary, duplicates)
                }
                _operationInProgress.value = false
                onResult(true, "تم دمج $totalMerged عميل مكرر بنجاح")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل دمج العملاء المكررين"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    // ---------------- Trash ("سلة المهملات") ----------------
    fun restoreTrashItem(item: TrashItem, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.restoreTrashItem(item)
                _operationInProgress.value = false
                val itemLabel = when (item.type) {
                    "raw_material" -> "المادة الخام"
                    "supplier" -> "المورد"
                    "customer" -> "العميل"
                    else -> "العنصر"
                }
                onResult(true, "تم استعادة $itemLabel بنجاح من سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشلت استعادة العنصر من سلة المهملات"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun permanentDeleteTrashItem(item: TrashItem, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.permanentDeleteTrashItem(item)
                _operationInProgress.value = false
                onResult(true, "تم حذف العنصر نهائياً بنجاح")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل الحذف النهائي للعنصر"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun emptyTrash(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.emptyTrash()
                _operationInProgress.value = false
                onResult(true, "تم إفراغ سلة المهملات بنجاح")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل إفراغ سلة المهملات"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deleteRawMaterial(material: RawMaterial, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.deleteRawMaterial(material)
                _operationInProgress.value = false
                onResult(true, "تم نقل المادة الخام إلى سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل نقل المادة الخام إلى سلة المهملات"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deleteSupplier(supplier: Supplier, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.deleteSupplier(supplier)
                _operationInProgress.value = false
                onResult(true, "تم نقل المورد إلى سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل نقل المورد إلى سلة المهملات"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun recordCustomerPayment(
        customerId: String,
        amount: Double,
        date: String,
        methodNote: String,
        notes: String,
        invoiceId: String? = null,
        method: String = "كاش",
        allocationMode: String = "",
        onResult: (Boolean) -> Unit = {},
        onMessage: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val normalizedMode = allocationMode.trim().lowercase()
                when {
                    normalizedMode == "opening_balance" || normalizedMode == "total_account" -> {
                        val balanceBefore = AgroFormatter.customerBalance(customerId, _customers.value, _invoices.value, _payments.value, _refunds.value, _salesReturns.value)
                        val balanceAfter = AgroFormatter.roundTo2(balanceBefore - amount)
                        val openingBefore = AgroBusinessLogic.openingBalanceRemaining(_customers.value.find { it.id == customerId }, _payments.value)
                        val openingAfter = AgroFormatter.roundTo2(maxOf(0.0, openingBefore - amount))
                        repository.recordCustomerPayment(
                            customerId = customerId,
                            amount = amount,
                            date = date,
                            methodNote = methodNote,
                            notes = notes,
                            invoiceId = null,
                            method = method,
                            allocationMode = normalizedMode
                        )
                        _operationInProgress.value = false
                        val msg = if (normalizedMode == "opening_balance") {
                            "تم تسجيل دفعة من المديونية السابقة ${AgroFormatter.formatMoney(AgroFormatter.roundTo2(amount))} جنيه، والمديونية السابقة أصبحت ${AgroFormatter.formatMoney(openingAfter)} جنيه، وإجمالي الحساب أصبح ${AgroFormatter.formatMoney(balanceAfter)} جنيه"
                        } else {
                            "تم خصم ${AgroFormatter.formatMoney(AgroFormatter.roundTo2(amount))} جنيه من إجمالي ${AgroFormatter.formatMoney(AgroFormatter.roundTo2(balanceBefore))} جنيه، المتبقي ${AgroFormatter.formatMoney(balanceAfter)} جنيه"
                        }
                        onMessage(msg)
                        onResult(true)
                    }
                    normalizedMode == "invoice" || !invoiceId.isNullOrBlank() -> {
                        val paidInv = _invoices.value.find { it.id == invoiceId?.trim() }
                        val balanceBefore = AgroFormatter.customerBalance(customerId, _customers.value, _invoices.value, _payments.value, _refunds.value, _salesReturns.value)
                        val balanceAfter = AgroFormatter.roundTo2(balanceBefore - amount)
                        val invRemainingBefore = paidInv?.let {
                            AgroFormatter.effectiveRemaining(it, AgroFormatter.invoiceAllocations(_invoices.value, _payments.value, _customers.value, _salesReturns.value))
                        }
                        repository.recordCustomerPayment(
                            customerId = customerId,
                            amount = amount,
                            date = date,
                            methodNote = methodNote,
                            notes = notes,
                            invoiceId = invoiceId,
                            method = method,
                            allocationMode = if (normalizedMode == "invoice") "invoice" else ""
                        )
                        _operationInProgress.value = false
                        if (paidInv != null && invRemainingBefore != null) {
                            val invLabel = paidInv.internalNumber.ifBlank { paidInv.id }
                            val invRemainingAfter = AgroFormatter.roundTo2(maxOf(0.0, invRemainingBefore - amount))
                            onMessage("تم خصم ${AgroFormatter.formatMoney(AgroFormatter.roundTo2(amount))} جنيه من الفاتورة $invLabel، والمتبقي عليها ${AgroFormatter.formatMoney(invRemainingAfter)} جنيه، وإجمالي الحساب أصبح ${AgroFormatter.formatMoney(balanceAfter)} جنيه")
                        }
                        onResult(true)
                    }
                    else -> {
                        val allInvoices = _invoices.value
                        val allPayments = _payments.value
                        val allCustomers = _customers.value
                        val targetCustomer = allCustomers.find { it.id == customerId } ?: Customer(id = customerId)
                        val customerInvoices = allInvoices
                            .filter { it.isActive() && AgroFormatter.invoiceBelongsToCustomer(it, targetCustomer, allCustomers) }
                            .sortedWith(
                                compareBy(
                                    { AgroBusinessLogic.parseDateToMillis(it.date) },
                                    { it.createdAt?.seconds ?: 0L },
                                    { it.createdAt?.nanoseconds ?: 0 },
                                    { it.id }
                                )
                            )
                        val allocations = AgroFormatter.invoiceAllocations(allInvoices, allPayments, allCustomers, _salesReturns.value)

                        var left = AgroFormatter.roundTo2(amount)
                        val parts = mutableListOf<PaymentSplitPart>()
                        val distributedSummaries = mutableListOf<String>()

                        for (inv in customerInvoices) {
                            if (left <= 0.005) break
                            val rem = AgroFormatter.effectiveRemaining(inv, allocations)
                            if (rem > 0.01) {
                                val partAmt = AgroFormatter.roundTo2(minOf(rem, left))
                                if (partAmt > 0.0) {
                                    parts.add(PaymentSplitPart(invoiceId = inv.id, amount = partAmt))
                                    val label = inv.internalNumber.ifBlank { inv.id }
                                    distributedSummaries.add("$label (${AgroFormatter.formatMoney(partAmt)} جنيه)")
                                    left = AgroFormatter.roundTo2(maxOf(0.0, left - partAmt))
                                }
                            }
                        }

                        var surplusAmt = 0.0
                        if (left > 0.005) {
                            surplusAmt = left
                            parts.add(PaymentSplitPart(invoiceId = null, amount = surplusAmt))
                        }

                        if (parts.isEmpty()) {
                            parts.add(PaymentSplitPart(invoiceId = null, amount = amount))
                        }

                        repository.recordPaymentSplit(
                            customerId = customerId,
                            parts = parts,
                            date = date,
                            method = method,
                            methodNote = methodNote,
                            notes = notes
                        )
                        _operationInProgress.value = false

                        val msg = when {
                            distributedSummaries.isEmpty() -> "تم تسجيل الدفعة كرصيد دائن على الحساب"
                            surplusAmt > 0.005 -> "تم تسجيل الدفعة وتوزيعها على: ${distributedSummaries.joinToString("، ")} - والباقي ${AgroFormatter.formatMoney(surplusAmt)} جنيه رصيد دائن"
                            else -> "تم تسجيل الدفعة وتوزيعها على: ${distributedSummaries.joinToString("، ")}"
                        }
                        onMessage(msg)
                        onResult(true)
                    }
                }
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل تسجيل الدفعة"
                _operationError.value = err
                onMessage(err)
                onResult(false)
            }
        }
    }

    fun editPayment(
        paymentId: String,
        newAmount: Double,
        newDate: String,
        newMethod: String,
        newNotes: String,
        newInvoiceId: String? = null,
        newAllocationMode: String? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.editPayment(
                    paymentId = paymentId,
                    newAmount = newAmount,
                    newDate = newDate,
                    newMethod = newMethod,
                    newNotes = newNotes,
                    newInvoiceId = newInvoiceId,
                    newAllocationMode = newAllocationMode
                )
                _operationInProgress.value = false
                onResult(true, "تم تعديل الدفعة وتحديث الحساب")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل تعديل الدفعة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun voidPayment(
        paymentId: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.voidPayment(paymentId)
                _operationInProgress.value = false
                onResult(true, "تم إلغاء الدفعة وتحديث الحساب")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل إلغاء الدفعة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun restorePayment(
        paymentId: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.restorePayment(paymentId)
                _operationInProgress.value = false
                onResult(true, "تم استرجاع الدفعة وتحديث الحساب")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل استرجاع الدفعة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    // ---------------- Invoices & Sales ----------------
    fun createInvoice(
        saleType: String,
        source: String,
        date: String,
        customer: Customer,
        items: List<InvoiceLineItem>,
        paymentMethod: String,
        advancePaid: Double,
        notes: String,
        paymentMethodType: String = "كاش",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val internalNum = repository.createInvoice(
                    saleType = saleType,
                    source = source,
                    date = date,
                    customer = customer,
                    items = items,
                    paymentMethod = paymentMethod,
                    advancePaid = advancePaid,
                    notes = notes,
                    paymentMethodType = paymentMethodType
                )
                _operationInProgress.value = false
                onResult(true, internalNum)
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل إصدار الفاتورة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun editInvoice(
        originalInvoice: Invoice,
        updatedCustomer: Customer,
        newSource: String,
        newDate: String,
        newItems: List<InvoiceLineItem>,
        newNotes: String,
        adjustedInitialPayment: Double?,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.editInvoice(
                    originalInvoice, updatedCustomer, newSource, newDate, newItems, newNotes, adjustedInitialPayment
                )
                _operationInProgress.value = false
                onResult(true, "")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل تعديل الفاتورة"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun cancelInvoice(invoice: Invoice, reason: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.cancelInvoice(invoice, reason)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل إلغاء الفاتورة"
                onResult(false)
            }
        }
    }

    fun restoreInvoice(invoice: Invoice, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.restoreInvoice(invoice)
                _operationInProgress.value = false
                onResult(true, "تم استرجاع الفاتورة ${invoice.internalNumber} وإعادة خصم الكميات وتفعيل دفعاتها")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل استرجاع الفاتورة"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun recordCustomerRefund(
        customerId: String,
        amount: Double,
        date: String,
        notes: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.recordCustomerRefund(customerId, amount, date, notes)
                _operationInProgress.value = false
                onResult(true, "تم تسجيل رد المبلغ وتحديث الحساب")
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل تسجيل رد المبلغ"
                onResult(false, e.message ?: "فشل تسجيل رد المبلغ")
            }
        }
    }

    fun recordSalesReturn(
        salesReturn: SalesReturn,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            val res = repository.recordSalesReturn(salesReturn)
            _operationInProgress.value = false
            res.onSuccess {
                onResult(true, "تم تسجيل المرتجع وإرجاع الكمية للمخزون")
            }.onFailure { e ->
                val msg = e.message ?: "فشل تسجيل المرتجع"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun moveCancelledInvoiceToTrash(
        invoice: Invoice,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.moveCancelledInvoiceToTrash(invoice)
                _operationInProgress.value = false
                onResult(true, "تم نقل الفاتورة الملغاة إلى سلة المهملات - يمكن استرجاعها منها")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val err = e.message ?: "فشل نقل الفاتورة إلى سلة المهملات"
                _operationError.value = err
                onResult(false, err)
            }
        }
    }

    fun recordLaterPayment(
        invoiceId: String,
        amount: Double,
        date: String,
        methodNote: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.recordLaterPayment(invoiceId, amount, date, methodNote)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل تسجيل الدفعة"
                onResult(false)
            }
        }
    }

    // ---------------- Settings ----------------
    fun updateSettings(newSettings: UserSettings, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.updateSettings(newSettings)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل تحديث الإعدادات"
                onResult(false)
            }
        }
    }

    fun addPackageSize(size: PackageSize) {
        viewModelScope.launch {
            try {
                repository.addPackageSize(size)
            } catch (e: Exception) {
                _operationError.value = e.message
            }
        }
    }

    // ---------------- Invoice numbering maintenance ----------------

    private val _invoiceRenumberPreview = MutableStateFlow<InvoiceRenumberPreview?>(null)
    val invoiceRenumberPreview: StateFlow<InvoiceRenumberPreview?> = _invoiceRenumberPreview.asStateFlow()

    private val _invoiceNumberingBusy = MutableStateFlow(false)
    val invoiceNumberingBusy: StateFlow<Boolean> = _invoiceNumberingBusy.asStateFlow()

    /** Dry run: reads every invoice and returns what the renumbering would write. */
    fun previewInvoiceRenumbering() {
        viewModelScope.launch {
            _invoiceNumberingBusy.value = true
            try {
                _invoiceRenumberPreview.value = repository.previewInvoiceRenumbering()
            } catch (e: Exception) {
                _operationError.value = e.message ?: "فشل قراءة الفواتير"
            } finally {
                _invoiceNumberingBusy.value = false
            }
        }
    }

    /** Runs the renumbering (or re-applies the prefix if it already ran). */
    fun applyInvoiceNumbering(onResult: (InvoiceRenumberResult) -> Unit) {
        viewModelScope.launch {
            _invoiceNumberingBusy.value = true
            try {
                val result = repository.renumberInvoicesSequentially()
                _invoiceRenumberPreview.value = result.preview
                onResult(result)
            } catch (e: Exception) {
                _operationError.value = e.message ?: "فشل ترقيم الفواتير"
            } finally {
                _invoiceNumberingBusy.value = false
            }
        }
    }

    fun clearInvoiceRenumberPreview() {
        _invoiceRenumberPreview.value = null
    }

    // ---------------- Inventory: Incoming, Outgoing, Stocktake ----------------
    fun recordIncoming(
        productId: String,
        quantity: Double,
        date: String,
        supplier: String,
        notes: String,
        purchaseCostPerUnit: Double? = null,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.recordIncomingStock(productId, quantity, date, supplier, notes, purchaseCostPerUnit)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل تسجيل الوارد"
                onResult(false)
            }
        }
    }

    fun saveRawMaterial(rawMaterial: RawMaterial, isNew: Boolean, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val id = repository.saveRawMaterial(rawMaterial, isNew)
                _operationInProgress.value = false
                onResult(true, id)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل حفظ المادة الخام"
                onResult(false, null)
            }
        }
    }

    fun saveSupplier(supplier: Supplier, isNew: Boolean, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val id = repository.saveSupplier(supplier, isNew)
                _operationInProgress.value = false
                onResult(true, id)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل حفظ بيانات المورد"
                onResult(false, null)
            }
        }
    }

    fun recordRawIncoming(
        material: RawMaterial,
        supplier: Supplier,
        quantity: Double,
        unitPrice: Double,
        date: String,
        paymentMethod: String,
        notes: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val id = repository.recordRawIncoming(material, supplier, quantity, unitPrice, date, paymentMethod, notes)
                _operationInProgress.value = false
                onResult(true, id)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل تسجيل وارد المواد الخام"
                onResult(false, null)
            }
        }
    }

    fun recordOutgoingWithVoucher(
        officerInCharge: String,
        category: String,
        categoryOther: String,
        date: String,
        destinationReason: String,
        customerName: String,
        customerPhone: String,
        receiverName: String,
        totalValue: Double?,
        notes: String,
        items: List<OutgoingLineItem>,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val voucherNum = repository.recordOutgoingWithVoucher(
                    officerInCharge = officerInCharge,
                    category = category,
                    categoryOther = categoryOther,
                    date = date,
                    destinationReason = destinationReason,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    receiverName = receiverName,
                    totalValue = totalValue,
                    notes = notes,
                    items = items
                )
                _operationInProgress.value = false
                onResult(true, voucherNum)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل تسجيل الصادر"
                onResult(false, null)
            }
        }
    }

    fun recordIncomingCompoundVoucher(
        date: String,
        source: String,
        notes: String,
        lines: List<IncomingVoucherLineItem>,
        receiverName: String = "",
        responsibleName: String = "",
        classification: String = "",
        voucherType: String = "",
        onResult: (Boolean, String?, IncomingVoucher?) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                val voucher = repository.recordIncomingCompoundVoucher(
                    date = date,
                    source = source,
                    notes = notes,
                    lines = lines,
                    receiverName = receiverName,
                    responsibleName = responsibleName,
                    classification = classification,
                    voucherType = voucherType
                )
                _operationInProgress.value = false
                onResult(true, "تم تسجيل فاتورة الوارد بنجاح (${voucher.internalNumber})", voucher)
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل تسجيل الوارد"
                _operationError.value = msg
                onResult(false, msg, null)
            }
        }
    }

    fun deleteIncomingVoucher(voucher: IncomingVoucher, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.deleteIncomingVoucher(voucher)
                _operationInProgress.value = false
                onResult(true, "تم حذف الفاتورة وإرجاع الكميات - يمكن استرجاعها من سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حذف فاتورة الوارد"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deleteOutgoingVoucher(voucher: OutgoingVoucher, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.deleteOutgoingVoucher(voucher)
                _operationInProgress.value = false
                onResult(true, "تم حذف الفاتورة وإرجاع الكميات - يمكن استرجاعها من سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حذف إذن الصرف"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deleteRawIncoming(record: RawIncoming, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.deleteRawIncoming(record)
                _operationInProgress.value = false
                onResult(true, "تم النقل إلى سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حذف سجل الوارد"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deleteStockMovement(movement: StockMovement, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _operationInProgress.value = true
            _operationError.value = null
            try {
                repository.deleteStockMovement(movement)
                _operationInProgress.value = false
                onResult(true, "تم النقل إلى سلة المهملات")
            } catch (e: Exception) {
                _operationInProgress.value = false
                val msg = e.message ?: "فشل حذف حركة المخزن"
                _operationError.value = msg
                onResult(false, msg)
            }
        }
    }

    fun recordOutgoing(
        productId: String,
        quantity: Double,
        date: String,
        destination: String,
        notes: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.recordOutgoingStock(productId, quantity, date, destination, notes)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل تسجيل الصادر"
                onResult(false)
            }
        }
    }

    fun recordStocktake(
        productId: String,
        actualQuantity: Double,
        date: String,
        note: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.recordStocktake(productId, actualQuantity, date, note)
                _operationInProgress.value = false
                onResult(true)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل حفظ الجرد الفعلي"
                onResult(false)
            }
        }
    }

    fun getCurrentUserId(): String = auth?.currentUser?.uid ?: ""

    fun restoreBackup(
        payload: com.example.data.util.AgroBackupPayload,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                repository.restoreUserCollections(payload)
                _operationInProgress.value = false
                onResult(true, null)
            } catch (e: Exception) {
                _operationInProgress.value = false
                _operationError.value = e.message ?: "فشل استعادة النسخة الاحتياطية"
                onResult(false, e.message)
            }
        }
    }
}
