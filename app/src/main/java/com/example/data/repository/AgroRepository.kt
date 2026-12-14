package com.example.data.repository

import com.example.data.model.AuditLogEntry
import com.example.data.model.Customer
import com.example.data.model.CustomerSnapshot
import com.example.data.model.DuplicateMergeGroup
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
import com.example.data.model.visitCategoryLabel
import com.example.data.util.AgroFormatter
import com.example.data.util.AgroInvoiceNumbering
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

data class PaymentSplitPart(
    val invoiceId: String?,
    val amount: Double
)

class AgroRepository(private val db: FirebaseFirestore) {
    constructor(context: android.content.Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(com.example.R.string.firestore_database_id)
        )
    )

    constructor() : this(
        FirebaseFirestore.getInstance(
            com.example.AgroApplication.instance.getString(com.example.R.string.firestore_database_id)
        )
    )

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore
        get() = db

    val currentUserId: String?
        get() = try { auth.currentUser?.uid } catch (e: Exception) { null }

    val currentUserEmail: String
        get() = try { auth.currentUser?.email ?: "user" } catch (e: Exception) { "user" }

    private fun authErrorMessage(e: Exception): String {
        val msg = e.message.orEmpty()
        if (msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true)) {
            return "البريد أو كلمة المرور غير صحيحة"
        }
        return when (e) {
            is FirebaseNetworkException -> "تعذر الاتصال بالإنترنت"
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" -> "تسجيل الدخول بالبريد وكلمة المرور غير مفعّل في Firebase. فعّله من Authentication ثم Sign-in method"
                "ERROR_EMAIL_ALREADY_IN_USE" -> "هذا البريد مسجّل بالفعل. اضغط تسجيل الدخول، أو نسيت كلمة المرور إذا كان الحساب عبر Google"
                "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "البريد أو كلمة المرور غير صحيحة"
                "ERROR_USER_NOT_FOUND" -> "لا يوجد حساب بهذا البريد"
                "ERROR_WEAK_PASSWORD" -> "كلمة المرور ضعيفة (6 أحرف على الأقل)"
                "ERROR_INVALID_EMAIL" -> "صيغة البريد غير صحيحة"
                "ERROR_TOO_MANY_REQUESTS" -> "محاولات كثيرة، انتظر قليلًا ثم أعد المحاولة"
                else -> e.localizedMessage ?: "فشلت العملية"
            }
            else -> e.localizedMessage ?: "فشلت العملية"
        }
    }

    suspend fun signInWithEmail(email: String, pass: String): Result<String> {
        return try {
            val res = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val u = res.user
            if (u != null) {
                Result.success(u.email ?: email)
            } else {
                Result.failure(Exception("لم يتم العثور على المستخدم"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(authErrorMessage(e), e))
        }
    }

    suspend fun registerWithEmail(email: String, pass: String): Result<String> {
        return try {
            val res = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            val u = res.user
            if (u != null) {
                initDefaultSettings()
                Result.success(u.email ?: email)
            } else {
                Result.failure(Exception("فشل إنشاء الحساب"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(authErrorMessage(e), e))
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(authErrorMessage(e), e))
        }
    }

    fun linkedProviders(): List<Pair<String, String>> {
        val user = auth.currentUser ?: return emptyList()
        return user.providerData
            .filter { it.providerId != "firebase" }
            .map { it.providerId to (it.email ?: "") }
    }

    private fun accountLinkErrorMessage(e: Exception): String {
        return when (e) {
            is FirebaseNetworkException -> "تعذر الاتصال بالإنترنت"
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" -> "هذه الطريقة غير مفعلة في Firebase (Authentication ثم Sign-in method)"
                "ERROR_EMAIL_ALREADY_IN_USE", "ERROR_CREDENTIAL_ALREADY_IN_USE" -> "هذا البريد أو الحساب مرتبط بحساب آخر ولا يمكن ربطه"
                "ERROR_PROVIDER_ALREADY_LINKED" -> "هذه الطريقة مرتبطة بحسابك بالفعل"
                "ERROR_REQUIRES_RECENT_LOGIN" -> "لأسباب أمنية سجّل الخروج ثم ادخل من جديد وأعد المحاولة"
                "ERROR_WEAK_PASSWORD" -> "كلمة المرور ضعيفة"
                "ERROR_INVALID_EMAIL" -> "صيغة البريد غير صحيحة"
                else -> e.localizedMessage ?: "فشلت العملية"
            }
            else -> e.localizedMessage ?: "فشلت العملية"
        }
    }

    suspend fun linkEmailPassword(email: String, password: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("لا يوجد مستخدم مسجل"))
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) {
            return Result.failure(Exception("صيغة البريد غير صحيحة"))
        }
        if (password.length < 6) {
            return Result.failure(Exception("كلمة المرور يجب ألا تقل عن 6 أحرف"))
        }
        return try {
            user.linkWithCredential(EmailAuthProvider.getCredential(cleanEmail, password)).await()
            user.reload().await()
            try {
                logAudit(
                    actionType = "ACCOUNT_LINK",
                    description = "ربط بريد إلكتروني بحساب المستخدم: $cleanEmail",
                    relatedType = "account",
                    relatedId = user.uid,
                    relatedLabel = cleanEmail
                )
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(accountLinkErrorMessage(e), e))
        }
    }

    suspend fun linkGoogle(idToken: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("لا يوجد مستخدم مسجل"))
        return try {
            val res = user.linkWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            user.reload().await()
            val linkedEmail = auth.currentUser?.providerData
                ?.firstOrNull { it.providerId == "google.com" }?.email
                ?: res.user?.email
                ?: ""
            try {
                logAudit(
                    actionType = "ACCOUNT_LINK",
                    description = if (linkedEmail.isNotBlank()) {
                        "ربط حساب Google بحساب المستخدم: $linkedEmail"
                    } else {
                        "ربط حساب Google بحساب المستخدم"
                    },
                    relatedType = "account",
                    relatedId = user.uid,
                    relatedLabel = linkedEmail.ifBlank { "Google" }
                )
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(accountLinkErrorMessage(e), e))
        }
    }

    suspend fun changePassword(newPassword: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("لا يوجد مستخدم مسجل"))
        if (newPassword.length < 6) {
            return Result.failure(Exception("كلمة المرور يجب ألا تقل عن 6 أحرف"))
        }
        return try {
            user.updatePassword(newPassword).await()
            try {
                logAudit(
                    actionType = "ACCOUNT_PASSWORD_CHANGE",
                    description = "تغيير كلمة مرور الحساب",
                    relatedType = "account",
                    relatedId = user.uid,
                    relatedLabel = currentUserEmail
                )
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(accountLinkErrorMessage(e), e))
        }
    }

    fun signOut() {
        auth.signOut()
    }

    private fun userDoc() = firestore.collection("users").document(currentUserId ?: "unauthenticated")

    private fun normalizePaymentMethod(method: String?, methodNote: String?): String {
        val m = method ?: ""
        val note = methodNote ?: ""
        val combined = "$m $note".lowercase()
        return when {
            combined.contains("تحويل") || combined.contains("transfer") -> "تحويل"
            combined.contains("أخرى") || combined.contains("اخرى") || combined.contains("other") -> "أخرى"
            else -> "كاش"
        }
    }

    // ---------------- Settings ----------------
    fun getSettingsFlow(): Flow<UserSettings> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(UserSettings())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("settings").document("current")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot != null && snapshot.exists()) {
                    val settings = snapshot.toObject(UserSettings::class.java) ?: UserSettings()
                    trySend(settings)
                } else {
                    userDoc().collection("settings").document("current").set(UserSettings())
                    trySend(UserSettings())
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun initDefaultSettings() {
        val uid = currentUserId ?: return
        val docRef = userDoc().collection("settings").document("current")
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val defaults = UserSettings()
            docRef.set(defaults).await()
        }
    }

    suspend fun updateSettings(settings: UserSettings) {
        val docRef = userDoc().collection("settings").document("current")
        // The settings screen sends a whole UserSettings object back. Never let a stale
        // copy reset the invoice counter (that would hand out duplicate numbers) or
        // switch the sequential numbering flag off.
        val liveSnap = docRef.get().await()
        val liveCounter = liveSnap.getLong("invoiceCounter") ?: 0L
        val liveSequential = liveSnap.getBoolean("sequentialInvoiceNumbers") ?: false
        docRef.set(
            settings.copy(
                invoiceCounter = maxOf(liveCounter, settings.invoiceCounter),
                sequentialInvoiceNumbers = liveSequential || settings.sequentialInvoiceNumbers
            )
        ).await()
        logAudit(
            actionType = "SETTINGS_UPDATE",
            description = "تحديث إعدادات الشركة وبيانات الاتصال وحجم العبوات",
            relatedType = "settings",
            relatedId = "current",
            relatedLabel = settings.companyNameAr
        )
    }

    suspend fun addPackageSize(newSize: PackageSize) {
        val docRef = userDoc().collection("settings").document("current")
        firestore.runTransaction { tx ->
            val snap = tx.get(docRef)
            val current = snap.toObject(UserSettings::class.java) ?: UserSettings()
            val existing = current.parsedPackageSizes().toMutableList()
            val alreadyExists = existing.any { it.value == newSize.value && it.unit == newSize.unit }
            if (!alreadyExists) {
                existing.add(newSize)
                val updatedMaps = existing.map { mapOf("value" to it.value, "unit" to it.unit) }
                tx.update(docRef, "packageSizes", updatedMaps)
            }
            null
        }.await()

        logAudit(
            actionType = "SETTINGS_UPDATE",
            description = "إضافة حجم عبوة جديد: ${newSize.label()}",
            relatedType = "packageSize",
            relatedId = "${newSize.value}_${newSize.unit}",
            relatedLabel = newSize.label()
        )
    }

    // ---------------- Products & Variants ----------------
    suspend fun lazyMigrateProductsIfMissing() {
        val uid = currentUserId ?: return
        try {
            val snap = userDoc().collection("products").get().await()
            for (doc in snap.documents) {
                val baseName = doc.getString("baseName")
                val groupId = doc.getString("groupId")
                val name = doc.getString("name") ?: ""

                val needsBaseName = baseName.isNullOrBlank()
                val needsGroupId = groupId.isNullOrBlank()

                if (needsBaseName || needsGroupId) {
                    val derivedBaseName = if (!baseName.isNullOrBlank()) baseName else name.trim()
                    val derivedGroupId = if (!groupId.isNullOrBlank()) groupId else ProductVariant.generateGroupId(derivedBaseName)

                    val updates = mutableMapOf<String, Any>()
                    if (needsBaseName) updates["baseName"] = derivedBaseName
                    if (needsGroupId) updates["groupId"] = derivedGroupId
                    doc.reference.update(updates).await()
                }
            }
        } catch (e: Exception) {
            // Non-blocking lazy migration
        }
    }

    // ---------------- Invoice numbering ----------------

    /** Dry run of the invoice renumbering. Reads only, writes nothing. */
    suspend fun previewInvoiceRenumbering(): InvoiceRenumberPreview {
        val snap = userDoc().collection("invoices").get().await()
        val invoices = snap.documents.mapNotNull { doc ->
            doc.toObject(Invoice::class.java)?.copy(id = doc.id)
        }
        return AgroInvoiceNumbering.preview(invoices)
    }

    /**
     * Renumbers every invoice 1..N in date order (oldest = 1), then rewrites the
     * stored copies of the number: payment snapshots and sales return snapshots.
     * Cancelled invoices are part of the sequence, so no number is ever reused.
     *
     * Safe to run twice:
     * - first run  : assigns the date-ordered sequences and sets the settings flag
     * - later runs : keep the stored invoiceSequence and only re-apply the current
     *                AgroInvoiceNumbering.PREFIX, so changing the two letters never
     *                moves the date order.
     */
    suspend fun renumberInvoicesSequentially(): InvoiceRenumberResult {
        val invoicesSnap = userDoc().collection("invoices").get().await()
        val invoices = invoicesSnap.documents.mapNotNull { doc ->
            doc.toObject(Invoice::class.java)?.copy(id = doc.id)
        }
        val preview = AgroInvoiceNumbering.preview(invoices)

        val settingsRef = userDoc().collection("settings").document("current")
        val settingsSnap = settingsRef.get().await()
        val alreadyApplied = settingsSnap.getBoolean("sequentialInvoiceNumbers") ?: false
        val currentCounter = settingsSnap.getLong("invoiceCounter") ?: 0L

        // invoiceId -> sequence number
        val sequenceById = LinkedHashMap<String, Long>()
        if (alreadyApplied) {
            // Second run: keep every stored sequence. Anything without one (an invoice
            // created while the first run was interrupted) takes the next free numbers,
            // never a date-order number that could collide with an existing one.
            var nextFree = currentCounter
            invoices.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }.forEach { inv ->
                val seq = if (inv.invoiceSequence > 0L) {
                    inv.invoiceSequence
                } else {
                    nextFree += 1L
                    nextFree
                }
                if (seq > 0L) sequenceById[inv.id] = seq
            }
        } else {
            preview.assignments.forEach { sequenceById[it.invoiceId] = it.newSequence }
        }

        // 1. Invoices (Firestore allows 500 writes per batch; 450 is the house limit here)
        var invoicesUpdated = 0
        sequenceById.entries.chunked(450).forEach { chunk ->
            val batch = firestore.batch()
            val now = Timestamp.now()
            chunk.forEach { (invoiceId, seq) ->
                batch.update(
                    userDoc().collection("invoices").document(invoiceId),
                    "internalNumber", AgroInvoiceNumbering.format(seq),
                    "invoiceSequence", seq,
                    "updatedAt", now
                )
            }
            batch.commit().await()
            invoicesUpdated += chunk.size
        }

        // 2. Payment snapshots (the ledger prints these before the live invoice number)
        var paymentsUpdated = 0
        val paymentsSnap = userDoc().collection("payments").get().await()
        paymentsSnap.documents
            .mapNotNull { doc ->
                val invoiceId = doc.getString("invoiceId") ?: return@mapNotNull null
                val seq = sequenceById[invoiceId] ?: return@mapNotNull null
                Pair(doc.reference, AgroInvoiceNumbering.format(seq))
            }
            .chunked(450)
            .forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { (ref, number) ->
                    batch.update(ref, "invoiceInternalNumberSnapshot", number)
                }
                batch.commit().await()
                paymentsUpdated += chunk.size
            }

        // 3. Sales return snapshots
        var returnsUpdated = 0
        val returnsSnap = userDoc().collection("returns").get().await()
        returnsSnap.documents
            .mapNotNull { doc ->
                val invoiceId = doc.getString("invoiceId") ?: return@mapNotNull null
                val seq = sequenceById[invoiceId] ?: return@mapNotNull null
                Pair(doc.reference, AgroInvoiceNumbering.format(seq))
            }
            .chunked(450)
            .forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { (ref, number) ->
                    batch.update(ref, "invoiceNumber", number)
                }
                batch.commit().await()
                returnsUpdated += chunk.size
            }

        // 4. Counter and flag last: an interrupted run is safe to repeat.
        val maxSequence = sequenceById.values.maxOrNull() ?: 0L
        var counterAfter = maxOf(maxSequence, currentCounter)
        firestore.runTransaction { tx ->
            val snap = tx.get(settingsRef)
            val liveCounter = snap.getLong("invoiceCounter") ?: 0L
            counterAfter = maxOf(counterAfter, liveCounter)
            tx.update(
                settingsRef,
                "invoiceCounter", counterAfter,
                "sequentialInvoiceNumbers", true
            )
            null
        }.await()

        logAudit(
            actionType = "INVOICE_NUMBERING_MIGRATION",
            description = if (alreadyApplied) {
                "إعادة تطبيق صيغة أرقام الفواتير (${AgroInvoiceNumbering.PREFIX}) على $invoicesUpdated فاتورة"
            } else {
                "ترقيم جميع الفواتير تسلسلياً من ${AgroInvoiceNumbering.format(1L)} إلى ${AgroInvoiceNumbering.format(maxSequence)}: $invoicesUpdated فاتورة، $paymentsUpdated دفعة، $returnsUpdated مرتجع"
            },
            relatedType = "settings",
            relatedId = "current",
            relatedLabel = AgroInvoiceNumbering.format(maxSequence)
        )

        return InvoiceRenumberResult(
            preview = preview,
            invoicesUpdated = invoicesUpdated,
            paymentsUpdated = paymentsUpdated,
            returnsUpdated = returnsUpdated,
            alreadyApplied = alreadyApplied,
            counterAfter = counterAfter
        )
    }

    fun getProductsFlow(): Flow<List<ProductVariant>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("products")
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(ProductVariant::class.java)?.copy(id = doc.id)
                }?.filterNot { it.isDeleted } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveProductVariant(variant: ProductVariant, isNew: Boolean): String {
        val productsCol = userDoc().collection("products")
        val docRef = if (isNew || variant.id.isEmpty()) productsCol.document() else productsCol.document(variant.id)
        val id = docRef.id

        val now = Timestamp.now()
        val derivedBaseName = variant.effectiveBaseName()
        val derivedGroupId = variant.effectiveGroupId()
        val formattedName = AgroFormatter.formatVariantLabel(derivedBaseName, variant.sizeValue, variant.sizeUnit)

        val data = variant.copy(
            id = id,
            groupId = derivedGroupId,
            baseName = derivedBaseName,
            name = formattedName,
            customerPrice = AgroFormatter.roundTo2(variant.customerPrice),
            farmerPrice = AgroFormatter.roundTo2(variant.farmerPrice),
            quantity = AgroFormatter.roundTo2(variant.quantity),
            minStock = AgroFormatter.roundTo2(variant.minStock),
            sizeValue = variant.sizeValue,
            createdAt = if (isNew) now else variant.createdAt ?: now,
            updatedAt = now
        )

        docRef.set(data).await()

        logAudit(
            actionType = if (isNew) "PRODUCT_ADD" else "PRODUCT_EDIT",
            description = if (isNew) "إضافة صنف جديد: ${data.displayName()}" else "تعديل بيانات الصنف: ${data.displayName()}",
            relatedType = "product",
            relatedId = id,
            relatedLabel = data.displayName()
        )

        return id
    }

    suspend fun saveProductGroup(
        existingGroupId: String?,
        baseName: String,
        category: String,
        categoryOther: String,
        sizeRows: List<ProductVariant>,
        deletedVariantIds: List<String> = emptyList()
    ) {
        val cleanBaseName = baseName.trim()
        require(cleanBaseName.isNotEmpty()) { "اسم الصنف مطلوب" }
        require(category.isNotBlank()) { "يجب تحديد تصنيف الصنف (رش / تسميد / نوع آخر)" }
        val needsOtherText = sizeRows.any {
            it.subCategory == "other_pesticide" || it.fertClass == "أنواع أخرى"
        }
        if (needsOtherText) {
            require(categoryOther.isNotBlank()) { "يرجى تحديد نوع التصنيف" }
        }
        require(sizeRows.isNotEmpty()) { "يجب إضافة حجم واحد على الأقل" }

        // Check duplicate size + unit inside the same product
        val duplicates = sizeRows.groupBy { "${it.sizeValue}_${it.sizeUnit.trim()}" }
            .filter { it.value.size > 1 }
        if (duplicates.isNotEmpty()) {
            val dupKey = duplicates.keys.first()
            throw IllegalArgumentException("لا يمكن تكرار نفس الحجم والوحدة داخل الصنف الواحد: $dupKey")
        }

        // Pre-inspect any deletions before running transaction
        val delPlans = deletedVariantIds.map { inspectVariantForDeletion(it) }

        val targetGroupId = if (!existingGroupId.isNullOrBlank()) existingGroupId else ProductVariant.generateGroupId(cleanBaseName)
        val now = Timestamp.now()
        val productsCol = userDoc().collection("products")
        val movementsCol = userDoc().collection("stockMovements")
        val auditCol = userDoc().collection("auditLog")

        firestore.runTransaction { tx ->
            // 1) READS FIRST: Read settings and existing docs to get current quantities and createdAt
            val settingsSnap = tx.get(userDoc().collection("settings").document("default"))
            val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false

            val existingData = mutableMapOf<String, Pair<Double, Timestamp>>()
            for (row in sizeRows) {
                if (row.id.isNotEmpty()) {
                    val docRef = productsCol.document(row.id)
                    val existingSnap = tx.get(docRef)
                    val existingQty = existingSnap.getDouble("quantity") ?: row.quantity
                    val existingCreated = existingSnap.getTimestamp("createdAt") ?: now
                    existingData[row.id] = Pair(existingQty, existingCreated)
                }
            }

            // Reads for deleted variants
            val delDocSnaps = mutableMapOf<String, DocumentSnapshot>()
            for (plan in delPlans) {
                val docRef = productsCol.document(plan.variantId)
                delDocSnaps[plan.variantId] = tx.get(docRef)
                if (plan.openingMovementRef != null) {
                    tx.get(plan.openingMovementRef)
                }
            }

            // Validate non-negative quantities if disallowed
            if (!allowNegative) {
                for (row in sizeRows) {
                    val q = AgroFormatter.roundTo2(row.quantity)
                    if (q < 0.0) {
                        throw IllegalStateException("لا يمكن أن يكون رصيد الصنف بالسالب (${cleanBaseName} ${PackageSize(row.sizeValue, row.sizeUnit).label()}) لأن إعدادات النظام تمنع الرصيد السالب")
                    }
                }
            }

            // 2) WRITES: Delete or soft-delete removed variants + audit
            for (plan in delPlans) {
                val prodSnap = delDocSnaps[plan.variantId]
                val currentQty = prodSnap?.getDouble("quantity") ?: 0.0
                val pName = prodSnap?.getString("name") ?: prodSnap?.getString("baseName") ?: plan.variantId
                val isHardDelete = !plan.hasReference && plan.onlyOpeningMovement && Math.abs(currentQty - plan.openingQuantity) < 0.0001
                val prodRef = productsCol.document(plan.variantId)

                if (isHardDelete) {
                    tx.delete(prodRef)
                    if (plan.openingMovementRef != null) {
                        tx.delete(plan.openingMovementRef)
                    }
                    val auditRef = auditCol.document()
                    val audit = AuditLogEntry(
                        id = auditRef.id,
                        actionType = "PRODUCT_DELETE",
                        description = "حذف نهائي لحجم الصنف (لم تسجل عليه حركات): $pName",
                        relatedType = "product",
                        relatedId = plan.variantId,
                        relatedLabel = pName,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                    tx.set(auditRef, audit)
                } else {
                    tx.update(prodRef, mapOf("isDeleted" to true, "updatedAt" to now))
                    val auditRef = auditCol.document()
                    val audit = AuditLogEntry(
                        id = auditRef.id,
                        actionType = "PRODUCT_DELETE",
                        description = "حذف وإخفاء حجم الصنف لوجود حركات سابقة: $pName (الرصيد: ${AgroFormatter.formatQuantity(currentQty)})",
                        relatedType = "product",
                        relatedId = plan.variantId,
                        relatedLabel = pName,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                    tx.set(auditRef, audit)
                }
            }

            // 3) WRITES: New variants + opening movement + audit
            for (row in sizeRows) {
                if (row.id.isEmpty()) {
                    val docRef = productsCol.document()
                    val variantId = docRef.id
                    val formattedLabel = AgroFormatter.formatVariantLabel(cleanBaseName, row.sizeValue, row.sizeUnit)

                    val initialQty = AgroFormatter.roundTo2(row.quantity)
                    val newVariant = row.copy(
                        id = variantId,
                        groupId = targetGroupId,
                        baseName = cleanBaseName,
                        name = formattedLabel,
                        category = category.trim(),
                        categoryOther = if (category == "other") categoryOther.trim() else "",
                        quantity = initialQty,
                        customerPrice = AgroFormatter.roundTo2(row.customerPrice),
                        farmerPrice = AgroFormatter.roundTo2(row.farmerPrice),
                        minStock = AgroFormatter.roundTo2(row.minStock),
                        sizeValue = row.sizeValue,
                        sizeUnit = row.sizeUnit.trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                    tx.set(docRef, newVariant)

                    // If initial opening balance > 0, record opening stockMovement + audit
                    if (initialQty > 0.0) {
                        val movRef = movementsCol.document()
                        val movement = StockMovement(
                            id = movRef.id,
                            type = "opening",
                            productId = variantId,
                            productName = cleanBaseName,
                            sizeLabel = PackageSize(row.sizeValue, row.sizeUnit).label(),
                            quantityChange = initialQty,
                            quantityBefore = 0.0,
                            quantityAfter = initialQty,
                            date = AgroFormatter.currentDateString(),
                            party = "رصيد افتتاحي",
                            notes = "رصيد افتتاحي عند إضافة الحجم",
                            createdAt = now
                        )
                        tx.set(movRef, movement)

                        val auditRef = auditCol.document()
                        val audit = AuditLogEntry(
                            id = auditRef.id,
                            actionType = "OPENING_BALANCE",
                            description = "تسجيل رصيد افتتاحي للصنف ($formattedLabel): $initialQty عبوة",
                            relatedType = "product",
                            relatedId = variantId,
                            relatedLabel = formattedLabel,
                            userEmail = currentUserEmail,
                            createdAt = now
                        )
                        tx.set(auditRef, audit)
                    }
                }
            }

            // 4) WRITES: Existing variants using the values read earlier
            for (row in sizeRows) {
                if (row.id.isNotEmpty()) {
                    val docRef = productsCol.document(row.id)
                    val variantId = docRef.id
                    val formattedLabel = AgroFormatter.formatVariantLabel(cleanBaseName, row.sizeValue, row.sizeUnit)

                    val (existingQty, existingCreated) = existingData[row.id] ?: Pair(row.quantity, now)
                    val newQty = AgroFormatter.roundTo2(row.quantity)
                    val qtyDiff = AgroFormatter.roundTo2(newQty - existingQty)

                    val updatedVariant = row.copy(
                        id = variantId,
                        groupId = targetGroupId,
                        baseName = cleanBaseName,
                        name = formattedLabel,
                        category = category.trim(),
                        categoryOther = if (category == "other") categoryOther.trim() else "",
                        quantity = newQty,
                        customerPrice = AgroFormatter.roundTo2(row.customerPrice),
                        farmerPrice = AgroFormatter.roundTo2(row.farmerPrice),
                        minStock = AgroFormatter.roundTo2(row.minStock),
                        sizeValue = row.sizeValue,
                        sizeUnit = row.sizeUnit.trim(),
                        createdAt = existingCreated,
                        updatedAt = now
                    )
                    tx.set(docRef, updatedVariant)

                    // If quantity changed, record stockMovement of type "adjustment" + audit
                    if (Math.abs(qtyDiff) > 0.0001) {
                        val movRef = movementsCol.document()
                        val movement = StockMovement(
                            id = movRef.id,
                            type = "adjustment",
                            productId = variantId,
                            productName = cleanBaseName,
                            sizeLabel = PackageSize(row.sizeValue, row.sizeUnit).label(),
                            quantityChange = qtyDiff,
                            quantityBefore = existingQty,
                            quantityAfter = newQty,
                            date = AgroFormatter.currentDateString(),
                            party = "تسوية رصيد",
                            notes = "تسوية رصيد من شاشة تعديل الصنف",
                            createdAt = now
                        )
                        tx.set(movRef, movement)

                        val auditRef = auditCol.document()
                        val audit = AuditLogEntry(
                            id = auditRef.id,
                            actionType = "STOCK_ADJUSTMENT",
                            description = "تسوية رصيد الصنف ($formattedLabel): من $existingQty إلى $newQty (الفرق: $qtyDiff عبوة)",
                            relatedType = "product",
                            relatedId = variantId,
                            relatedLabel = formattedLabel,
                            userEmail = currentUserEmail,
                            createdAt = now
                        )
                        tx.set(auditRef, audit)
                    }
                }
            }

            // 5) WRITES: General audit entry for the product group save
            val groupAuditRef = auditCol.document()
            val groupAudit = AuditLogEntry(
                id = groupAuditRef.id,
                actionType = if (existingGroupId.isNullOrBlank()) "PRODUCT_GROUP_ADD" else "PRODUCT_GROUP_EDIT",
                description = "حفظ بيانات الصنف: $cleanBaseName (${sizeRows.size} أحجام)",
                relatedType = "product_group",
                relatedId = targetGroupId,
                relatedLabel = cleanBaseName,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(groupAuditRef, groupAudit)

            null
        }.await()
    }

    data class VariantDeletionPlan(
        val variantId: String,
        val openingMovementRef: DocumentReference?,
        val openingQuantity: Double,
        val onlyOpeningMovement: Boolean,
        val hasReference: Boolean
    )

    private suspend fun inspectVariantForDeletion(variantId: String): VariantDeletionPlan {
        val movementsSnap = userDoc().collection("stockMovements")
            .whereEqualTo("productId", variantId)
            .get().await()

        val invoices = userDoc().collection("invoices").get().await()
        val hasInvoiceLine = invoices.documents.any { doc ->
            val inv = doc.toObject(Invoice::class.java)
            inv?.items?.any { it.productId == variantId } == true
        }

        val outVouchers = userDoc().collection("outgoingVouchers").get().await()
        val hasOutLine = outVouchers.documents.any { doc ->
            val v = doc.toObject(OutgoingVoucher::class.java)
            v?.items?.any { it.productId == variantId } == true
        }

        val inVouchers = userDoc().collection("incomingVouchers").get().await()
        val hasInLine = inVouchers.documents.any { doc ->
            val v = doc.toObject(IncomingVoucher::class.java)
            v?.lines?.any { it.productId == variantId } == true
        }

        val experiments = userDoc().collection("experiments").get().await()
        val hasExpLine = experiments.documents.any { doc ->
            val exp = doc.toObject(Experiment::class.java)
            exp?.samples?.any { it.productId == variantId } == true
        }

        val hasRef = hasInvoiceLine || hasOutLine || hasInLine || hasExpLine

        var onlyOpening = false
        var openingRef: DocumentReference? = null
        var openingQty = 0.0

        if (movementsSnap.isEmpty) {
            onlyOpening = true
            openingRef = null
            openingQty = 0.0
        } else if (movementsSnap.size() == 1) {
            val movDoc = movementsSnap.documents[0]
            val mType = movDoc.getString("type") ?: ""
            val mParty = movDoc.getString("party") ?: ""
            if (mType == "opening" || mParty == "رصيد افتتاحي") {
                onlyOpening = true
                openingRef = movDoc.reference
                openingQty = movDoc.getDouble("quantityChange") ?: (movDoc.getDouble("quantityAfter") ?: 0.0)
            }
        }

        return VariantDeletionPlan(
            variantId = variantId,
            openingMovementRef = openingRef,
            openingQuantity = openingQty,
            onlyOpeningMovement = onlyOpening,
            hasReference = hasRef
        )
    }

    suspend fun canDeleteProduct(productId: String): Pair<Boolean, String> {
        return Pair(true, "")
    }

    suspend fun deleteProductVariant(productId: String, productName: String) {
        val plan = inspectVariantForDeletion(productId)
        val now = Timestamp.now()
        val productsCol = userDoc().collection("products")
        val auditCol = userDoc().collection("auditLog")

        firestore.runTransaction { tx ->
            // ALL READS FIRST
            val prodRef = productsCol.document(productId)
            val prodSnap = tx.get(prodRef)
            if (plan.openingMovementRef != null) {
                tx.get(plan.openingMovementRef)
            }

            val currentQty = prodSnap.getDouble("quantity") ?: 0.0
            val pName = prodSnap.getString("name") ?: prodSnap.getString("baseName") ?: productName
            val isHardDelete = !plan.hasReference && plan.onlyOpeningMovement && Math.abs(currentQty - plan.openingQuantity) < 0.0001

            // ALL WRITES
            if (isHardDelete) {
                tx.delete(prodRef)
                if (plan.openingMovementRef != null) {
                    tx.delete(plan.openingMovementRef)
                }
                val auditRef = auditCol.document()
                tx.set(auditRef, AuditLogEntry(
                    id = auditRef.id,
                    actionType = "PRODUCT_DELETE",
                    description = "حذف نهائي لحجم الصنف (لم تسجل عليه حركات): $pName",
                    relatedType = "product",
                    relatedId = productId,
                    relatedLabel = pName,
                    userEmail = currentUserEmail,
                    createdAt = now
                ))
            } else {
                tx.update(prodRef, mapOf("isDeleted" to true, "updatedAt" to now))

                val pNameStored = prodSnap.getString("name") ?: pName
                val pBaseName = prodSnap.getString("baseName") ?: ""
                val pSizeValue = prodSnap.getDouble("sizeValue") ?: 0.0
                val pSizeUnit = prodSnap.getString("sizeUnit") ?: ""
                val pCategory = prodSnap.getString("category") ?: ""
                val pQtyStr = AgroFormatter.formatQuantity(currentQty)

                val trashRef = userDoc().collection("trash").document("product_$productId")
                val trashData = mapOf(
                    "id" to "product_$productId",
                    "type" to "product",
                    "originalCollection" to "products",
                    "originalId" to productId,
                    "label" to pNameStored,
                    "summary" to "رصيد $pQtyStr عبوة - $pCategory",
                    "data" to mapOf(
                        "name" to pNameStored,
                        "baseName" to pBaseName,
                        "sizeValue" to pSizeValue,
                        "sizeUnit" to pSizeUnit,
                        "quantity" to currentQty,
                        "category" to pCategory
                    ),
                    "deletedAt" to now,
                    "deletedBy" to currentUserEmail
                )
                tx.set(trashRef, trashData)

                val auditRef = auditCol.document()
                tx.set(auditRef, AuditLogEntry(
                    id = auditRef.id,
                    actionType = "PRODUCT_DELETE",
                    description = "حذف وإخفاء حجم الصنف لوجود حركات سابقة: $pName (الرصيد: ${AgroFormatter.formatQuantity(currentQty)})",
                    relatedType = "product",
                    relatedId = productId,
                    relatedLabel = pName,
                    userEmail = currentUserEmail,
                    createdAt = now
                ))
            }
            null
        }.await()
    }

    suspend fun deleteProductGroup(groupId: String, variants: List<ProductVariant>) {
        if (variants.isEmpty()) return
        val plans = variants.map { inspectVariantForDeletion(it.id) }
        val now = Timestamp.now()
        val productsCol = userDoc().collection("products")
        val auditCol = userDoc().collection("auditLog")
        val groupBaseName = variants.firstOrNull()?.effectiveBaseName() ?: groupId

        firestore.runTransaction { tx ->
            // 1) ALL READS FIRST
            val docSnaps = mutableMapOf<String, DocumentSnapshot>()
            for (plan in plans) {
                val prodRef = productsCol.document(plan.variantId)
                docSnaps[plan.variantId] = tx.get(prodRef)
                if (plan.openingMovementRef != null) {
                    tx.get(plan.openingMovementRef)
                }
            }

            // 2) ALL WRITES
            for (plan in plans) {
                val prodRef = productsCol.document(plan.variantId)
                val prodSnap = docSnaps[plan.variantId]
                val currentQty = prodSnap?.getDouble("quantity") ?: 0.0
                val pName = prodSnap?.getString("name") ?: prodSnap?.getString("baseName") ?: plan.variantId
                val isHardDelete = !plan.hasReference && plan.onlyOpeningMovement && Math.abs(currentQty - plan.openingQuantity) < 0.0001

                if (isHardDelete) {
                    tx.delete(prodRef)
                    if (plan.openingMovementRef != null) {
                        tx.delete(plan.openingMovementRef)
                    }
                    val auditRef = auditCol.document()
                    tx.set(auditRef, AuditLogEntry(
                        id = auditRef.id,
                        actionType = "PRODUCT_DELETE",
                        description = "حذف نهائي لحجم الصنف (لم تسجل عليه حركات): $pName",
                        relatedType = "product",
                        relatedId = plan.variantId,
                        relatedLabel = pName,
                        userEmail = currentUserEmail,
                        createdAt = now
                    ))
                } else {
                    tx.update(prodRef, mapOf("isDeleted" to true, "updatedAt" to now))

                    val pNameStored = prodSnap?.getString("name") ?: pName
                    val pBaseName = prodSnap?.getString("baseName") ?: ""
                    val pSizeValue = prodSnap?.getDouble("sizeValue") ?: 0.0
                    val pSizeUnit = prodSnap?.getString("sizeUnit") ?: ""
                    val pCategory = prodSnap?.getString("category") ?: ""
                    val pQtyStr = AgroFormatter.formatQuantity(currentQty)

                    val trashRef = userDoc().collection("trash").document("product_${plan.variantId}")
                    val trashData = mapOf(
                        "id" to "product_${plan.variantId}",
                        "type" to "product",
                        "originalCollection" to "products",
                        "originalId" to plan.variantId,
                        "label" to pNameStored,
                        "summary" to "رصيد $pQtyStr عبوة - $pCategory",
                        "data" to mapOf(
                            "name" to pNameStored,
                            "baseName" to pBaseName,
                            "sizeValue" to pSizeValue,
                            "sizeUnit" to pSizeUnit,
                            "quantity" to currentQty,
                            "category" to pCategory
                        ),
                        "deletedAt" to now,
                        "deletedBy" to currentUserEmail
                    )
                    tx.set(trashRef, trashData)

                    val auditRef = auditCol.document()
                    tx.set(auditRef, AuditLogEntry(
                        id = auditRef.id,
                        actionType = "PRODUCT_DELETE",
                        description = "حذف وإخفاء حجم الصنف لوجود حركات سابقة: $pName (الرصيد: ${AgroFormatter.formatQuantity(currentQty)})",
                        relatedType = "product",
                        relatedId = plan.variantId,
                        relatedLabel = pName,
                        userEmail = currentUserEmail,
                        createdAt = now
                    ))
                }
            }

            // Group audit entry
            val groupAuditRef = auditCol.document()
            tx.set(groupAuditRef, AuditLogEntry(
                id = groupAuditRef.id,
                actionType = "PRODUCT_GROUP_DELETE",
                description = "حذف الصنف بالكامل: $groupBaseName (${variants.size} أحجام)",
                relatedType = "product_group",
                relatedId = groupId,
                relatedLabel = groupBaseName,
                userEmail = currentUserEmail,
                createdAt = now
            ))
            null
        }.await()
    }

    suspend fun mergeDuplicateGroup(group: DuplicateMergeGroup): Int {
        val canonicalId = group.canonicalVariant.id
        if (canonicalId.isBlank()) return 0

        val productsCol = userDoc().collection("products")
        val canonicalRef = productsCol.document(canonicalId)

        val distinctDups = group.duplicateVariants
            .filter { it.id.isNotBlank() && it.id != canonicalId }
            .distinctBy { it.id }

        if (distinctDups.isEmpty()) return 0

        val dupRefs = distinctDups.map { dup ->
            dup to productsCol.document(dup.id)
        }

        return firestore.runTransaction { tx ->
            // --- ALL tx.get(...) CALLS FIRST ---
            val canonicalSnap = tx.get(canonicalRef)
            if (!canonicalSnap.exists()) {
                throw IllegalStateException("الصنف الأساسي غير صالح للدمج")
            }
            val canonicalProduct = canonicalSnap.toObject(ProductVariant::class.java)
                ?: throw IllegalStateException("الصنف الأساسي غير صالح للدمج")

            if (!canonicalProduct.mergedInto.isNullOrBlank()) {
                throw IllegalStateException("الصنف الأساسي غير صالح للدمج")
            }

            // Read every duplicate document
            val validDuplicates = mutableListOf<Pair<DocumentReference, ProductVariant>>()
            for ((_, dupRef) in dupRefs) {
                val dupSnap = tx.get(dupRef)
                if (!dupSnap.exists()) continue
                val dupProduct = dupSnap.toObject(ProductVariant::class.java) ?: continue
                if (!dupProduct.mergedInto.isNullOrBlank()) continue
                validDuplicates.add(dupRef to dupProduct)
            }

            if (validDuplicates.isEmpty()) {
                return@runTransaction 0
            }

            // --- ALL WRITES AFTER READS ---
            val now = Timestamp.now()
            val today = AgroFormatter.currentDateString()
            var runningCanonicalQty = canonicalProduct.quantity

            val movementsCol = userDoc().collection("stockMovements")
            val auditCol = userDoc().collection("auditLog")

            for ((dupRef, dupProduct) in validDuplicates) {
                val dupQty = dupProduct.quantity

                // 1. tx.update the duplicate with quantity=0.0, mergedInto=canonicalId, updatedAt=now
                tx.update(
                    dupRef,
                    "quantity", 0.0,
                    "mergedInto", canonicalId,
                    "updatedAt", now
                )

                // 2. create stockMovements document for duplicate
                val dupMovRef = movementsCol.document()
                val dupMov = StockMovement(
                    id = dupMovRef.id,
                    type = "stocktake",
                    productId = dupProduct.id,
                    productName = dupProduct.name,
                    sizeLabel = dupProduct.sizeLabel(),
                    quantityChange = -dupQty,
                    quantityBefore = dupQty,
                    quantityAfter = 0.0,
                    date = today,
                    party = "دمج أصناف مكررة",
                    notes = "دمج في الصنف الأساسي ${canonicalProduct.displayName()}",
                    createdAt = now
                )
                tx.set(dupMovRef, dupMov)

                // 3. create stockMovements document for canonical
                val canBefore = runningCanonicalQty
                val canAfter = AgroFormatter.roundTo2(runningCanonicalQty + dupQty)
                runningCanonicalQty = canAfter

                val canMovRef = movementsCol.document()
                val canMov = StockMovement(
                    id = canMovRef.id,
                    type = "stocktake",
                    productId = canonicalProduct.id,
                    productName = canonicalProduct.name,
                    sizeLabel = canonicalProduct.sizeLabel(),
                    quantityChange = dupQty,
                    quantityBefore = canBefore,
                    quantityAfter = canAfter,
                    date = today,
                    party = "دمج أصناف مكررة",
                    notes = "استيعاب رصيد الصنف المكرر (${dupProduct.displayName()})",
                    createdAt = now
                )
                tx.set(canMovRef, canMov)

                // 4. auditLog entry (actionType PRODUCT_MERGE) per duplicate
                val auditRef = auditCol.document()
                val audit = AuditLogEntry(
                    id = auditRef.id,
                    actionType = "PRODUCT_MERGE",
                    description = "دمج الصنف المكرر (${dupProduct.displayName()}) برصيد ${AgroFormatter.formatQuantity(dupQty)} في الصنف الأساسي (${canonicalProduct.displayName()})",
                    relatedType = "product",
                    relatedId = dupProduct.id,
                    relatedLabel = dupProduct.displayName(),
                    userEmail = currentUserEmail,
                    createdAt = now
                )
                tx.set(auditRef, audit)
            }

            // Finally tx.update the canonical with quantity = running total (roundTo2) and updatedAt=now
            val finalCanonicalQty = AgroFormatter.roundTo2(runningCanonicalQty)
            tx.update(
                canonicalRef,
                "quantity", finalCanonicalQty,
                "updatedAt", now
            )

            validDuplicates.size
        }.await()
    }

    // ---------------- Customers ----------------
    fun getCustomersFlow(): Flow<List<Customer>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("customers")
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Customer::class.java)?.copy(id = doc.id)
                }?.filter { !it.isDeleted } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveCustomer(customer: Customer, isNew: Boolean): Customer {
        val col = userDoc().collection("customers")
        val docRef = if (isNew || customer.id.isEmpty()) col.document() else col.document(customer.id)
        val now = Timestamp.now()
        val toSave = customer.copy(
            id = docRef.id,
            createdAt = if (isNew) now else customer.createdAt ?: now
        )
        docRef.set(toSave).await()

        logAudit(
            actionType = if (isNew) "CUSTOMER_ADD" else "CUSTOMER_EDIT",
            description = if (isNew) "إضافة عميل/مزارع جديد: ${toSave.name} (${toSave.type})" else "تعديل بيانات العميل: ${toSave.name}",
            relatedType = "customer",
            relatedId = toSave.id,
            relatedLabel = toSave.name
        )

        return toSave
    }

    /**
     * Soft delete customer: marks isDeleted = true and deletedAt = now,
     * and writes a deterministic trash entry in ONE batch.
     * All invoices, payments and history remain untouched and viewable.
     */
    suspend fun deleteCustomer(customer: Customer) {
        val custRef = userDoc().collection("customers").document(customer.id)
        val trashRef = userDoc().collection("trash").document("customer_${customer.id}")
        val now = Timestamp.now()

        val trashData = mapOf(
            "id" to "customer_${customer.id}",
            "type" to "customer",
            "originalCollection" to "customers",
            "originalId" to customer.id,
            "label" to customer.name,
            "summary" to "${customer.type} - ${customer.phone}",
            "data" to mapOf(
                "name" to customer.name,
                "phone" to customer.phone,
                "address" to customer.address,
                "type" to customer.type,
                "notes" to customer.notes,
                "openingBalance" to customer.openingBalance
            ),
            "deletedAt" to now,
            "deletedBy" to currentUserEmail
        )

        val batch = firestore.batch()
        batch.update(
            custRef,
            mapOf(
                "isDeleted" to true,
                "deletedAt" to now
            )
        )
        batch.set(trashRef, trashData)
        batch.commit().await()

        logAudit(
            actionType = "CUSTOMER_DELETE",
            description = "حذف العميل: ${customer.name} (حذف ناعم - تم نقله إلى سلة المهملات)",
            relatedType = "customer",
            relatedId = customer.id,
            relatedLabel = customer.name
        )
    }

    suspend fun mergeCustomers(primary: Customer, duplicates: List<Customer>): Int {
        if (primary.id.isBlank() || duplicates.isEmpty()) return 0

        val validDuplicates = duplicates
            .filter { it.id.isNotBlank() && it.id != primary.id && !it.isDeleted }
            .distinctBy { it.id }

        if (validDuplicates.isEmpty()) return 0

        val invoicesCol = userDoc().collection("invoices")
        val paymentsCol = userDoc().collection("payments")
        val customersCol = userDoc().collection("customers")
        val trashCol = userDoc().collection("trash")
        val auditCol = userDoc().collection("auditLog")
        val now = Timestamp.now()

        val batchActions = mutableListOf<(WriteBatch) -> Unit>()
        var mergedCount = 0

        for (dup in validDuplicates) {
            // (a) query invoices whereEqualTo("customerId", dup.id) and whereEqualTo("customerSnapshot.id", dup.id)
            val invByCustId = invoicesCol.whereEqualTo("customerId", dup.id).get().await()
            val invBySnapId = invoicesCol.whereEqualTo("customerSnapshot.id", dup.id).get().await()
            val distinctInvoices = (invByCustId.documents + invBySnapId.documents).distinctBy { it.id }

            for (invDoc in distinctInvoices) {
                batchActions.add { batch ->
                    batch.update(
                        invDoc.reference,
                        mapOf(
                            "customerId" to primary.id,
                            "customerSnapshot.id" to primary.id
                        )
                    )
                }
            }

            // (b) query payments whereEqualTo("customerId", dup.id) and set customerId = primary.id
            val payByCustId = paymentsCol.whereEqualTo("customerId", dup.id).get().await()
            for (payDoc in payByCustId.documents) {
                batchActions.add { batch ->
                    batch.update(
                        payDoc.reference,
                        mapOf("customerId" to primary.id)
                    )
                }
            }

            // (c) soft-delete the duplicate exactly like existing deleteCustomer does
            val custRef = customersCol.document(dup.id)
            batchActions.add { batch ->
                batch.update(
                    custRef,
                    mapOf(
                        "isDeleted" to true,
                        "deletedAt" to now
                    )
                )
            }

            val trashRef = trashCol.document("customer_${dup.id}")
            val trashData = mapOf(
                "id" to "customer_${dup.id}",
                "type" to "customer",
                "originalCollection" to "customers",
                "originalId" to dup.id,
                "label" to dup.name,
                "summary" to "${dup.type} - ${dup.phone} (مدمج في ${primary.name})",
                "data" to mapOf(
                    "name" to dup.name,
                    "phone" to dup.phone,
                    "address" to dup.address,
                    "type" to dup.type,
                    "notes" to dup.notes,
                    "openingBalance" to dup.openingBalance,
                    "mergedInto" to primary.id
                ),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            batchActions.add { batch ->
                batch.set(trashRef, trashData)
            }

            val auditRef = auditCol.document()
            val auditData = AuditLogEntry(
                id = auditRef.id,
                actionType = "CUSTOMER_MERGE",
                description = "دمج العميل (${dup.name}) في العميل الأساسي (${primary.name}) ونقل فواتيره (${distinctInvoices.size}) ومدفوعاته (${payByCustId.size()})",
                relatedType = "customer",
                relatedId = dup.id,
                relatedLabel = dup.name,
                userEmail = currentUserEmail,
                createdAt = now
            )
            batchActions.add { batch ->
                batch.set(auditRef, auditData)
            }

            mergedCount++
        }

        // Execute batch actions in chunks of at most 400 operations
        batchActions.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { action -> action(batch) }
            batch.commit().await()
        }

        return mergedCount
    }

    // ---------------- Trash ("سلة المهملات") ----------------
    fun getTrashFlow(): Flow<List<TrashItem>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("trash")
            .orderBy("deletedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(TrashItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun restoreTrashItem(item: TrashItem) {
        if (item.type != "customer" &&
            item.type != "raw_material" &&
            item.type != "supplier" &&
            item.type != "product" &&
            item.type != "incoming_voucher" &&
            item.type != "outgoing_voucher" &&
            item.type != "raw_incoming" &&
            item.type != "stock_movement" &&
            item.type != "experiment" &&
            item.type != "invoice" &&
            item.type != "visit"
        ) {
            throw IllegalStateException("هذا النوع غير مدعوم بعد")
        }

        if (item.type == "customer") {
            val custRef = userDoc().collection("customers").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "customer_${item.originalId}" })

            firestore.runTransaction { tx ->
                // ALL tx.get calls FIRST
                val custSnap = tx.get(custRef)
                val trashSnap = tx.get(trashRef)

                // Then WRITES
                if (custSnap.exists()) {
                    tx.update(custRef, "isDeleted", false, "deletedAt", null)
                } else {
                    val now = Timestamp.now()
                    val restoredCustomer = mapOf(
                        "id" to item.originalId,
                        "name" to (item.data["name"] as? String ?: item.label),
                        "phone" to (item.data["phone"] as? String ?: ""),
                        "address" to (item.data["address"] as? String ?: ""),
                        "type" to (item.data["type"] as? String ?: "عميل"),
                        "notes" to (item.data["notes"] as? String ?: ""),
                        "openingBalance" to ((item.data["openingBalance"] as? Number)?.toDouble() ?: 0.0),
                        "isDeleted" to false,
                        "deletedAt" to null,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                    tx.set(custRef, restoredCustomer)
                }
                tx.delete(trashRef)
                null
            }.await()

            logAudit(
                actionType = "TRASH_RESTORE",
                description = "استعادة العميل من سلة المهملات: ${item.label}",
                relatedType = "customer",
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "product") {
            val prodRef = userDoc().collection("products").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "product_${item.originalId}" })
            val now = Timestamp.now()

            firestore.runTransaction { tx ->
                // ALL tx.get calls FIRST
                val prodSnap = tx.get(prodRef)
                if (!prodSnap.exists()) {
                    throw IllegalStateException("الصنف غير موجود")
                }

                // WRITES
                tx.update(prodRef, mapOf("isDeleted" to false, "updatedAt" to now))
                tx.delete(trashRef)
                null
            }.await()

            logAudit(
                actionType = "TRASH_RESTORE",
                description = "استعادة الصنف من سلة المهملات: ${item.label}",
                relatedType = "product",
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "incoming_voucher") {
            val origRef = userDoc().collection("incomingVouchers").document(item.originalId)
            val settingsRef = userDoc().collection("settings").document("current")
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "incoming_voucher_${item.originalId}" })
            val auditRef = userDoc().collection("auditLog").document()
            val now = Timestamp.now()

            val rawLines = (item.data["lines"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            val voucherNum = (item.data["number"] as? String)?.takeIf { it.isNotBlank() }
                ?: (item.data["internalNumber"] as? String)?.takeIf { it.isNotBlank() }
                ?: item.originalId
            val voucherDate = item.data["date"] as? String ?: AgroFormatter.currentDateString()
            val voucherSource = (item.data["source"] as? String)?.ifBlank { "من المصنع" } ?: "من المصنع"
            val voucherNotes = item.data["notes"] as? String ?: ""

            firestore.runTransaction { tx ->
                // --- ALL tx.get(...) FIRST ---
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("الفاتورة موجودة بالفعل")
                }
                tx.get(settingsRef)

                val prodSnaps = mutableMapOf<String, DocumentSnapshot>()
                for (lineMap in rawLines) {
                    val productId = lineMap["productId"] as? String ?: ""
                    val productName = lineMap["productName"] as? String ?: ""
                    if (productId.isNotBlank() && !prodSnaps.containsKey(productId)) {
                        val pRef = userDoc().collection("products").document(productId)
                        val pSnap = tx.get(pRef)
                        if (!pSnap.exists()) {
                            throw IllegalStateException("الصنف $productName غير موجود")
                        }
                        prodSnaps[productId] = pSnap
                    }
                }

                // Compute stock changes per line
                val runningQty = mutableMapOf<String, Double>()
                val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
                val movementSpecs = mutableListOf<StockMovement>()

                for (lineMap in rawLines) {
                    val productId = lineMap["productId"] as? String ?: ""
                    val lineProductName = lineMap["productName"] as? String ?: ""
                    val lineSizeUnit = lineMap["sizeUnit"] as? String ?: ""
                    val lineNotes = lineMap["notes"] as? String ?: ""
                    val qty = (lineMap["quantity"] as? Number)?.toDouble() ?: 0.0

                    val pSnap = prodSnaps[productId]
                        ?: throw IllegalStateException("الصنف $lineProductName غير موجود")
                    val prod = pSnap.toObject(ProductVariant::class.java)
                    val qtyBefore = runningQty[productId] ?: (pSnap.getDouble("quantity") ?: 0.0)
                    val qtyAfter = AgroFormatter.roundTo2(qtyBefore + qty)
                    runningQty[productId] = qtyAfter
                    finalProductQuantities[pSnap.reference] = qtyAfter

                    val movRef = userDoc().collection("stockMovements").document()
                    movementSpecs.add(
                        StockMovement(
                            id = movRef.id,
                            type = "incoming",
                            productId = productId,
                            productName = prod?.name?.ifBlank { lineProductName } ?: lineProductName,
                            sizeLabel = prod?.sizeLabel()?.ifBlank { lineSizeUnit } ?: lineSizeUnit,
                            quantityChange = qty,
                            quantityBefore = qtyBefore,
                            quantityAfter = qtyAfter,
                            date = voucherDate,
                            party = voucherSource,
                            notes = buildString {
                                append("وارد بفاتورة ($voucherNum)")
                                if (voucherSource.isNotBlank()) append(" - المصدر: $voucherSource")
                                if (lineNotes.isNotBlank()) append(" - $lineNotes")
                                if (voucherNotes.isNotBlank()) append(" - $voucherNotes")
                                append(" - تم الاسترجاع")
                            },
                            relatedVoucherId = voucherNum,
                            createdAt = now
                        )
                    )
                }

                // --- ALL WRITES AFTER READS ---
                for ((pRef, finalQty) in finalProductQuantities) {
                    tx.update(pRef, "quantity", finalQty, "updatedAt", now)
                }

                val restoredData = item.data.toMutableMap()
                restoredData["id"] = item.originalId
                tx.set(origRef, restoredData)

                for (mov in movementSpecs) {
                    tx.set(userDoc().collection("stockMovements").document(mov.id), mov)
                }

                tx.delete(trashRef)

                tx.set(
                    auditRef,
                    AuditLogEntry(
                        id = auditRef.id,
                        actionType = "TRASH_RESTORE",
                        description = "استعادة فاتورة الوارد من سلة المهملات: ${item.label}",
                        relatedType = "incomingVoucher",
                        relatedId = item.originalId,
                        relatedLabel = voucherNum,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                )
                null
            }.await()
        } else if (item.type == "outgoing_voucher") {
            val origRef = userDoc().collection("outgoingVouchers").document(item.originalId)
            val settingsRef = userDoc().collection("settings").document("current")
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "outgoing_voucher_${item.originalId}" })
            val auditRef = userDoc().collection("auditLog").document()
            val now = Timestamp.now()

            val rawItems = (item.data["items"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            val voucherNum = (item.data["internalNumber"] as? String)?.takeIf { it.isNotBlank() }
                ?: (item.data["number"] as? String)?.takeIf { it.isNotBlank() }
                ?: item.originalId
            val voucherDate = item.data["date"] as? String ?: AgroFormatter.currentDateString()
            val officer = item.data["officerInCharge"] as? String ?: ""
            val destReason = item.data["destinationReason"] as? String ?: ""
            val voucherNotes = item.data["notes"] as? String ?: ""

            firestore.runTransaction { tx ->
                // --- ALL tx.get(...) FIRST ---
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("الفاتورة موجودة بالفعل")
                }
                val settingsSnap = tx.get(settingsRef)
                val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false

                val prodSnaps = mutableMapOf<String, DocumentSnapshot>()
                for (itemMap in rawItems) {
                    val productId = itemMap["productId"] as? String ?: ""
                    val productName = itemMap["productName"] as? String ?: ""
                    if (productId.isNotBlank() && !prodSnaps.containsKey(productId)) {
                        val pRef = userDoc().collection("products").document(productId)
                        val pSnap = tx.get(pRef)
                        if (!pSnap.exists()) {
                            throw IllegalStateException("الصنف $productName غير موجود")
                        }
                        prodSnaps[productId] = pSnap
                    }
                }

                // Validate & compute stock changes
                val runningQty = mutableMapOf<String, Double>()
                val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
                val movementSpecs = mutableListOf<StockMovement>()

                for (itemMap in rawItems) {
                    val productId = itemMap["productId"] as? String ?: ""
                    val itemProductName = itemMap["productName"] as? String ?: ""
                    val itemSizeLabel = itemMap["sizeLabel"] as? String ?: ""
                    val qtyNote = itemMap["quantityNote"] as? String ?: ""
                    val itemNotes = itemMap["notes"] as? String ?: ""
                    val qty = (itemMap["quantity"] as? Number)?.toDouble() ?: 0.0

                    val pSnap = prodSnaps[productId]
                        ?: throw IllegalStateException("الصنف $itemProductName غير موجود")
                    val prod = pSnap.toObject(ProductVariant::class.java)
                    val qtyBefore = runningQty[productId] ?: (pSnap.getDouble("quantity") ?: 0.0)
                    val qtyAfter = AgroFormatter.roundTo2(qtyBefore - qty)
                    val resolvedName = prod?.name?.ifBlank { itemProductName } ?: itemProductName
                    if (qtyAfter < 0.0 && !allowNegative) {
                        throw IllegalStateException("لا يمكن الاسترجاع لأن رصيد الصنف $resolvedName غير كافٍ")
                    }
                    runningQty[productId] = qtyAfter
                    finalProductQuantities[pSnap.reference] = qtyAfter

                    val movRef = userDoc().collection("stockMovements").document()
                    movementSpecs.add(
                        StockMovement(
                            id = movRef.id,
                            type = "outgoing",
                            productId = productId,
                            productName = resolvedName,
                            sizeLabel = prod?.sizeLabel()?.ifBlank { itemSizeLabel } ?: itemSizeLabel,
                            quantityChange = -qty,
                            quantityBefore = qtyBefore,
                            quantityAfter = qtyAfter,
                            date = voucherDate,
                            party = destReason.ifBlank { officer },
                            notes = buildString {
                                append("صادر بإذن ($voucherNum) - المسؤول: $officer")
                                if (qtyNote.isNotBlank()) append(" - ملاحظة الكمية: $qtyNote")
                                if (itemNotes.isNotBlank()) append(" - $itemNotes")
                                if (voucherNotes.isNotBlank()) append(" - $voucherNotes")
                                append(" - تم الاسترجاع")
                            },
                            relatedVoucherId = voucherNum,
                            createdAt = now
                        )
                    )
                }

                // --- ALL WRITES AFTER READS ---
                for ((pRef, finalQty) in finalProductQuantities) {
                    tx.update(pRef, "quantity", finalQty, "updatedAt", now)
                }

                val restoredData = item.data.toMutableMap()
                restoredData["id"] = item.originalId
                tx.set(origRef, restoredData)

                for (mov in movementSpecs) {
                    tx.set(userDoc().collection("stockMovements").document(mov.id), mov)
                }

                tx.delete(trashRef)

                tx.set(
                    auditRef,
                    AuditLogEntry(
                        id = auditRef.id,
                        actionType = "TRASH_RESTORE",
                        description = "استعادة إذن الصرف من سلة المهملات: ${item.label}",
                        relatedType = "outgoingVoucher",
                        relatedId = item.originalId,
                        relatedLabel = voucherNum,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                )
                null
            }.await()
        } else if (item.type == "raw_incoming") {
            val origRef = userDoc().collection("rawIncoming").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "raw_incoming_${item.originalId}" })
            val auditRef = userDoc().collection("auditLog").document()
            val now = Timestamp.now()

            firestore.runTransaction { tx ->
                // ALL tx.get(...) FIRST
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("السجل موجود بالفعل")
                }

                // WRITES
                val restoredData = item.data.toMutableMap().apply {
                    this["id"] = item.originalId
                }
                tx.set(origRef, restoredData)
                tx.delete(trashRef)
                tx.set(
                    auditRef,
                    AuditLogEntry(
                        id = auditRef.id,
                        actionType = "TRASH_RESTORE",
                        description = "استعادة سجل وارد مادة خام من سلة المهملات: ${item.label}",
                        relatedType = "rawIncoming",
                        relatedId = item.originalId,
                        relatedLabel = item.label,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                )
                null
            }.await()
        } else if (item.type == "stock_movement") {
            val origRef = userDoc().collection("stockMovements").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "stock_movement_${item.originalId}" })
            val settingsRef = userDoc().collection("settings").document("current")
            val auditRef = userDoc().collection("auditLog").document()
            val now = Timestamp.now()

            val productId = item.data["productId"] as? String ?: ""
            if (productId.isBlank()) {
                throw IllegalStateException("الصنف غير موجود")
            }
            val prodRef = userDoc().collection("products").document(productId)
            val quantityChange = (item.data["quantityChange"] as? Number)?.toDouble() ?: 0.0

            firestore.runTransaction { tx ->
                // ALL tx.get(...) FIRST
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("الحركة موجودة بالفعل")
                }
                val prodSnap = tx.get(prodRef)
                if (!prodSnap.exists()) {
                    throw IllegalStateException("الصنف غير موجود")
                }
                val settingsSnap = tx.get(settingsRef)
                val allowNegativeStock = settingsSnap.getBoolean("allowNegativeStock") ?: false

                val currentQty = prodSnap.getDouble("quantity") ?: 0.0
                val newQty = AgroFormatter.roundTo2(currentQty + quantityChange)
                if (newQty < 0.0 && !allowNegativeStock) {
                    throw IllegalStateException("لا يمكن الاسترجاع لأن رصيد الصنف غير كافٍ")
                }

                // WRITES
                tx.update(prodRef, "quantity", newQty, "updatedAt", now)
                val restoredData = item.data.toMutableMap().apply {
                    this["id"] = item.originalId
                    this["quantityBefore"] = currentQty
                    this["quantityAfter"] = newQty
                }
                tx.set(origRef, restoredData)
                tx.delete(trashRef)
                tx.set(
                    auditRef,
                    AuditLogEntry(
                        id = auditRef.id,
                        actionType = "TRASH_RESTORE",
                        description = "استعادة حركة المخزن من سلة المهملات: ${item.label}",
                        relatedType = "stockMovement",
                        relatedId = item.originalId,
                        relatedLabel = item.label,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                )
                null
            }.await()
        } else if (item.type == "experiment") {
            val origRef = userDoc().collection("experiments").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "experiment_${item.originalId}" })
            val settingsRef = userDoc().collection("settings").document("current")
            val auditRef = userDoc().collection("auditLog").document()
            val now = Timestamp.now()

            val source = item.data["source"] as? String ?: ""
            val isWarehouse = source == "من المخزن" || source == "warehouse"
            val rawSamples = (item.data["samples"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            val internalNum = item.data["internalNumber"] as? String ?: ""
            val expType = item.data["type"] as? String ?: ""
            val ownerName = item.data["ownerName"] as? String ?: ""
            val expDate = item.data["date"] as? String ?: AgroFormatter.currentDateString()

            firestore.runTransaction { tx ->
                // --- ALL tx.get(...) FIRST ---
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("التجربة موجودة بالفعل")
                }

                val settingsSnap = tx.get(settingsRef)
                val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false

                val prodSnaps = mutableMapOf<String, DocumentSnapshot>()
                if (isWarehouse) {
                    for (sampleMap in rawSamples) {
                        val productId = sampleMap["productId"] as? String ?: ""
                        val productName = sampleMap["productName"] as? String ?: ""
                        if (productId.isBlank()) {
                            throw IllegalStateException("الصنف $productName غير موجود")
                        }
                        if (!prodSnaps.containsKey(productId)) {
                            val pRef = userDoc().collection("products").document(productId)
                            val pSnap = tx.get(pRef)
                            if (!pSnap.exists()) {
                                throw IllegalStateException("الصنف $productName غير موجود")
                            }
                            prodSnaps[productId] = pSnap
                        }
                    }
                }

                val runningQty = mutableMapOf<String, Double>()
                val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
                val movementSpecs = mutableListOf<StockMovement>()

                if (isWarehouse) {
                    for (sampleMap in rawSamples) {
                        val productId = sampleMap["productId"] as? String ?: ""
                        val sampleName = sampleMap["productName"] as? String ?: ""
                        val sampleSizeLabel = sampleMap["sizeLabel"] as? String ?: ""
                        val qty = (sampleMap["quantity"] as? Number)?.toDouble() ?: 0.0

                        val pSnap = prodSnaps[productId]
                            ?: throw IllegalStateException("الصنف $sampleName غير موجود")
                        val currentQty = runningQty[productId] ?: (pSnap.getDouble("quantity") ?: 0.0)
                        val projected = AgroFormatter.roundTo2(currentQty - qty)
                        if (projected < 0.0 && !allowNegative) {
                            throw IllegalStateException("لا يمكن استرجاع التجربة لأن رصيد الصنف $sampleName غير كافٍ")
                        }
                        runningQty[productId] = projected
                        finalProductQuantities[pSnap.reference] = projected

                        val movRef = userDoc().collection("stockMovements").document()
                        movementSpecs.add(
                            StockMovement(
                                id = movRef.id,
                                type = "experiment",
                                productId = productId,
                                productName = sampleName,
                                sizeLabel = sampleSizeLabel,
                                quantityChange = -qty,
                                quantityBefore = currentQty,
                                quantityAfter = projected,
                                date = expDate,
                                party = "تجربة ($internalNum) - $ownerName",
                                notes = "صرف عينات لتجربة: $internalNum ($expType) - تم الاسترجاع",
                                relatedExperimentId = item.originalId,
                                createdAt = now
                            )
                        )
                    }
                }

                // --- ALL WRITES AFTER READS ---
                for ((pRef, finalQty) in finalProductQuantities) {
                    tx.update(pRef, "quantity", finalQty, "updatedAt", now)
                }
                for (mov in movementSpecs) {
                    tx.set(userDoc().collection("stockMovements").document(mov.id), mov)
                }

                val restoredData = item.data.toMutableMap().apply {
                    this["id"] = item.originalId
                }
                tx.set(origRef, restoredData)
                tx.delete(trashRef)
                tx.set(
                    auditRef,
                    AuditLogEntry(
                        id = auditRef.id,
                        actionType = "TRASH_RESTORE",
                        description = "استعادة التجربة من سلة المهملات: ${item.label}",
                        relatedType = "experiment",
                        relatedId = item.originalId,
                        relatedLabel = internalNum.ifBlank { item.label },
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                )
                null
            }.await()
        } else if (item.type == "invoice") {
            val origRef = userDoc().collection("invoices").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "invoice_${item.originalId}" })
            val auditRef = userDoc().collection("auditLog").document()
            val settingsRef = userDoc().collection("settings").document("current")
            val now = Timestamp.now()

            // Payments that belong to the restored invoice, read before the transaction.
            val invoicePayments = userDoc().collection("payments")
                .whereEqualTo("invoiceId", item.originalId)
                .get()
                .await()

            firestore.runTransaction { tx ->
                // ALL tx.get(...) FIRST
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("الفاتورة موجودة بالفعل")
                }
                val settingsSnap = tx.get(settingsRef)

                // A restored invoice takes the next number: the one it carried when it
                // was trashed may already belong to another invoice after the renumbering.
                val currentCounter = settingsSnap.getLong("invoiceCounter") ?: 0L
                val sequentialNumbering = settingsSnap.getBoolean("sequentialInvoiceNumbers") ?: false
                val newSequence = currentCounter + 1L
                val newNumber = AgroInvoiceNumbering.forCounter(newSequence, sequentialNumbering)

                // WRITES
                val restoredData = item.data.toMutableMap().apply {
                    this["id"] = item.originalId
                    this["internalNumber"] = newNumber
                    this["invoiceSequence"] = newSequence
                }
                tx.set(origRef, restoredData)
                tx.delete(trashRef)
                tx.update(settingsRef, "invoiceCounter", newSequence)
                invoicePayments.documents.forEach { payDoc ->
                    tx.update(payDoc.reference, "invoiceInternalNumberSnapshot", newNumber)
                }
                tx.set(
                    auditRef,
                    AuditLogEntry(
                        id = auditRef.id,
                        actionType = "TRASH_RESTORE",
                        description = "استعادة الفاتورة الملغاة من سلة المهملات برقم جديد ($newNumber): ${item.label}",
                        relatedType = "invoice",
                        relatedId = item.originalId,
                        relatedLabel = newNumber,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                )
                null
            }.await()
        } else if (item.type == "visit") {
            val origRef = userDoc().collection("visits").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "visit_${item.originalId}" })
            val auditRef = userDoc().collection("auditLog").document()
            val now = Timestamp.now()

            firestore.runTransaction { tx ->
                // ALL tx.get(...) FIRST
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("الزيارة موجودة بالفعل")
                }

                // WRITES
                val restoredData = item.data.toMutableMap().apply {
                    this["id"] = item.originalId
                }
                tx.set(origRef, restoredData)
                tx.delete(trashRef)
                tx.set(
                    auditRef,
                    AuditLogEntry(
                        id = auditRef.id,
                        actionType = "TRASH_RESTORE",
                        description = "استعادة الزيارة من سلة المهملات: ${item.label}",
                        relatedType = "visit",
                        relatedId = item.originalId,
                        relatedLabel = item.label,
                        userEmail = currentUserEmail,
                        createdAt = now
                    )
                )
                null
            }.await()
        } else {
            val collectionName = if (item.type == "raw_material") "rawMaterials" else "suppliers"
            val origRef = userDoc().collection(collectionName).document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "${item.type}_${item.originalId}" })

            firestore.runTransaction { tx ->
                // ALL tx.get calls FIRST
                val origSnap = tx.get(origRef)
                if (origSnap.exists()) {
                    throw IllegalStateException("يوجد عنصر بنفس المعرف بالفعل")
                }

                // WRITES
                tx.set(origRef, item.data)
                tx.delete(trashRef)
                null
            }.await()

            val labelType = if (item.type == "raw_material") "المادة الخام" else "المورد"
            val relType = if (item.type == "raw_material") "rawMaterial" else "supplier"
            logAudit(
                actionType = "TRASH_RESTORE",
                description = "استعادة $labelType من سلة المهملات: ${item.label}",
                relatedType = relType,
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        }
    }

    suspend fun permanentDeleteTrashItem(item: TrashItem) {
        if (item.type != "customer" &&
            item.type != "raw_material" &&
            item.type != "supplier" &&
            item.type != "product" &&
            item.type != "incoming_voucher" &&
            item.type != "outgoing_voucher" &&
            item.type != "raw_incoming" &&
            item.type != "stock_movement" &&
            item.type != "experiment" &&
            item.type != "invoice" &&
            item.type != "visit"
        ) {
            throw IllegalStateException("هذا النوع غير مدعوم بعد")
        }

        if (item.type == "customer") {
            val custRef = userDoc().collection("customers").document(item.originalId)
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "customer_${item.originalId}" })

            val batch = firestore.batch()
            batch.delete(custRef)
            batch.delete(trashRef)
            batch.commit().await()

            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي للعميل من سلة المهملات: ${item.label}",
                relatedType = "customer",
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "product") {
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "product_${item.originalId}" })
            trashRef.delete().await()

            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي للصنف من سلة المهملات: ${item.label}",
                relatedType = "product",
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "incoming_voucher" || item.type == "outgoing_voucher") {
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "${item.type}_${item.originalId}" })
            trashRef.delete().await()

            val labelType = if (item.type == "incoming_voucher") "فاتورة الوارد" else "إذن الصرف"
            val relType = if (item.type == "incoming_voucher") "incomingVoucher" else "outgoingVoucher"
            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي لـ $labelType من سلة المهملات: ${item.label}",
                relatedType = relType,
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "raw_incoming" || item.type == "stock_movement") {
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "${item.type}_${item.originalId}" })
            trashRef.delete().await()

            val labelType = if (item.type == "raw_incoming") "وارد المادة الخام" else "حركة المخزن"
            val relType = if (item.type == "raw_incoming") "rawIncoming" else "stockMovement"
            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي لـ $labelType من سلة المهملات: ${item.label}",
                relatedType = relType,
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "experiment") {
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "experiment_${item.originalId}" })
            trashRef.delete().await()

            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي للتجربة من سلة المهملات: ${item.label}",
                relatedType = "experiment",
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "invoice") {
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "invoice_${item.originalId}" })
            trashRef.delete().await()

            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي للفاتورة الملغاة من سلة المهملات: ${item.label}",
                relatedType = "invoice",
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else if (item.type == "visit") {
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "visit_${item.originalId}" })
            trashRef.delete().await()

            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي للزيارة من سلة المهملات: ${item.label}",
                relatedType = "visit",
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        } else {
            val trashRef = userDoc().collection("trash").document(item.id.ifBlank { "${item.type}_${item.originalId}" })
            trashRef.delete().await()

            val labelType = if (item.type == "raw_material") "المادة الخام" else "المورد"
            val relType = if (item.type == "raw_material") "rawMaterial" else "supplier"
            logAudit(
                actionType = "TRASH_DELETE_PERMANENT",
                description = "حذف نهائي لـ $labelType من سلة المهملات: ${item.label}",
                relatedType = relType,
                relatedId = item.originalId,
                relatedLabel = item.label
            )
        }
    }

    suspend fun emptyTrash() {
        val trashSnap = userDoc().collection("trash").get().await()
        val trashItems = trashSnap.documents.mapNotNull { doc ->
            doc.toObject(TrashItem::class.java)?.copy(id = doc.id)
        }.filter {
            it.type in listOf(
                "customer",
                "raw_material",
                "supplier",
                "product",
                "incoming_voucher",
                "outgoing_voucher",
                "raw_incoming",
                "stock_movement",
                "experiment",
                "invoice",
                "visit"
            )
        }

        if (trashItems.isNotEmpty()) {
            val actions = mutableListOf<(WriteBatch) -> Unit>()
            for (item in trashItems) {
                val trashRef = userDoc().collection("trash").document(item.id)
                if (item.type == "customer") {
                    val custRef = userDoc().collection("customers").document(item.originalId)
                    actions.add { batch -> batch.delete(custRef) }
                    actions.add { batch -> batch.delete(trashRef) }
                } else {
                    actions.add { batch -> batch.delete(trashRef) }
                }
            }

            actions.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                for (action in chunk) {
                    action(batch)
                }
                batch.commit().await()
            }

            logAudit(
                actionType = "TRASH_EMPTY",
                description = "إفراغ سلة المهملات: حذف ${trashItems.size} سجل نهائياً",
                relatedType = "trash",
                relatedId = "all_supported",
                relatedLabel = "سلة المهملات"
            )
        }
    }

    /**
     * Creates an independent payment record in a Firestore transaction:
     * - amount > 0
     * - invoiceId is optional (null/empty for general payment on account, or specific invoiceId)
     * - Never modifies any invoice document!
     * - Audit log entry included in the transaction.
     */
    suspend fun recordCustomerPayment(
        customerId: String,
        amount: Double,
        date: String,
        methodNote: String,
        notes: String,
        invoiceId: String? = null,
        method: String = "كاش",
        allocationMode: String = ""
    ): PaymentRecord {
        require(amount > 0) { "يجب أن تكون قيمة الدفعة أكبر من صفر" }
        val roundedAmount = AgroFormatter.roundTo2(amount)

        val custRef = userDoc().collection("customers").document(customerId)
        val payRef = userDoc().collection("payments").document()
        val auditRef = userDoc().collection("auditLog").document()

        val normalizedMode = allocationMode.trim().lowercase()
        val cleanInvId = when (normalizedMode) {
            "opening_balance", "total_account" -> ""
            "invoice" -> {
                val id = invoiceId?.trim() ?: ""
                require(id.isNotEmpty()) { "يرجى اختيار فاتورة محددة" }
                id
            }
            else -> invoiceId?.trim() ?: ""
        }

        val resultPayment = firestore.runTransaction { tx ->
            val custSnap = tx.get(custRef)
            val customerName = if (custSnap.exists()) {
                custSnap.getString("name") ?: ""
            } else ""

            var invNumberSnapshot = ""
            if (cleanInvId.isNotEmpty()) {
                val invRef = userDoc().collection("invoices").document(cleanInvId)
                val invSnap = tx.get(invRef)
                if (invSnap.exists()) {
                    invNumberSnapshot = invSnap.getString("internalNumber") ?: ""
                }
            }

            val now = Timestamp.now()
            val payment = PaymentRecord(
                id = payRef.id,
                customerId = customerId,
                customerNameSnapshot = customerName,
                invoiceId = cleanInvId,
                invoiceInternalNumberSnapshot = invNumberSnapshot,
                amount = roundedAmount,
                date = date,
                paymentDate = date,
                method = normalizePaymentMethod(method, methodNote),
                methodNote = methodNote,
                notes = notes,
                kind = if (cleanInvId.isEmpty()) "account" else "later",
                allocationMode = normalizedMode,
                voided = false,
                createdAt = now
            )
            tx.set(payRef, payment)

            val auditDesc = when {
                cleanInvId.isNotEmpty() ->
                    "تسجيل دفعة بقيمة ${AgroFormatter.formatMoney(roundedAmount)} جنيه للفاتورة ($invNumberSnapshot) لحساب ($customerName)."
                normalizedMode == "opening_balance" ->
                    "تسجيل دفعة خصم من المديونية السابقة بقيمة ${AgroFormatter.formatMoney(roundedAmount)} جنيه لحساب ($customerName)."
                normalizedMode == "total_account" ->
                    "تسجيل دفعة خصم من إجمالي الحساب بقيمة ${AgroFormatter.formatMoney(roundedAmount)} جنيه لحساب ($customerName)."
                else ->
                    "تسجيل دفعة على الحساب بقيمة ${AgroFormatter.formatMoney(roundedAmount)} جنيه لحساب ($customerName)."
            }

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "PAYMENT_ADD",
                description = auditDesc,
                relatedType = "payment",
                relatedId = payRef.id,
                relatedLabel = if (invNumberSnapshot.isNotEmpty()) invNumberSnapshot else customerName,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            payment
        }.await()

        return resultPayment
    }

    suspend fun recordPaymentSplit(
        customerId: String,
        parts: List<PaymentSplitPart>,
        date: String,
        method: String,
        methodNote: String,
        notes: String
    ): List<PaymentRecord> {
        require(parts.isNotEmpty()) { "يجب أن تكون قيمة الدفعة أكبر من صفر" }
        parts.forEach { part ->
            require(part.amount > 0.0) { "يجب أن تكون قيمة الدفعة أكبر من صفر" }
        }

        val custRef = userDoc().collection("customers").document(customerId)
        val auditRef = userDoc().collection("auditLog").document()

        return firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val custSnap = tx.get(custRef)
            val customerName = if (custSnap.exists()) (custSnap.getString("name") ?: "") else ""
            val customerPhone = if (custSnap.exists()) (custSnap.getString("phone") ?: "") else ""
            val customerAddress = if (custSnap.exists()) (custSnap.getString("address") ?: "") else ""
            val customerType = if (custSnap.exists()) (custSnap.getString("type") ?: "") else ""

            val distinctInvoiceIds = parts
                .mapNotNull { it.invoiceId?.trim()?.takeIf { id -> id.isNotEmpty() } }
                .distinct()

            val invoiceDataMap = mutableMapOf<String, Pair<DocumentReference, Invoice>>()
            for (invId in distinctInvoiceIds) {
                val invRef = userDoc().collection("invoices").document(invId)
                val invSnap = tx.get(invRef)
                if (!invSnap.exists()) {
                    throw IllegalStateException("الفاتورة غير موجودة")
                }
                val invoice = invSnap.toObject(Invoice::class.java)!!.copy(id = invSnap.id)
                if (invoice.status == "cancelled") {
                    throw IllegalStateException("لا يمكن تسجيل دفعة على فاتورة ملغاة")
                }
                invoiceDataMap[invId] = invRef to invoice
            }

            val sumByInvoice = parts
                .filter { !it.invoiceId.isNullOrBlank() }
                .groupBy { it.invoiceId!!.trim() }
                .mapValues { (_, list) ->
                    AgroFormatter.roundTo2(list.sumOf { AgroFormatter.roundTo2(it.amount) })
                }

            for ((invId, partSum) in sumByInvoice) {
                val invoice = invoiceDataMap[invId]!!.second
                if (invoice.paidAmount + partSum > invoice.total + 0.01) {
                    throw IllegalStateException("قيمة الدفعة أكبر من المتبقي على الفاتورة")
                }
            }

            // --- WRITES ---
            val now = Timestamp.now()
            val normalizedMethod = normalizePaymentMethod(method, methodNote)
            val createdPayments = mutableListOf<PaymentRecord>()

            for (part in parts) {
                val payRef = userDoc().collection("payments").document()
                val cleanInvId = part.invoiceId?.trim() ?: ""
                val roundedPartAmount = AgroFormatter.roundTo2(part.amount)
                val invNumberSnapshot = if (cleanInvId.isNotEmpty()) {
                    invoiceDataMap[cleanInvId]?.second?.internalNumber ?: ""
                } else {
                    ""
                }

                val payment = PaymentRecord(
                    id = payRef.id,
                    customerId = customerId,
                    customerNameSnapshot = customerName,
                    customerPhoneSnapshot = customerPhone,
                    customerAddressSnapshot = customerAddress,
                    customerTypeSnapshot = customerType,
                    invoiceId = cleanInvId,
                    invoiceInternalNumberSnapshot = invNumberSnapshot,
                    amount = roundedPartAmount,
                    date = date,
                    paymentDate = date,
                    method = normalizedMethod,
                    methodNote = methodNote,
                    notes = notes,
                    kind = if (cleanInvId.isEmpty()) "account" else "later",
                    voided = false,
                    createdAt = now
                )
                tx.set(payRef, payment)
                createdPayments.add(payment)
            }

            for ((invId, partSum) in sumByInvoice) {
                val (invRef, invoice) = invoiceDataMap[invId]!!
                val newPaid = AgroFormatter.roundTo2(invoice.paidAmount + partSum)
                val newRemaining = AgroFormatter.roundTo2(maxOf(0.0, invoice.total - newPaid))
                tx.update(invRef, "paidAmount", newPaid, "remaining", newRemaining, "updatedAt", now)
            }

            val totalAmount = AgroFormatter.roundTo2(parts.sumOf { AgroFormatter.roundTo2(it.amount) })
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "CUSTOMER_PAYMENT_SPLIT",
                description = "تسجيل دفعة بقيمة ${AgroFormatter.formatMoney(totalAmount)} جنيه للعميل ($customerName) موزعة على ${parts.size} بنود.",
                relatedType = "payment",
                relatedId = createdPayments.firstOrNull()?.id ?: customerId,
                relatedLabel = customerName,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            createdPayments
        }.await()
    }

    // ---------------- Invoices & Sales (Transactions) ----------------
    fun getInvoicesFlow(): Flow<List<Invoice>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("invoices")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Invoice::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun getPaymentsFlow(): Flow<List<PaymentRecord>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("payments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(PaymentRecord::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun getRefundsFlow(): Flow<List<RefundRecord>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("refunds")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(RefundRecord::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun getSalesReturnsFlow(): Flow<List<SalesReturn>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("returns")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(SalesReturn::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getReturnsForInvoice(invoiceId: String): List<SalesReturn> {
        if (currentUserId == null || invoiceId.isBlank()) return emptyList()
        val snap = userDoc().collection("returns")
            .whereEqualTo("invoiceId", invoiceId.trim())
            .get()
            .await()
        return snap.documents.mapNotNull { doc ->
            doc.toObject(SalesReturn::class.java)?.copy(id = doc.id)
        }.sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    suspend fun getReturnsForCustomer(customerId: String): List<SalesReturn> {
        if (currentUserId == null || customerId.isBlank()) return emptyList()
        val snap = userDoc().collection("returns")
            .whereEqualTo("customerId", customerId.trim())
            .get()
            .await()
        return snap.documents.mapNotNull { doc ->
            doc.toObject(SalesReturn::class.java)?.copy(id = doc.id)
        }.sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    /**
     * Create Invoice inside a single Firestore runTransaction:
     * - Sequential internalNumber generation using settings.invoiceCounter
     *   (AC-1, AC-2, ... once settings.sequentialInvoiceNumbers is true,
     *    legacy INV-0001 before that). Format lives in AgroInvoiceNumbering.
     * - Stock check & deduction if source == "warehouse"
     * - Save invoice with customer snapshot
     * - Create initial payment record if paid > 0
     * - Record stockMovements (type sale) per line if warehouse
     * - Log audit entry
     */
    suspend fun createInvoice(
        saleType: String, // "customer" | "farmer"
        source: String, // "warehouse" | "factory"
        date: String,
        customer: Customer,
        items: List<InvoiceLineItem>,
        paymentMethod: String, // "cash" | "credit" | "advance"
        advancePaid: Double,
        notes: String,
        paymentMethodType: String = "كاش"
    ): String {
        require(items.isNotEmpty()) { "يجب أن تحتوي الفاتورة على صنف واحد على الأقل" }

        val settingsRef = userDoc().collection("settings").document("current")
        val invoicesCol = userDoc().collection("invoices")
        val invoiceRef = invoicesCol.document()
        val invoiceId = invoiceRef.id

        // Calculate totals
        var totalAmount = 0.0
        val sanitizedItems = items.map { item ->
            val lineTotal = AgroFormatter.roundTo2(item.quantity * item.unitPrice)
            totalAmount += lineTotal
            item.copy(
                quantity = AgroFormatter.roundTo2(item.quantity),
                unitPrice = AgroFormatter.roundTo2(item.unitPrice),
                lineTotal = lineTotal
            )
        }
        totalAmount = AgroFormatter.roundTo2(totalAmount)

        val paid = when (paymentMethod) {
            "cash" -> totalAmount
            "credit" -> 0.0
            "advance" -> AgroFormatter.roundTo2(advancePaid)
            else -> 0.0
        }

        if (paymentMethod == "advance") {
            if (paid <= 0 || paid >= totalAmount) {
                throw IllegalArgumentException("في حالة الدفع المقدم، يجب أن تكون الدفعة أكبر من صفر وأقل من إجمالي الفاتورة")
            }
        }

        val remaining = AgroFormatter.roundTo2(totalAmount - paid)
        val isWarehouse = source == "warehouse"

        val createdInternalNumber = firestore.runTransaction { tx ->
            // 1. Read Settings for invoice counter and allowNegativeStock
            val settingsSnap = tx.get(settingsRef)
            val currentCounter = settingsSnap.getLong("invoiceCounter") ?: 0L
            val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false
            // Until the renumbering migration has run this stays on the legacy format,
            // so new invoices cannot collide with the numbers the migration writes.
            val sequentialNumbering = settingsSnap.getBoolean("sequentialInvoiceNumbers") ?: false
            val newCounter = currentCounter + 1L
            val internalNum = AgroInvoiceNumbering.forCounter(newCounter, sequentialNumbering)

            // 2. Read products if source is warehouse
            val productSnapshots = if (isWarehouse) {
                sanitizedItems.map { item ->
                    val pRef = userDoc().collection("products").document(item.productId)
                    val pSnap = tx.get(pRef)
                    if (!pSnap.exists()) {
                        throw IllegalStateException("الصنف (${item.productName}) غير موجود في النظام")
                    }
                    val currentQty = pSnap.getDouble("quantity") ?: 0.0
                    val projected = AgroFormatter.roundTo2(currentQty - item.quantity)
                    if (projected < 0 && !allowNegative) {
                        throw IllegalStateException(
                            "الرصيد المتاح من الصنف (${item.productName} - ${item.sizeLabel}) بالمخزن هو ${AgroFormatter.formatQuantity(currentQty)} فقط، والكمية المطلوبة هي ${AgroFormatter.formatQuantity(item.quantity)}. تم إيقاف الحفظ لعدم كفاية المخزون."
                        )
                    }
                    Triple(pRef, pSnap, projected)
                }
            } else {
                emptyList()
            }

            // --- ALL WRITES AFTER READS ---
            // A. Update invoice counter in settings
            tx.update(settingsRef, "invoiceCounter", newCounter)

            // B. Deduct stock and write stock movements if warehouse
            val now = Timestamp.now()
            if (isWarehouse) {
                sanitizedItems.forEachIndexed { index, item ->
                    val (pRef, pSnap, projected) = productSnapshots[index]
                    val qtyBefore = pSnap.getDouble("quantity") ?: 0.0
                    tx.update(pRef, "quantity", projected, "updatedAt", now)

                    val movRef = userDoc().collection("stockMovements").document()
                    val mov = StockMovement(
                        id = movRef.id,
                        type = "sale",
                        productId = item.productId,
                        productName = item.productName,
                        sizeLabel = item.sizeLabel,
                        quantityChange = -item.quantity,
                        quantityBefore = qtyBefore,
                        quantityAfter = projected,
                        date = date,
                        party = "فاتورة بيع ($internalNum) - ${customer.name}",
                        notes = "مبيعات فاتورة: $internalNum",
                        relatedInvoiceId = invoiceId,
                        createdAt = now
                    )
                    tx.set(movRef, mov)
                }
            }

            // C. Create Invoice document
            val invoice = Invoice(
                id = invoiceId,
                internalNumber = internalNum,
                invoiceSequence = newCounter,
                customerId = customer.id,
                customerSnapshot = CustomerSnapshot(
                    id = customer.id,
                    name = customer.name,
                    phone = customer.phone,
                    address = customer.address
                ),
                saleType = saleType,
                source = source,
                date = date,
                items = sanitizedItems,
                total = totalAmount,
                paymentMethod = paymentMethod,
                paidAmount = paid,
                remaining = remaining,
                status = "active",
                notes = notes,
                createdAt = now,
                updatedAt = now
            )
            tx.set(invoiceRef, invoice)

            // D. Create initial payment record if paid > 0
            if (paid > 0) {
                val payRef = userDoc().collection("payments").document()
                val payment = PaymentRecord(
                    id = payRef.id,
                    invoiceId = invoiceId,
                    customerId = customer.id,
                    customerNameSnapshot = customer.name,
                    invoiceInternalNumberSnapshot = internalNum,
                    amount = paid,
                    date = date,
                    method = normalizePaymentMethod(paymentMethodType, null),
                    methodNote = when (paymentMethod) {
                        "cash" -> "سداد نقدي كامل للفاتورة"
                        "advance" -> "دفعة مقدمة عند إصدار الفاتورة"
                        else -> "دفعة أولى"
                    },
                    kind = "initial",
                    voided = false,
                    createdAt = now
                )
                tx.set(payRef, payment)
            }

            // E. Create Audit Log
            val auditRef = userDoc().collection("auditLog").document()
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "INVOICE_CREATE",
                description = "إنشاء فاتورة مبيعات جديدة رقم ($internalNum) للعميل (${customer.name}) بإجمالي ${AgroFormatter.formatMoney(totalAmount)} جنيه ومصدر: ${if (isWarehouse) "المخزن" else "المصنع"}. المدفوع: ${AgroFormatter.formatMoney(paid)} جنيه، المتبقي: ${AgroFormatter.formatMoney(remaining)} جنيه.",
                relatedType = "invoice",
                relatedId = invoiceId,
                relatedLabel = internalNum,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            internalNum
        }.await()

        return createdInternalNumber
    }

    /**
     * Add Later Payment to an active invoice in a transaction:
     * - Validate amount <= remaining
     * - Update invoice.paidAmount and invoice.remaining
     * - Create payment record (kind = "later")
     * - Audit log entry
     */
    suspend fun recordLaterPayment(
        invoiceId: String,
        amount: Double,
        date: String,
        methodNote: String
    ) {
        require(amount > 0) { "يجب أن تكون قيمة الدفعة أكبر من صفر" }
        val roundedAmount = AgroFormatter.roundTo2(amount)

        val invoiceRef = userDoc().collection("invoices").document(invoiceId)
        val payRef = userDoc().collection("payments").document()
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            val snap = tx.get(invoiceRef)
            if (!snap.exists()) throw IllegalStateException("الفاتورة غير موجودة")
            val invoice = snap.toObject(Invoice::class.java)!!

            if (invoice.status == "cancelled") {
                throw IllegalStateException("لا يمكن تسجيل دفعات على فاتورة ملغاة")
            }

            if (roundedAmount > invoice.remaining) {
                throw IllegalStateException("قيمة الدفعة (${AgroFormatter.formatMoney(roundedAmount)}) أكبر من المبلغ المتبقي على الفاتورة (${AgroFormatter.formatMoney(invoice.remaining)})")
            }

            val newPaid = AgroFormatter.roundTo2(invoice.paidAmount + roundedAmount)
            val newRemaining = AgroFormatter.roundTo2(invoice.total - newPaid)
            val now = Timestamp.now()

            // Update invoice
            tx.update(invoiceRef, "paidAmount", newPaid, "remaining", newRemaining, "updatedAt", now)

            // Create payment
            val payment = PaymentRecord(
                id = payRef.id,
                invoiceId = invoiceId,
                customerId = invoice.customerId,
                customerNameSnapshot = invoice.customerSnapshot.name,
                invoiceInternalNumberSnapshot = invoice.internalNumber,
                amount = roundedAmount,
                date = date,
                method = normalizePaymentMethod(null, methodNote),
                methodNote = methodNote,
                kind = "later",
                voided = false,
                createdAt = now
            )
            tx.set(payRef, payment)

            // Audit
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "PAYMENT_ADD",
                description = "تسجيل دفعة لاحقة بقيمة ${AgroFormatter.formatMoney(roundedAmount)} جنيه للفاتورة (${invoice.internalNumber}) للعميل (${invoice.customerSnapshot.name}). المتبقي الجديد: ${AgroFormatter.formatMoney(newRemaining)} جنيه.",
                relatedType = "payment",
                relatedId = payRef.id,
                relatedLabel = invoice.internalNumber,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    suspend fun voidPayment(paymentId: String) {
        val payRef = userDoc().collection("payments").document(paymentId)
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val paySnap = tx.get(payRef)
            if (!paySnap.exists()) {
                throw IllegalStateException("الدفعة غير موجودة")
            }
            val payment = paySnap.toObject(PaymentRecord::class.java)!!
            if (payment.isVoided()) {
                throw IllegalStateException("الدفعة ملغاة بالفعل")
            }

            val cleanInvId = payment.invoiceId.trim()
            val invRef = if (cleanInvId.isNotEmpty()) {
                userDoc().collection("invoices").document(cleanInvId)
            } else null
            val invSnap = if (invRef != null) tx.get(invRef) else null

            // --- ALL WRITES AFTER READS ---
            val now = Timestamp.now()

            tx.update(
                payRef,
                "voided", true,
                "status", "ملغاة",
                "voidedAt", now,
                "updatedAt", now
            )

            if (invRef != null && invSnap != null && invSnap.exists()) {
                val invoice = invSnap.toObject(Invoice::class.java)!!
                if (invoice.isActive()) {
                    val newPaid = maxOf(0.0, AgroFormatter.roundTo2(invoice.paidAmount - payment.amount))
                    val newRemaining = AgroFormatter.roundTo2(invoice.total - newPaid)
                    tx.update(
                        invRef,
                        "paidAmount", newPaid,
                        "remaining", newRemaining,
                        "updatedAt", now
                    )
                }
            }

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "PAYMENT_VOID",
                description = "إلغاء دفعة بقيمة ${AgroFormatter.formatMoney(payment.amount)} جنيه للعميل (${payment.customerNameSnapshot})${if (cleanInvId.isNotEmpty()) " للفاتورة (${payment.invoiceInternalNumberSnapshot})" else ""}.",
                relatedType = "payment",
                relatedId = paymentId,
                relatedLabel = payment.invoiceInternalNumberSnapshot.ifBlank { payment.customerNameSnapshot },
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    suspend fun restorePayment(paymentId: String) {
        val payRef = userDoc().collection("payments").document(paymentId)
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val paySnap = tx.get(payRef)
            if (!paySnap.exists()) {
                throw IllegalStateException("الدفعة غير موجودة")
            }
            val payment = paySnap.toObject(PaymentRecord::class.java)!!
            if (!payment.isVoided()) {
                throw IllegalStateException("الدفعة غير ملغاة")
            }

            val cleanInvId = payment.invoiceId.trim()
            val invRef = if (cleanInvId.isNotEmpty()) {
                userDoc().collection("invoices").document(cleanInvId)
            } else null
            val invSnap = if (invRef != null) tx.get(invRef) else null

            var newInvoicePaid: Double? = null
            var newInvoiceRemaining: Double? = null
            var invoiceInternalNumber = payment.invoiceInternalNumberSnapshot

            if (invRef != null) {
                if (invSnap == null || !invSnap.exists()) {
                    throw IllegalStateException("لا يمكن استرجاع دفعة على فاتورة ملغاة أو محذوفة")
                }
                val invoice = invSnap.toObject(Invoice::class.java)!!
                if (!invoice.isActive()) {
                    throw IllegalStateException("لا يمكن استرجاع دفعة على فاتورة ملغاة أو محذوفة")
                }
                invoiceInternalNumber = invoice.internalNumber.ifBlank { invoiceInternalNumber }

                val calculatedPaid = AgroFormatter.roundTo2(invoice.paidAmount + payment.amount)
                if (calculatedPaid > invoice.total + 0.01) {
                    throw IllegalStateException("لا يمكن الاسترجاع لأن مبلغ الدفعة أكبر من المتبقي على الفاتورة")
                }
                newInvoicePaid = calculatedPaid
                newInvoiceRemaining = AgroFormatter.roundTo2(invoice.total - calculatedPaid)
            }

            // --- ALL WRITES AFTER READS ---
            val now = Timestamp.now()

            tx.update(
                payRef,
                "voided", false,
                "status", "active",
                "voidedAt", null,
                "updatedAt", now
            )

            if (invRef != null && newInvoicePaid != null && newInvoiceRemaining != null) {
                tx.update(
                    invRef,
                    "paidAmount", newInvoicePaid,
                    "remaining", newInvoiceRemaining,
                    "updatedAt", now
                )
            }

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "PAYMENT_RESTORE",
                description = "استرجاع دفعة ملغاة بقيمة ${AgroFormatter.formatMoney(payment.amount)} جنيه للعميل (${payment.customerNameSnapshot})${if (cleanInvId.isNotEmpty()) " للفاتورة ($invoiceInternalNumber)" else ""}.",
                relatedType = "payment",
                relatedId = paymentId,
                relatedLabel = invoiceInternalNumber.ifBlank { payment.customerNameSnapshot },
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    suspend fun editPayment(
        paymentId: String,
        newAmount: Double,
        newDate: String,
        newMethod: String,
        newNotes: String,
        newInvoiceId: String?,
        newAllocationMode: String? = null
    ) {
        if (newAmount <= 0.0) {
            throw IllegalArgumentException("يجب أن تكون قيمة الدفعة أكبر من صفر")
        }
        val roundedNewAmount = AgroFormatter.roundTo2(newAmount)

        val payRef = userDoc().collection("payments").document(paymentId)
        val auditRef = userDoc().collection("auditLog").document()
        val requestedMode = newAllocationMode?.trim()?.lowercase()
        val cleanNewInvId = if (requestedMode == "opening_balance" || requestedMode == "total_account") {
            ""
        } else {
            newInvoiceId?.trim() ?: ""
        }

        firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val paySnap = tx.get(payRef)
            if (!paySnap.exists()) {
                throw IllegalStateException("الدفعة غير موجودة")
            }
            val oldPayment = paySnap.toObject(PaymentRecord::class.java)!!
            if (oldPayment.isVoided()) {
                throw IllegalStateException("لا يمكن تعديل دفعة ملغاة")
            }

            val oldAmount = oldPayment.amount
            val oldInvId = oldPayment.invoiceId.trim()

            val oldInvRef = if (oldInvId.isNotEmpty()) {
                userDoc().collection("invoices").document(oldInvId)
            } else null
            val newInvRef = if (cleanNewInvId.isNotEmpty() && cleanNewInvId != oldInvId) {
                userDoc().collection("invoices").document(cleanNewInvId)
            } else null

            val oldInvSnap = if (oldInvRef != null) tx.get(oldInvRef) else null
            val newInvSnap = if (newInvRef != null) tx.get(newInvRef) else null

            // Target invoice validation (if target invoice requested)
            var targetInternalNumber = ""
            if (cleanNewInvId.isNotEmpty()) {
                val targetInvSnap = if (cleanNewInvId == oldInvId) oldInvSnap else newInvSnap
                if (targetInvSnap == null || !targetInvSnap.exists()) {
                    throw IllegalStateException("الفاتورة غير موجودة")
                }
                val targetInv = targetInvSnap.toObject(Invoice::class.java)!!
                if (!targetInv.isActive()) {
                    throw IllegalStateException("لا يمكن تسجيل دفعات على فاتورة ملغاة")
                }
                targetInternalNumber = targetInv.internalNumber
            }

            // Calculations for touched invoices
            val invoiceUpdates = mutableListOf<Triple<DocumentReference, Double, Double>>()

            if (cleanNewInvId.isNotEmpty() && cleanNewInvId == oldInvId) {
                val inv = oldInvSnap!!.toObject(Invoice::class.java)!!
                val newPaid = AgroFormatter.roundTo2(inv.paidAmount - oldAmount + roundedNewAmount)
                if (newPaid > inv.total + 0.001) {
                    throw IllegalStateException("قيمة الدفعة أكبر من المتبقي على الفاتورة")
                }
                val finalPaid = maxOf(0.0, newPaid)
                val finalRemaining = AgroFormatter.roundTo2(inv.total - finalPaid)
                invoiceUpdates.add(Triple(oldInvRef!!, finalPaid, finalRemaining))
            } else {
                if (oldInvRef != null && oldInvSnap != null && oldInvSnap.exists()) {
                    val oldInv = oldInvSnap.toObject(Invoice::class.java)!!
                    val oldNewPaid = maxOf(0.0, AgroFormatter.roundTo2(oldInv.paidAmount - oldAmount))
                    val oldNewRemaining = AgroFormatter.roundTo2(oldInv.total - oldNewPaid)
                    invoiceUpdates.add(Triple(oldInvRef, oldNewPaid, oldNewRemaining))
                }

                if (newInvRef != null && newInvSnap != null && newInvSnap.exists()) {
                    val newInv = newInvSnap.toObject(Invoice::class.java)!!
                    val newInvoicePaid = AgroFormatter.roundTo2(newInv.paidAmount + roundedNewAmount)
                    if (newInvoicePaid > newInv.total + 0.001) {
                        throw IllegalStateException("قيمة الدفعة أكبر من المتبقي على الفاتورة")
                    }
                    val finalRemaining = AgroFormatter.roundTo2(newInv.total - newInvoicePaid)
                    invoiceUpdates.add(Triple(newInvRef, newInvoicePaid, finalRemaining))
                }
            }

            // --- ALL WRITES AFTER READS ---
            val now = Timestamp.now()

            // Update touched invoices
            for ((ref, paid, remaining) in invoiceUpdates) {
                tx.update(
                    ref,
                    "paidAmount", paid,
                    "remaining", remaining,
                    "updatedAt", now
                )
            }

            // Update payment
            val normalizedMethod = normalizePaymentMethod(newMethod, newMethod)
            val newKind = when {
                oldPayment.kind == "initial" -> "initial"
                cleanNewInvId.isNotEmpty() -> "later"
                else -> "account"
            }
            val oldMode = oldPayment.effectiveAllocationMode()
            val resolvedMode = when {
                requestedMode != null -> when {
                    requestedMode == "opening_balance" || requestedMode == "total_account" -> requestedMode
                    cleanNewInvId.isNotEmpty() -> if (requestedMode == "invoice" || oldMode.isNotBlank()) "invoice" else ""
                    else -> requestedMode
                }
                cleanNewInvId.isNotEmpty() -> if (oldMode.isNotBlank()) "invoice" else ""
                else -> if (oldMode == "invoice") "total_account" else oldMode
            }

            tx.update(
                payRef,
                "amount", roundedNewAmount,
                "date", newDate,
                "paymentDate", newDate,
                "method", normalizedMethod,
                "methodNote", newMethod,
                "notes", newNotes,
                "invoiceId", cleanNewInvId,
                "invoiceInternalNumberSnapshot", targetInternalNumber,
                "kind", newKind,
                "allocationMode", resolvedMode,
                "updatedAt", now
            )

            // Audit log entry
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "PAYMENT_EDIT",
                description = "تعديل دفعة للعميل (${oldPayment.customerNameSnapshot}): تم تعديل المبلغ من ${AgroFormatter.formatMoney(oldAmount)} جنيه إلى ${AgroFormatter.formatMoney(roundedNewAmount)} جنيه (طريقة الدفع: $normalizedMethod)${if (cleanNewInvId.isNotEmpty()) "، الفاتورة: $targetInternalNumber" else ""}.",
                relatedType = "payment",
                relatedId = paymentId,
                relatedLabel = targetInternalNumber.ifBlank { oldPayment.invoiceInternalNumberSnapshot.ifBlank { oldPayment.customerNameSnapshot } },
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    suspend fun recordCustomerRefund(
        customerId: String,
        amount: Double,
        date: String,
        notes: String
    ): RefundRecord {
        require(amount > 0) { "يجب أن تكون قيمة المبلغ المردود أكبر من صفر" }

        val cleanCustomerId = customerId.trim()
        val custRef = userDoc().collection("customers").document(cleanCustomerId)
        val refundRef = userDoc().collection("refunds").document()
        val auditRef = userDoc().collection("auditLog").document()

        val roundedAmount = AgroFormatter.roundTo2(amount)

        return firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val custSnap = tx.get(custRef)
            val customer = if (custSnap.exists()) {
                custSnap.toObject(Customer::class.java)
            } else null

            val nameSnapshot = customer?.name?.ifBlank { "عميل غير معروف" } ?: "عميل غير معروف"
            val phoneSnapshot = customer?.phone ?: ""
            val addressSnapshot = customer?.address ?: ""
            val typeSnapshot = customer?.type ?: "customer"

            val now = Timestamp.now()

            val refund = RefundRecord(
                id = refundRef.id,
                customerId = cleanCustomerId,
                customerNameSnapshot = nameSnapshot,
                customerPhoneSnapshot = phoneSnapshot,
                customerAddressSnapshot = addressSnapshot,
                customerTypeSnapshot = typeSnapshot,
                amount = roundedAmount,
                date = date,
                method = "cash",
                notes = notes,
                createdAt = now
            )

            // --- ALL WRITES AFTER READS ---
            tx.set(refundRef, refund)

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "CUSTOMER_REFUND",
                description = "رد مبلغ للعميل ($nameSnapshot): ${AgroFormatter.formatMoney(roundedAmount)} جنيه",
                relatedType = "refund",
                relatedId = refundRef.id,
                relatedLabel = nameSnapshot,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            refund
        }.await()
    }

    suspend fun recordSalesReturn(salesReturn: SalesReturn): Result<Unit> {
        return try {
            val activeItems = salesReturn.items
                .filter { it.quantity > 0.0 }
                .map { item ->
                    val qty = AgroFormatter.roundTo2(item.quantity)
                    val unitPrice = AgroFormatter.roundTo2(item.unitPrice)
                    val lineTotal = AgroFormatter.roundTo2(qty * unitPrice)
                    item.copy(quantity = qty, unitPrice = unitPrice, lineTotal = lineTotal)
                }
            if (activeItems.isEmpty()) {
                return Result.failure(IllegalArgumentException("يجب تحديد كمية مرتجعة أكبر من الصفر"))
            }

            val returnsCol = userDoc().collection("returns")
            val returnRef = if (salesReturn.id.isBlank()) returnsCol.document() else returnsCol.document(salesReturn.id.trim())
            val auditRef = userDoc().collection("auditLog").document()
            val computedTotal = AgroFormatter.roundTo2(activeItems.sumOf { it.lineTotal })

            val distinctProductIds = activeItems.map { it.productId.trim() }.filter { it.isNotEmpty() }.distinct()

            firestore.runTransaction { tx ->
                // --- ALL tx.get(...) FIRST ---
                val productRefs = mutableMapOf<String, DocumentReference>()
                val runningQtyMap = mutableMapOf<String, Double>()
                for (pid in distinctProductIds) {
                    val pRef = userDoc().collection("products").document(pid)
                    val pSnap = tx.get(pRef)
                    if (pSnap.exists()) {
                        productRefs[pid] = pRef
                        runningQtyMap[pid] = pSnap.getDouble("quantity") ?: 0.0
                    }
                }

                val now = Timestamp.now()
                val returnToSave = salesReturn.copy(
                    id = returnRef.id,
                    items = activeItems,
                    total = computedTotal,
                    createdAt = now
                )

                // --- ALL WRITES AFTER READS ---
                tx.set(returnRef, returnToSave)

                for (item in activeItems) {
                    val pid = item.productId.trim()
                    val qtyBefore = if (pid.isNotEmpty() && runningQtyMap.containsKey(pid)) {
                        runningQtyMap[pid] ?: 0.0
                    } else {
                        0.0
                    }
                    val qtyAfter = AgroFormatter.roundTo2(qtyBefore + item.quantity)
                    if (pid.isNotEmpty() && runningQtyMap.containsKey(pid)) {
                        runningQtyMap[pid] = qtyAfter
                    }

                    val movRef = userDoc().collection("stockMovements").document()
                    val mov = StockMovement(
                        id = movRef.id,
                        type = "return",
                        productId = pid,
                        productName = item.productName,
                        sizeLabel = item.sizeLabel,
                        quantityChange = item.quantity,
                        quantityBefore = qtyBefore,
                        quantityAfter = qtyAfter,
                        date = returnToSave.date,
                        party = returnToSave.customerNameSnapshot,
                        notes = returnToSave.notes.ifBlank {
                            if (returnToSave.invoiceNumber.isNotBlank()) "مرتجع فاتورة ${returnToSave.invoiceNumber}" else "مرتجع مبيعات"
                        },
                        relatedInvoiceId = returnToSave.invoiceId,
                        createdAt = now
                    )
                    tx.set(movRef, mov)
                }

                for ((pid, pRef) in productRefs) {
                    val finalQty = runningQtyMap[pid] ?: continue
                    tx.update(pRef, "quantity", finalQty, "updatedAt", now)
                }

                val audit = AuditLogEntry(
                    id = auditRef.id,
                    actionType = "SALES_RETURN",
                    description = "مرتجع للعميل ${returnToSave.customerNameSnapshot}: ${AgroFormatter.formatMoney(returnToSave.total)} جنيه",
                    relatedType = "return",
                    relatedId = returnToSave.id,
                    relatedLabel = returnToSave.invoiceNumber.ifBlank { returnToSave.customerNameSnapshot },
                    userEmail = currentUserEmail,
                    createdAt = now
                )
                tx.set(auditRef, audit)

                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Edit Active Invoice inside a single transaction:
     * - Recalculate total, paid, remaining
     * - If new total < paid, block save
     * - Stock corrected by DIFFERENCE per variant only (e.g. 10 -> 7 returns 3)
     * - Source changes (warehouse <-> factory) handled correctly
     * - Product variant changes: return old qty, deduct new qty
     * - Write stockMovements (edit_adjustment) & audit log
     */
    suspend fun editInvoice(
        originalInvoice: Invoice,
        updatedCustomer: Customer,
        newSource: String,
        newDate: String,
        newItems: List<InvoiceLineItem>,
        newNotes: String,
        adjustedInitialPayment: Double? = null
    ) {
        if (originalInvoice.status == "cancelled") {
            throw IllegalStateException("لا يمكن تعديل فاتورة ملغاة")
        }
        require(newItems.isNotEmpty()) { "يجب أن تحتوي الفاتورة على صنف واحد على الأقل" }

        val invoiceRef = userDoc().collection("invoices").document(originalInvoice.id)
        val settingsRef = userDoc().collection("settings").document("current")
        val now = Timestamp.now()

        // Calculate new line totals and grand total
        var newTotal = 0.0
        val sanitizedNewItems = newItems.map { item ->
            val lineTotal = AgroFormatter.roundTo2(item.quantity * item.unitPrice)
            newTotal += lineTotal
            item.copy(
                quantity = AgroFormatter.roundTo2(item.quantity),
                unitPrice = AgroFormatter.roundTo2(item.unitPrice),
                lineTotal = lineTotal
            )
        }
        newTotal = AgroFormatter.roundTo2(newTotal)

        // Compute new paid amount
        // If adjustedInitialPayment is specified, adjust difference from previous initial payment
        val previousPaid = originalInvoice.paidAmount
        val finalPaid = if (adjustedInitialPayment != null) {
            AgroFormatter.roundTo2(adjustedInitialPayment)
        } else {
            previousPaid
        }

        if (newTotal < finalPaid) {
            throw IllegalStateException("إجمالي الفاتورة الجديد (${AgroFormatter.formatMoney(newTotal)} جنيه) أقل من المبالغ المسددة بالفعل (${AgroFormatter.formatMoney(finalPaid)} جنيه). يرجى ضبط الأصناف أو تسوية المدفوعات أولاً.")
        }

        val newRemaining = AgroFormatter.roundTo2(newTotal - finalPaid)

        // Determine stock adjustments per variant
        // Map of productId -> net stock change required (positive = deduct from warehouse, negative = return to warehouse)
        val oldWasWarehouse = originalInvoice.source == "warehouse"
        val newIsWarehouse = newSource == "warehouse"

        val netStockDeltas = mutableMapOf<String, Double>() // delta > 0 means need to deduct, delta < 0 means return

        if (oldWasWarehouse) {
            // Return old items back
            originalInvoice.items.forEach { item ->
                netStockDeltas[item.productId] = (netStockDeltas[item.productId] ?: 0.0) - item.quantity
            }
        }
        if (newIsWarehouse) {
            // Deduct new items
            sanitizedNewItems.forEach { item ->
                netStockDeltas[item.productId] = (netStockDeltas[item.productId] ?: 0.0) + item.quantity
            }
        }

        firestore.runTransaction { tx ->
            val settingsSnap = tx.get(settingsRef)
            val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false

            // Check stock feasibility for all products with non-zero delta
            val productUpdates = mutableListOf<Triple<com.google.firebase.firestore.DocumentReference, Double, Double>>()

            for ((productId, delta) in netStockDeltas) {
                if (delta == 0.0) continue
                val pRef = userDoc().collection("products").document(productId)
                val pSnap = tx.get(pRef)
                if (!pSnap.exists()) {
                    throw IllegalStateException("صنف برقم $productId غير موجود")
                }
                val currentQty = pSnap.getDouble("quantity") ?: 0.0
                val newQty = AgroFormatter.roundTo2(currentQty - delta) // deduct delta
                val pName = pSnap.getString("name") ?: ""

                if (delta > 0 && newQty < 0 && !allowNegative) {
                    throw IllegalStateException("لا يمكن تعديل الفاتورة لأن الرصيد المتاح من ($pName) بالمخزن هو ${AgroFormatter.formatQuantity(currentQty)} فقط ولا يكفي الزيادة المطلوبة (${AgroFormatter.formatQuantity(delta)}).")
                }
                productUpdates.add(Triple(pRef, currentQty, newQty))
            }

            // --- ALL WRITES AFTER READS ---
            // 1. Update Products stock & write stock movements
            for (index in productUpdates.indices) {
                val (pRef, before, after) = productUpdates[index]
                val productId = pRef.id
                val delta = netStockDeltas[productId] ?: 0.0
                tx.update(pRef, "quantity", after, "updatedAt", now)

                // Only record movement if change is non-zero
                if (delta != 0.0) {
                    val movRef = userDoc().collection("stockMovements").document()
                    val mov = StockMovement(
                        id = movRef.id,
                        type = "edit_adjustment",
                        productId = productId,
                        productName = sanitizedNewItems.find { it.productId == productId }?.productName
                            ?: originalInvoice.items.find { it.productId == productId }?.productName ?: "",
                        sizeLabel = sanitizedNewItems.find { it.productId == productId }?.sizeLabel
                            ?: originalInvoice.items.find { it.productId == productId }?.sizeLabel ?: "",
                        quantityChange = -delta, // negative if deducted, positive if returned
                        quantityBefore = before,
                        quantityAfter = after,
                        date = newDate,
                        party = "تعديل فاتورة (${originalInvoice.internalNumber})",
                        notes = "فارق تعديل أصناف الفاتورة: ${originalInvoice.internalNumber}",
                        relatedInvoiceId = originalInvoice.id,
                        createdAt = now
                    )
                    tx.set(movRef, mov)
                }
            }

            // 2. Update Invoice
            val updatedInvoice = originalInvoice.copy(
                customerId = updatedCustomer.id,
                customerSnapshot = CustomerSnapshot(
                    id = updatedCustomer.id,
                    name = updatedCustomer.name,
                    phone = updatedCustomer.phone,
                    address = updatedCustomer.address
                ),
                source = newSource,
                date = newDate,
                items = sanitizedNewItems,
                total = newTotal,
                paidAmount = finalPaid,
                remaining = newRemaining,
                notes = newNotes,
                updatedAt = now
            )
            tx.set(invoiceRef, updatedInvoice)

            // 3. Audit log
            val auditRef = userDoc().collection("auditLog").document()
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "INVOICE_EDIT",
                description = "تعديل بيانات وأصناف الفاتورة (${originalInvoice.internalNumber}). الإجمالي الجديد: ${AgroFormatter.formatMoney(newTotal)} جنيه، المدفوع: ${AgroFormatter.formatMoney(finalPaid)} جنيه، المتبقي: ${AgroFormatter.formatMoney(newRemaining)} جنيه.",
                relatedType = "invoice",
                relatedId = originalInvoice.id,
                relatedLabel = originalInvoice.internalNumber,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    /**
     * Cancel Invoice in a transaction:
     * - status = "cancelled"
     * - cancelledAt = server timestamp
     * - mark all associated payments voided = true
     * - return stock if source was "warehouse" (type: cancel_return)
     * - write audit log entry
     */
    suspend fun cancelInvoice(invoice: Invoice, reason: String) {
        if (invoice.status == "cancelled") {
            throw IllegalStateException("الفاتورة ملغاة بالفعل")
        }

        val invoiceRef = userDoc().collection("invoices").document(invoice.id)
        val now = Timestamp.now()

        // Fetch payments for this invoice
        val paymentsSnap = userDoc().collection("payments")
            .whereEqualTo("invoiceId", invoice.id)
            .get().await()

        val isWarehouse = invoice.source == "warehouse"

        firestore.runTransaction { tx ->
            // 1. Read product quantities if returning to warehouse
            val productSnapshots = if (isWarehouse) {
                invoice.items.map { item ->
                    val pRef = userDoc().collection("products").document(item.productId)
                    val pSnap = tx.get(pRef)
                    val currentQty = if (pSnap.exists()) pSnap.getDouble("quantity") ?: 0.0 else 0.0
                    val newQty = AgroFormatter.roundTo2(currentQty + item.quantity)
                    Triple(pRef, currentQty, newQty)
                }
            } else {
                emptyList()
            }

            // --- ALL WRITES AFTER READS ---
            // A. Update Invoice status to cancelled
            tx.update(
                invoiceRef,
                "status", "cancelled",
                "cancelledAt", now,
                "updatedAt", now
            )

            // B. Void all payments for this invoice
            for (doc in paymentsSnap.documents) {
                tx.update(doc.reference, "voided", true)
            }

            // C. Return stock to warehouse if applicable
            if (isWarehouse) {
                invoice.items.forEachIndexed { index, item ->
                    val (pRef, before, after) = productSnapshots[index]
                    tx.update(pRef, "quantity", after, "updatedAt", now)

                    val movRef = userDoc().collection("stockMovements").document()
                    val mov = StockMovement(
                        id = movRef.id,
                        type = "cancel_return",
                        productId = item.productId,
                        productName = item.productName,
                        sizeLabel = item.sizeLabel,
                        quantityChange = item.quantity, // positive return
                        quantityBefore = before,
                        quantityAfter = after,
                        date = AgroFormatter.currentDateString(),
                        party = "مرتجع إلغاء فاتورة (${invoice.internalNumber})",
                        notes = "إلغاء الفاتورة ${invoice.internalNumber}، السبب: $reason",
                        relatedInvoiceId = invoice.id,
                        createdAt = now
                    )
                    tx.set(movRef, mov)
                }
            }

            // D. Audit Log
            val auditRef = userDoc().collection("auditLog").document()
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "INVOICE_CANCEL",
                description = "إلغاء الفاتورة (${invoice.internalNumber}) للعميل (${invoice.customerSnapshot.name}) بإجمالي ${AgroFormatter.formatMoney(invoice.total)} جنيه. السبب: $reason. تم إبطال الدفعات وإعادة المخزون (${if (isWarehouse) "من المخزن" else "من المصنع"}).",
                relatedType = "invoice",
                relatedId = invoice.id,
                relatedLabel = invoice.internalNumber,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    suspend fun restoreInvoice(invoice: Invoice) {
        val invoiceRef = userDoc().collection("invoices").document(invoice.id)
        val settingsRef = userDoc().collection("settings").document("current")
        val now = Timestamp.now()

        // Fetch payments for this invoice outside the transaction (same as cancelInvoice)
        val paymentsSnap = userDoc().collection("payments")
            .whereEqualTo("invoiceId", invoice.id)
            .get().await()

        firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val invSnap = tx.get(invoiceRef)
            if (!invSnap.exists()) {
                throw IllegalStateException("الفاتورة غير موجودة")
            }
            val currentStatus = invSnap.getString("status") ?: ""
            if (currentStatus != "cancelled") {
                throw IllegalStateException("الفاتورة ليست ملغاة")
            }

            val settingsSnap = tx.get(settingsRef)
            val allowNegativeStock = settingsSnap.getBoolean("allowNegativeStock") ?: false

            val invObj = invSnap.toObject(Invoice::class.java)
            val effectiveSource = invObj?.source?.ifBlank { invoice.source } ?: invoice.source
            val effectiveItems = invObj?.items ?: invoice.items
            val effectiveInternalNum = invObj?.internalNumber?.ifBlank { invoice.internalNumber } ?: invoice.internalNumber
            val isWarehouse = effectiveSource == "warehouse"

            val prodSnaps = mutableMapOf<String, DocumentSnapshot>()
            if (isWarehouse) {
                for (item in effectiveItems) {
                    if (!prodSnaps.containsKey(item.productId)) {
                        val pRef = userDoc().collection("products").document(item.productId)
                        val pSnap = tx.get(pRef)
                        if (!pSnap.exists()) {
                            throw IllegalStateException("الصنف ${item.productName} غير موجود")
                        }
                        prodSnaps[item.productId] = pSnap
                    }
                }
            }

            // Validate and compute stock updates
            val itemUpdates = mutableListOf<Triple<DocumentReference, Double, Double>>()
            val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
            if (isWarehouse) {
                val runningQty = mutableMapOf<String, Double>()
                for (item in effectiveItems) {
                    val pSnap = prodSnaps[item.productId]!!
                    val currentQty = runningQty[item.productId] ?: (pSnap.getDouble("quantity") ?: 0.0)
                    val newQty = AgroFormatter.roundTo2(currentQty - item.quantity)
                    if (newQty < 0 && !allowNegativeStock) {
                        throw IllegalStateException("لا يمكن استرجاع الفاتورة لأن رصيد الصنف ${item.productName} غير كافٍ")
                    }
                    runningQty[item.productId] = newQty
                    itemUpdates.add(Triple(pSnap.reference, currentQty, newQty))
                    finalProductQuantities[pSnap.reference] = newQty
                }
            }

            // --- ALL WRITES AFTER READS ---
            // A. Reactivate Invoice without altering totals, items, paidAmount, remaining, or customer data
            tx.update(
                invoiceRef,
                "status", "active",
                "cancelledAt", null,
                "updatedAt", now
            )

            // B. Re-enable payments voided as part of invoice cancellation (voided == true AND voidedAt == null)
            for (doc in paymentsSnap.documents) {
                val isVoided = doc.getBoolean("voided") == true
                val hasVoidedAt = doc.get("voidedAt") != null
                if (isVoided && !hasVoidedAt) {
                    tx.update(doc.reference, "voided", false)
                }
            }

            // C. Deduct stock from warehouse and record sale movements if applicable
            if (isWarehouse) {
                for ((pRef, finalQty) in finalProductQuantities) {
                    tx.update(pRef, "quantity", finalQty, "updatedAt", now)
                }
                val today = AgroFormatter.currentDateString()
                effectiveItems.forEachIndexed { index, item ->
                    val (_, qtyBefore, qtyAfter) = itemUpdates[index]
                    val movRef = userDoc().collection("stockMovements").document()
                    val mov = StockMovement(
                        id = movRef.id,
                        type = "sale",
                        productId = item.productId,
                        productName = item.productName,
                        sizeLabel = item.sizeLabel,
                        quantityChange = -item.quantity,
                        quantityBefore = qtyBefore,
                        quantityAfter = qtyAfter,
                        date = today,
                        party = "استرجاع فاتورة ($effectiveInternalNum)",
                        notes = "استرجاع الفاتورة $effectiveInternalNum بعد الإلغاء",
                        relatedInvoiceId = invoice.id,
                        createdAt = now
                    )
                    tx.set(movRef, mov)
                }
            }

            // D. Audit Log
            val auditRef = userDoc().collection("auditLog").document()
            val customerName = invObj?.customerSnapshot?.name?.ifBlank { invoice.customerSnapshot.name }
                ?: invoice.customerSnapshot.name
            val invTotal = invObj?.total ?: invoice.total
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "INVOICE_RESTORE",
                description = "استرجاع الفاتورة الملغاة ($effectiveInternalNum) للعميل ($customerName) بإجمالي ${AgroFormatter.formatMoney(invTotal)} جنيه (${if (isWarehouse) "من المخزن" else "من المصنع"}).",
                relatedType = "invoice",
                relatedId = invoice.id,
                relatedLabel = effectiveInternalNum,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    /**
     * Auto cleanup of cancelled invoices older than 14 days (14 * 24h).
     * Deletes ONLY cancelled invoices older than 14 days.
     * Retains active invoices, customers, voided payment records, inventory, movements, and audit log.
     *
     * Note for Cloud Functions: In production with a Blaze plan, this cleanup can be run via
     * a daily scheduled Cloud Function (e.g. Firebase Functions v2 onSchedule("every 24 hours")).
     * In this client applet, it automatically executes on app startup and whenever the Cancelled Invoices screen opens.
     */
    suspend fun cleanupExpiredCancelledInvoices(): Int {
        val uid = currentUserId ?: return 0
        val fourteenDaysAgo = Date(System.currentTimeMillis() - (14L * 24 * 60 * 60 * 1000))
        val thresholdTimestamp = Timestamp(fourteenDaysAgo)

        val expiredInvoicesQuery = userDoc().collection("invoices")
            .whereEqualTo("status", "cancelled")
            .whereLessThan("cancelledAt", thresholdTimestamp)
            .get().await()

        var deletedCount = 0
        for (doc in expiredInvoicesQuery.documents) {
            val internalNum = doc.getString("internalNumber") ?: doc.id
            doc.reference.delete().await()
            deletedCount++

            logAudit(
                actionType = "INVOICE_AUTO_CLEANUP",
                description = "حذف دوري تلقائي للفاتورة الملغاة ($internalNum) بعد انقضاء فترة الاحتفاظ النظامية (14 يوماً)",
                relatedType = "invoice",
                relatedId = doc.id,
                relatedLabel = internalNum
            )
        }
        return deletedCount
    }

    // ---------------- Stock Movements & Inventory ----------------
    fun getStockMovementsFlow(): Flow<List<StockMovement>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("stockMovements")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(StockMovement::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun getStocktakesFlow(): Flow<List<StocktakeRecord>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("stocktakes")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(StocktakeRecord::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordIncomingStock(
        productId: String,
        quantity: Double,
        date: String,
        supplier: String,
        notes: String,
        purchaseCostPerUnit: Double? = null
    ) {
        if (quantity <= 0) throw IllegalArgumentException("يجب أن تكون الكمية أكبر من الصفر")

        val productRef = userDoc().collection("products").document(productId)
        val movementRef = userDoc().collection("stockMovements").document()
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            val productSnap = tx.get(productRef)
            if (!productSnap.exists()) throw IllegalStateException("الصنف غير موجود")
            val product = productSnap.toObject(ProductVariant::class.java)!!
            val qtyBefore = product.quantity
            val qtyAfter = AgroFormatter.roundTo2(qtyBefore + quantity)

            // Saving adds quantity to variant's stock. It does NOT change customerPrice or farmerPrice.
            tx.update(productRef, "quantity", qtyAfter, "updatedAt", Timestamp.now())

            val costNote = if (purchaseCostPerUnit != null && purchaseCostPerUnit > 0) {
                val totalCost = AgroFormatter.roundTo2(quantity * purchaseCostPerUnit)
                " | سعر الشراء للوحدة: ${AgroFormatter.formatMoney(purchaseCostPerUnit)} (إجمالي: ${AgroFormatter.formatMoney(totalCost)})"
            } else ""

            val movement = StockMovement(
                id = movementRef.id,
                type = "incoming",
                productId = productId,
                productName = product.name,
                sizeLabel = product.sizeLabel(),
                quantityChange = quantity,
                quantityBefore = qtyBefore,
                quantityAfter = qtyAfter,
                date = date,
                party = supplier,
                notes = buildString {
                    append(notes.trim())
                    if (costNote.isNotBlank()) append(costNote)
                }.trim(),
                createdAt = Timestamp.now()
            )
            tx.set(movementRef, movement)

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "STOCK_INCOMING",
                description = "تسجيل وارد جديد للصنف (${product.displayName()}): +${AgroFormatter.formatQuantity(quantity)} ${product.sizeLabel()} من مورد/جهة: $supplier. الرصيد قبل: ${AgroFormatter.formatQuantity(qtyBefore)}، الرصيد بعد: ${AgroFormatter.formatQuantity(qtyAfter)}$costNote",
                relatedType = "movement",
                relatedId = movementRef.id,
                relatedLabel = product.displayName(),
                userEmail = currentUserEmail,
                createdAt = Timestamp.now()
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    suspend fun recordOutgoingStock(
        productId: String,
        quantity: Double,
        date: String,
        destination: String,
        notes: String
    ) {
        if (quantity <= 0) throw IllegalArgumentException("يجب أن تكون الكمية أكبر من الصفر")

        val productRef = userDoc().collection("products").document(productId)
        val settingsRef = userDoc().collection("settings").document("current")
        val movementRef = userDoc().collection("stockMovements").document()
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            val productSnap = tx.get(productRef)
            if (!productSnap.exists()) throw IllegalStateException("الصنف غير موجود")
            val settingsSnap = tx.get(settingsRef)
            val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false

            val product = productSnap.toObject(ProductVariant::class.java)!!
            val qtyBefore = product.quantity
            val qtyAfter = AgroFormatter.roundTo2(qtyBefore - quantity)

            if (qtyAfter < 0.0 && !allowNegative) {
                throw IllegalStateException("لا يمكن صرف هذه الكمية لأن الرصيد الحالي (${AgroFormatter.formatQuantity(qtyBefore)}) غير كافٍ، وإعدادات النظام لا تسمح بالأرصدة السالبة.")
            }

            tx.update(productRef, "quantity", qtyAfter, "updatedAt", Timestamp.now())

            val movement = StockMovement(
                id = movementRef.id,
                type = "outgoing",
                productId = productId,
                productName = product.name,
                sizeLabel = product.sizeLabel(),
                quantityChange = -quantity,
                quantityBefore = qtyBefore,
                quantityAfter = qtyAfter,
                date = date,
                party = destination,
                notes = notes,
                createdAt = Timestamp.now()
            )
            tx.set(movementRef, movement)

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "STOCK_OUTGOING",
                description = "تسجيل صادر للصنف (${product.displayName()}): -${AgroFormatter.formatQuantity(quantity)} ${product.sizeLabel()} إلى جهة/سبب: $destination. الرصيد قبل: ${AgroFormatter.formatQuantity(qtyBefore)}، الرصيد بعد: ${AgroFormatter.formatQuantity(qtyAfter)}",
                relatedType = "movement",
                relatedId = movementRef.id,
                relatedLabel = product.displayName(),
                userEmail = currentUserEmail,
                createdAt = Timestamp.now()
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    suspend fun recordStocktake(
        productId: String,
        actualQuantity: Double,
        date: String,
        note: String
    ) {
        val productRef = userDoc().collection("products").document(productId)
        val stocktakeRef = userDoc().collection("stocktakes").document()
        val movementRef = userDoc().collection("stockMovements").document()
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            val productSnap = tx.get(productRef)
            if (!productSnap.exists()) throw IllegalStateException("الصنف غير موجود")
            val product = productSnap.toObject(ProductVariant::class.java)!!
            val qtyBefore = product.quantity
            val qtyActual = AgroFormatter.roundTo2(actualQuantity)
            val difference = AgroFormatter.roundTo2(qtyActual - qtyBefore)

            tx.update(productRef, "quantity", qtyActual, "updatedAt", Timestamp.now())

            val stocktake = StocktakeRecord(
                id = stocktakeRef.id,
                date = date,
                productId = productId,
                name = product.name,
                size = product.sizeLabel(),
                previousQuantity = qtyBefore,
                actualQuantity = qtyActual,
                difference = difference,
                note = note,
                userEmail = currentUserEmail,
                createdAt = Timestamp.now()
            )
            tx.set(stocktakeRef, stocktake)

            val movement = StockMovement(
                id = movementRef.id,
                type = "stocktake",
                productId = productId,
                productName = product.name,
                sizeLabel = product.sizeLabel(),
                quantityChange = difference,
                quantityBefore = qtyBefore,
                quantityAfter = qtyActual,
                date = date,
                party = "جرد فعلي للمخزن",
                notes = if (note.isNotBlank()) "جرد مخزني: $note" else "مطابقة الجرد الفعلي للمخزن",
                createdAt = Timestamp.now()
            )
            tx.set(movementRef, movement)

            val diffStr = if (difference >= 0) "+${AgroFormatter.formatQuantity(difference)}" else AgroFormatter.formatQuantity(difference)
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "STOCKTAKE",
                description = "جرد فعلي للصنف (${product.displayName()}): تم تعديل الرصيد من ${AgroFormatter.formatQuantity(qtyBefore)} إلى ${AgroFormatter.formatQuantity(qtyActual)} (فارق: $diffStr). ملاحظات: $note",
                relatedType = "stocktake",
                relatedId = stocktakeRef.id,
                relatedLabel = product.displayName(),
                userEmail = currentUserEmail,
                createdAt = Timestamp.now()
            )
            tx.set(auditRef, audit)

            null
        }.await()
    }

    // ---------------- Audit Log ----------------
    fun getAuditLogFlow(): Flow<List<AuditLogEntry>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = userDoc().collection("auditLog")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(AuditLogEntry::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    // ---------------- Backup & Restore ----------------
    suspend fun restoreUserCollections(payload: com.example.data.util.AgroBackupPayload) {
        val rootUser = userDoc()

        // 1. Restore Settings
        rootUser.collection("settings").document("current").set(payload.settings).await()

        // 2. Clear existing collections and rewrite with payload
        val collectionNames = listOf(
            "products", "stockMovements", "customers", "invoices",
            "payments", "stocktakes", "experiments",
            "rawMaterials", "suppliers", "rawIncoming", "outgoingVouchers"
        )
        for (colName in collectionNames) {
            val colRef = rootUser.collection(colName)
            val existingDocs = colRef.get().await()
            val deleteBatch = firestore.batch()
            for (doc in existingDocs.documents) {
                deleteBatch.delete(doc.reference)
            }
            deleteBatch.commit().await()
        }

        // Helper to commit in batches of up to 450
        suspend fun commitBatches(items: List<Pair<com.google.firebase.firestore.DocumentReference, Any>>) {
            items.chunked(450).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { (ref, data) ->
                    batch.set(ref, data)
                }
                batch.commit().await()
            }
        }

        // Write products
        commitBatches(payload.products.map { p ->
            val ref = if (p.id.isNotBlank()) rootUser.collection("products").document(p.id) else rootUser.collection("products").document()
            Pair(ref, p.copy(id = ref.id, updatedAt = Timestamp.now()))
        })

        // Write stockMovements
        commitBatches(payload.stockMovements.map { m ->
            val ref = if (m.id.isNotBlank()) rootUser.collection("stockMovements").document(m.id) else rootUser.collection("stockMovements").document()
            Pair(ref, m.copy(id = ref.id))
        })

        // Write customers
        commitBatches(payload.customers.map { c ->
            val ref = if (c.id.isNotBlank()) rootUser.collection("customers").document(c.id) else rootUser.collection("customers").document()
            Pair(ref, c.copy(id = ref.id))
        })

        // Write invoices
        commitBatches(payload.invoices.map { inv ->
            val ref = if (inv.id.isNotBlank()) rootUser.collection("invoices").document(inv.id) else rootUser.collection("invoices").document()
            Pair(ref, inv.copy(id = ref.id))
        })

        // Write payments
        commitBatches(payload.payments.map { pay ->
            val ref = if (pay.id.isNotBlank()) rootUser.collection("payments").document(pay.id) else rootUser.collection("payments").document()
            Pair(ref, pay.copy(id = ref.id))
        })

        // Write stocktakes
        commitBatches(payload.stocktakes.map { st ->
            val ref = if (st.id.isNotBlank()) rootUser.collection("stocktakes").document(st.id) else rootUser.collection("stocktakes").document()
            Pair(ref, st.copy(id = ref.id))
        })

        // Write experiments
        commitBatches(payload.experiments.map { exp ->
            val ref = if (exp.id.isNotBlank()) rootUser.collection("experiments").document(exp.id) else rootUser.collection("experiments").document()
            Pair(ref, exp.copy(id = ref.id))
        })

        // Write rawMaterials
        commitBatches(payload.rawMaterials.map { rm ->
            val ref = if (rm.id.isNotBlank()) rootUser.collection("rawMaterials").document(rm.id) else rootUser.collection("rawMaterials").document()
            Pair(ref, rm.copy(id = ref.id))
        })

        // Write suppliers
        commitBatches(payload.suppliers.map { s ->
            val ref = if (s.id.isNotBlank()) rootUser.collection("suppliers").document(s.id) else rootUser.collection("suppliers").document()
            Pair(ref, s.copy(id = ref.id))
        })

        // Write rawIncoming
        commitBatches(payload.rawIncoming.map { rInc ->
            val ref = if (rInc.id.isNotBlank()) rootUser.collection("rawIncoming").document(rInc.id) else rootUser.collection("rawIncoming").document()
            Pair(ref, rInc.copy(id = ref.id))
        })

        // Write outgoingVouchers
        commitBatches(payload.outgoingVouchers.map { ov ->
            val ref = if (ov.id.isNotBlank()) rootUser.collection("outgoingVouchers").document(ov.id) else rootUser.collection("outgoingVouchers").document()
            Pair(ref, ov.copy(id = ref.id))
        })

        // Add audit log entry for restore
        logAudit(
            actionType = "BACKUP_RESTORE",
            description = "تمت استعادة نسخة احتياطية بنجاح مؤرخة بتاريخ (${payload.exportDate}) واستبدال البيانات السابقة بشكل آمن.",
            relatedType = "backup",
            relatedId = payload.uid,
            relatedLabel = "نسخة احتياطية ${payload.exportDate}"
        )
    }

    // ---------------- Experiments (التجارب الحقلية) ----------------
    fun getExperimentsFlow(): Flow<List<Experiment>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userDoc().collection("experiments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Experiment::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun createExperiment(
        type: String,
        source: String,
        location: String,
        areaValue: Double,
        areaUnit: String,
        date: String,
        cropType: String,
        samples: List<ExperimentSample>,
        ownerName: String,
        treatmentNumber: String,
        notes: String
    ): String {
        require(samples.isNotEmpty()) { "يجب إضافة عينة واحدة على الأقل للتجربة" }
        require(samples.all { it.quantity > 0 }) { "يجب أن تكون كميات العينات أكبر من الصفر" }
        require(location.isNotBlank()) { "يرجى إدخال مكان التجربة" }
        require(ownerName.isNotBlank()) { "يرجى إدخال اسم صاحب التجربة" }

        val isWarehouse = source == "من المخزن" || source == "warehouse"
        val settingsRef = userDoc().collection("settings").document("current")
        val expRef = userDoc().collection("experiments").document()
        val expId = expRef.id
        val auditRef = userDoc().collection("auditLog").document()

        val generatedInternalNumber = firestore.runTransaction { tx ->
            val settingsSnap = tx.get(settingsRef)
            val currentCounter = settingsSnap.getLong("experimentCounter") ?: 0L
            val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false
            val newCounter = currentCounter + 1L
            val internalNum = String.format("EXP-%04d", newCounter)

            val productSnapshots = if (isWarehouse) {
                samples.map { sample ->
                    val pRef = userDoc().collection("products").document(sample.productId)
                    val pSnap = tx.get(pRef)
                    if (!pSnap.exists()) {
                        throw IllegalStateException("الصنف (${sample.productName}) غير موجود في النظام")
                    }
                    val currentQty = pSnap.getDouble("quantity") ?: 0.0
                    val projected = AgroFormatter.roundTo2(currentQty - sample.quantity)
                    if (projected < 0 && !allowNegative) {
                        throw IllegalStateException(
                            "الرصيد المتاح من الصنف (${sample.productName} - ${sample.sizeLabel}) بالمخزن هو ${AgroFormatter.formatQuantity(currentQty)} فقط، والكمية المطلوبة للتجربة هي ${AgroFormatter.formatQuantity(sample.quantity)}. تم إيقاف الحفظ لعدم كفاية المخزون."
                        )
                    }
                    Triple(pRef, pSnap, projected)
                }
            } else {
                emptyList()
            }

            // Writes
            tx.update(settingsRef, "experimentCounter", newCounter)
            val now = Timestamp.now()

            if (isWarehouse) {
                samples.forEachIndexed { index, sample ->
                    val (pRef, pSnap, projected) = productSnapshots[index]
                    val qtyBefore = pSnap.getDouble("quantity") ?: 0.0
                    tx.update(pRef, "quantity", projected, "updatedAt", now)

                    val movRef = userDoc().collection("stockMovements").document()
                    val mov = StockMovement(
                        id = movRef.id,
                        type = "experiment",
                        productId = sample.productId,
                        productName = sample.productName,
                        sizeLabel = sample.sizeLabel,
                        quantityChange = -sample.quantity,
                        quantityBefore = qtyBefore,
                        quantityAfter = projected,
                        date = date,
                        party = "تجربة ($internalNum) - $ownerName",
                        notes = "صرف عينات لتجربة: $internalNum ($type)",
                        relatedExperimentId = expId,
                        createdAt = now
                    )
                    tx.set(movRef, mov)
                }
            }

            val experiment = Experiment(
                id = expId,
                internalNumber = internalNum,
                type = type,
                source = source,
                location = location,
                areaValue = areaValue,
                areaUnit = areaUnit,
                date = date,
                cropType = cropType,
                samples = samples,
                ownerName = ownerName,
                treatmentNumber = treatmentNumber,
                notes = notes,
                createdAt = now,
                updatedAt = now
            )
            tx.set(expRef, experiment)

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "EXPERIMENT_CREATE",
                description = "إضافة تجربة جديدة برقم ($internalNum) من نوع ($type) للمالك ($ownerName). المصدر: $source. عدد العينات: ${samples.size}.",
                relatedType = "experiment",
                relatedId = expId,
                relatedLabel = internalNum,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            internalNum
        }.await()

        return generatedInternalNumber
    }

    suspend fun editExperiment(
        original: Experiment,
        updated: Experiment
    ) {
        val wasWarehouse = original.isWarehouse()
        val isWarehouse = updated.isWarehouse()
        val settingsRef = userDoc().collection("settings").document("current")
        val expRef = userDoc().collection("experiments").document(original.id)
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            val settingsSnap = tx.get(settingsRef)
            val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false

            // Calculate stock impact per productId
            val netChanges = mutableMapOf<String, Double>()

            if (wasWarehouse && !isWarehouse) {
                // Switching from warehouse to factory: return all original quantities to warehouse
                original.samples.forEach { s ->
                    netChanges[s.productId] = (netChanges[s.productId] ?: 0.0) + s.quantity
                }
            } else if (!wasWarehouse && isWarehouse) {
                // Switching from factory to warehouse: deduct all updated quantities
                updated.samples.forEach { s ->
                    netChanges[s.productId] = (netChanges[s.productId] ?: 0.0) - s.quantity
                }
            } else if (wasWarehouse && isWarehouse) {
                // Both were warehouse: return old quantities, deduct new quantities
                original.samples.forEach { s ->
                    netChanges[s.productId] = (netChanges[s.productId] ?: 0.0) + s.quantity
                }
                updated.samples.forEach { s ->
                    netChanges[s.productId] = (netChanges[s.productId] ?: 0.0) - s.quantity
                }
            }

            // Validate and apply changes to products
            data class ProdAdj(val ref: com.google.firebase.firestore.DocumentReference, val name: String, val size: String, val before: Double, val after: Double, val delta: Double)
            val adjustments = netChanges.filter { Math.abs(it.value) > 0.0001 }.map { (productId, delta) ->
                val pRef = userDoc().collection("products").document(productId)
                val pSnap = tx.get(pRef)
                if (!pSnap.exists()) {
                    throw IllegalStateException("الصنف ($productId) غير موجود في المخزن")
                }
                val currentQty = pSnap.getDouble("quantity") ?: 0.0
                val pName = pSnap.getString("name") ?: ""
                val sizeVal = pSnap.getDouble("sizeValue") ?: 0.0
                val sizeU = pSnap.getString("sizeUnit") ?: ""
                val sizeLbl = PackageSize(sizeVal, sizeU).label()
                val projected = AgroFormatter.roundTo2(currentQty + delta)

                if (projected < 0 && !allowNegative) {
                    throw IllegalStateException(
                        "الرصيد المتاح من الصنف ($pName - $sizeLbl) بالمخزن هو ${AgroFormatter.formatQuantity(currentQty)} فقط. لا يكفي لتغطية التعديل على التجربة."
                    )
                }
                ProdAdj(pRef, pName, sizeLbl, currentQty, projected, delta)
            }

            // Writes
            val now = Timestamp.now()
            adjustments.forEach { adj ->
                tx.update(adj.ref, "quantity", adj.after, "updatedAt", now)

                val movRef = userDoc().collection("stockMovements").document()
                val mov = StockMovement(
                    id = movRef.id,
                    type = if (adj.delta > 0) "experiment_return" else "experiment",
                    productId = adj.ref.id,
                    productName = adj.name,
                    sizeLabel = adj.size,
                    quantityChange = adj.delta,
                    quantityBefore = adj.before,
                    quantityAfter = adj.after,
                    date = updated.date,
                    party = "تعديل تجربة (${updated.internalNumber}) - ${updated.ownerName}",
                    notes = "تسوية رصيد ناتجة عن تعديل التجربة ${updated.internalNumber}",
                    relatedExperimentId = updated.id,
                    createdAt = now
                )
                tx.set(movRef, mov)
            }

            // Update experiment doc
            tx.set(expRef, updated.copy(updatedAt = now))

            // Audit
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "EXPERIMENT_EDIT",
                description = "تعديل بيانات التجربة رقم (${updated.internalNumber}) للمالك (${updated.ownerName}).",
                relatedType = "experiment",
                relatedId = updated.id,
                relatedLabel = updated.internalNumber,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)
            null
        }.await()
    }

    suspend fun deleteExperiment(experiment: Experiment) {
        val expRef = userDoc().collection("experiments").document(experiment.id)
        val trashRef = userDoc().collection("trash").document("experiment_${experiment.id}")
        val auditRef = userDoc().collection("auditLog").document()

        firestore.runTransaction { tx ->
            val now = Timestamp.now()

            // --- ALL tx.get(...) FIRST ---
            val expSnap = tx.get(expRef)
            if (!expSnap.exists()) {
                throw IllegalStateException("التجربة غير موجودة")
            }

            val storedExp = expSnap.toObject(Experiment::class.java)
            val effectiveWasWarehouse = storedExp?.isWarehouse() ?: experiment.isWarehouse()
            val effectiveSamples = storedExp?.samples ?: experiment.samples
            val effectiveInternalNum = storedExp?.internalNumber?.ifBlank { experiment.internalNumber }
                ?: experiment.internalNumber
            val effectiveOwnerName = storedExp?.ownerName?.ifBlank { experiment.ownerName }
                ?: experiment.ownerName
            val effectiveDate = storedExp?.date?.ifBlank { experiment.date } ?: experiment.date

            val prodSnaps = mutableMapOf<String, DocumentSnapshot>()
            if (effectiveWasWarehouse) {
                for (sample in effectiveSamples) {
                    if (sample.productId.isNotBlank() && !prodSnaps.containsKey(sample.productId)) {
                        val pRef = userDoc().collection("products").document(sample.productId)
                        prodSnaps[sample.productId] = tx.get(pRef)
                    }
                }
            }

            // Compute stock return per product (accumulating if same product appears multiple times)
            val runningQty = mutableMapOf<String, Double>()
            val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
            val returnMovements = mutableListOf<StockMovement>()

            if (effectiveWasWarehouse) {
                for (sample in effectiveSamples) {
                    val pSnap = prodSnaps[sample.productId]
                    if (pSnap != null && pSnap.exists()) {
                        val currentQty = runningQty[sample.productId] ?: (pSnap.getDouble("quantity") ?: 0.0)
                        val newQty = AgroFormatter.roundTo2(currentQty + sample.quantity)
                        runningQty[sample.productId] = newQty
                        finalProductQuantities[pSnap.reference] = newQty

                        val movRef = userDoc().collection("stockMovements").document()
                        returnMovements.add(
                            StockMovement(
                                id = movRef.id,
                                type = "experiment_return",
                                productId = sample.productId,
                                productName = sample.productName,
                                sizeLabel = sample.sizeLabel,
                                quantityChange = sample.quantity,
                                quantityBefore = currentQty,
                                quantityAfter = newQty,
                                date = effectiveDate,
                                party = "حذف تجربة ($effectiveInternalNum) - $effectiveOwnerName",
                                notes = "إرجاع عينات للمخزن بسبب حذف التجربة $effectiveInternalNum",
                                relatedExperimentId = experiment.id,
                                createdAt = now
                            )
                        )
                    }
                }
            }

            // --- ALL WRITES AFTER READS ---
            for ((pRef, finalQty) in finalProductQuantities) {
                tx.update(pRef, "quantity", finalQty, "updatedAt", now)
            }
            for (mov in returnMovements) {
                tx.set(userDoc().collection("stockMovements").document(mov.id), mov)
            }

            val trashData = mapOf(
                "id" to "experiment_${experiment.id}",
                "type" to "experiment",
                "originalCollection" to "experiments",
                "originalId" to experiment.id,
                "label" to "تجربة $effectiveInternalNum - $effectiveOwnerName",
                "summary" to "$effectiveDate - ${effectiveSamples.size} عينات",
                "data" to (expSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)
            tx.delete(expRef)

            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "EXPERIMENT_DELETE",
                description = "حذف التجربة ($effectiveInternalNum) بالكامل${if (effectiveWasWarehouse) " وإرجاع العينات للمخزن" else ""}.",
                relatedType = "experiment",
                relatedId = experiment.id,
                relatedLabel = effectiveInternalNum,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)
            null
        }.await()
    }

    private suspend fun logAudit(
        actionType: String,
        description: String,
        relatedType: String,
        relatedId: String,
        relatedLabel: String
    ) {
        val auditCol = userDoc().collection("auditLog")
        val doc = auditCol.document()
        val entry = AuditLogEntry(
            id = doc.id,
            actionType = actionType,
            description = description,
            relatedType = relatedType,
            relatedId = relatedId,
            relatedLabel = relatedLabel,
            userEmail = currentUserEmail,
            createdAt = Timestamp.now()
        )
        doc.set(entry).await()
    }

    // ---------------- Raw Materials, Suppliers, Raw Incoming & Outgoing Vouchers ----------------

    fun getRawMaterialsFlow(): Flow<List<RawMaterial>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userDoc().collection("rawMaterials")
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(RawMaterial::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveRawMaterial(rawMaterial: RawMaterial, isNew: Boolean): String {
        val nameClean = rawMaterial.name.trim()
        require(nameClean.isNotBlank()) { "اسم المادة الخام مطلوب" }
        val col = userDoc().collection("rawMaterials")
        val docRef = if (isNew || rawMaterial.id.isBlank()) col.document() else col.document(rawMaterial.id)
        val id = docRef.id
        val now = Timestamp.now()
        val toSave = rawMaterial.copy(
            id = id,
            name = nameClean,
            unit = rawMaterial.unit.ifBlank { "كجم" },
            createdAt = if (isNew) now else rawMaterial.createdAt ?: now,
            updatedAt = now
        )
        docRef.set(toSave).await()
        logAudit(
            actionType = if (isNew) "RAW_MATERIAL_ADD" else "RAW_MATERIAL_EDIT",
            description = if (isNew) "إضافة مادة خام جديدة: $nameClean (${toSave.unit})" else "تعديل مادة خام: $nameClean",
            relatedType = "rawMaterial",
            relatedId = id,
            relatedLabel = nameClean
        )
        return id
    }

    suspend fun deleteRawMaterial(material: RawMaterial) {
        val origRef = userDoc().collection("rawMaterials").document(material.id)
        val trashRef = userDoc().collection("trash").document("raw_material_${material.id}")
        val auditRef = userDoc().collection("auditLog").document()
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            // ALL tx.get FIRST
            val origSnap = tx.get(origRef)
            if (!origSnap.exists()) {
                throw IllegalStateException("العنصر غير موجود")
            }

            // WRITES
            val trashData = mapOf(
                "id" to "raw_material_${material.id}",
                "type" to "raw_material",
                "originalCollection" to "rawMaterials",
                "originalId" to material.id,
                "label" to material.name,
                "summary" to "مادة خام - ${material.unit.ifBlank { "كجم" }}",
                "data" to (origSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)
            tx.delete(origRef)
            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "RAW_MATERIAL_DELETE",
                    description = "حذف المادة الخام ونقلها إلى سلة المهملات: ${material.name}",
                    relatedType = "rawMaterial",
                    relatedId = material.id,
                    relatedLabel = material.name,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }

    fun getSuppliersFlow(): Flow<List<Supplier>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userDoc().collection("suppliers")
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Supplier::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveSupplier(supplier: Supplier, isNew: Boolean): String {
        val nameClean = supplier.name.trim()
        require(nameClean.isNotBlank()) { "اسم المورد مطلوب" }
        val col = userDoc().collection("suppliers")
        val docRef = if (isNew || supplier.id.isBlank()) col.document() else col.document(supplier.id)
        val id = docRef.id
        val now = Timestamp.now()
        val toSave = supplier.copy(
            id = id,
            name = nameClean,
            phone = supplier.phone.trim(),
            createdAt = if (isNew) now else supplier.createdAt ?: now,
            updatedAt = now
        )
        docRef.set(toSave).await()
        logAudit(
            actionType = if (isNew) "SUPPLIER_ADD" else "SUPPLIER_EDIT",
            description = if (isNew) "إضافة مورد جديد: $nameClean ${if (toSave.phone.isNotBlank()) "(${toSave.phone})" else ""}" else "تعديل بيانات مورد: $nameClean",
            relatedType = "supplier",
            relatedId = id,
            relatedLabel = nameClean
        )
        return id
    }

    suspend fun deleteSupplier(supplier: Supplier) {
        val origRef = userDoc().collection("suppliers").document(supplier.id)
        val trashRef = userDoc().collection("trash").document("supplier_${supplier.id}")
        val auditRef = userDoc().collection("auditLog").document()
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            // ALL tx.get FIRST
            val origSnap = tx.get(origRef)
            if (!origSnap.exists()) {
                throw IllegalStateException("العنصر غير موجود")
            }

            // WRITES
            val trashData = mapOf(
                "id" to "supplier_${supplier.id}",
                "type" to "supplier",
                "originalCollection" to "suppliers",
                "originalId" to supplier.id,
                "label" to supplier.name,
                "summary" to "مورد - ${supplier.phone.ifBlank { "بدون هاتف" }}",
                "data" to (origSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)
            tx.delete(origRef)
            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "SUPPLIER_DELETE",
                    description = "حذف المورد ونقله إلى سلة المهملات: ${supplier.name}",
                    relatedType = "supplier",
                    relatedId = supplier.id,
                    relatedLabel = supplier.name,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }

    fun getRawIncomingFlow(): Flow<List<RawIncoming>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userDoc().collection("rawIncoming")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(RawIncoming::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordRawIncoming(
        material: RawMaterial,
        supplier: Supplier,
        quantity: Double,
        unitPrice: Double,
        date: String,
        paymentMethod: String,
        notes: String
    ): String {
        require(material.name.isNotBlank()) { "يرجى اختيار المادة الخام" }
        require(supplier.name.isNotBlank()) { "يرجى اختيار المورد" }
        require(quantity > 0) { "يجب أن تكون الكمية أكبر من الصفر" }
        require(unitPrice >= 0) { "يجب أن يكون سعر الوحدة أكبر من أو يساوي الصفر" }

        val docRef = userDoc().collection("rawIncoming").document()
        val totalCost = AgroFormatter.roundTo2(quantity * unitPrice)
        val now = Timestamp.now()
        val incoming = RawIncoming(
            id = docRef.id,
            rawMaterialId = material.id,
            rawMaterialNameSnapshot = material.name,
            supplierId = supplier.id,
            supplierNameSnapshot = supplier.name,
            supplierPhoneSnapshot = supplier.phone,
            unitPrice = AgroFormatter.roundTo2(unitPrice),
            quantity = AgroFormatter.roundTo2(quantity),
            totalCost = totalCost,
            date = date.trim(),
            paymentMethod = if (paymentMethod == "آجل") "آجل" else "مقدمًا",
            notes = notes.trim(),
            createdAt = now
        )

        val auditRef = userDoc().collection("auditLog").document()
        firestore.runTransaction { tx ->
            tx.set(docRef, incoming)
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "RAW_INCOMING",
                description = "تسجيل وارد مادة خام (${material.name}): +${AgroFormatter.formatQuantity(quantity)} ${material.unit} بسعر ${AgroFormatter.formatMoney(unitPrice)} (إجمالي: ${AgroFormatter.formatMoney(totalCost)}) من المورد: ${supplier.name} (${incoming.paymentMethod})",
                relatedType = "rawIncoming",
                relatedId = docRef.id,
                relatedLabel = material.name,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)
            null
        }.await()

        return docRef.id
    }

    fun getOutgoingVouchersFlow(): Flow<List<OutgoingVoucher>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userDoc().collection("outgoingVouchers")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(OutgoingVoucher::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordOutgoingWithVoucher(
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
        items: List<OutgoingLineItem>
    ): String {
        val officer = officerInCharge.trim()
        require(category.isNotBlank()) { "يرجى تحديد نوع الصادر (رش / تسميد / نوع آخر)" }
        if (category == "other") {
            require(categoryOther.trim().isNotBlank()) { "يرجى كتابة نوع الصادر عند اختيار نوع آخر" }
        }
        require(items.isNotEmpty()) { "يجب إضافة صنف واحد على الأقل في الصادر" }
        for (item in items) {
            require(item.productId.isNotBlank()) { "يرجى اختيار الصنف لكل سطر" }
            require(item.quantity > 0) { "يجب أن تكون كمية الصرف أكبر من الصفر للصنف (${item.productName})" }
        }

        val settingsRef = userDoc().collection("settings").document("current")
        val voucherRef = userDoc().collection("outgoingVouchers").document()
        val now = Timestamp.now()

        // Generate next voucher internal number (OUT-0001) using max existing & trashed suffix + 1
        val vouchersSnap = userDoc().collection("outgoingVouchers").get().await()
        val trashVouchersSnap = userDoc().collection("trash")
            .whereEqualTo("type", "outgoing_voucher")
            .get().await()
        var maxNum = 0
        for (doc in vouchersSnap.documents) {
            maxNum = maxOf(maxNum, extractVoucherNumericSuffix(doc.getString("internalNumber")))
        }
        for (doc in trashVouchersSnap.documents) {
            val dataMap = doc.get("data") as? Map<*, *>
            val num = (dataMap?.get("internalNumber") as? String)?.takeIf { it.isNotBlank() }
                ?: (dataMap?.get("number") as? String)
            maxNum = maxOf(maxNum, extractVoucherNumericSuffix(num))
        }
        val count = maxNum + 1
        val voucherNumber = "OUT-${String.format("%04d", count)}"

        firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val settingsSnap = tx.get(settingsRef)
            val allowNegative = settingsSnap.getBoolean("allowNegativeStock") ?: false

            val prodRefs = mutableMapOf<String, DocumentReference>()
            val prodMap = mutableMapOf<String, ProductVariant>()
            for (item in items) {
                if (!prodMap.containsKey(item.productId)) {
                    val prodRef = userDoc().collection("products").document(item.productId)
                    val prodSnap = tx.get(prodRef)
                    if (!prodSnap.exists()) {
                        throw IllegalStateException("الصنف (${item.productName}) غير موجود بالمخزن")
                    }
                    val prod = prodSnap.toObject(ProductVariant::class.java)!!
                    prodRefs[item.productId] = prodRef
                    prodMap[item.productId] = prod
                }
            }

            // Compute running quantities & validate negative-stock rule
            val runningQty = mutableMapOf<String, Double>()
            val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
            val linePlans = mutableListOf<Triple<OutgoingLineItem, ProductVariant, Pair<Double, Double>>>()

            for (item in items) {
                val prod = prodMap[item.productId]!!
                val prodRef = prodRefs[item.productId]!!
                val qtyBefore = runningQty[item.productId] ?: prod.quantity
                val qtyAfter = AgroFormatter.roundTo2(qtyBefore - item.quantity)
                if (qtyAfter < 0.0 && !allowNegative) {
                    throw IllegalStateException("لا يمكن صرف الصنف (${prod.displayName()}) لأن الرصيد الحالي (${AgroFormatter.formatQuantity(qtyBefore)}) غير كافٍ لصرف (${AgroFormatter.formatQuantity(item.quantity)}) وإعدادات النظام تمنع الرصيد السالب.")
                }
                runningQty[item.productId] = qtyAfter
                finalProductQuantities[prodRef] = qtyAfter
                linePlans.add(Triple(item, prod, qtyBefore to qtyAfter))
            }

            // --- ALL WRITES AFTER READS ---
            for ((prodRef, finalQty) in finalProductQuantities) {
                tx.update(prodRef, "quantity", finalQty, "updatedAt", now)
            }

            for ((item, prod, beforeAfter) in linePlans) {
                val (qtyBefore, qtyAfter) = beforeAfter
                val movRef = userDoc().collection("stockMovements").document()
                val movement = StockMovement(
                    id = movRef.id,
                    type = "outgoing",
                    productId = item.productId,
                    productName = prod.name,
                    sizeLabel = prod.sizeLabel(),
                    quantityChange = -item.quantity,
                    quantityBefore = qtyBefore,
                    quantityAfter = qtyAfter,
                    date = date.trim(),
                    party = destinationReason.trim().ifBlank { officer },
                    notes = buildString {
                        append("صادر بإذن ($voucherNumber) - المسؤول: $officer")
                        if (item.quantityNote.isNotBlank()) append(" - ملاحظة الكمية: ${item.quantityNote}")
                        if (item.notes.isNotBlank()) append(" - ${item.notes}")
                        if (notes.isNotBlank()) append(" - $notes")
                    },
                    relatedVoucherId = voucherNumber,
                    createdAt = now
                )
                tx.set(movRef, movement)
            }

            // Save Outgoing Voucher
            val voucher = OutgoingVoucher(
                id = voucherRef.id,
                internalNumber = voucherNumber,
                date = date.trim(),
                officerInCharge = officer,
                category = category,
                categoryOther = categoryOther.trim(),
                destinationReason = destinationReason.trim(),
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                receiverName = receiverName.trim(),
                items = items,
                totalValue = totalValue?.let { AgroFormatter.roundTo2(it) } ?: 0.0,
                notes = notes.trim(),
                createdAt = now
            )
            tx.set(voucherRef, voucher)

            // Audit entry
            val auditRef = userDoc().collection("auditLog").document()
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "STOCK_OUTGOING_VOUCHER",
                description = "تسجيل إذن صرف مخزني جديد ($voucherNumber): نوع الصادر (${voucher.categoryLabelAr()})، المسؤول: $officer، الوجهة: $destinationReason، عدد الأصناف: ${items.size}${if (voucher.totalValue > 0) "، القيمة: ${AgroFormatter.formatMoney(voucher.totalValue)}" else ""}.",
                relatedType = "outgoingVoucher",
                relatedId = voucherRef.id,
                relatedLabel = voucherNumber,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()

        return voucherNumber
    }

    fun getIncomingVouchersFlow(): Flow<List<IncomingVoucher>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userDoc().collection("incomingVouchers")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(IncomingVoucher::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordIncomingCompoundVoucher(
        date: String,
        source: String,
        notes: String,
        lines: List<IncomingVoucherLineItem>,
        receiverName: String = "",
        responsibleName: String = "",
        classification: String = "",
        voucherType: String = ""
    ): IncomingVoucher {
        require(lines.isNotEmpty()) { "يجب إضافة صنف واحد على الأقل في الوارد" }
        for (line in lines) {
            require(line.productId.isNotBlank()) { "يرجى اختيار الصنف لكل سطر" }
            require(line.quantity > 0) { "يجب أن تكون الكمية الواردة أكبر من الصفر للصنف (${line.productName})" }
        }

        // Unpack signatures if packed into notes
        var cleanNotes = notes
        var parsedReceiver = ""
        var parsedResponsible = ""
        var parsedClassification = ""
        var parsedVoucherType = ""
        val sigRegex = Regex("""\[META_SIG:(.*?)\]""")
        val match = sigRegex.find(notes)
        if (match != null) {
            cleanNotes = notes.replace(match.value, "").trim()
            val parts = match.groupValues[1].split("|")
            for (part in parts) {
                if (part.startsWith("RECV=")) parsedReceiver = part.substring(5).trim()
                if (part.startsWith("RESP=")) parsedResponsible = part.substring(5).trim()
                if (part.startsWith("CLASS=")) parsedClassification = part.substring(6).trim()
                if (part.startsWith("TYPE=")) parsedVoucherType = part.substring(5).trim()
            }
        }
        val finalReceiver = receiverName.ifBlank { parsedReceiver }.trim()
        val finalResponsible = responsibleName.ifBlank { parsedResponsible }.trim()
        val finalClassification = classification.ifBlank { parsedClassification }.trim()
        val finalVoucherType = voucherType.ifBlank { parsedVoucherType }.trim()

        val voucherRef = userDoc().collection("incomingVouchers").document()
        val now = Timestamp.now()

        // Generate next voucher internal number (IN-0001) using max existing & trashed suffix + 1
        val vouchersSnap = userDoc().collection("incomingVouchers").get().await()
        val trashVouchersSnap = userDoc().collection("trash")
            .whereEqualTo("type", "incoming_voucher")
            .get().await()
        var maxNum = 0
        for (doc in vouchersSnap.documents) {
            val num = doc.getString("number")?.takeIf { it.isNotBlank() }
                ?: doc.getString("internalNumber")
            maxNum = maxOf(maxNum, extractVoucherNumericSuffix(num))
        }
        for (doc in trashVouchersSnap.documents) {
            val dataMap = doc.get("data") as? Map<*, *>
            val num = (dataMap?.get("number") as? String)?.takeIf { it.isNotBlank() }
                ?: (dataMap?.get("internalNumber") as? String)
            maxNum = maxOf(maxNum, extractVoucherNumericSuffix(num))
        }
        val count = maxNum + 1
        val voucherNumber = "IN-${String.format("%04d", count)}"

        firestore.runTransaction { tx ->
            // CRITICAL: Execute ALL tx.get reads FIRST before any writes!
            val productReads = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, ProductVariant>>()
            for (line in lines) {
                val prodRef = userDoc().collection("products").document(line.productId)
                val prodSnap = tx.get(prodRef)
                if (!prodSnap.exists()) {
                    throw IllegalStateException("الصنف (${line.productName}) غير موجود بالمخزن")
                }
                val prod = prodSnap.toObject(ProductVariant::class.java)!!
                productReads.add(Pair(prodRef, prod))
            }

            // Now execute all writes
            for (i in lines.indices) {
                val line = lines[i]
                val (prodRef, prod) = productReads[i]
                val qtyBefore = prod.quantity
                val qtyAfter = AgroFormatter.roundTo2(qtyBefore + line.quantity)

                tx.update(prodRef, "quantity", qtyAfter, "updatedAt", now)

                val movRef = userDoc().collection("stockMovements").document()
                val movement = StockMovement(
                    id = movRef.id,
                    type = "incoming",
                    productId = prod.id,
                    productName = prod.name,
                    sizeLabel = prod.sizeLabel(),
                    quantityChange = line.quantity,
                    quantityBefore = qtyBefore,
                    quantityAfter = qtyAfter,
                    date = date.trim(),
                    party = source.trim().ifBlank { "من المصنع" },
                    notes = buildString {
                        append("وارد بفاتورة ($voucherNumber)")
                        if (source.isNotBlank()) append(" - المصدر: ${source.trim()}")
                        if (line.notes.isNotBlank()) append(" - ${line.notes.trim()}")
                        if (cleanNotes.isNotBlank()) append(" - $cleanNotes")
                    },
                    relatedVoucherId = voucherNumber,
                    createdAt = now
                )
                tx.set(movRef, movement)
            }

            val voucher = IncomingVoucher(
                id = voucherRef.id,
                number = voucherNumber,
                internalNumber = voucherNumber,
                date = date.trim(),
                source = source.trim().ifBlank { "من المصنع" },
                voucherType = finalVoucherType,
                classification = finalClassification,
                notes = cleanNotes,
                receiverName = finalReceiver,
                responsibleName = finalResponsible,
                lines = lines,
                createdAt = now
            )
            tx.set(voucherRef, voucher)

            val auditRef = userDoc().collection("auditLog").document()
            val totalQty = lines.sumOf { it.quantity }
            val audit = AuditLogEntry(
                id = auditRef.id,
                actionType = "STOCK_INCOMING_VOUCHER",
                description = "تسجيل فاتورة وارد مركبات ($voucherNumber): المصدر: ${voucher.source}، عدد الأصناف: ${lines.size}، إجمالي العبوات: ${AgroFormatter.formatQuantity(totalQty)}.",
                relatedType = "incomingVoucher",
                relatedId = voucherRef.id,
                relatedLabel = voucherNumber,
                userEmail = currentUserEmail,
                createdAt = now
            )
            tx.set(auditRef, audit)

            null
        }.await()

        return IncomingVoucher(
            id = voucherRef.id,
            number = voucherNumber,
            internalNumber = voucherNumber,
            date = date.trim(),
            source = source.trim().ifBlank { "من المصنع" },
            voucherType = finalVoucherType,
            classification = finalClassification,
            notes = notes.trim(),
            receiverName = finalReceiver,
            responsibleName = finalResponsible,
            lines = lines,
            createdAt = now
        )
    }

    private fun extractVoucherNumericSuffix(value: String?): Int {
        if (value.isNullOrBlank()) return 0
        val match = Regex("""(\d+)$""").find(value.trim()) ?: return 0
        return match.groupValues[1].toIntOrNull() ?: 0
    }

    suspend fun deleteIncomingVoucher(voucher: IncomingVoucher) {
        val voucherRef = userDoc().collection("incomingVouchers").document(voucher.id)
        val settingsRef = userDoc().collection("settings").document("current")
        val trashRef = userDoc().collection("trash").document("incoming_voucher_${voucher.id}")
        val auditRef = userDoc().collection("auditLog").document()
        val voucherNum = voucher.number.ifBlank { voucher.internalNumber }
        val now = Timestamp.now()

        // Query linked stockMovements outside transaction
        val movementsSnap = if (voucherNum.isNotBlank()) {
            userDoc().collection("stockMovements")
                .whereEqualTo("relatedVoucherId", voucherNum)
                .get().await()
        } else null

        firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val voucherSnap = tx.get(voucherRef)
            if (!voucherSnap.exists()) {
                throw IllegalStateException("الفاتورة غير موجودة")
            }

            val settingsSnap = tx.get(settingsRef)
            val allowNegativeStock = settingsSnap.getBoolean("allowNegativeStock") ?: false

            val storedVoucher = voucherSnap.toObject(IncomingVoucher::class.java)
            val lines = storedVoucher?.lines ?: voucher.lines
            val effectiveNum = storedVoucher?.number?.ifBlank { storedVoucher.internalNumber }?.ifBlank { voucherNum }
                ?: voucherNum
            val effectiveDate = storedVoucher?.date?.ifBlank { voucher.date } ?: voucher.date

            val prodSnaps = mutableMapOf<String, DocumentSnapshot>()
            for (line in lines) {
                if (!prodSnaps.containsKey(line.productId)) {
                    val pRef = userDoc().collection("products").document(line.productId)
                    val pSnap = tx.get(pRef)
                    if (!pSnap.exists()) {
                        throw IllegalStateException("الصنف ${line.productName} غير موجود")
                    }
                    prodSnaps[line.productId] = pSnap
                }
            }

            // Validate & compute stock reversal
            val runningQty = mutableMapOf<String, Double>()
            val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
            for (line in lines) {
                val pSnap = prodSnaps[line.productId]!!
                val currentQty = runningQty[line.productId] ?: (pSnap.getDouble("quantity") ?: 0.0)
                val newQty = AgroFormatter.roundTo2(currentQty - line.quantity)
                if (newQty < 0.0 && !allowNegativeStock) {
                    throw IllegalStateException("لا يمكن الحذف لأن جزءًا من الكمية تم بيعه أو صرفه (${line.productName})")
                }
                runningQty[line.productId] = newQty
                finalProductQuantities[pSnap.reference] = newQty
            }

            // --- ALL WRITES AFTER READS ---
            for ((pRef, finalQty) in finalProductQuantities) {
                tx.update(pRef, "quantity", finalQty, "updatedAt", now)
            }

            movementsSnap?.documents?.forEach { movDoc ->
                tx.delete(movDoc.reference)
            }
            tx.delete(voucherRef)

            val trashData = mapOf(
                "id" to "incoming_voucher_${voucher.id}",
                "type" to "incoming_voucher",
                "originalCollection" to "incomingVouchers",
                "originalId" to voucher.id,
                "label" to "فاتورة وارد $effectiveNum",
                "summary" to "$effectiveDate - ${lines.size} أصناف",
                "data" to (voucherSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)

            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "DELETE_INCOMING_VOUCHER",
                    description = "حذف فاتورة الوارد ($effectiveNum) وإرجاع كمياتها إلى المخزن ونقلها إلى سلة المهملات",
                    relatedType = "incomingVoucher",
                    relatedId = voucher.id,
                    relatedLabel = effectiveNum,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }

    suspend fun deleteOutgoingVoucher(voucher: OutgoingVoucher) {
        val voucherRef = userDoc().collection("outgoingVouchers").document(voucher.id)
        val settingsRef = userDoc().collection("settings").document("current")
        val trashRef = userDoc().collection("trash").document("outgoing_voucher_${voucher.id}")
        val auditRef = userDoc().collection("auditLog").document()
        val voucherNum = voucher.internalNumber
        val now = Timestamp.now()

        // Query linked stockMovements outside transaction
        val movementsSnap = if (voucherNum.isNotBlank()) {
            userDoc().collection("stockMovements")
                .whereEqualTo("relatedVoucherId", voucherNum)
                .get().await()
        } else null

        firestore.runTransaction { tx ->
            // --- ALL tx.get(...) FIRST ---
            val voucherSnap = tx.get(voucherRef)
            if (!voucherSnap.exists()) {
                throw IllegalStateException("الفاتورة غير موجودة")
            }

            tx.get(settingsRef)

            val storedVoucher = voucherSnap.toObject(OutgoingVoucher::class.java)
            val items = storedVoucher?.items ?: voucher.items
            val effectiveNum = storedVoucher?.internalNumber?.ifBlank { voucherNum } ?: voucherNum
            val effectiveDate = storedVoucher?.date?.ifBlank { voucher.date } ?: voucher.date

            val prodSnaps = mutableMapOf<String, DocumentSnapshot>()
            for (item in items) {
                if (!prodSnaps.containsKey(item.productId)) {
                    val pRef = userDoc().collection("products").document(item.productId)
                    val pSnap = tx.get(pRef)
                    if (!pSnap.exists()) {
                        throw IllegalStateException("الصنف ${item.productName} غير موجود")
                    }
                    prodSnaps[item.productId] = pSnap
                }
            }

            // Compute stock return
            val runningQty = mutableMapOf<String, Double>()
            val finalProductQuantities = mutableMapOf<DocumentReference, Double>()
            for (item in items) {
                val pSnap = prodSnaps[item.productId]!!
                val currentQty = runningQty[item.productId] ?: (pSnap.getDouble("quantity") ?: 0.0)
                val newQty = AgroFormatter.roundTo2(currentQty + item.quantity)
                runningQty[item.productId] = newQty
                finalProductQuantities[pSnap.reference] = newQty
            }

            // --- ALL WRITES AFTER READS ---
            for ((pRef, finalQty) in finalProductQuantities) {
                tx.update(pRef, "quantity", finalQty, "updatedAt", now)
            }

            movementsSnap?.documents?.forEach { movDoc ->
                tx.delete(movDoc.reference)
            }
            tx.delete(voucherRef)

            val trashData = mapOf(
                "id" to "outgoing_voucher_${voucher.id}",
                "type" to "outgoing_voucher",
                "originalCollection" to "outgoingVouchers",
                "originalId" to voucher.id,
                "label" to "إذن صرف $effectiveNum",
                "summary" to "$effectiveDate - ${items.size} أصناف",
                "data" to (voucherSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)

            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "DELETE_OUTGOING_VOUCHER",
                    description = "حذف إذن الصرف ($effectiveNum) وإرجاع كمياته إلى المخزن ونقله إلى سلة المهملات",
                    relatedType = "outgoingVoucher",
                    relatedId = voucher.id,
                    relatedLabel = effectiveNum,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }

    suspend fun deleteRawIncoming(record: RawIncoming) {
        val origRef = userDoc().collection("rawIncoming").document(record.id)
        val trashRef = userDoc().collection("trash").document("raw_incoming_${record.id}")
        val auditRef = userDoc().collection("auditLog").document()
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            // ALL tx.get(...) FIRST
            val snap = tx.get(origRef)
            if (!snap.exists()) {
                throw IllegalStateException("السجل غير موجود")
            }

            val stored = snap.toObject(RawIncoming::class.java)
            val matName = stored?.rawMaterialNameSnapshot?.ifBlank { record.rawMaterialNameSnapshot }
                ?: record.rawMaterialNameSnapshot
            val supName = stored?.supplierNameSnapshot?.ifBlank { record.supplierNameSnapshot }
                ?: record.supplierNameSnapshot
            val dateStr = stored?.date?.ifBlank { record.date } ?: record.date
            val qtyVal = stored?.quantity ?: record.quantity

            // WRITES
            val trashData = mapOf(
                "id" to "raw_incoming_${record.id}",
                "type" to "raw_incoming",
                "originalCollection" to "rawIncoming",
                "originalId" to record.id,
                "label" to "وارد خام $matName",
                "summary" to "$dateStr - ${AgroFormatter.formatQuantity(qtyVal)} - $supName",
                "data" to (snap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)
            tx.delete(origRef)
            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "DELETE_RAW_INCOMING",
                    description = "حذف سجل وارد مادة خام ($matName) ونقله إلى سلة المهملات",
                    relatedType = "rawIncoming",
                    relatedId = record.id,
                    relatedLabel = matName,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }

    suspend fun deleteStockMovement(movement: StockMovement) {
        val preEligible = (movement.type == "incoming" || movement.type == "outgoing") &&
            movement.relatedVoucherId.isBlank() &&
            movement.relatedInvoiceId.isBlank() &&
            movement.relatedExperimentId.isBlank()
        if (!preEligible) {
            throw IllegalStateException("لا يمكن حذف هذه الحركة من هنا")
        }

        val movRef = userDoc().collection("stockMovements").document(movement.id)
        val trashRef = userDoc().collection("trash").document("stock_movement_${movement.id}")
        val settingsRef = userDoc().collection("settings").document("current")
        val auditRef = userDoc().collection("auditLog").document()
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            // ALL tx.get(...) FIRST
            val movSnap = tx.get(movRef)
            if (!movSnap.exists()) {
                throw IllegalStateException("الحركة غير موجودة")
            }

            val storedMov = movSnap.toObject(StockMovement::class.java)?.copy(id = movSnap.id) ?: movement
            val storedEligible = (storedMov.type == "incoming" || storedMov.type == "outgoing") &&
                storedMov.relatedVoucherId.isBlank() &&
                storedMov.relatedInvoiceId.isBlank() &&
                storedMov.relatedExperimentId.isBlank()
            if (!storedEligible) {
                throw IllegalStateException("لا يمكن حذف هذه الحركة من هنا")
            }

            val productId = storedMov.productId.ifBlank { movement.productId }
            val prodRef = userDoc().collection("products").document(productId)
            val prodSnap = tx.get(prodRef)
            if (!prodSnap.exists()) {
                throw IllegalStateException("الصنف غير موجود")
            }

            val settingsSnap = tx.get(settingsRef)
            val allowNegativeStock = settingsSnap.getBoolean("allowNegativeStock") ?: false

            val absQty = Math.abs(storedMov.quantityChange)
            val currentQty = prodSnap.getDouble("quantity") ?: 0.0
            val newQty = if (storedMov.type == "incoming") {
                AgroFormatter.roundTo2(currentQty - absQty)
            } else {
                AgroFormatter.roundTo2(currentQty + absQty)
            }
            if (newQty < 0.0 && !allowNegativeStock) {
                throw IllegalStateException("لا يمكن الحذف لأن جزءًا من الكمية تم بيعه أو صرفه")
            }

            // WRITES
            tx.update(prodRef, "quantity", newQty, "updatedAt", now)

            val trashData = mapOf(
                "id" to "stock_movement_${movement.id}",
                "type" to "stock_movement",
                "originalCollection" to "stockMovements",
                "originalId" to movement.id,
                "label" to "${storedMov.typeLabelAr()} ${storedMov.productName}",
                "summary" to "${storedMov.date} - ${AgroFormatter.formatQuantity(absQty)} عبوة",
                "data" to (movSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)
            tx.delete(movRef)
            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "DELETE_STOCK_MOVEMENT",
                    description = "حذف حركة مخزن (${storedMov.typeLabelAr()} - ${storedMov.productName}) وعكس أثرها على الرصيد ونقلها إلى سلة المهملات",
                    relatedType = "stockMovement",
                    relatedId = movement.id,
                    relatedLabel = storedMov.productName,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }

    suspend fun moveCancelledInvoiceToTrash(invoice: Invoice) {
        val invRef = userDoc().collection("invoices").document(invoice.id)
        val trashId = "invoice_${invoice.id}"
        val trashRef = userDoc().collection("trash").document(trashId)
        val auditRef = userDoc().collection("auditLog").document()
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            // ALL tx.get(...) FIRST
            val invSnap = tx.get(invRef)
            if (!invSnap.exists()) {
                throw IllegalStateException("الفاتورة غير موجودة")
            }
            val currentStatus = invSnap.getString("status") ?: ""
            if (currentStatus != "cancelled") {
                throw IllegalStateException("لا يمكن نقل فاتورة نشطة إلى السلة، ألغِها أولاً")
            }

            val storedInv = invSnap.toObject(Invoice::class.java)
            val internalNum = storedInv?.internalNumber?.ifBlank { invoice.internalNumber } ?: invoice.internalNumber
            val customerName = storedInv?.customerSnapshot?.name?.ifBlank { invoice.customerSnapshot.name }
                ?: invoice.customerSnapshot.name
            val invDate = storedInv?.date?.ifBlank { invoice.date } ?: invoice.date
            val invTotal = storedInv?.total ?: invoice.total

            // WRITES AFTER READS
            val trashData = mapOf(
                "id" to trashId,
                "type" to "invoice",
                "originalCollection" to "invoices",
                "originalId" to invoice.id,
                "label" to "فاتورة ملغاة $internalNum - $customerName",
                "summary" to "$invDate - الإجمالي ${AgroFormatter.formatMoney(invTotal)}",
                "data" to (invSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)
            tx.delete(invRef)
            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "INVOICE_TO_TRASH",
                    description = "نقل الفاتورة الملغاة ($internalNum) للعميل ($customerName) إلى سلة المهملات",
                    relatedType = "invoice",
                    relatedId = invoice.id,
                    relatedLabel = internalNum,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }

    // ---------------- Visits (الزيارات) ----------------
    fun getVisitsFlow(): Flow<List<Visit>> = callbackFlow {
        val uid = currentUserId
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userDoc().collection("visits")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Visit::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveVisit(visit: Visit): Visit {
        val col = userDoc().collection("visits")
        val isNew = visit.id.isBlank()
        val docRef = if (isNew) col.document() else col.document(visit.id)
        val now = Timestamp.now()
        val toSave = visit.copy(
            id = docRef.id,
            createdBy = if (isNew) currentUserEmail else visit.createdBy.ifBlank { currentUserEmail },
            createdAt = if (isNew) now else (visit.createdAt ?: now),
            updatedAt = now
        )
        docRef.set(toSave).await()

        logAudit(
            actionType = "VISIT_SAVE",
            description = "تسجيل زيارة: ${toSave.customerName} بتاريخ ${toSave.visitDate}",
            relatedType = "visit",
            relatedId = toSave.id,
            relatedLabel = toSave.customerName
        )

        return toSave
    }

    suspend fun deleteVisit(visit: Visit) {
        val visitRef = userDoc().collection("visits").document(visit.id)
        val trashId = "visit_${visit.id}"
        val trashRef = userDoc().collection("trash").document(trashId)
        val auditRef = userDoc().collection("auditLog").document()
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            // ALL tx.get(...) FIRST
            val visitSnap = tx.get(visitRef)
            if (!visitSnap.exists()) {
                throw IllegalStateException("الزيارة غير موجودة")
            }

            val storedVisit = visitSnap.toObject(Visit::class.java)
            val custName = storedVisit?.customerName?.ifBlank { visit.customerName } ?: visit.customerName
            val vDate = storedVisit?.visitDate?.ifBlank { visit.visitDate } ?: visit.visitDate
            val vTime = storedVisit?.visitTime?.ifBlank { visit.visitTime } ?: visit.visitTime
            val vCat = storedVisit?.category?.ifBlank { visit.category } ?: visit.category

            // WRITES AFTER READS
            val trashData = mapOf(
                "id" to trashId,
                "type" to "visit",
                "originalCollection" to "visits",
                "originalId" to visit.id,
                "label" to "زيارة $custName",
                "summary" to "$vDate $vTime - ${visitCategoryLabel(vCat)}".trim(),
                "data" to (visitSnap.data ?: emptyMap<String, Any>()),
                "deletedAt" to now,
                "deletedBy" to currentUserEmail
            )
            tx.set(trashRef, trashData)
            tx.delete(visitRef)
            tx.set(
                auditRef,
                AuditLogEntry(
                    id = auditRef.id,
                    actionType = "VISIT_DELETE",
                    description = "حذف زيارة: $custName بتاريخ $vDate ونقلها إلى سلة المهملات",
                    relatedType = "visit",
                    relatedId = visit.id,
                    relatedLabel = custName,
                    userEmail = currentUserEmail,
                    createdAt = now
                )
            )
            null
        }.await()
    }
}


