package com.example.data.model

import com.example.data.util.AgroFormatter
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

// Package size value + unit
data class PackageSize(
    val value: Double = 0.0,
    val unit: String = "" // "kg", "g", "L", "ml", "cm³"
) {
    fun label(): String {
        val formatted = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
        val englishUnit = AgroFormatter.shortUnit(unit)
        return if (englishUnit.isNotEmpty()) "$formatted $englishUnit" else formatted
    }
}

// User settings doc under users/{uid}/settings/current
data class UserSettings(
    val companyNameAr: String = "أجرو كورتكس للأسمدة والمخصبات الزراعية",
    val companyNameEn: String = "AGRO CORTEX",
    val tagline: String = "الأسمدة والمخصبات الزراعية",
    val phone1: String = "01200033651",
    val phone2: String = "01287755471",
    val currencyLabel: String = "جنيه",
    val allowNegativeStock: Boolean = false,
    val invoiceCounter: Long = 0L,
    // true once the invoice numbers were renumbered to AC-1, AC-2, AC-3 ...
    // Kept on the settings document so createInvoice knows which format to use.
    val sequentialInvoiceNumbers: Boolean = false,
    val experimentCounter: Long = 0L,
    val outgoingVoucherCounter: Long = 0L,
    val packageSizes: List<Map<String, Any>> = defaultPackageSizesMaps()
) {
    companion object {
        fun defaultPackageSizes(): List<PackageSize> = listOf(
            PackageSize(1.0, "L"),
            PackageSize(0.5, "L"),
            PackageSize(1.0, "kg"),
            PackageSize(0.5, "kg"),
            PackageSize(5.0, "kg"),
            PackageSize(10.0, "kg"),
            PackageSize(20.0, "kg"),
            PackageSize(100.0, "cm³"),
            PackageSize(70.0, "cm³"),
            PackageSize(700.0, "g")
        )

        fun defaultPackageSizesMaps(): List<Map<String, Any>> =
            defaultPackageSizes().map { mapOf("value" to it.value, "unit" to it.unit) }
    }

    fun parsedPackageSizes(): List<PackageSize> {
        return packageSizes.mapNotNull { map ->
            val v = (map["value"] as? Number)?.toDouble() ?: return@mapNotNull null
            val u = map["unit"] as? String ?: return@mapNotNull null
            PackageSize(v, u)
        }
    }
}

// Product variant document in users/{uid}/products/{productId}
data class ProductVariant(
    val id: String = "",
    val groupId: String = "",
    val baseName: String = "",
    val name: String = "",
    val category: String = "", // "spray" | "fertilizer" | "other" or legacy/unclassified
    val categoryOther: String = "",
    val sizeValue: Double = 0.0,
    val sizeUnit: String = "L",
    val customerPrice: Double = 0.0,
    val farmerPrice: Double = 0.0,
    val minStock: Double = 0.0,
    val quantity: Double = 0.0,
    val notes: String = "",
    val mergedInto: String? = null,
    @get:PropertyName("isDeleted") @set:PropertyName("isDeleted")
    var isDeleted: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun sizeLabel(): String = PackageSize(sizeValue, sizeUnit).label()

    fun isMerged(): Boolean = !mergedInto.isNullOrBlank()

    fun effectiveBaseName(): String {
        return if (baseName.isNotBlank()) baseName.trim() else deriveBaseName(name)
    }

    fun effectiveGroupId(): String {
        if (groupId.isNotBlank()) return groupId
        return generateGroupId(effectiveBaseName())
    }

    fun normalizedCategory(): String {
        return when (category.trim().lowercase()) {
            "spray", "رش" -> "spray"
            "fertilizer", "تسميد" -> "fertilizer"
            "insecticide", "حشري" -> "insecticide"
            "fungicide", "فطري" -> "fungicide"
            "herbicide", "حشائش" -> "herbicide"
            "other", "نوع آخر", "اخر", "آخر" -> "other"
            "" -> ""
            else -> "other"
        }
    }

    fun categoryLabelAr(): String {
        return when (normalizedCategory()) {
            "spray" -> "رش"
            "fertilizer" -> "تسميد"
            "insecticide" -> "حشري"
            "fungicide" -> "فطري"
            "herbicide" -> "حشائش"
            "other" -> if (categoryOther.isNotBlank()) categoryOther else (if (category.isNotBlank() && category != "other") category else "نوع آخر")
            else -> "غير مصنف"
        }
    }

    fun displayName(): String = AgroFormatter.formatVariantLabel(this)

    fun stockStatus(): StockStatus {
        return when {
            quantity <= 0.0 -> StockStatus.OUT_OF_STOCK
            quantity <= minStock -> StockStatus.LOW_STOCK
            else -> StockStatus.IN_STOCK
        }
    }

    companion object {
        fun deriveBaseName(rawName: String): String {
            val clean = rawName.trim()
            if (clean.contains(" _ ")) {
                val parts = clean.split(" _ ")
                if (parts.size >= 2) {
                    return parts.drop(1).joinToString(" _ ").trim()
                }
            }
            val prefixMatch = Regex("""^([\d.]*\s*(?:كجم|جم|لتر|مل|سم³|سم3|kg|g|l|ml|cm³|cm3|ك))\s*[-–_]\s*(.*)$""", RegexOption.IGNORE_CASE).find(clean)
            if (prefixMatch != null && prefixMatch.groupValues[2].isNotBlank()) {
                val rest = prefixMatch.groupValues[2].trim()
                return deriveBaseName(rest)
            }
            val suffixMatch = Regex("""^(.*?)\s*[-–_]?\s*[\d.]+\s*(كجم|جم|لتر|مل|سم³|سم3|kg|g|l|ml|cm³|cm3|ك)$""", RegexOption.IGNORE_CASE).find(clean)
            if (suffixMatch != null && suffixMatch.groupValues[1].isNotBlank()) {
                return suffixMatch.groupValues[1].trim()
            }
            return clean
        }

        fun generateGroupId(baseName: String): String {
            val normalized = baseName.trim().lowercase()
                .replace(Regex("[\\s\\-_]+"), "_")
                .replace(Regex("[^a-zA-Z0-9_\\u0600-\\u06FF]"), "")
            return if (normalized.isNotEmpty()) "grp_$normalized" else "grp_default"
        }
    }
}

data class DuplicateMergeGroup(
    val key: String,
    val canonicalVariant: ProductVariant,
    val duplicateVariants: List<ProductVariant>,
    val totalStockBefore: Double,
    val totalStockAfter: Double
)

// A Product in the UI is a group of variants that share the same groupId
data class ProductGroup(
    val groupId: String,
    val baseName: String,
    val category: String, // "spray" | "fertilizer" | "other" or ""
    val categoryOther: String = "",
    val variants: List<ProductVariant>
) {
    fun categoryLabelAr(): String {
        return when (category.trim().lowercase()) {
            "spray", "رش" -> "رش"
            "fertilizer", "تسميد" -> "تسميد"
            "insecticide", "حشري" -> "حشري"
            "fungicide", "فطري" -> "فطري"
            "herbicide", "حشائش" -> "حشائش"
            "other", "نوع آخر" -> if (categoryOther.isNotBlank()) categoryOther else "نوع آخر"
            else -> "غير مصنف"
        }
    }

    /** هل تصنيف المجموعة من عائلة المبيدات (فطري / حشري / حشائش / نوع آخر)؟ */
    fun isPesticideCategory(): Boolean {
        return category.trim().lowercase() in setOf(
            "insecticide", "fungicide", "herbicide", "other",
            "حشري", "فطري", "حشائش", "نوع آخر"
        )
    }

    fun isUnclassified(): Boolean = category.isBlank()
}

fun List<ProductVariant>.toProductGroups(): List<ProductGroup> {
    return this.groupBy { it.effectiveGroupId() }
        .map { (grpId, variantList) ->
            val first = variantList.first()
            val withCategory = variantList.firstOrNull { it.normalizedCategory().isNotBlank() } ?: first
            ProductGroup(
                groupId = grpId,
                baseName = first.effectiveBaseName(),
                category = withCategory.normalizedCategory(),
                categoryOther = withCategory.categoryOther,
                variants = variantList.sortedWith(compareBy({ it.sizeUnit }, { it.sizeValue }))
            )
        }
        .sortedBy { it.baseName }
}

enum class StockStatus(val labelAr: String) {
    IN_STOCK("متوفر"),
    LOW_STOCK("مخزون منخفض"),
    OUT_OF_STOCK("نفد المخزون")
}

// Customer document in users/{uid}/customers/{customerId}
data class Customer(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val type: String = "عميل", // "عميل" | "مزارع"
    val notes: String = "",
    val openingBalance: Double = 0.0,
    @get:PropertyName("isDeleted") @set:PropertyName("isDeleted")
    var isDeleted: Boolean = false,
    val deletedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun isFarmer(): Boolean = type == "مزارع"
}

// Customer snapshot embedded in invoice
data class CustomerSnapshot(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val type: String = "عميل"
)

// Single line item in an invoice
data class InvoiceLineItem(
    val productId: String = "",
    val productName: String = "",
    val sizeLabel: String = "",
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val saleDate: String = "" // dd/MM/yyyy
) {
    fun effectiveSaleDate(fallbackInvoiceDate: String): String =
        if (saleDate.isNotBlank()) saleDate else fallbackInvoiceDate
}

// Invoice document in users/{uid}/invoices/{invoiceId}
data class Invoice(
    val id: String = "",
    val internalNumber: String = "", // the number shown everywhere, e.g. AC-1042
    // The numeric part of internalNumber, kept so the number can be re-formatted
    // (prefix change) or compared without parsing the string. 0 on invoices that
    // were never renumbered.
    val invoiceSequence: Long = 0L,
    val customerId: String = "",
    val customerSnapshot: CustomerSnapshot = CustomerSnapshot(),
    val saleType: String = "customer", // "customer" (مبيعات عملاء) | "farmer" (مبيعات مزارعين)
    val source: String = "warehouse", // "warehouse" (من المخزن) | "factory" (من المصنع)
    val date: String = "", // dd/MM/yyyy
    val items: List<InvoiceLineItem> = emptyList(),
    val total: Double = 0.0,
    val paymentMethod: String = "cash", // "cash" | "credit" | "advance"
    val paidAmount: Double = 0.0,
    val remaining: Double = 0.0,
    val status: String = "active", // "active" | "cancelled"
    val cancelledAt: Timestamp? = null,
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun isActive(): Boolean = status == "active"
    fun isCancelled(): Boolean = status == "cancelled"

    fun saleTypeLabelAr(): String = if (saleType == "farmer") "مبيعات مزارعين" else "مبيعات عملاء"
    fun sourceLabelAr(): String = if (source == "factory") "من المصنع" else "من المخزن"
    fun paymentMethodLabelAr(): String = when (paymentMethod) {
        "cash" -> "كاش (نقداً)"
        "advance" -> "آجل (دفع جزئي)"
        "credit" -> if (paidAmount > 0.0 && paidAmount < total) "آجل (دفع جزئي)" else "آجل"
        else -> paymentMethod
    }
}

// Result of the invoice renumbering dry run / migration (see AgroInvoiceNumbering)
data class InvoiceNumberAssignment(
    val invoiceId: String = "",
    val oldNumber: String = "",
    val newSequence: Long = 0L,
    val newNumber: String = "",
    val date: String = "",
    val customerName: String = "",
    val total: Double = 0.0,
    val status: String = "",
    val hasValidDate: Boolean = true
)

data class InvoiceRenumberPreview(
    val totalInvoices: Int = 0,
    val activeCount: Int = 0,
    val cancelledCount: Int = 0,
    val undatedCount: Int = 0,
    val duplicateDateCount: Int = 0,
    val firstDate: String = "",
    val lastDate: String = "",
    val assignments: List<InvoiceNumberAssignment> = emptyList()
)

data class InvoiceRenumberResult(
    val preview: InvoiceRenumberPreview = InvoiceRenumberPreview(),
    val invoicesUpdated: Int = 0,
    val paymentsUpdated: Int = 0,
    val returnsUpdated: Int = 0,
    val alreadyApplied: Boolean = false,
    val counterAfter: Long = 0L
)

// Payment document in users/{uid}/payments/{paymentId}
data class PaymentRecord(
    val id: String = "",
    val invoiceId: String = "", // empty for general account payment
    val customerId: String = "",
    val customerNameSnapshot: String = "",
    val customerPhoneSnapshot: String = "",
    val customerAddressSnapshot: String = "",
    val customerTypeSnapshot: String = "",
    val invoiceInternalNumberSnapshot: String = "",
    val amount: Double = 0.0,
    val date: String = "", // dd/MM/yyyy (legacy / fallback)
    val paymentDate: String = "", // dd/MM/yyyy
    val method: String = "cash", // "cash" | "transfer" | "other" | "كاش" | "تحويل" | "أخرى"
    val methodNote: String = "",
    val notes: String = "",
    val kind: String = "initial", // "initial" | "later" | "account"
    val allocationMode: String = "", // "" (legacy) | "opening_balance" | "invoice" | "total_account"
    val status: String = "active", // "active" | "ملغاة"
    @get:PropertyName("voided") @set:PropertyName("voided")
    var voided: Boolean = false,
    val voidedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun effectiveDate(): String = if (paymentDate.isNotBlank()) paymentDate else date
    @Exclude
    fun effectiveAllocationMode(): String = allocationMode.trim().lowercase()
    @Exclude
    fun isVoided(): Boolean = voided || status == "ملغاة" || status == "voided"
    fun methodLabelAr(): String = when (method) {
        "cash", "كاش" -> when {
            methodNote.contains("تحويل") || methodNote.contains("transfer", ignoreCase = true) -> "تحويل"
            methodNote.contains("أخرى") || methodNote.contains("اخرى") || methodNote.contains("other", ignoreCase = true) -> "أخرى"
            else -> "كاش"
        }
        "transfer", "تحويل" -> "تحويل"
        "other", "أخرى", "اخرى" -> "أخرى"
        else -> if (method.isBlank()) {
            when {
                methodNote.contains("تحويل") || methodNote.contains("transfer", ignoreCase = true) -> "تحويل"
                methodNote.contains("أخرى") || methodNote.contains("اخرى") || methodNote.contains("other", ignoreCase = true) -> "أخرى"
                else -> "كاش"
            }
        } else {
            method
        }
    }
    fun kindLabelAr(): String = when (kind) {
        "initial" -> "دفعة أولى عند إنشاء الفاتورة"
        "account" -> "دفعة على الحساب"
        else -> "دفعة لاحقة"
    }
}

// Refund document in users/{uid}/refunds/{refundId}
data class RefundRecord(
    val id: String = "",
    val customerId: String = "",
    val customerNameSnapshot: String = "",
    val customerPhoneSnapshot: String = "",
    val customerAddressSnapshot: String = "",
    val customerTypeSnapshot: String = "",
    val amount: Double = 0.0,
    val date: String = "", // dd/MM/yyyy
    val method: String = "cash",
    val notes: String = "",
    val createdAt: Timestamp? = null
)

data class SalesReturnItem(
    val productId: String = "",
    val productName: String = "",
    val sizeLabel: String = "",
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0
)

// Sales return document in users/{uid}/returns/{id}
data class SalesReturn(
    val id: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerNameSnapshot: String = "",
    val date: String = "",
    val items: List<SalesReturnItem> = emptyList(),
    val total: Double = 0.0,
    val notes: String = "",
    val createdAt: Timestamp? = null
)

// Trash document in users/{uid}/trash/{trashId}
data class TrashItem(
    val id: String = "",
    val type: String = "", // "customer" | "product" | "raw_material" | "supplier" | "experiment" | "invoice"
    val originalCollection: String = "", // "customers" | "products" | "rawMaterials" | "suppliers" | "experiments"
    val originalId: String = "",
    val data: Map<String, Any?> = emptyMap(),
    val label: String = "",
    val summary: String = "",
    val deletedAt: Timestamp? = null,
    val deletedBy: String = ""
) {
    fun typeLabelAr(): String = when (type) {
        "customer" -> "عميل / مزارع"
        "product" -> "صنف / عبوة"
        "raw_material" -> "مادة خام"
        "supplier" -> "مورد"
        "experiment" -> "تجربة حقلية"
        "invoice" -> "فاتورة"
        else -> type
    }
}

// Ledger entry types for Running Account (الحساب الجاري)
enum class LedgerEntryType(val labelAr: String) {
    OPENING_BALANCE("مديونية سابقة"),
    INVOICE("فاتورة"),
    PAYMENT_AT_SALE("دفعة عند البيع"),
    PAYMENT_INVOICE("دفعة"),
    PAYMENT_ACCOUNT("دفعة على الحساب"),
    REFUND("رد مبلغ"),
    SALES_RETURN("مرتجع"),
    CANCELLED_INVOICE("فاتورة ملغاة")
}

data class LedgerEntry(
    val id: String,
    val type: LedgerEntryType,
    val date: String,
    val title: String,
    val description: String,
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val runningBalance: Double = 0.0,
    val relatedInvoiceId: String? = null,
    val relatedPaymentId: String? = null,
    val relatedInvoice: Invoice? = null,
    val relatedPayment: PaymentRecord? = null,
    val isCancelled: Boolean = false,
    val sortMillis: Long = 0L,
    val tieOrder: Int = 0
)

data class CustomerAccountComputation(
    val customerId: String,
    val previousBalance: Double = 0.0,
    val currentBalance: Double = 0.0,
    val totalSales: Double = 0.0,
    val totalPayments: Double = 0.0,
    val totalRefunds: Double = 0.0,
    val lastPaymentDate: String = "",
    val ledgerEntries: List<LedgerEntry> = emptyList()
) {
    fun balanceStatus(): String {
        return when {
            currentBalance > 0.001 -> "عليه (${AgroFormatter.formatMoney(currentBalance)})"
            currentBalance < -0.001 -> "له (رصيد دائن: ${AgroFormatter.formatMoney(-currentBalance)})"
            else -> "خالص"
        }
    }
}

data class InvoiceAllocationResult(
    val invoiceId: String,
    val total: Double,
    val allocatedPaid: Double,
    val remaining: Double,
    val status: String // "paid" (مسدد) | "partial" (جزئي) | "unpaid" (غير مسدد)
)

// Stock Movement document in users/{uid}/stockMovements/{movementId}
data class StockMovement(
    val id: String = "",
    val type: String = "", // incoming | outgoing | sale | edit_adjustment | cancel_return | stocktake
    val productId: String = "",
    val productName: String = "",
    val sizeLabel: String = "",
    val quantityChange: Double = 0.0, // signed (+ or -)
    val quantityBefore: Double = 0.0,
    val quantityAfter: Double = 0.0,
    val date: String = "", // dd/MM/yyyy
    val party: String = "", // supplier, destination, reason
    val notes: String = "",
    val relatedInvoiceId: String = "",
    val relatedExperimentId: String = "",
    val relatedVoucherId: String = "",
    val rawIncomingId: String = "",
    val createdAt: Timestamp? = null
) {
    fun typeLabelAr(): String = when (type) {
        "incoming" -> "وارد"
        "outgoing" -> "صادر"
        "sale" -> "بيع (فاتورة)"
        "adjustment" -> "تسوية"
        "edit_adjustment" -> "تعديل رصيد"
        "cancel_return" -> "مرتجع إلغاء"
        "return" -> "مرتجع"
        "stocktake" -> "جرد فعلي"
        "experiment" -> "صرف عينات تجربة"
        "experiment_return" -> "مرتجع عينات تجربة"
        "raw_incoming" -> "وارد مواد خام"
        "merge" -> "دمج صنف مكرر"
        else -> type
    }
}

// Raw Material in users/{uid}/rawMaterials/{id}
data class RawMaterial(
    val id: String = "",
    val name: String = "",
    val unit: String = "كجم", // كجم / لتر / طن / جم / إلخ
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

// Supplier in users/{uid}/suppliers/{id}
data class Supplier(
    val id: String = "",
    val name: String = "",
    val phone: String = "", // OPTIONAL, never required
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun totalPurchases(incomings: List<RawIncoming>): Double =
        incomings.filter { it.supplierId == id }.sumOf { it.totalCost }

    fun totalCredit(incomings: List<RawIncoming>): Double =
        incomings.filter { it.supplierId == id && it.paymentMethod == "آجل" }.sumOf { it.totalCost }
}

// Raw Material Incoming document in users/{uid}/rawIncoming/{id}
data class RawIncoming(
    val id: String = "",
    val rawMaterialId: String = "",
    val rawMaterialNameSnapshot: String = "",
    val supplierId: String = "",
    val supplierNameSnapshot: String = "",
    val supplierPhoneSnapshot: String = "",
    val unitPrice: Double = 0.0,
    val quantity: Double = 0.0,
    val totalCost: Double = 0.0, // unitPrice * quantity
    val date: String = "", // dd/MM/yyyy
    val paymentMethod: String = "مقدمًا", // "مقدمًا" | "آجل"
    val notes: String = "",
    val createdAt: Timestamp? = null
)

// Outgoing Voucher line item
data class OutgoingLineItem(
    val productId: String = "",
    val productName: String = "",
    val sizeLabel: String = "",
    val quantity: Double = 0.0,
    val quantityNote: String = "", // Optional free text note, never affects stock
    val notes: String = ""
)

// Outgoing Voucher in users/{uid}/outgoingVouchers/{id}
data class OutgoingVoucher(
    val id: String = "",
    val internalNumber: String = "", // OUT-0001
    val date: String = "", // dd/MM/yyyy
    val officerInCharge: String = "", // Mandatory: اسم المسؤول عن العملية
    val category: String = "رش", // "رش" | "تسميد" | "نوع آخر"
    val categoryOther: String = "",
    val destinationReason: String = "", // الوجهة / السبب
    val items: List<OutgoingLineItem> = emptyList(),
    val totalValue: Double = 0.0, // Optional: قيمة العملية
    val notes: String = "",
    val createdAt: Timestamp? = null
) {
    fun categoryLabelAr(): String = when (category) {
        "رش" -> "رش"
        "تسميد" -> "تسميد"
        else -> if (categoryOther.isNotBlank()) categoryOther else "نوع آخر"
    }
}

fun StockMovement.toOutgoingVoucherFallback(): OutgoingVoucher {
    return OutgoingVoucher(
        id = id,
        internalNumber = if (relatedVoucherId.isNotBlank()) relatedVoucherId else "OUT-${id.takeLast(4).uppercase()}",
        date = date,
        officerInCharge = party.ifBlank { "المسؤول عن العملية" },
        destinationReason = party,
        items = listOf(
            OutgoingLineItem(
                productId = productId,
                productName = productName,
                sizeLabel = sizeLabel,
                quantity = Math.abs(quantityChange),
                quantityNote = "",
                notes = notes
            )
        ),
        notes = notes,
        createdAt = createdAt
    )
}

// Incoming Voucher line item
data class IncomingVoucherLineItem(
    val productId: String = "",
    val productName: String = "",
    val baseName: String = "",
    val sizeValue: Double = 0.0,
    val sizeUnit: String = "",
    val quantity: Double = 0.0,
    val notes: String = ""
)

// Incoming Voucher in users/{uid}/incomingVouchers/{id}
data class IncomingVoucher(
    val id: String = "",
    val number: String = "", // IN-0001
    val internalNumber: String = "", // IN-0001
    val date: String = "", // dd/MM/yyyy
    val source: String = "من المصنع", // المصدر (default "من المصنع")
    val voucherType: String = "", // "compounds" | "pesticides" | "raw"
    val classification: String = "", // "fertilizer" | "spray" | "insecticide" | "fungicide" | "herbicide"
    val notes: String = "",
    val receiverName: String = "",
    val responsibleName: String = "",
    val lines: List<IncomingVoucherLineItem> = emptyList(),
    val createdAt: Timestamp? = null
)

fun StockMovement.toIncomingVoucherFallback(): IncomingVoucher {
    return IncomingVoucher(
        id = id,
        number = if (relatedVoucherId.isNotBlank()) relatedVoucherId else "IN-${id.takeLast(4).uppercase()}",
        internalNumber = if (relatedVoucherId.isNotBlank()) relatedVoucherId else "IN-${id.takeLast(4).uppercase()}",
        date = date,
        source = party.ifBlank { "من المصنع" },
        lines = listOf(
            IncomingVoucherLineItem(
                productId = productId,
                productName = productName,
                baseName = productName,
                sizeValue = 0.0,
                sizeUnit = sizeLabel,
                quantity = Math.abs(quantityChange),
                notes = notes
            )
        ),
        notes = notes,
        createdAt = createdAt
    )
}


// Single sample line used in an experiment
data class ExperimentSample(
    val productId: String = "",
    val productName: String = "",
    val sizeLabel: String = "",
    val quantity: Double = 0.0
)

// Experiment document in users/{uid}/experiments/{experimentId}
data class Experiment(
    val id: String = "",
    val internalNumber: String = "", // e.g. EXP-0001
    val type: String = "تجربة مزرعة", // "تجربة مزرعة" | "تجربة مزارع"
    val source: String = "من المخزن", // "من المخزن" | "من المصنع"
    val location: String = "", // المكان
    val areaValue: Double = 1.0, // المساحة
    val areaUnit: String = "فدان", // فدان / قيراط / سهم / متر مربع
    val date: String = "", // dd/MM/yyyy
    val cropType: String = "", // نوع المحصول
    val samples: List<ExperimentSample> = emptyList(), // العينات المستخدمة
    val ownerName: String = "", // اسم صاحب التجربة
    val treatmentNumber: String = "", // رقم المعاملة
    val notes: String = "", // ملاحظات
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun areaLabel(): String = "$areaValue $areaUnit"
    fun isWarehouse(): Boolean = source == "من المخزن" || source == "warehouse"
}

// Physical Inventory / Stocktake document in users/{uid}/stocktakes/{id}
data class StocktakeRecord(
    val id: String = "",
    val date: String = "",
    val productId: String = "",
    val name: String = "",
    val size: String = "",
    val previousQuantity: Double = 0.0,
    val actualQuantity: Double = 0.0,
    val difference: Double = 0.0,
    val note: String = "",
    val userEmail: String = "",
    val createdAt: Timestamp? = null
)

// Audit Log entry in users/{uid}/auditLog/{id} (append-only)
data class AuditLogEntry(
    val id: String = "",
    val actionType: String = "",
    val description: String = "",
    val relatedType: String = "",
    val relatedId: String = "",
    val relatedLabel: String = "",
    val userEmail: String = "",
    val createdAt: Timestamp? = null
)

// Customer Visit document in users/{uid}/visits/{visitId}
data class Visit(
    val id: String = "",
    val visitDate: String = "", // dd/MM/yyyy, western digits
    val visitTime: String = "", // HH:mm
    val customerId: String = "", // blank for a prospect that is not in the customers list
    val customerName: String = "",
    val phone: String = "",
    val area: String = "", // المنطقة أو المكان
    val category: String = "target", // "current" | "target" | "not_target" | "not_possible"
    val firstVisit: Boolean = true,
    val notes: String = "",
    val nextVisitDate: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

fun visitCategoryLabel(category: String): String = when (category) {
    "current" -> "عميل حالي"
    "target" -> "عميل مستهدف"
    "not_target" -> "عميل غير مستهدف"
    "not_possible" -> "لا يمكن التعامل معه"
    else -> "عميل مستهدف"
}

