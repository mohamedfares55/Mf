package com.example

import com.example.data.model.CustomerSnapshot
import com.example.data.model.Invoice
import com.example.data.util.AgroInvoiceNumbering
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Invoice numbering: AC-1, AC-2, AC-3 ... in date order, cancelled invoices included.
 */
class InvoiceNumberingTest {

    private fun invoice(
        id: String,
        date: String,
        createdAtSeconds: Long,
        status: String = "active",
        oldNumber: String = "INV-0000",
        customer: String = "عميل"
    ) = Invoice(
        id = id,
        internalNumber = oldNumber,
        customerSnapshot = CustomerSnapshot(id = "c_$id", name = customer),
        date = date,
        total = 100.0,
        status = status,
        createdAt = Timestamp(createdAtSeconds, 0)
    )

    @Test
    fun format_usesThePrefixConstant() {
        assertEquals("AC-1", AgroInvoiceNumbering.format(1))
        assertEquals("AC-1042", AgroInvoiceNumbering.format(1042))
    }

    @Test
    fun beforeMigration_theLegacyFormatIsKept() {
        assertEquals("INV-0007", AgroInvoiceNumbering.forCounter(7, sequential = false))
        assertEquals("AC-7", AgroInvoiceNumbering.forCounter(7, sequential = true))
    }

    @Test
    fun oldestDateGetsNumberOne_regardlessOfCreationOrder() {
        val invoices = listOf(
            invoice("a", "05/01/2026", 300, oldNumber = "INV-0003"),
            invoice("b", "02/01/2026", 200, oldNumber = "INV-0001"),
            invoice("c", "09/02/2026", 100, oldNumber = "INV-0002")
        )

        val assignments = AgroInvoiceNumbering.assignSequences(invoices)

        assertEquals(listOf("b", "a", "c"), assignments.map { it.invoiceId })
        assertEquals(listOf(1L, 2L, 3L), assignments.map { it.newSequence })
        assertEquals(listOf("AC-1", "AC-2", "AC-3"), assignments.map { it.newNumber })
    }

    @Test
    fun sameDate_keepsCreationOrder() {
        val invoices = listOf(
            invoice("late", "05/01/2026", 900),
            invoice("early", "05/01/2026", 100),
            invoice("middle", "05/01/2026", 500)
        )

        val assignments = AgroInvoiceNumbering.assignSequences(invoices)

        assertEquals(listOf("early", "middle", "late"), assignments.map { it.invoiceId })
    }

    @Test
    fun cancelledInvoicesArePartOfTheSequence() {
        val invoices = listOf(
            invoice("a", "01/01/2026", 100),
            invoice("cancelled", "02/01/2026", 200, status = "cancelled"),
            invoice("c", "03/01/2026", 300)
        )

        val assignments = AgroInvoiceNumbering.assignSequences(invoices)

        assertEquals("AC-2", assignments.first { it.invoiceId == "cancelled" }.newNumber)
        assertEquals(listOf(1L, 2L, 3L), assignments.map { it.newSequence })
    }

    @Test
    fun undatedInvoicesGoLast() {
        val invoices = listOf(
            invoice("undated", "", 50),
            invoice("dated", "01/01/2026", 900)
        )

        val assignments = AgroInvoiceNumbering.assignSequences(invoices)

        assertEquals(listOf("dated", "undated"), assignments.map { it.invoiceId })
        assertTrue(assignments.last().hasValidDate.not())
    }

    @Test
    fun previewCountsWhatTheDialogShows() {
        val invoices = listOf(
            invoice("a", "01/01/2026", 100),
            invoice("b", "01/01/2026", 200),
            invoice("c", "02/01/2026", 300, status = "cancelled"),
            invoice("d", "", 400)
        )

        val preview = AgroInvoiceNumbering.preview(invoices)

        assertEquals(4, preview.totalInvoices)
        assertEquals(3, preview.activeCount)
        assertEquals(1, preview.cancelledCount)
        assertEquals(1, preview.undatedCount)
        assertEquals(1, preview.duplicateDateCount)
        assertEquals("01/01/2026", preview.firstDate)
        assertEquals("02/01/2026", preview.lastDate)
        assertEquals(4, preview.assignments.size)
    }
}
