package com.example.data.util

import com.example.data.model.Customer
import com.example.data.model.CustomerAccountComputation
import com.example.data.model.DuplicateMergeGroup
import com.example.data.model.Experiment
import com.example.data.model.Invoice
import com.example.data.model.InvoiceAllocationResult
import com.example.data.model.InvoiceLineItem
import com.example.data.model.LedgerEntry
import com.example.data.model.LedgerEntryType
import com.example.data.model.OutgoingVoucher
import com.example.data.model.PackageSize
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.example.data.model.StockMovement
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pure functions encapsulating core business rules and calculations for AGRO CORTEX:
 * - Sales types & stock deductions (Warehouse vs Factory)
 * - Farmer sales restrictions
 * - Edit difference corrections
 * - Source switching (Warehouse <-> Factory)
 * - Invoice cancellation & stock returns
 * - Payment math & advances
 * - 14-day retention calculation
 * - Backup validation
 * - Printed invoice compliance
 */
data class AllocatedPaymentPart(
    val payment: PaymentRecord,
    val invoiceId: String,
    val amount: Double,
    val fromAccountPool: Boolean
)

object AgroBusinessLogic {

    const val RETENTION_DAYS = 14
    const val RETENTION_MILLIS = RETENTION_DAYS * 24L * 60L * 60L * 1000L

    /**
     * T1: Creates a product variant with both prices.
     */
    fun createProductVariant(
        name: String,
        packageSize: PackageSize,
        category: String,
        customerPrice: Double,
        farmerPrice: Double,
        minStock: Double
    ): ProductVariant {
        return ProductVariant(
            name = name.trim(),
            sizeValue = packageSize.value,
            sizeUnit = packageSize.unit,
            category = category.trim(),
            customerPrice = customerPrice,
            farmerPrice = farmerPrice,
            minStock = minStock,
            quantity = 0.0
        )
    }

    /**
     * T2: Incoming stock calculation.
     */
    fun calculateIncomingStock(currentStock: Double, incomingQuantity: Double): Double {
        require(incomingQuantity > 0) { "الكمية الواردة يجب أن تكون أكبر من الصفر" }
        return currentStock + incomingQuantity
    }

    /**
     * T3, T4, T5, T6: Stock validation and deduction for sales.
     * Returns the new stock level if valid, or throws IllegalArgumentException with clear Arabic message.
     */
    fun calculateSaleStockDeduction(
        currentStock: Double,
        quantityToSell: Double,
        saleType: String, // "customer" or "farmer"
        source: String,   // "warehouse" or "factory"
        allowNegativeStock: Boolean = false
    ): Double {
        require(quantityToSell > 0) { "الكمية المباعة يجب أن تكون أكبر من الصفر" }

        // Customer sale from Factory: no stock check, no deduction, always allowed
        if (saleType == "customer" && source == "factory") {
            return currentStock
        }

        // Warehouse sale (Customer from warehouse OR Farmer sale):
        if (!allowNegativeStock && currentStock < quantityToSell) {
            val typeStr = if (saleType == "farmer") "مبيعات المزارعين" else "مبيعات المخزن"
            throw IllegalArgumentException("الكمية المتاحة في المخزن غير كافية لـ $typeStr: متوفر $currentStock عبوة فقط، والمطلوب $quantityToSell عبوة")
        }

        return currentStock - quantityToSell
    }

    /**
     * T7: Initial payment and remaining calculations.
     */
    fun calculatePaymentSplits(total: Double, paymentMethod: String, advanceAmount: Double = 0.0): Pair<Double, Double> {
        require(total >= 0) { "إجمالي الفاتورة لا يمكن أن يكون سالباً" }
        return when (paymentMethod) {
            "cash" -> Pair(total, 0.0)
            "credit" -> Pair(0.0, total)
            "down_payment", "advance" -> {
                require(advanceAmount > 0) { "مبلغ الدفعة المقدمة يجب أن يكون أكبر من الصفر" }
                require(advanceAmount <= total) { "مبلغ الدفعة المقدمة لا يمكن أن يتجاوز إجمالي الفاتورة" }
                Pair(advanceAmount, total - advanceAmount)
            }
            else -> Pair(total, 0.0)
        }
    }

    /**
     * T8: Later payment calculation on existing invoice.
     */
    fun calculateLaterPayment(currentPaid: Double, currentRemaining: Double, paymentAmount: Double): Pair<Double, Double> {
        require(paymentAmount > 0) { "مبلغ الدفعة يجب أن يكون أكبر من الصفر" }
        require(paymentAmount <= currentRemaining) { "مبلغ الدفعة ($paymentAmount) يتجاوز الرصيد المتبقي المستحق ($currentRemaining)" }
        val newPaid = currentPaid + paymentAmount
        val newRemaining = currentRemaining - paymentAmount
        return Pair(newPaid, newRemaining)
    }

    /**
     * T9: Stock correction for editing invoice quantities:
     * Returns the quantity difference that should be added to or removed from warehouse.
     * E.g. original 10 -> new 7 => returns +3 (add 3 back to warehouse).
     */
    fun calculateEditQuantityDifference(originalQuantity: Double, newQuantity: Double): Double {
        return originalQuantity - newQuantity
    }

    /**
     * T10: Source change adjustments:
     * - Warehouse -> Factory: Return original warehouse quantity (+originalQuantity)
     * - Factory -> Warehouse: Check and deduct new quantity (-newQuantity)
     */
    fun calculateSourceChangeAdjustment(
        oldSource: String,
        newSource: String,
        oldQuantity: Double,
        newQuantity: Double,
        currentWarehouseStock: Double,
        allowNegativeStock: Boolean = false
    ): Double {
        if (oldSource == "warehouse" && newSource == "factory") {
            // Returned to warehouse
            return oldQuantity
        }
        if (oldSource == "factory" && newSource == "warehouse") {
            // Must deduct from warehouse
            if (!allowNegativeStock && currentWarehouseStock < newQuantity) {
                throw IllegalArgumentException("لا يمكن التحويل للمخزن: الرصيد المتوفر ($currentWarehouseStock) غير كافٍ لصرف ($newQuantity)")
            }
            return -newQuantity
        }
        // Same source: difference
        return if (newSource == "warehouse") oldQuantity - newQuantity else 0.0
    }

    /**
     * T11, T12: Cancel invoice stock return.
     * If source was warehouse, stock is returned (+quantity).
     * If factory, stock remains unchanged (0.0).
     */
    fun calculateCancelStockReturn(source: String, quantity: Double): Double {
        return if (source == "warehouse") quantity else 0.0
    }

    /**
     * T15: Retention remaining formatting in Arabic.
     */
    fun formatRetentionRemaining(cancelledAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val elapsed = nowMillis - cancelledAtMillis
        val remainingMillis = RETENTION_MILLIS - elapsed
        if (remainingMillis <= 0) return "منتهية الصلاحية (مؤهلة للحذف)"

        val hours = remainingMillis / (1000 * 60 * 60)
        val days = hours / 24
        val remHours = hours % 24

        return when {
            days > 10 -> "متبقي $days يومًا"
            days in 3..10 -> if (remHours > 0) "متبقي $days أيام و$remHours ساعة" else "متبقي $days أيام"
            days == 2L -> if (remHours > 0) "متبقي يومان و$remHours ساعة" else "متبقي يومان"
            days == 1L -> if (remHours > 0) "متبقي يوم واحد و$remHours ساعة" else "متبقي يوم واحد"
            else -> "متبقي أقل من يوم ($remHours ساعة)"
        }
    }

    /**
     * T16: Check if cancelled invoice is older than 14 days and eligible for deletion.
     */
    fun isEligibleFor14DayPurge(cancelledAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return (nowMillis - cancelledAtMillis) >= RETENTION_MILLIS
    }

    /**
     * T17, T18: Validate backup ownership by matching UIDs.
     */
    fun validateBackupUid(backupUid: String, currentUid: String): Boolean {
        return backupUid.isNotBlank() && backupUid == currentUid
    }

    /**
     * T19: Validates printed invoice compliance.
     * Must contain ONLY the 5 required sections, and NOT show internal invoice number,
     * previous balance, payments, remaining balance, or settlement boxes.
     */
    fun validatePrintedInvoiceHtml(html: String): Boolean {
        val containsHeader = html.contains("أجرو كورتكس") && html.contains("AGRO CORTEX") && html.contains("الأسمدة والمخصبات الزراعية")
        val containsTitle = html.contains("فاتورة مبيعات")
        val containsTotalLine = html.contains("إجمالي العملية:")

        // Disallowed elements in printed layout
        val disallowedInvoiceNumberHeader = html.contains("رقم الفاتورة:") || html.contains("كود الفاتورة:")
        val disallowedPrevBalance = html.contains("الرصيد السابق")
        val disallowedRemaining = html.contains("المتبقي:") || html.contains("الرصيد المدين:")
        val disallowedSettlement = html.contains("صندوق تسوية") || html.contains("جدول السداد")

        return containsHeader && containsTitle && containsTotalLine &&
                !disallowedInvoiceNumberHeader && !disallowedPrevBalance &&
                !disallowedRemaining && !disallowedSettlement
    }

    /**
     * Parses dd/MM/yyyy date string to milliseconds.
     */
    fun parseDateToMillis(dateStr: String): Long {
        return try {
            val parts = dateStr.trim().split("/")
            if (parts.size == 3) {
                val d = parts[0].toIntOrNull() ?: 1
                val m = parts[1].toIntOrNull() ?: 1
                val y = parts[2].toIntOrNull() ?: 2026
                val cal = Calendar.getInstance()
                cal.set(y, m - 1, d, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            } else 0L
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * Allocates payments to active invoices for a customer:
     * - First applies payments linked to a specific invoice (capped at invoice total; excess goes to general pool).
     * - Then allocates general payments (invoiceId empty or excess) to active invoices oldest first.
     */
    fun allocatePaymentsToInvoices(
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        openingRemaining: Double? = null,
        returns: List<SalesReturn> = emptyList()
    ): Map<String, InvoiceAllocationResult> {
        val activeInvoices = invoices.filter { it.isActive() }
            .sortedWith(compareBy({ parseDateToMillis(it.date) }, { it.createdAt?.seconds ?: 0L }))

        val returnsByInvoice = returns
            .filter { it.invoiceId.isNotBlank() }
            .groupBy { it.invoiceId.trim() }
            .mapValues { (_, list) -> AgroFormatter.roundTo2(list.sumOf { it.total }) }

        fun netTotalOf(inv: Invoice): Double =
            maxOf(0.0, AgroFormatter.roundTo2(inv.total - (returnsByInvoice[inv.id] ?: 0.0)))

        val validPayments = payments.filter { !it.isVoided() }

        val invoicePaidMap = mutableMapOf<String, Double>()
        var generalPool = 0.0
        var accountPool = 0.0

        for (p in validPayments) {
            val mode = p.effectiveAllocationMode()
            if (mode == "opening_balance") {
                continue
            }
            if (mode == "total_account") {
                if (openingRemaining != null) {
                    accountPool += p.amount
                }
                continue
            }
            val invId = p.invoiceId.trim()
            if (invId.isNotEmpty() && activeInvoices.any { it.id == invId }) {
                val inv = activeInvoices.first { it.id == invId }
                val invNet = netTotalOf(inv)
                val currentAssigned = invoicePaidMap[invId] ?: 0.0
                val capacity = maxOf(0.0, invNet - currentAssigned)
                if (p.amount <= capacity) {
                    invoicePaidMap[invId] = currentAssigned + p.amount
                } else {
                    invoicePaidMap[invId] = invNet
                    generalPool += (p.amount - capacity)
                }
            } else {
                generalPool += p.amount
            }
        }

        if (openingRemaining != null) {
            generalPool += maxOf(0.0, accountPool - openingRemaining)
        }

        // Allocate generalPool to active invoices oldest first
        for (inv in activeInvoices) {
            val currentAssigned = invoicePaidMap[inv.id] ?: 0.0
            val needed = maxOf(0.0, netTotalOf(inv) - currentAssigned)
            if (needed > 0 && generalPool > 0) {
                val toApply = minOf(needed, generalPool)
                invoicePaidMap[inv.id] = currentAssigned + toApply
                generalPool -= toApply
            }
        }

        val result = mutableMapOf<String, InvoiceAllocationResult>()
        for (inv in activeInvoices) {
            val paid = AgroFormatter.roundTo2(invoicePaidMap[inv.id] ?: 0.0)
            val rem = AgroFormatter.roundTo2(maxOf(0.0, netTotalOf(inv) - paid))
            val status = when {
                rem <= 0.001 -> "paid"
                paid > 0.001 -> "partial"
                else -> "unpaid"
            }
            result[inv.id] = InvoiceAllocationResult(
                invoiceId = inv.id,
                total = inv.total,
                allocatedPaid = paid,
                remaining = rem,
                status = status
            )
        }
        return result
    }

    /**
     * Breaks out every payment contribution applied to each active invoice, reproducing the exact
     * rules of [allocatePaymentsToInvoices] so UI/print views can list both direct invoice payments
     * and pooled "على الحساب" / overflow portions allocated oldest-invoice-first.
     */
    fun paymentPartsForInvoices(
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        openingRemaining: Double? = null,
        returns: List<SalesReturn> = emptyList()
    ): Map<String, List<AllocatedPaymentPart>> {
        val activeInvoices = invoices.filter { it.isActive() }
            .sortedWith(compareBy({ parseDateToMillis(it.date) }, { it.createdAt?.seconds ?: 0L }))

        if (activeInvoices.isEmpty()) return emptyMap()

        val returnsByInvoice = returns
            .filter { it.invoiceId.isNotBlank() }
            .groupBy { it.invoiceId.trim() }
            .mapValues { (_, list) -> AgroFormatter.roundTo2(list.sumOf { it.total }) }

        fun netTotalOf(inv: Invoice): Double =
            maxOf(0.0, AgroFormatter.roundTo2(inv.total - (returnsByInvoice[inv.id] ?: 0.0)))

        val activeInvoiceMap = activeInvoices.associateBy { it.id }
        val validPayments = payments.filter { !it.isVoided() }
            .sortedWith(
                compareBy(
                    { parseDateToMillis(it.effectiveDate()) },
                    { it.createdAt?.seconds ?: 0L },
                    { it.createdAt?.nanoseconds ?: 0 },
                    { it.id }
                )
            )

        data class PoolChunk(
            val payment: PaymentRecord,
            var remaining: Double
        )

        val invoicePaidMap = mutableMapOf<String, Double>()
        val partsByInvoice = mutableMapOf<String, MutableList<AllocatedPaymentPart>>()
        activeInvoices.forEach { partsByInvoice[it.id] = mutableListOf() }
        val poolChunks = mutableListOf<PoolChunk>()
        var openingLeft = openingRemaining ?: 0.0

        for (p in validPayments) {
            if (p.amount <= 0.0) continue
            val mode = p.effectiveAllocationMode()
            if (mode == "opening_balance") continue
            if (mode == "total_account") {
                if (openingRemaining != null) {
                    val absorbed = minOf(openingLeft, p.amount)
                    openingLeft -= absorbed
                    val rest = p.amount - absorbed
                    if (rest > 0.0001) {
                        poolChunks.add(PoolChunk(payment = p, remaining = rest))
                    }
                }
                continue
            }
            val invId = p.invoiceId.trim()
            val targetInv = if (invId.isNotEmpty()) activeInvoiceMap[invId] else null
            if (targetInv != null) {
                val targetNet = netTotalOf(targetInv)
                val currentAssigned = invoicePaidMap[invId] ?: 0.0
                val capacity = maxOf(0.0, targetNet - currentAssigned)
                if (p.amount <= capacity) {
                    val applied = AgroFormatter.roundTo2(p.amount)
                    if (applied > 0.0) {
                        partsByInvoice.getOrPut(invId) { mutableListOf() }.add(
                            AllocatedPaymentPart(
                                payment = p,
                                invoiceId = invId,
                                amount = applied,
                                fromAccountPool = false
                            )
                        )
                    }
                    invoicePaidMap[invId] = currentAssigned + p.amount
                } else {
                    val applied = AgroFormatter.roundTo2(capacity)
                    if (applied > 0.0) {
                        partsByInvoice.getOrPut(invId) { mutableListOf() }.add(
                            AllocatedPaymentPart(
                                payment = p,
                                invoiceId = invId,
                                amount = applied,
                                fromAccountPool = false
                            )
                        )
                    }
                    invoicePaidMap[invId] = targetNet
                    val overflow = p.amount - capacity
                    if (overflow > 0.0001) {
                        poolChunks.add(PoolChunk(payment = p, remaining = overflow))
                    }
                }
            } else {
                poolChunks.add(PoolChunk(payment = p, remaining = p.amount))
            }
        }

        // Allocate pool chunks to active invoices oldest first
        var chunkIdx = 0
        for (inv in activeInvoices) {
            val currentAssigned = invoicePaidMap[inv.id] ?: 0.0
            var needed = maxOf(0.0, netTotalOf(inv) - currentAssigned)
            while (needed > 0.0001 && chunkIdx < poolChunks.size) {
                val chunk = poolChunks[chunkIdx]
                if (chunk.remaining <= 0.0001) {
                    chunkIdx++
                    continue
                }
                val toApply = minOf(needed, chunk.remaining)
                val roundedPart = AgroFormatter.roundTo2(toApply)
                if (roundedPart > 0.0) {
                    partsByInvoice.getOrPut(inv.id) { mutableListOf() }.add(
                        AllocatedPaymentPart(
                            payment = chunk.payment,
                            invoiceId = inv.id,
                            amount = roundedPart,
                            fromAccountPool = true
                        )
                    )
                }
                invoicePaidMap[inv.id] = (invoicePaidMap[inv.id] ?: 0.0) + toApply
                chunk.remaining -= toApply
                needed -= toApply
                if (chunk.remaining <= 0.0001) {
                    chunkIdx++
                }
            }
        }

        return partsByInvoice.mapValues { (_, list) ->
            list.sortedWith(
                compareBy(
                    { parseDateToMillis(it.payment.effectiveDate()) },
                    { it.payment.createdAt?.seconds ?: 0L },
                    { it.fromAccountPool },
                    { it.payment.id }
                )
            )
        }
    }

    /**
     * Sum of active (non-voided) payments explicitly allocated to the customer's opening balance.
     */
    fun openingBalancePaid(
        customerId: String,
        payments: List<PaymentRecord>
    ): Double {
        if (customerId.isBlank()) return 0.0
        return AgroFormatter.roundTo2(
            payments.filter {
                !it.isVoided() &&
                    it.customerId == customerId &&
                    it.effectiveAllocationMode() == "opening_balance"
            }.sumOf { it.amount }
        )
    }

    /**
     * Remaining opening balance after subtracting payments explicitly marked "opening_balance".
     * Payments marked "total_account", "invoice", or legacy "" do not reduce opening balance outstanding.
     */
    fun openingBalanceRemaining(
        customer: Customer?,
        payments: List<PaymentRecord>
    ): Double {
        if (customer == null || customer.openingBalance <= 0.0) return 0.0
        val paid = openingBalancePaid(customer.id, payments)
        return AgroFormatter.roundTo2(maxOf(0.0, customer.openingBalance - paid))
    }

    fun openingRemainingAfterAccountPool(customer: Customer?, payments: List<PaymentRecord>): Double {
        if (customer == null) return 0.0
        val base = openingBalanceRemaining(customer, payments)
        val pool = payments.filter { !it.isVoided() && it.customerId == customer.id && it.effectiveAllocationMode() == "total_account" }.sumOf { it.amount }
        return AgroFormatter.roundTo2(maxOf(0.0, base - pool))
    }

    /**
     * Computes Running Account (الحساب الجاري):
     * Balance = Σ(total of active invoices) - Σ(payments) + Σ(refunds).
     * Chronological order:
     * - "فاتورة" (debit = total)
     * - "دفعة عند البيع" (credit = initial payment of invoice)
     * - "دفعة" (credit = payment with invoiceId)
     * - "دفعة على الحساب" (credit = general payment)
     * - "رد مبلغ" (debit = refund)
     * - "فاتورة ملغاة" (zero effect, shown only when showCancelled is true)
     */
    fun computeAccount(
        customerId: String,
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        refunds: List<RefundRecord> = emptyList(),
        fromDate: String? = null,
        toDate: String? = null,
        allCustomers: List<Customer> = emptyList(),
        customer: Customer? = null,
        salesReturns: List<SalesReturn> = emptyList()
    ): CustomerAccountComputation {
        val resolvedCustomer = allCustomers.find { it.id == customerId } ?: customer
        val custInvoices = if (allCustomers.isNotEmpty()) {
            val matchCustomer = resolvedCustomer ?: Customer(id = customerId)
            invoices.filter { AgroFormatter.invoiceBelongsToCustomer(it, matchCustomer, allCustomers) }
        } else {
            invoices.filter { it.customerId == customerId }
        }
        val custInvoiceIds = custInvoices.map { it.id }.filter { it.isNotBlank() }.toSet()
        val custPayments = payments.filter { p ->
            !p.isVoided() && (p.customerId == customerId || (p.invoiceId.isNotBlank() && p.invoiceId in custInvoiceIds))
        }
        val custRefunds = refunds.filter { it.customerId == customerId }
        val custSalesReturns = salesReturns.filter { sr ->
            sr.customerId == customerId || (sr.invoiceId.isNotBlank() && sr.invoiceId in custInvoiceIds)
        }

        val fromMillis = fromDate?.takeIf { it.isNotBlank() }?.let { parseDateToMillis(it) }
        val toMillis = toDate?.takeIf { it.isNotBlank() }?.let { parseDateToMillis(it) + 86400000L - 1L }

        data class RawEntry(
            val id: String,
            val dateStr: String,
            val dateMillis: Long,
            val tieOrder: Int,
            val createdAtMillis: Long,
            val type: LedgerEntryType,
            val title: String,
            val description: String,
            val debit: Double,
            val credit: Double,
            val relatedInvoiceId: String?,
            val relatedPaymentId: String?,
            val relatedInvoice: Invoice?,
            val relatedPayment: PaymentRecord?,
            val isCancelled: Boolean
        )

        val rawList = mutableListOf<RawEntry>()

        // 0. Opening balance (مديونية سابقة)
        if (resolvedCustomer != null && resolvedCustomer.openingBalance > 0.0) {
            val openingAmount = AgroFormatter.roundTo2(resolvedCustomer.openingBalance)
            if (openingAmount > 0.0) {
                val createdTs = resolvedCustomer.createdAt
                val openingDateStr = if (createdTs != null) {
                    SimpleDateFormat("dd/MM/yyyy", Locale.US).format(createdTs.toDate())
                } else {
                    AgroFormatter.currentDateString()
                }
                val dMillis = parseDateToMillis(openingDateStr)
                val cMillis = (createdTs?.seconds ?: 0L) * 1000L
                rawList.add(
                    RawEntry(
                        id = "opening_${resolvedCustomer.id.ifBlank { customerId }}",
                        dateStr = openingDateStr,
                        dateMillis = dMillis,
                        tieOrder = -1,
                        createdAtMillis = cMillis,
                        type = LedgerEntryType.OPENING_BALANCE,
                        title = "مديونية سابقة",
                        description = "مديونية سابقة قبل استخدام التطبيق",
                        debit = openingAmount,
                        credit = 0.0,
                        relatedInvoiceId = null,
                        relatedPaymentId = null,
                        relatedInvoice = null,
                        relatedPayment = null,
                        isCancelled = false
                    )
                )
            }
        }

        // 1. Invoices
        for (inv in custInvoices) {
            val dMillis = parseDateToMillis(inv.date)
            val cMillis = (inv.createdAt?.seconds ?: 0L) * 1000L
            val isCanc = inv.isCancelled()

            val itemsSummary = inv.items.joinToString("، ") {
                "${AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel)} (${AgroFormatter.formatQuantity(it.quantity)})"
            }
            val desc = "${inv.saleTypeLabelAr()} - ${inv.sourceLabelAr()}${if (itemsSummary.isNotBlank()) " | $itemsSummary" else ""}"

            if (!isCanc) {
                rawList.add(
                    RawEntry(
                        id = "inv_${inv.id}",
                        dateStr = inv.date,
                        dateMillis = dMillis,
                        tieOrder = 0,
                        createdAtMillis = cMillis,
                        type = LedgerEntryType.INVOICE,
                        title = "فاتورة ${inv.internalNumber}",
                        description = desc,
                        debit = inv.total,
                        credit = 0.0,
                        relatedInvoiceId = inv.id,
                        relatedPaymentId = null,
                        relatedInvoice = inv,
                        relatedPayment = null,
                        isCancelled = false
                    )
                )
            } else {
                rawList.add(
                    RawEntry(
                        id = "inv_canc_${inv.id}",
                        dateStr = inv.date,
                        dateMillis = dMillis,
                        tieOrder = 0,
                        createdAtMillis = cMillis,
                        type = LedgerEntryType.CANCELLED_INVOICE,
                        title = "فاتورة ملغاة (${inv.internalNumber})",
                        description = desc,
                        debit = 0.0,
                        credit = 0.0,
                        relatedInvoiceId = inv.id,
                        relatedPaymentId = null,
                        relatedInvoice = inv,
                        relatedPayment = null,
                        isCancelled = true
                    )
                )
            }
        }

        // 2. Payments
        for (p in custPayments) {
            val dStr = p.effectiveDate()
            val dMillis = parseDateToMillis(dStr)
            val cMillis = (p.createdAt?.seconds ?: 0L) * 1000L
            val isInitial = p.kind == "initial"
            val hasInv = p.invoiceId.isNotBlank()

            val mode = p.effectiveAllocationMode()
            val entryType = when {
                mode == "opening_balance" || mode == "total_account" -> LedgerEntryType.PAYMENT_ACCOUNT
                isInitial -> LedgerEntryType.PAYMENT_AT_SALE
                hasInv -> LedgerEntryType.PAYMENT_INVOICE
                else -> LedgerEntryType.PAYMENT_ACCOUNT
            }
            val title = when (entryType) {
                LedgerEntryType.PAYMENT_AT_SALE -> "دفعة عند البيع"
                LedgerEntryType.PAYMENT_INVOICE -> if (p.invoiceInternalNumberSnapshot.isNotBlank()) "دفعة (فاتورة ${p.invoiceInternalNumberSnapshot})" else "دفعة"
                else -> when (mode) {
                    "opening_balance" -> "دفعة (خصم من المديونية السابقة)"
                    "total_account" -> "دفعة (خصم من إجمالي الحساب)"
                    else -> "دفعة على الحساب"
                }
            }
            val desc = buildString {
                if (p.methodNote.isNotBlank()) append(p.methodNote)
                if (p.notes.isNotBlank()) {
                    if (isNotEmpty()) append(" - ")
                    append(p.notes)
                }
            }.ifBlank { title }

            rawList.add(
                RawEntry(
                    id = "pay_${p.id}",
                    dateStr = dStr,
                    dateMillis = dMillis,
                    tieOrder = if (isInitial) 1 else 2,
                    createdAtMillis = cMillis,
                    type = entryType,
                    title = title,
                    description = desc,
                    debit = 0.0,
                    credit = p.amount,
                    relatedInvoiceId = p.invoiceId.ifBlank { null },
                    relatedPaymentId = p.id,
                    relatedInvoice = custInvoices.firstOrNull { it.id == p.invoiceId },
                    relatedPayment = p,
                    isCancelled = false
                )
            )
        }

        // 3. Refunds
        for (rf in custRefunds) {
            val dMillis = parseDateToMillis(rf.date)
            val cMillis = (rf.createdAt?.seconds ?: 0L) * 1000L
            rawList.add(
                RawEntry(
                    id = "rf_${rf.id}",
                    dateStr = rf.date,
                    dateMillis = dMillis,
                    tieOrder = 3,
                    createdAtMillis = cMillis,
                    type = LedgerEntryType.REFUND,
                    title = "رد مبلغ",
                    description = rf.notes.ifBlank { "رد مبلغ للعميل" },
                    debit = rf.amount,
                    credit = 0.0,
                    relatedInvoiceId = null,
                    relatedPaymentId = null,
                    relatedInvoice = null,
                    relatedPayment = null,
                    isCancelled = false
                )
            )
        }

        // 4. Sales returns (مرتجع مبيعات - credit line)
        for (sr in custSalesReturns) {
            val dMillis = parseDateToMillis(sr.date)
            val cMillis = (sr.createdAt?.seconds ?: 0L) * 1000L
            val itemsSummary = sr.items.joinToString("، ") {
                "${AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel)} (${AgroFormatter.formatQuantity(it.quantity)})"
            }
            val desc = buildString {
                if (sr.invoiceNumber.isNotBlank()) append("فاتورة ${sr.invoiceNumber}")
                if (itemsSummary.isNotBlank()) {
                    if (isNotEmpty()) append(" | ")
                    append(itemsSummary)
                }
                if (sr.notes.isNotBlank()) {
                    if (isNotEmpty()) append(" - ")
                    append(sr.notes)
                }
            }.ifBlank { "مرتجع مبيعات" }

            rawList.add(
                RawEntry(
                    id = "sr_${sr.id}",
                    dateStr = sr.date,
                    dateMillis = dMillis,
                    tieOrder = 2,
                    createdAtMillis = cMillis,
                    type = LedgerEntryType.SALES_RETURN,
                    title = "مرتجع",
                    description = desc,
                    debit = 0.0,
                    credit = sr.total,
                    relatedInvoiceId = sr.invoiceId.ifBlank { null },
                    relatedPaymentId = null,
                    relatedInvoice = custInvoices.firstOrNull { it.id == sr.invoiceId },
                    relatedPayment = null,
                    isCancelled = false
                )
            )
        }

        // Sort all entries chronologically (oldest to newest)
        val sortedAll = rawList.sortedWith(
            compareBy<RawEntry> { it.dateMillis }
                .thenBy { it.tieOrder }
                .thenBy { it.createdAtMillis }
        )

        // Compute running balances
        var running = 0.0
        var prevBal = 0.0
        val finalEntries = mutableListOf<LedgerEntry>()

        var periodSales = 0.0
        var periodPayments = 0.0
        var periodRefunds = 0.0
        var lastPayDate = ""

        for (item in sortedAll) {
            val beforeFrom = fromMillis != null && item.dateMillis < fromMillis
            val afterTo = toMillis != null && item.dateMillis > toMillis
            val isPaymentEntry = item.type == LedgerEntryType.PAYMENT_AT_SALE ||
                item.type == LedgerEntryType.PAYMENT_INVOICE ||
                item.type == LedgerEntryType.PAYMENT_ACCOUNT

            if (!item.isCancelled) {
                running = AgroFormatter.roundTo2(running + item.debit - item.credit)
                if (isPaymentEntry && item.credit > 0) {
                    lastPayDate = item.dateStr
                }
            }

            if (beforeFrom) {
                prevBal = running
            } else if (!afterTo) {
                if (!item.isCancelled) {
                    if (item.type == LedgerEntryType.INVOICE) periodSales += item.debit
                    if (isPaymentEntry && item.credit > 0) periodPayments += item.credit
                    if (item.type == LedgerEntryType.REFUND) periodRefunds += item.debit
                }

                finalEntries.add(
                    LedgerEntry(
                        id = item.id,
                        type = item.type,
                        date = item.dateStr,
                        title = item.title,
                        description = item.description,
                        debit = item.debit,
                        credit = item.credit,
                        runningBalance = running,
                        relatedInvoiceId = item.relatedInvoiceId,
                        relatedPaymentId = item.relatedPaymentId,
                        relatedInvoice = item.relatedInvoice,
                        relatedPayment = item.relatedPayment,
                        isCancelled = item.isCancelled,
                        sortMillis = item.dateMillis,
                        tieOrder = item.tieOrder
                    )
                )
            }
        }

        return CustomerAccountComputation(
            customerId = customerId,
            previousBalance = AgroFormatter.roundTo2(prevBal),
            currentBalance = AgroFormatter.roundTo2(running),
            totalSales = AgroFormatter.roundTo2(if (fromMillis == null && toMillis == null) custInvoices.filter { it.isActive() }.sumOf { it.total } else periodSales),
            totalPayments = AgroFormatter.roundTo2(if (fromMillis == null && toMillis == null) custPayments.sumOf { it.amount } else periodPayments),
            totalRefunds = AgroFormatter.roundTo2(if (fromMillis == null && toMillis == null) custRefunds.sumOf { it.amount } else periodRefunds),
            lastPaymentDate = lastPayDate,
            ledgerEntries = finalEntries
        )
    }

    /**
     * Normalizes base names for robust duplicate detection (Arabic diacritics, alef forms, teh marbuta, etc.).
     */
    fun normalizeBaseName(name: String): String {
        return name.trim().lowercase()
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ة", "ه")
            .replace("ى", "ي")
            .replace(Regex("[ـ\\s]+"), " ")
    }

    /**
     * Generates a duplicate comparison key for variant: normalized baseName + sizeValue + shortUnit.
     */
    fun duplicateKey(variant: ProductVariant): String {
        val normBase = normalizeBaseName(variant.effectiveBaseName())
        val normVal = AgroFormatter.roundTo2(variant.sizeValue)
        val normUnit = AgroFormatter.shortUnit(variant.sizeUnit)
        return "$normBase|$normVal|$normUnit"
    }

    /**
     * Resolves references to merged variant IDs without rewriting historical records.
     */
    fun resolveProductId(productId: String, allVariants: List<ProductVariant>): String {
        if (productId.isBlank()) return ""
        var currentId = productId
        val visited = mutableSetOf<String>()
        while (visited.add(currentId)) {
            val variant = allVariants.find { it.id == currentId } ?: break
            val target = variant.mergedInto
            if (!target.isNullOrBlank() && target != currentId) {
                currentId = target
            } else {
                break
            }
        }
        return currentId
    }

    /**
     * Detects real duplicate variants across the catalogue, selecting the canonical variant
     * based on most activity history (or oldest creation), planning atomic merge and stock preservation.
     */
    fun detectDuplicateGroups(
        allVariants: List<ProductVariant>,
        invoices: List<Invoice>,
        movements: List<StockMovement>,
        experiments: List<Experiment>,
        outgoingVouchers: List<OutgoingVoucher> = emptyList()
    ): List<DuplicateMergeGroup> {
        val unmerged = allVariants.filter { it.mergedInto.isNullOrBlank() }.distinctBy { it.id }
        val groups = unmerged.groupBy { duplicateKey(it) }.filter { it.value.size > 1 }

        val result = mutableListOf<DuplicateMergeGroup>()
        for ((key, variants) in groups) {
            fun historyScore(v: ProductVariant): Long {
                val invCount = invoices.sumOf { inv -> inv.items.count { it.productId == v.id } }
                val movCount = movements.count { it.productId == v.id }
                val expCount = experiments.sumOf { exp -> exp.samples.count { it.productId == v.id } }
                val ovCount = outgoingVouchers.sumOf { ov -> ov.items.count { it.productId == v.id } }
                return (invCount * 100L) + (movCount * 10L) + (expCount * 5L) + ovCount.toLong()
            }

            val sorted = variants.sortedWith { a, b ->
                val scoreDiff = historyScore(b).compareTo(historyScore(a))
                if (scoreDiff != 0) return@sortedWith scoreDiff
                val timeA = a.createdAt?.seconds ?: Long.MAX_VALUE
                val timeB = b.createdAt?.seconds ?: Long.MAX_VALUE
                val timeDiff = timeA.compareTo(timeB)
                if (timeDiff != 0) return@sortedWith timeDiff
                a.id.compareTo(b.id)
            }
            val bestCanonical = sorted.first()
            val duplicates = sorted.drop(1)

            val stockBefore = AgroFormatter.roundTo2(variants.sumOf { it.quantity })
            val stockAfter = stockBefore // Total stock before and after merge is identical

            result.add(
                DuplicateMergeGroup(
                    key = key,
                    canonicalVariant = bestCanonical,
                    duplicateVariants = duplicates,
                    totalStockBefore = stockBefore,
                    totalStockAfter = stockAfter
                )
            )
        }
        return result
    }
}
