package com.example.data.util

import com.example.data.model.Invoice
import com.example.data.model.InvoiceNumberAssignment
import com.example.data.model.InvoiceRenumberPreview

/**
 * Invoice numbering for AGRO CORTEX.
 *
 * Every invoice number is built here and nowhere else:
 *   AC-1, AC-2, AC-3 ... AC-1042
 *
 * To change the two letters, change [PREFIX] and nothing else, then run
 * "إعادة تطبيق صيغة الترقيم" from the settings screen. Existing invoices are
 * re-formatted from their stored invoiceSequence, so the date order never moves.
 */
object AgroInvoiceNumbering {

    /** The two letters in front of every invoice number. The only place to change them. */
    const val PREFIX: String = "AC"

    /** Separator between the prefix and the sequence number. */
    const val SEPARATOR: String = "-"

    /** Formats a sequence number: 1042 -> "AC-1042". */
    fun format(sequence: Long): String = "$PREFIX$SEPARATOR$sequence"

    /** The format used before the migration, kept only so old invoices keep their string. */
    fun legacyFormat(counter: Long): String = String.format("INV-%04d", counter)

    /**
     * The number a new invoice gets. Until the migration has run the legacy format is
     * kept, so newly created invoices never collide with the numbers the migration
     * is about to write.
     */
    fun forCounter(counter: Long, sequential: Boolean): String =
        if (sequential) format(counter) else legacyFormat(counter)

    /**
     * Assigns 1..N to every invoice in date order, oldest first.
     * Same-day invoices keep their creation order. Invoices with a blank or unreadable
     * date go last so they never displace real history. Cancelled invoices are included,
     * so a number is never reused and never duplicated.
     */
    fun assignSequences(invoices: List<Invoice>): List<InvoiceNumberAssignment> {
        val sorted = invoices.sortedWith(
            compareBy<Invoice> { if (AgroBusinessLogic.parseDateToMillis(it.date) > 0L) 0 else 1 }
                .thenBy { AgroBusinessLogic.parseDateToMillis(it.date) }
                .thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                .thenBy { it.id }
        )
        return sorted.mapIndexed { index, inv ->
            val seq = (index + 1).toLong()
            InvoiceNumberAssignment(
                invoiceId = inv.id,
                oldNumber = inv.internalNumber,
                newSequence = seq,
                newNumber = format(seq),
                date = inv.date,
                customerName = inv.customerSnapshot.name,
                total = inv.total,
                status = inv.status,
                hasValidDate = AgroBusinessLogic.parseDateToMillis(inv.date) > 0L
            )
        }
    }

    /** Builds the dry-run summary the settings screen shows before anything is written. */
    fun preview(invoices: List<Invoice>): InvoiceRenumberPreview {
        val assignments = assignSequences(invoices)
        val duplicateDateCount = invoices
            .filter { it.date.isNotBlank() }
            .groupingBy { it.date.trim() }
            .eachCount()
            .count { it.value > 1 }
        val dated = assignments.filter { it.hasValidDate }

        return InvoiceRenumberPreview(
            totalInvoices = invoices.size,
            activeCount = invoices.count { it.status != "cancelled" },
            cancelledCount = invoices.count { it.status == "cancelled" },
            undatedCount = assignments.count { !it.hasValidDate },
            duplicateDateCount = duplicateDateCount,
            firstDate = dated.firstOrNull()?.date ?: "",
            lastDate = dated.lastOrNull()?.date ?: "",
            assignments = assignments
        )
    }
}
