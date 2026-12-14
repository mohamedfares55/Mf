package com.example.data.util

import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.InvoiceAllocationResult
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RefundRecord
import com.example.data.model.SalesReturn
import com.google.firebase.Timestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AgroFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US) // Standard Western digits (0-9)
    private val decimalFormat = DecimalFormat("#,##0.##", symbols)
    private val qtyFormat = DecimalFormat("#,##0.##", symbols)
    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy - hh:mm a", Locale.US)

    fun formatMoney(amount: Double): String {
        val safeAmount = if (Math.abs(amount) < 0.00001) 0.0 else amount
        return decimalFormat.format(safeAmount)
    }

    fun formatQuantity(qty: Double): String {
        val safeQty = if (Math.abs(qty) < 0.00001) 0.0 else qty
        return qtyFormat.format(safeQty)
    }

    fun currentDateString(): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        return sdf.format(Date())
    }

    fun formatTimestamp(timestamp: Timestamp?): String {
        if (timestamp == null) return ""
        return dateTimeFormat.format(timestamp.toDate())
    }

    fun roundTo2(value: Double): Double {
        return Math.round(value * 100.0) / 100.0
    }

    /**
     * Maps units to their standardized short forms:
     * كجم → "ك", جم → "جم", لتر → "لتر", مل → "مل", سم³ → "سم³", custom units as typed.
     */
    fun shortUnit(rawUnit: String): String {
        val u = rawUnit.trim()
        return when {
            u == "كجم" || u.equals("kg", ignoreCase = true) || u == "ك" -> "ك"
            u == "جم" || u.equals("g", ignoreCase = true) || u.equals("gm", ignoreCase = true) -> "جم"
            u == "لتر" || u.equals("l", ignoreCase = true) || u.equals("liter", ignoreCase = true) || u.equals("litre", ignoreCase = true) -> "لتر"
            u == "مل" || u.equals("ml", ignoreCase = true) -> "مل"
            u == "سم³" || u == "سم3" || u.equals("cm³", ignoreCase = true) || u.equals("cm3", ignoreCase = true) || u == "cm^3" -> "سم³"
            else -> u
        }
    }

    /**
     * Formats size number in Western digits, dropping trailing zeros (1 not 1.0, but keeping 0.5).
     */
    fun formatSizeNumber(value: Double): String {
        if (value <= 0.0) return ""
        val df = DecimalFormat("0.##", symbols)
        return df.format(value)
    }

    /**
     * Standard product variant label formatter with Unicode directional isolates (FSI U+2068 ... PDI U+2069):
     * Output format: "<name> - <size> <unit>"
     * Examples: "K40 - 1 L", "هاي فوس - 5 kg", "كورتكس كير 40 - 0.5 L"
     * Display unit mapping:
     *   كيلو/كجم -> kg
     *   جرام -> g
     *   لتر -> L
     *   مل/ملليلتر -> ml
     */
    fun formatVariantLabel(baseName: String, sizeValue: Double, sizeUnit: String): String {
        val cleanBase = baseName.trim()
            .removeSurrounding("\u2068", "\u2069")
            .removeSurrounding("\u2067", "\u2069")
            .trim()
        val formattedNum = formatSizeNumber(sizeValue)
        val trimmedUnit = sizeUnit.trim()
            .removeSurrounding("\u2068", "\u2069")
            .removeSurrounding("\u2067", "\u2069")
            .trim()

        val mappedUnit = when (trimmedUnit.lowercase()) {
            "كيلو", "كجم", "ك", "kg", "كيلوجرام" -> "kg"
            "جرام", "جم", "غرام", "g", "gm" -> "g"
            "لتر", "l", "liter", "litre" -> "L"
            "مل", "ملليلتر", "ml" -> "ml"
            "سم³", "سم3", "cm³", "cm3" -> "cm³"
            else -> when (trimmedUnit) {
                "كيلو", "كجم", "ك", "كيلوجرام" -> "kg"
                "جرام", "جم", "غرام" -> "g"
                "لتر" -> "L"
                "مل", "ملليلتر" -> "ml"
                else -> trimmedUnit
            }
        }

        val sizePart = when {
            formattedNum.isNotEmpty() && mappedUnit.isNotEmpty() -> "$formattedNum $mappedUnit"
            formattedNum.isNotEmpty() -> formattedNum
            else -> mappedUnit
        }

        val fsi = "\u2068"
        val pdi = "\u2069"

        return when {
            cleanBase.isNotEmpty() && sizePart.isNotEmpty() -> "$fsi$cleanBase$pdi - $fsi$sizePart$pdi"
            cleanBase.isNotEmpty() -> "$fsi$cleanBase$pdi"
            sizePart.isNotEmpty() -> "$fsi$sizePart$pdi"
            else -> ""
        }
    }

    fun formatVariantLabel(variant: ProductVariant): String {
        return formatVariantLabel(variant.effectiveBaseName(), variant.sizeValue, variant.sizeUnit)
    }

    /**
     * UI display only: Formats product variant labels cleanly for Arabic RTL interfaces.
     * Format: <name> <size part>
     * Separated by single spaces only. NO dash, NO parentheses, NO other symbols.
     *
     * Size part rules:
     * - 0.5 liter -> "نصف لتر"
     * - 1 liter -> "لتر" (do NOT write the number 1)
     * - any other liter value -> "<number> لتر"
     * - kilograms -> "<number> كيلو" (e.g. "5 كيلو", "10 كيلو")
     * - 0.5 kg -> "نصف كيلو"
     * - 1 kg -> "كيلو"
     * - grams -> "<number> جرام"; milliliters -> "<number> مل"
     *
     * Name rule:
     * - If baseName contains "كورتكس" or "Cortex"/"cortex", make it the FIRST word (replace "Cortex"/"cortex" with "كورتكس")
     *   followed by remaining words in original order. Names that are fully Arabic or Latin stay in original order.
     *   Do not duplicate "كورتكس" if already first.
     *
     * Unicode isolates:
     * - Each part wrapped in FSI (\u2068) ... PDI (\u2069), joined with space, whole string wrapped in RLI (\u2067) ... PDI (\u2069).
     */
    /**
     * Formats base name ensuring 'كورتكس' (or 'Cortex') is placed as the first word when present.
     */
    fun formatBaseName(baseName: String): String {
        val cleanBase = baseName
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()
        if (cleanBase.isEmpty()) return ""
        val words = cleanBase.split(Regex("\\s+")).filter { it.isNotBlank() }
        val isCortexWord = { w: String ->
            val stripped = w.replace(Regex("""[()_,\-]"""), "").trim()
            stripped == "كورتكس" || stripped.equals("cortex", ignoreCase = true)
        }
        return if (words.any { isCortexWord(it) }) {
            val remaining = words.filterNot { isCortexWord(it) }
            if (remaining.isNotEmpty()) {
                "كورتكس " + remaining.joinToString(" ")
            } else {
                "كورتكس"
            }
        } else {
            cleanBase
        }
    }

    /**
     * Formats size and unit into the standard display size part:
     * 0.5 liter -> 'نصف لتر'; 1 liter -> 'لتر'; other liters -> '<n> لتر'
     * kg -> '<n> كيلو' (1 kg -> 'كيلو', 0.5 kg -> 'نصف كيلو')
     * grams -> '<n> جرام'; ml -> '<n> مل'
     */
    fun displaySizePart(sizeValue: Double, sizeUnit: String): String {
        val cleanUnit = sizeUnit
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()

        val mappedUnit = when (cleanUnit.lowercase()) {
            "لتر", "l", "liter", "litre" -> "لتر"
            "كيلو", "كجم", "ك", "kg", "كيلوجرام" -> "كيلو"
            "جرام", "جم", "غرام", "g", "gm" -> "جرام"
            "مل", "ملليلتر", "ml" -> "مل"
            "سم³", "سم3", "cm³", "cm3" -> "سم³"
            else -> when (cleanUnit) {
                "لتر" -> "لتر"
                "كيلو", "كجم", "ك", "كيلوجرام" -> "كيلو"
                "جرام", "جم", "غرام" -> "جرام"
                "مل", "ملليلتر" -> "مل"
                else -> cleanUnit
            }
        }

        val isHalf = Math.abs(sizeValue - 0.5) < 0.0001
        val isOne = Math.abs(sizeValue - 1.0) < 0.0001

        val (sizeNumStr, arabicUnit) = when (mappedUnit) {
            "لتر" -> when {
                isHalf -> "نصف" to "لتر"
                isOne -> null to "لتر"
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "لتر"
                else -> null to (if (cleanUnit.isNotEmpty()) "لتر" else "")
            }
            "كيلو" -> when {
                isHalf -> "نصف" to "كيلو"
                isOne -> null to "كيلو"
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "كيلو"
                else -> null to (if (cleanUnit.isNotEmpty()) "كيلو" else "")
            }
            "جرام" -> when {
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "جرام"
                else -> null to (if (cleanUnit.isNotEmpty()) "جرام" else "")
            }
            "مل" -> when {
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "مل"
                else -> null to (if (cleanUnit.isNotEmpty()) "مل" else "")
            }
            else -> when {
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to mappedUnit
                else -> null to mappedUnit
            }
        }

        val parts = mutableListOf<String>()
        if (!sizeNumStr.isNullOrEmpty()) {
            parts.add(sizeNumStr)
        }
        if (arabicUnit.isNotEmpty()) {
            parts.add(arabicUnit)
        }
        return parts.joinToString(" ")
    }

    /**
     * UI display only: Formats product variant labels cleanly for Arabic RTL interfaces.
     * Format: <name> <size part>
     * Separated by single spaces only. NO dash, NO parentheses, NO other symbols.
     */
    fun displayVariantLabel(baseName: String, sizeValue: Double, sizeUnit: String): String {
        val formattedName = formatBaseName(baseName)
        val cleanUnit = sizeUnit
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()

        val mappedUnit = when (cleanUnit.lowercase()) {
            "لتر", "l", "liter", "litre" -> "لتر"
            "كيلو", "كجم", "ك", "kg", "كيلوجرام" -> "كيلو"
            "جرام", "جم", "غرام", "g", "gm" -> "جرام"
            "مل", "ملليلتر", "ml" -> "مل"
            "سم³", "سم3", "cm³", "cm3" -> "سم³"
            else -> when (cleanUnit) {
                "لتر" -> "لتر"
                "كيلو", "كجم", "ك", "كيلوجرام" -> "كيلو"
                "جرام", "جم", "غرام" -> "جرام"
                "مل", "ملليلتر" -> "مل"
                else -> cleanUnit
            }
        }

        val isHalf = Math.abs(sizeValue - 0.5) < 0.0001
        val isOne = Math.abs(sizeValue - 1.0) < 0.0001

        val (sizeNumStr, arabicUnit) = when (mappedUnit) {
            "لتر" -> when {
                isHalf -> "نصف" to "لتر"
                isOne -> null to "لتر"
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "لتر"
                else -> null to (if (cleanUnit.isNotEmpty()) "لتر" else "")
            }
            "كيلو" -> when {
                isHalf -> "نصف" to "كيلو"
                isOne -> null to "كيلو"
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "كيلو"
                else -> null to (if (cleanUnit.isNotEmpty()) "كيلو" else "")
            }
            "جرام" -> when {
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "جرام"
                else -> null to (if (cleanUnit.isNotEmpty()) "جرام" else "")
            }
            "مل" -> when {
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to "مل"
                else -> null to (if (cleanUnit.isNotEmpty()) "مل" else "")
            }
            else -> when {
                sizeValue > 0.0 -> formatSizeNumber(sizeValue) to mappedUnit
                else -> null to mappedUnit
            }
        }

        val parts = mutableListOf<String>()
        if (formattedName.isNotEmpty()) {
            parts.add(formattedName)
        }
        if (!sizeNumStr.isNullOrEmpty()) {
            parts.add(sizeNumStr)
        }
        if (arabicUnit.isNotEmpty()) {
            parts.add(arabicUnit)
        }

        if (parts.isEmpty()) return ""

        val fsi = "\u2068"
        val pdi = "\u2069"
        val rli = "\u2067"

        val isolatedJoined = parts.joinToString(" ") { "$fsi$it$pdi" }
        return "$rli$isolatedJoined$pdi"
    }

    fun displayVariantLabel(variant: ProductVariant): String {
        return displayVariantLabel(variant.effectiveBaseName(), variant.sizeValue, variant.sizeUnit)
    }

    fun displayVariantLabelFromSnapshot(productName: String, sizeLabel: String): String {
        val cleanName = productName
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()
        val cleanSize = sizeLabel
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()

        if (cleanSize.isNotEmpty()) {
            val sizeMatch = Regex("""^([\d.]+)\s*(.*)$""").find(cleanSize)
            if (sizeMatch != null) {
                val num = sizeMatch.groupValues[1].toDoubleOrNull()
                val unit = sizeMatch.groupValues[2].trim()
                if (num != null && num > 0.0) {
                    val base = ProductVariant.deriveBaseName(cleanName)
                    return displayVariantLabel(base, num, unit)
                }
            }
        }

        val embeddedSuffixMatch = Regex("""^(.*?)\s*[-–_]?\s*([\d.]+)\s*(كجم|جم|لتر|مل|سم³|سم3|kg|g|l|ml|cm³|cm3|ك)$""", RegexOption.IGNORE_CASE).find(cleanName)
        if (embeddedSuffixMatch != null) {
            val base = ProductVariant.deriveBaseName(embeddedSuffixMatch.groupValues[1].trim())
            val num = embeddedSuffixMatch.groupValues[2].toDoubleOrNull()
            val unit = embeddedSuffixMatch.groupValues[3].trim()
            if (base.isNotEmpty() && num != null && num > 0.0) {
                return displayVariantLabel(base, num, unit)
            }
        }

        val base = ProductVariant.deriveBaseName(cleanName)
        return displayVariantLabel(base, 0.0, "")
    }

    /**
     * Preserves stored text snapshots for old records, formatting them at display time
     * into the standard format {size}{unit} _ {name} when size fields are present.
     * Never modifies underlying stored data.
     */
    fun formatVariantLabelFromSnapshot(productName: String, sizeLabel: String): String {
        val cleanName = productName.trim()
        val cleanSize = sizeLabel.trim()

        if (cleanName.contains(" _ ")) {
            return cleanName
        }

        if (cleanSize.isNotEmpty()) {
            val sizeMatch = Regex("""^([\d.]+)\s*(.*)$""").find(cleanSize)
            if (sizeMatch != null) {
                val num = sizeMatch.groupValues[1].toDoubleOrNull()
                val unit = sizeMatch.groupValues[2].trim()
                if (num != null && num > 0.0) {
                    return formatVariantLabel(cleanName, num, unit)
                }
            }
        }

        val embeddedSuffixMatch = Regex("""^(.*?)\s+([\d.]+)\s*(كجم|جم|لتر|مل|سم³|سم3|kg|g|l|ml|cm³|cm3|ك)$""", RegexOption.IGNORE_CASE).find(cleanName)
        if (embeddedSuffixMatch != null) {
            val base = embeddedSuffixMatch.groupValues[1].trim()
            val num = embeddedSuffixMatch.groupValues[2].toDoubleOrNull()
            val unit = embeddedSuffixMatch.groupValues[3].trim()
            if (base.isNotEmpty() && num != null && num > 0.0) {
                return formatVariantLabel(base, num, unit)
            }
        }

        val embeddedPrefixMatch = Regex("""^([\d.]+)\s*(كجم|جم|لتر|مل|سم³|سم3|kg|g|l|ml|cm³|cm3|ك)\s+(.*)$""", RegexOption.IGNORE_CASE).find(cleanName)
        if (embeddedPrefixMatch != null) {
            val num = embeddedPrefixMatch.groupValues[1].toDoubleOrNull()
            val unit = embeddedPrefixMatch.groupValues[2].trim()
            val base = embeddedPrefixMatch.groupValues[3].trim()
            if (base.isNotEmpty() && num != null && num > 0.0) {
                return formatVariantLabel(base, num, unit)
            }
        }

        return if (cleanName.isNotEmpty()) cleanName else cleanSize
    }

    /**
     * Bidi isolation: wraps mixed Arabic and Latin text in Right-to-Left Isolate (\u2067)
     * and Pop Directional Isolate (\u2069) so characters never jump or reorder.
     */
    fun bidiIsolate(text: String): String {
        return "\u2067$text\u2069"
    }

    /**
     * Remaining retention calculation: exactly 14 days (14 * 24 hours) from cancelledAt.
     * Returns clear Arabic string: "متبقي 13 يومًا", "متبقي 5 أيام و8 ساعات", "متبقي أقل من يوم".
     */
    fun formatRemainingRetention(cancelledAt: Timestamp?): String {
        if (cancelledAt == null) return "متبقي 14 يومًا"
        val cancelMillis = cancelledAt.toDate().time
        val expirationMillis = cancelMillis + (14L * 24 * 60 * 60 * 1000)
        val nowMillis = System.currentTimeMillis()
        val remainingMillis = expirationMillis - nowMillis

        if (remainingMillis <= 0) {
            return "مكتمل فترة الحفظ (بانتظار الحذف الآلي)"
        }

        val totalHours = remainingMillis / (1000 * 60 * 60)
        val days = totalHours / 24
        val hours = totalHours % 24

        return when {
            days > 10 -> "متبقي $days يومًا"
            days in 3..10 -> if (hours > 0) "متبقي $days أيام و$hours ساعات" else "متبقي $days أيام"
            days in 1..2 -> if (hours > 0) "متبقي $days يوم و$hours ساعات" else "متبقي $days يوم"
            hours > 0 -> "متبقي $hours ساعة (أقل من يوم)"
            else -> "متبقي أقل من ساعة"
        }
    }

    /**
     * Computes the paid amount for an invoice:
     * Sum of non-voided payments linked to this invoice (by invoiceId).
     * If no payment records are linked yet, falls back to stored invoice.paidAmount.
     */
    fun invoicePaid(invoice: Invoice, payments: List<PaymentRecord>): Double {
        if (!invoice.isActive()) return 0.0
        val linkedPayments = payments.filter {
            it.invoiceId == invoice.id &&
                !it.isVoided() &&
                it.effectiveAllocationMode().let { m -> m != "opening_balance" && m != "total_account" }
        }
        val paid = if (linkedPayments.isNotEmpty()) {
            linkedPayments.sumOf { it.amount }
        } else {
            invoice.paidAmount
        }
        return roundTo2(minOf(invoice.total, maxOf(0.0, paid)))
    }

    /**
     * Computes the remaining amount for an invoice:
     * invoice total minus the sum of the non-voided payments linked to the invoice; only invoices with status active.
     */
    fun invoiceRemaining(invoice: Invoice, payments: List<PaymentRecord>): Double {
        if (!invoice.isActive()) return 0.0
        val paid = invoicePaid(invoice, payments)
        return roundTo2(maxOf(0.0, invoice.total - paid))
    }

    /**
     * Computes payment status for an invoice:
     * "paid", "partial", or "unpaid" (or "cancelled" if inactive).
     */
    fun invoicePaymentStatus(invoice: Invoice, payments: List<PaymentRecord>): String {
        if (!invoice.isActive()) return "cancelled"
        val remaining = invoiceRemaining(invoice, payments)
        val paid = invoicePaid(invoice, payments)
        return when {
            remaining <= 0.001 -> "paid"
            paid > 0.001 -> "partial"
            else -> "unpaid"
        }
    }

    fun invoiceAllocations(
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        customers: List<Customer> = emptyList(),
        returns: List<SalesReturn> = emptyList()
    ): Map<String, InvoiceAllocationResult> {
        val activeInvoices = invoices.filter { it.isActive() }
        if (activeInvoices.isEmpty()) return emptyMap()

        val activeCustomers = customers.filter { !it.isDeleted }
        val groupedInvoices = activeInvoices.groupBy { invoice ->
            val matchedCustomer = activeCustomers.firstOrNull { c ->
                invoiceBelongsToCustomer(invoice, c, customers)
            }
            matchedCustomer?.id?.takeIf { it.isNotBlank() }
                ?: invoice.customerId.ifBlank { invoice.customerSnapshot.id }
        }
        val allActiveInvoiceIds = activeInvoices
            .map { it.id.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val nonVoidedPayments = payments.filter { !it.isVoided() }

        val merged = mutableMapOf<String, InvoiceAllocationResult>()
        for ((groupKey, groupInvoices) in groupedInvoices) {
            val groupInvoiceIds = groupInvoices
                .map { it.id.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            val groupPayments = nonVoidedPayments.filter { payment ->
                val invId = payment.invoiceId.trim()
                val matchesGroupInvoice = invId.isNotEmpty() && invId in groupInvoiceIds
                val matchesCustomerUnlinked = payment.customerId == groupKey &&
                    (invId.isEmpty() || invId !in allActiveInvoiceIds)
                matchesGroupInvoice || matchesCustomerUnlinked
            }
            val groupReturns = returns.filter { sr ->
                val invId = sr.invoiceId.trim()
                (invId.isNotEmpty() && invId in groupInvoiceIds) || sr.customerId == groupKey
            }
            val groupCustomer = activeCustomers.firstOrNull { it.id == groupKey }
            val openingRem: Double? = if (groupCustomer != null) AgroBusinessLogic.openingRemainingAfterAccountPool(groupCustomer, groupPayments) else null
            merged.putAll(AgroBusinessLogic.allocatePaymentsToInvoices(groupInvoices, groupPayments, openingRem, groupReturns))
        }
        return merged
    }

    fun effectivePaid(
        invoice: Invoice,
        allocations: Map<String, InvoiceAllocationResult>
    ): Double = allocations[invoice.id]?.allocatedPaid ?: invoicePaid(invoice, emptyList())

    fun effectiveRemaining(
        invoice: Invoice,
        allocations: Map<String, InvoiceAllocationResult>
    ): Double {
        if (!invoice.isActive()) return 0.0
        val rem = allocations[invoice.id]?.remaining ?: invoice.remaining
        return roundTo2(maxOf(0.0, rem))
    }

    fun effectiveStatus(
        invoice: Invoice,
        allocations: Map<String, InvoiceAllocationResult>
    ): String {
        if (!invoice.isActive()) return "cancelled"
        allocations[invoice.id]?.status?.let { return it }
        val paid = effectivePaid(invoice, allocations)
        val rem = effectiveRemaining(invoice, allocations)
        return when {
            rem <= 0.001 -> "paid"
            paid > 0.001 -> "partial"
            else -> "unpaid"
        }
    }

    /**
     * Normalizes Arabic text and whitespace (multiple spaces, non-breaking spaces, zero-width characters).
     */
    fun normalizeArabicText(text: String): String {
        return text
            .replace("\u00A0", " ")
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")
            .trim()
            .replace("\\s+".toRegex(), " ")
            .lowercase()
    }

    /**
     * Shared helper to determine if an invoice belongs to a customer:
     * a) true if invoice.customerId == customer.id, or (invoice.customerId is blank and invoice.customerSnapshot.id == customer.id);
     * b) otherwise, as a FALLBACK ONLY: true if the invoice's customerId does not match ANY customer in allCustomers (orphan id),
     *    AND invoice.customerSnapshot.name trimmed equals customer.name trimmed (ignore case, normalize Arabic spaces),
     *    AND exactly ONE non-deleted customer in allCustomers has that name. If two or more customers share the name, do NOT match by name.
     */
    fun invoiceBelongsToCustomer(
        invoice: Invoice,
        customer: Customer,
        allCustomers: List<Customer>
    ): Boolean {
        // a) Primary match: by customerId (or customerSnapshot.id when customerId is blank)
        if (customer.id.isNotBlank()) {
            if (invoice.customerId == customer.id) return true
            if (invoice.customerId.isBlank() && invoice.customerSnapshot.id == customer.id) return true
        }

        // b) FALLBACK ONLY:
        val effectiveInvoiceCustId = invoice.customerId.trim().ifEmpty { invoice.customerSnapshot.id.trim() }
        val isOrphanId = effectiveInvoiceCustId.isEmpty() || allCustomers.none { it.id == effectiveInvoiceCustId }
        if (!isOrphanId) return false

        val invoiceNameNorm = normalizeArabicText(invoice.customerSnapshot.name)
        val customerNameNorm = normalizeArabicText(customer.name)

        if (invoiceNameNorm.isEmpty() || customerNameNorm.isEmpty()) return false
        if (invoiceNameNorm != customerNameNorm) return false

        val matchingNonDeletedCount = allCustomers.count {
            !it.isDeleted && normalizeArabicText(it.name) == invoiceNameNorm
        }

        return matchingNonDeletedCount == 1
    }

    /**
     * Computes customer balance identically to AgroBusinessLogic.computeAccount():
     * openingBalance + active invoice totals - all non-voided payments + refunds.
     */
    fun customerBalance(
        customer: Customer,
        allCustomers: List<Customer>,
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        refunds: List<RefundRecord> = emptyList(),
        salesReturns: List<SalesReturn> = emptyList()
    ): Double {
        if (customer.id.isBlank() && customer.name.isBlank()) return 0.0
        val custInvoices = if (allCustomers.isNotEmpty()) {
            invoices.filter { invoiceBelongsToCustomer(it, customer, allCustomers) }
        } else {
            invoices.filter { it.customerId == customer.id }
        }
        val custInvoiceIds = custInvoices.map { it.id.trim() }.filter { it.isNotEmpty() }.toSet()
        val totalSales = custInvoices.filter { it.isActive() }.sumOf { it.total }
        val totalPaid = payments
            .filter { p -> !p.isVoided() && (p.customerId == customer.id || (p.invoiceId.isNotBlank() && p.invoiceId.trim() in custInvoiceIds)) }
            .sumOf { it.amount }
        val totalRefunds = refunds
            .filter { it.customerId == customer.id }
            .sumOf { it.amount }
        val totalReturns = salesReturns
            .filter { sr -> sr.customerId == customer.id || (sr.invoiceId.isNotBlank() && sr.invoiceId.trim() in custInvoiceIds) }
            .sumOf { it.total }
        val openingBalance = if (customer.openingBalance > 0.0) customer.openingBalance else 0.0
        return roundTo2(openingBalance + totalSales - totalPaid + totalRefunds - totalReturns)
    }

    fun customerBalance(
        customerId: String,
        allCustomers: List<Customer>,
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        refunds: List<RefundRecord> = emptyList(),
        salesReturns: List<SalesReturn> = emptyList()
    ): Double {
        val cust = allCustomers.find { it.id == customerId } ?: Customer(id = customerId)
        return customerBalance(cust, allCustomers, invoices, payments, refunds, salesReturns)
    }

    fun customerBalance(
        customerId: String,
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        refunds: List<RefundRecord> = emptyList(),
        salesReturns: List<SalesReturn> = emptyList()
    ): Double {
        return customerBalance(customerId, emptyList(), invoices, payments, refunds, salesReturns)
    }

    /**
     * Normalizes customer name for duplicate detection:
     * - trim, collapse repeated spaces, lowercase
     * - remove Arabic diacritics (tashkeel) and tatweel
     * - normalize أ/إ/آ to ا, ى to ي, ة to ه
     */
    fun normalizeCustomerName(name: String): String {
        return name
            .replace("\u00A0", " ")
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")
            .trim()
            .replace("\\s+".toRegex(), " ")
            .lowercase()
            .replace("[\u064B-\u065F\u0670]".toRegex(), "")
            .replace("\u0640", "")
            .replace("[أإآ]".toRegex(), "ا")
            .replace("ى", "ي")
            .replace("ة", "ه")
            .trim()
    }

    /**
     * Finds groups of non-deleted customers sharing the same normalized name (size >= 2).
     */
    fun findDuplicateCustomerGroups(customers: List<Customer>): List<List<Customer>> {
        return customers
            .filter { !it.isDeleted && it.name.isNotBlank() }
            .groupBy { normalizeCustomerName(it.name) }
            .filter { it.key.isNotBlank() && it.value.size >= 2 }
            .values
            .toList()
    }
}
