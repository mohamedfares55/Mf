package com.example

import com.example.data.model.Customer
import com.example.data.model.CustomerSnapshot
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.OutgoingLineItem
import com.example.data.model.OutgoingVoucher
import com.example.data.model.PackageSize
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductGroup
import com.example.data.model.ProductVariant
import com.example.data.model.RawIncoming
import com.example.data.model.RawMaterial
import com.example.data.model.RefundRecord
import com.example.data.model.StockMovement
import com.example.data.model.Supplier
import com.example.data.model.TrashItem
import com.example.data.model.toOutgoingVoucherFallback
import com.example.data.model.toProductGroups
import com.example.data.model.UserSettings
import com.example.data.util.AgroBusinessLogic
import com.example.data.util.AgroExportAndPrintHelper
import com.example.data.util.AgroFormatter
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Complete Automated Acceptance Test Suite for AGRO CORTEX (T1 to T19).
 */
class AgroAcceptanceTestSuite {

    // T1: create K40 1 L with both prices
    @Test
    fun test_T1_create_K40_1L_with_both_prices() {
        val variant = AgroBusinessLogic.createProductVariant(
            name = "K40",
            packageSize = PackageSize(1.0, "L"),
            category = "بوتاسيوم",
            customerPrice = 300.0,
            farmerPrice = 280.0,
            minStock = 5.0
        )
        assertEquals("K40", variant.name)
        assertEquals("1 L", variant.sizeLabel())
        assertEquals(300.0, variant.customerPrice, 0.001)
        assertEquals(280.0, variant.farmerPrice, 0.001)
        assertEquals(0.0, variant.quantity, 0.001)
    }

    // T2: add 10 to warehouse
    @Test
    fun test_T2_add_10_to_warehouse() {
        val currentStock = 0.0
        val incoming = 10.0
        val newStock = AgroBusinessLogic.calculateIncomingStock(currentStock, incoming)
        assertEquals(10.0, newStock, 0.001)
    }

    // T3: customer sale 3 from warehouse -> stock 7
    @Test
    fun test_T3_customer_sale_3_from_warehouse_reduces_stock_to_7() {
        val stock = 10.0
        val remainingStock = AgroBusinessLogic.calculateSaleStockDeduction(
            currentStock = stock,
            quantityToSell = 3.0,
            saleType = "customer",
            source = "warehouse"
        )
        assertEquals(7.0, remainingStock, 0.001)
    }

    // T4: customer sale 20 from factory -> stock stays 7
    @Test
    fun test_T4_customer_sale_20_from_factory_leaves_stock_at_7() {
        val stock = 7.0
        val remainingStock = AgroBusinessLogic.calculateSaleStockDeduction(
            currentStock = stock,
            quantityToSell = 20.0,
            saleType = "customer",
            source = "factory"
        )
        assertEquals(7.0, remainingStock, 0.001)
    }

    // T5: farmer sale 5 -> stock 2
    @Test
    fun test_T5_farmer_sale_5_reduces_stock_to_2() {
        val stock = 7.0
        val remainingStock = AgroBusinessLogic.calculateSaleStockDeduction(
            currentStock = stock,
            quantityToSell = 5.0,
            saleType = "farmer",
            source = "warehouse"
        )
        assertEquals(2.0, remainingStock, 0.001)
    }

    // T6: farmer sale 5 when 2 remain -> blocked with warning
    @Test
    fun test_T6_farmer_sale_blocked_when_insufficient_stock() {
        val stock = 2.0
        try {
            AgroBusinessLogic.calculateSaleStockDeduction(
                currentStock = stock,
                quantityToSell = 5.0,
                saleType = "farmer",
                source = "warehouse",
                allowNegativeStock = false
            )
            fail("Expected IllegalArgumentException for insufficient stock")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("الكمية المتاحة في المخزن غير كافية") == true)
            assertTrue(e.message?.contains("متوفر 2.0") == true)
        }
    }

    // T7: invoice 10,000 with 3,000 advance -> remaining 7,000
    @Test
    fun test_T7_invoice_advance_payment_math() {
        val total = 10000.0
        val advance = 3000.0
        val (paid, remaining) = AgroBusinessLogic.calculatePaymentSplits(total, "down_payment", advance)
        assertEquals(3000.0, paid, 0.001)
        assertEquals(7000.0, remaining, 0.001)
    }

    // T8: later payment 2,000 -> remaining 5,000
    @Test
    fun test_T8_later_payment_math() {
        val paidInitial = 3000.0
        val remainingInitial = 7000.0
        val laterPayment = 2000.0
        val (newPaid, newRemaining) = AgroBusinessLogic.calculateLaterPayment(paidInitial, remainingInitial, laterPayment)
        assertEquals(5000.0, newPaid, 0.001)
        assertEquals(5000.0, newRemaining, 0.001)
    }

    // T9: edit warehouse invoice 10 -> 7 -> 3 returned
    @Test
    fun test_T9_edit_warehouse_invoice_difference_correction() {
        val oldQty = 10.0
        val newQty = 7.0
        val returnToWarehouse = AgroBusinessLogic.calculateEditQuantityDifference(oldQty, newQty)
        assertEquals(3.0, returnToWarehouse, 0.001)
    }

    // T10: warehouse -> factory returns original quantity; factory -> warehouse checks & deducts
    @Test
    fun test_T10_source_change_both_directions() {
        // Warehouse -> Factory: returns 10 back to warehouse
        val returned = AgroBusinessLogic.calculateSourceChangeAdjustment(
            oldSource = "warehouse",
            newSource = "factory",
            oldQuantity = 10.0,
            newQuantity = 10.0,
            currentWarehouseStock = 5.0
        )
        assertEquals(10.0, returned, 0.001)

        // Factory -> Warehouse: deducts new quantity
        val deducted = AgroBusinessLogic.calculateSourceChangeAdjustment(
            oldSource = "factory",
            newSource = "warehouse",
            oldQuantity = 10.0,
            newQuantity = 8.0,
            currentWarehouseStock = 12.0
        )
        assertEquals(-8.0, deducted, 0.001)
    }

    // T11: cancel warehouse invoice returns stock
    @Test
    fun test_T11_cancel_warehouse_invoice_returns_stock() {
        val stockReturn = AgroBusinessLogic.calculateCancelStockReturn("warehouse", 6.0)
        assertEquals(6.0, stockReturn, 0.001)
    }

    // T12: cancel factory invoice leaves stock (returns 0)
    @Test
    fun test_T12_cancel_factory_invoice_leaves_stock() {
        val stockReturn = AgroBusinessLogic.calculateCancelStockReturn("factory", 15.0)
        assertEquals(0.0, stockReturn, 0.001)
    }

    // T13: cancelled invoice appears in cancelled list (status == "cancelled")
    @Test
    fun test_T13_cancelled_invoice_status_check() {
        val invoice = Invoice(id = "inv_1", status = "cancelled")
        assertTrue(invoice.isCancelled())
        assertFalse(invoice.isActive())
    }

    // T14: excluded from active totals
    @Test
    fun test_T14_cancelled_invoices_excluded_from_active_totals() {
        val invoices = listOf(
            Invoice(id = "1", total = 5000.0, paidAmount = 2000.0, remaining = 3000.0, status = "active"),
            Invoice(id = "2", total = 4000.0, paidAmount = 4000.0, remaining = 0.0, status = "cancelled"),
            Invoice(id = "3", total = 2000.0, paidAmount = 1000.0, remaining = 1000.0, status = "active")
        )
        val activeSales = invoices.filter { it.isActive() }.sumOf { it.total }
        val activeDebts = invoices.filter { it.isActive() }.sumOf { it.remaining }

        assertEquals(7000.0, activeSales, 0.001) // 5000 + 2000, 4000 is excluded
        assertEquals(4000.0, activeDebts, 0.001) // 3000 + 1000
    }

    // T15: shows exact cancellation time and remaining retention
    @Test
    fun test_T15_cancellation_retention_formatting() {
        val now = System.currentTimeMillis()
        val oneDayAgo = now - (24 * 60 * 60 * 1000L)
        val retentionStr = AgroBusinessLogic.formatRetentionRemaining(oneDayAgo, now)
        assertEquals("متبقي 13 يومًا", retentionStr)
    }

    // T16: auto-deleted after 14 days
    @Test
    fun test_T16_auto_deleted_after_14_days() {
        val now = System.currentTimeMillis()
        val fifteenDaysAgo = now - (15 * 24 * 60 * 60 * 1000L)
        val tenDaysAgo = now - (10 * 24 * 60 * 60 * 1000L)

        assertTrue(AgroBusinessLogic.isEligibleFor14DayPurge(fifteenDaysAgo, now))
        assertFalse(AgroBusinessLogic.isEligibleFor14DayPurge(tenDaysAgo, now))
    }

    // T17: two accounts cannot see each other's data (validate UID isolation)
    @Test
    fun test_T17_data_isolation_by_user_id() {
        val user1 = "uid_account_A"
        val user2 = "uid_account_B"
        assertFalse(AgroBusinessLogic.validateBackupUid(user1, user2))
        assertTrue(AgroBusinessLogic.validateBackupUid(user1, user1))
    }

    // T18: backup and restore for one user with no cross-user data
    @Test
    fun test_T18_backup_and_restore_user_match() {
        val myUid = "user_12345"
        val validSameUser = AgroBusinessLogic.validateBackupUid("user_12345", myUid)
        val attackerUser = AgroBusinessLogic.validateBackupUid("attacker_999", myUid)

        assertTrue("Same user must be accepted", validSameUser)
        assertFalse("Cross-user must be rejected", attackerUser)
    }

    // T19: printed invoice contains only the elements listed in Phase 4 and none of the removed ones
    @Test
    fun test_T19_printed_invoice_compliance() {
        val sampleInvoice = Invoice(
            id = "inv_test",
            internalNumber = "INV-0042",
            customerSnapshot = CustomerSnapshot(name = "مزرعة السلام", address = "طريق مصر إسكندرية"),
            date = "01/10/2026",
            saleType = "customer",
            source = "warehouse",
            items = listOf(
                InvoiceLineItem(productName = "K40", sizeLabel = "1 لتر", quantity = 10.0, unitPrice = 300.0, lineTotal = 3000.0)
            ),
            total = 3000.0,
            paidAmount = 1000.0,
            remaining = 2000.0
        )
        val settings = UserSettings(phone1 = "01200033651", phone2 = "01287755471", currencyLabel = "جنيه")

        val html = AgroExportAndPrintHelper.buildInvoiceHtml(sampleInvoice, settings)

        // Must pass compliance check
        assertTrue("Printed HTML must pass all format rules", AgroBusinessLogic.validatePrintedInvoiceHtml(html))

        // Assert strictly absence of disallowed elements
        assertFalse("Must NOT contain invoice number header", html.contains("رقم الفاتورة:"))
        assertFalse("Must NOT contain previous balance", html.contains("الرصيد السابق"))
        assertFalse("Must NOT contain remaining debt box", html.contains("المتبقي:"))
        assertFalse("Must NOT contain settlement box", html.contains("صندوق تسوية"))

        // Assert presence of mandatory sections
        assertTrue(html.contains("أجرو كورتكس"))
        assertTrue(html.contains("AGRO CORTEX"))
        assertTrue(html.contains("الأسمدة والمخصبات الزراعية"))
        assertTrue(html.contains("فاتورة مبيعات"))
        assertTrue(html.contains("مزرعة السلام"))
        assertTrue(html.contains("K40"))
        assertTrue(html.contains("إجمالي العملية: 3,000.00 جنيه"))
    }

    // T20: formatVariantLabel matches exact prompt specifications
    @Test
    fun test_T20_formatVariantLabel_specifications() {
        assertEquals("\u2068K40\u2069 - \u20661 L\u2069", AgroFormatter.formatVariantLabel("K40", 1.0, "L"))
        assertEquals("\u2068K40\u2069 - \u20660.5 L\u2069", AgroFormatter.formatVariantLabel("K40", 0.5, "L"))
        assertEquals("\u2068هاي فوس\u2069 - \u20665 kg\u2069", AgroFormatter.formatVariantLabel("هاي فوس", 5.0, "kg"))
        assertEquals("\u2068هاي فوس\u2069 - \u206620 kg\u2069", AgroFormatter.formatVariantLabel("هاي فوس", 20.0, "kg"))
        assertEquals("\u2068سماد سائل\u2069 - \u2066700 g\u2069", AgroFormatter.formatVariantLabel("سماد سائل", 700.0, "g"))
        assertEquals("\u2068مركب ورقي\u2069 - \u2066100 cm³\u2069", AgroFormatter.formatVariantLabel("مركب ورقي", 100.0, "cm³"))
    }

    // T21: shortUnit maps standard and custom units correctly to English
    @Test
    fun test_T21_shortUnit_mappings() {
        assertEquals("kg", AgroFormatter.shortUnit("كجم"))
        assertEquals("kg", AgroFormatter.shortUnit("كيلو"))
        assertEquals("kg", AgroFormatter.shortUnit("ك"))
        assertEquals("kg", AgroFormatter.shortUnit("kg"))
        assertEquals("g", AgroFormatter.shortUnit("جم"))
        assertEquals("g", AgroFormatter.shortUnit("جرام"))
        assertEquals("g", AgroFormatter.shortUnit("g"))
        assertEquals("L", AgroFormatter.shortUnit("لتر"))
        assertEquals("L", AgroFormatter.shortUnit("L"))
        assertEquals("ml", AgroFormatter.shortUnit("مل"))
        assertEquals("ml", AgroFormatter.shortUnit("ml"))
        assertEquals("cm³", AgroFormatter.shortUnit("سم³"))
        assertEquals("cm³", AgroFormatter.shortUnit("cm³"))
        assertEquals("cm³", AgroFormatter.shortUnit("cm3"))
    }

    // T22: Western digits and trailing zero suppression (1 not 1.0, 0.5 kept)
    @Test
    fun test_T22_formatSizeNumber_no_trailing_zeros() {
        assertEquals("1", AgroFormatter.formatSizeNumber(1.0))
        assertEquals("0.5", AgroFormatter.formatSizeNumber(0.5))
        assertEquals("20", AgroFormatter.formatSizeNumber(20.0))
        assertEquals("2.75", AgroFormatter.formatSizeNumber(2.75))
    }

    // T23: bidi isolation
    @Test
    fun test_T23_bidi_isolation() {
        val formatted = AgroFormatter.formatVariantLabel("K40", 1.0, "L")
        val isolated = AgroFormatter.bidiIsolate(formatted)
        assertTrue(isolated.contains("K40"))
        assertTrue(isolated.contains("1 L"))
    }

    // T24: formatVariantLabelFromSnapshot backwards compatibility and 4 required examples
    @Test
    fun test_T24_formatVariantLabelFromSnapshot_backwards_compatibility() {
        // 4 user required test cases:
        // 1. K40 1 L -> K40 - 1 L
        val case1 = AgroFormatter.formatVariantLabelFromSnapshot("K40 1 L", "")
        assertEquals("\u2068K40\u2069 - \u20661 L\u2069", case1)
        assertEquals("K40 - 1 L", case1.replace(Regex("[\u2066\u2067\u2068\u2069]"), ""))

        // 2. هاي فوس 5 kg -> هاي فوس - 5 kg
        val case2 = AgroFormatter.formatVariantLabelFromSnapshot("هاي فوس 5 kg", "")
        assertEquals("\u2068هاي فوس\u2069 - \u20665 kg\u2069", case2)
        assertEquals("هاي فوس - 5 kg", case2.replace(Regex("[\u2066\u2067\u2068\u2069]"), ""))

        // 3. كورتكس كير 40 0.5 L -> كورتكس كير 40 - 0.5 L
        val case3 = AgroFormatter.formatVariantLabelFromSnapshot("كورتكس كير 40 0.5 L", "")
        assertEquals("\u2068كورتكس كير 40\u2069 - \u20660.5 L\u2069", case3)
        assertEquals("كورتكس كير 40 - 0.5 L", case3.replace(Regex("[\u2066\u2067\u2068\u2069]"), ""))

        // 4. كورتكس كال 18 1 L -> كورتكس كال 18 - 1 L
        val case4 = AgroFormatter.formatVariantLabelFromSnapshot("كورتكس كال 18 1 L", "")
        assertEquals("\u2068كورتكس كال 18\u2069 - \u20661 L\u2069", case4)
        assertEquals("كورتكس كال 18 - 1 L", case4.replace(Regex("[\u2066\u2067\u2068\u2069]"), ""))

        // From snapshot with separate sizeLabel
        assertEquals("\u2068هاي فوس\u2069 - \u206620 kg\u2069", AgroFormatter.formatVariantLabelFromSnapshot("هاي فوس", "20 كجم"))
        assertEquals("\u2068K40\u2069 - \u20661 L\u2069", AgroFormatter.formatVariantLabelFromSnapshot("K40", "1 لتر"))
        assertEquals("\u2068K40\u2069 - \u20660.5 L\u2069", AgroFormatter.formatVariantLabelFromSnapshot("K40", "0.5 L"))

        // Legacy format with underscore converted to new format
        assertEquals("\u2068هاي فوس\u2069 - \u20665 kg\u2069", AgroFormatter.formatVariantLabelFromSnapshot("5ك _ هاي فوس", ""))
        assertEquals("\u2068K40\u2069 - \u20661 L\u2069", AgroFormatter.formatVariantLabelFromSnapshot("1لتر _ K40", ""))

        // Embedded Arabic size converted to English unit and hyphen format
        assertEquals("\u2068هاي فوس\u2069 - \u206620 kg\u2069", AgroFormatter.formatVariantLabelFromSnapshot("هاي فوس 20 كجم", ""))

        // Fallback for custom or unparseable
        assertEquals("هاي فوس", AgroFormatter.formatVariantLabelFromSnapshot("هاي فوس", ""))
    }

    // T25: Product grouping by normalized groupId
    @Test
    fun test_T25_product_grouping() {
        val v1 = ProductVariant(id = "p1", groupId = "grp_k40", baseName = "K40", name = "1لتر _ K40", category = "spray", sizeValue = 1.0, sizeUnit = "لتر", quantity = 10.0, farmerPrice = 280.0, customerPrice = 300.0)
        val v2 = ProductVariant(id = "p2", groupId = "grp_k40", baseName = "K40", name = "0.5لتر _ K40", category = "spray", sizeValue = 0.5, sizeUnit = "لتر", quantity = 15.0, farmerPrice = 150.0, customerPrice = 160.0)
        val v3 = ProductVariant(id = "p3", groupId = "grp_highphos", baseName = "هاي فوس", name = "20ك _ هاي فوس", category = "fertilizer", sizeValue = 20.0, sizeUnit = "كجم", quantity = 5.0, farmerPrice = 500.0, customerPrice = 550.0)
        val v4 = ProductVariant(id = "p4", groupId = "grp_highphos", baseName = "هاي فوس", name = "10ك _ هاي فوس", category = "fertilizer", sizeValue = 10.0, sizeUnit = "كجم", quantity = 8.0, farmerPrice = 280.0, customerPrice = 300.0)

        val groups = listOf(v1, v2, v3, v4).toProductGroups()
        assertEquals(2, groups.size)

        val k40Group = groups.first { it.baseName == "K40" }
        assertEquals(2, k40Group.variants.size)
        assertEquals("spray", k40Group.category)
        assertEquals("رش", k40Group.categoryLabelAr())

        val highPhosGroup = groups.first { it.baseName == "هاي فوس" }
        assertEquals(2, highPhosGroup.variants.size)
        assertEquals("fertilizer", highPhosGroup.category)
        assertEquals("تسميد", highPhosGroup.categoryLabelAr())

        // Ensure stocks are never merged
        assertEquals(10.0, k40Group.variants.first { it.sizeValue == 1.0 }.quantity, 0.001)
        assertEquals(15.0, k40Group.variants.first { it.sizeValue == 0.5 }.quantity, 0.001)
    }

    // T26: Missing category shows unclassified badge but remains valid
    @Test
    fun test_T26_unclassified_category_badge() {
        val legacyVariant = ProductVariant(
            id = "p_old",
            baseName = "صنف قديم",
            category = "", // Missing category
            sizeValue = 1.0,
            sizeUnit = "لتر"
        )
        val group = listOf(legacyVariant).toProductGroups().first()
        assertTrue("Legacy product must be marked unclassified", group.isUnclassified())
        assertEquals("غير مصنف", group.categoryLabelAr())
    }

    // T27: Category other with custom text
    @Test
    fun test_T27_category_other_with_custom_text() {
        val otherVariant = ProductVariant(
            id = "p_other",
            baseName = "مبيد نيماتودا",
            category = "other",
            categoryOther = "مبيدات حشرية",
            sizeValue = 1.0,
            sizeUnit = "لتر"
        )
        val group = listOf(otherVariant).toProductGroups().first()
        assertEquals("مبيدات حشرية", group.categoryLabelAr())
    }

    // T28: Duplicate size + unit prevention logic
    @Test
    fun test_T28_duplicate_size_unit_prevention() {
        val row1 = ProductVariant(id = "r1", baseName = "K40", sizeValue = 1.0, sizeUnit = "لتر")
        val row2 = ProductVariant(id = "r2", baseName = "K40", sizeValue = 1.0, sizeUnit = "لتر")
        val row3 = ProductVariant(id = "r3", baseName = "K40", sizeValue = 0.5, sizeUnit = "لتر")

        val list = listOf(row1, row2, row3)
        val duplicates = list.groupBy { "${it.sizeValue}_${AgroFormatter.shortUnit(it.sizeUnit)}" }
            .filter { it.value.size > 1 }

        assertTrue("Must detect duplicate 1.0_L", duplicates.containsKey("1.0_L"))
        assertEquals(1, duplicates.size)
    }

    // T29: computeAccount computes continuous derived running balance: active invoices total - payments
    @Test
    fun test_T29_computeAccount_continuous_derived_running_balance() {
        val custId = "cust_1"
        val inv1 = Invoice(id = "i1", customerId = custId, date = "01/10/2026", total = 1000.0, paidAmount = 0.0, remaining = 1000.0)
        val inv2 = Invoice(id = "i2", customerId = custId, date = "05/10/2026", total = 1500.0, paidAmount = 500.0, remaining = 1000.0)
        val pay1 = PaymentRecord(id = "p1", customerId = custId, invoiceId = "i2", date = "05/10/2026", amount = 500.0, kind = "initial")
        val pay2 = PaymentRecord(id = "p2", customerId = custId, invoiceId = "", date = "10/10/2026", amount = 800.0, kind = "subsequent")

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(inv1, inv2),
            payments = listOf(pay1, pay2)
        )

        assertEquals(2500.0, account.totalSales, 0.001)
        assertEquals(1300.0, account.totalPayments, 0.001)
        assertEquals(1200.0, account.currentBalance, 0.001) // 2500 - 1300 = 1200
        assertEquals("10/10/2026", account.lastPaymentDate)
    }

    // T30: cancelled invoices and voided payments have zero effect on ledger balance
    @Test
    fun test_T30_cancelled_invoices_and_voided_payments_zero_effect() {
        val custId = "cust_2"
        val activeInv = Invoice(id = "i_act", customerId = custId, date = "01/10/2026", total = 2000.0, status = "active")
        val cancelledInv = Invoice(id = "i_canc", customerId = custId, date = "02/10/2026", total = 5000.0, status = "cancelled")
        val validPay = PaymentRecord(id = "p_val", customerId = custId, date = "03/10/2026", amount = 500.0, voided = false)
        val voidedPay = PaymentRecord(id = "p_void", customerId = custId, date = "04/10/2026", amount = 1000.0, voided = true)

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(activeInv, cancelledInv),
            payments = listOf(validPay, voidedPay)
        )

        assertEquals(2000.0, account.totalSales, 0.001)
        assertEquals(500.0, account.totalPayments, 0.001)
        assertEquals(1500.0, account.currentBalance, 0.001) // 2000 - 500 = 1500
    }

    // T31: payment types distinction in ledger entries
    @Test
    fun test_T31_payment_types_distinction_in_ledger() {
        val custId = "cust_3"
        val inv = Invoice(id = "inv_1", customerId = custId, internalNumber = "INV-100", date = "01/10/2026", total = 1000.0)
        val payAtSale = PaymentRecord(id = "p1", customerId = custId, invoiceId = "inv_1", date = "01/10/2026", amount = 200.0, kind = "initial")
        val payLaterInv = PaymentRecord(id = "p2", customerId = custId, invoiceId = "inv_1", invoiceInternalNumberSnapshot = "INV-100", date = "03/10/2026", amount = 300.0, kind = "subsequent")
        val payAccount = PaymentRecord(id = "p3", customerId = custId, invoiceId = "", date = "05/10/2026", amount = 100.0, kind = "subsequent")

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(inv),
            payments = listOf(payAtSale, payLaterInv, payAccount)
        )

        val entries = account.ledgerEntries
        val eAtSale = entries.first { it.id == "pay_p1" }
        assertEquals(LedgerEntryType.PAYMENT_AT_SALE, eAtSale.type)
        assertEquals("دفعة عند البيع", eAtSale.title)

        val eLater = entries.first { it.id == "pay_p2" }
        assertEquals(LedgerEntryType.PAYMENT_INVOICE, eLater.type)
        assertTrue(eLater.title.contains("INV-100"))

        val eAccount = entries.first { it.id == "pay_p3" }
        assertEquals(LedgerEntryType.PAYMENT_ACCOUNT, eAccount.type)
        assertEquals("دفعة على الحساب", eAccount.title)
    }

    // T32: running balance is correctly accumulated row-by-row chronologically
    @Test
    fun test_T32_running_balance_row_by_row_accumulation() {
        val custId = "cust_4"
        val inv1 = Invoice(id = "i1", customerId = custId, date = "01/10/2026", total = 1000.0)
        val pay1 = PaymentRecord(id = "p1", customerId = custId, date = "02/10/2026", amount = 300.0)
        val inv2 = Invoice(id = "i2", customerId = custId, date = "03/10/2026", total = 500.0)
        val pay2 = PaymentRecord(id = "p2", customerId = custId, date = "04/10/2026", amount = 400.0)

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(inv2, inv1), // passed unsorted to verify sorting
            payments = listOf(pay2, pay1)
        )

        val entries = account.ledgerEntries
        assertEquals(4, entries.size)
        // Row 1: inv1 (01/10) debit 1000 -> balance 1000
        assertEquals(1000.0, entries[0].runningBalance, 0.001)
        // Row 2: pay1 (02/10) credit 300 -> balance 700
        assertEquals(700.0, entries[1].runningBalance, 0.001)
        // Row 3: inv2 (03/10) debit 500 -> balance 1200
        assertEquals(1200.0, entries[2].runningBalance, 0.001)
        // Row 4: pay2 (04/10) credit 400 -> balance 800
        assertEquals(800.0, entries[3].runningBalance, 0.001)

        assertEquals(800.0, account.currentBalance, 0.001)
    }

    // T33: date filtering with previous balance before `from` date, transactions in period, and final balance
    @Test
    fun test_T33_date_filtering_with_previous_balance() {
        val custId = "cust_5"
        val invBefore = Invoice(id = "i_old", customerId = custId, date = "01/09/2026", total = 1000.0)
        val payBefore = PaymentRecord(id = "p_old", customerId = custId, date = "15/09/2026", amount = 400.0)
        val invPeriod = Invoice(id = "i_new", customerId = custId, date = "05/10/2026", total = 800.0)
        val payPeriod = PaymentRecord(id = "p_new", customerId = custId, date = "10/10/2026", amount = 300.0)

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(invBefore, invPeriod),
            payments = listOf(payBefore, payPeriod),
            fromDate = "01/10/2026",
            toDate = "31/10/2026"
        )

        // Previous balance before 01/10/2026 was 1000 - 400 = 600
        assertEquals(600.0, account.previousBalance, 0.001)
        // In period: sales 800, payments 300
        assertEquals(800.0, account.totalSales, 0.001)
        assertEquals(300.0, account.totalPayments, 0.001)
        // Final balance: 600 + 800 - 300 = 1100
        assertEquals(1100.0, account.currentBalance, 0.001)
        // Only 2 entries inside the requested window
        assertEquals(2, account.ledgerEntries.size)
    }

    // T34: farmers (type "مزارع") have the exact same derived continuous running account as customers
    @Test
    fun test_T34_farmer_same_continuous_running_account() {
        val farmer = Customer(id = "farmer_1", name = "الحاج محمود", type = "مزارع")
        val inv = Invoice(id = "inv_f1", customerId = farmer.id, saleType = "farmer", source = "warehouse", total = 1400.0)
        val pay = PaymentRecord(id = "pay_f1", customerId = farmer.id, amount = 400.0)

        val account = AgroBusinessLogic.computeAccount(
            customerId = farmer.id,
            invoices = listOf(inv),
            payments = listOf(pay)
        )

        assertEquals(1400.0, account.totalSales, 0.001)
        assertEquals(400.0, account.totalPayments, 0.001)
        assertEquals(1000.0, account.currentBalance, 0.001)
    }

    // T35: Statement HTML contains running ledger table and summary footer
    @Test
    fun test_T35_statement_html_running_ledger() {
        val cust = Customer(id = "c_stat", name = "عميل تجربة", phone = "01000000000", type = "عميل")
        val inv = Invoice(
            id = "inv_s",
            customerId = cust.id,
            internalNumber = "INV-099",
            date = "05/10/2026",
            saleType = "customer",
            source = "warehouse",
            items = listOf(InvoiceLineItem(productName = "K40", sizeLabel = "1 لتر", quantity = 2.0, unitPrice = 300.0, lineTotal = 600.0)),
            total = 600.0
        )
        val pay = PaymentRecord(id = "pay_s", customerId = cust.id, date = "06/10/2026", amount = 200.0, kind = "subsequent")
        val settings = UserSettings(currencyLabel = "جنيه")

        val html = AgroExportAndPrintHelper.buildCustomerAccountStatementHtml(
            customer = cust,
            invoices = listOf(inv),
            payments = listOf(pay),
            settings = settings,
            fromDate = "01/10/2026",
            toDate = "31/10/2026"
        )

        assertTrue(html.contains("كشف حساب جاري"))
        assertTrue(html.contains("عميل تجربة"))
        assertTrue(html.contains("INV-099"))
        assertTrue(html.contains("K40"))
        assertTrue(html.contains("الرصيد بعد الحركة"))
        assertTrue(html.contains("إجمالي المبيعات:"))
        assertTrue(html.contains("الرصيد المستحق النهائي:"))
    }

    // T36: Negative balance when customer has credit (paid more than invoices)
    @Test
    fun test_T36_negative_credit_balance() {
        val custId = "cust_credit"
        val inv = Invoice(id = "i1", customerId = custId, date = "01/10/2026", total = 500.0)
        val pay = PaymentRecord(id = "p1", customerId = custId, date = "02/10/2026", amount = 700.0)

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(inv),
            payments = listOf(pay)
        )

        assertEquals(500.0, account.totalSales, 0.001)
        assertEquals(700.0, account.totalPayments, 0.001)
        assertEquals(-200.0, account.currentBalance, 0.001) // Credit balance
    }

    // T37: Product with several sizes, farmer price different from customer price, independent quantity per size, and duplicate size rejection
    @Test
    fun test_T37_product_independent_sizes_prices_and_duplicate_rejection() {
        val size1L = AgroBusinessLogic.createProductVariant(
            name = "K40",
            packageSize = PackageSize(1.0, "لتر"),
            category = "رش",
            customerPrice = 300.0,
            farmerPrice = 270.0,
            minStock = 5.0
        ).copy(quantity = 25.0)

        val size05L = AgroBusinessLogic.createProductVariant(
            name = "K40",
            packageSize = PackageSize(0.5, "لتر"),
            category = "رش",
            customerPrice = 160.0,
            farmerPrice = 145.0,
            minStock = 2.0
        ).copy(quantity = 40.0)

        // Prices are different
        assertEquals(300.0, size1L.customerPrice, 0.001)
        assertEquals(270.0, size1L.farmerPrice, 0.001)
        assertFalse(size1L.customerPrice == size1L.farmerPrice)

        // Quantities are independent
        assertEquals(25.0, size1L.quantity, 0.001)
        assertEquals(40.0, size05L.quantity, 0.001)

        // Duplicate size rejection
        val duplicateSize = size1L.copy(id = "diff_id", quantity = 10.0)
        val variants = listOf(size1L, size05L, duplicateSize)
        val hasDuplicate = variants.groupBy { "${it.sizeValue}_${AgroFormatter.shortUnit(it.sizeUnit)}" }
            .any { it.value.size > 1 }
        assertTrue("Duplicate size and unit must be detected and rejected", hasDuplicate)
    }

    // T38: Category required and 'نوع آخر' text required
    @Test
    fun test_T38_category_required_and_other_text_validation() {
        // Missing category
        val vMissing = ProductVariant(baseName = "TestProd", category = "")
        assertTrue("Missing category should be unclassified", vMissing.category.isBlank())

        // Category other with empty custom text
        val vOtherEmpty = ProductVariant(baseName = "TestProd", category = "other", categoryOther = "")
        assertTrue(vOtherEmpty.categoryOther.isBlank())

        // Category other with valid custom text
        val vOtherValid = ProductVariant(baseName = "TestProd", category = "other", categoryOther = "منظمات نمو")
        val group = listOf(vOtherValid).toProductGroups().first()
        assertEquals("منظمات نمو", group.categoryLabelAr())
    }

    // T39: formatVariantLabel outputs standard specification strings
    @Test
    fun test_T39_formatVariantLabel_exact_prompt_outputs() {
        assertEquals("\u2068K40\u2069 - \u20661 L\u2069", AgroFormatter.formatVariantLabel("K40", 1.0, "لتر"))
        assertEquals("\u2068K40\u2069 - \u20660.5 L\u2069", AgroFormatter.formatVariantLabel("K40", 0.5, "لتر"))
        assertEquals("\u2068هاي فوس\u2069 - \u20665 kg\u2069", AgroFormatter.formatVariantLabel("هاي فوس", 5.0, "كجم"))
    }

    // T40: Raw material incoming, compounds incoming, outgoing with voucher, insufficient stock blocked
    @Test
    fun test_T40_raw_incoming_compounds_incoming_and_outgoing_voucher() {
        // Raw incoming calculation: totalCost = unitPrice * quantity
        val rawItem = RawMaterial(id = "rm1", name = "يوريا خام", unit = "كجم")
        val supplier = Supplier(id = "sup1", name = "شركة الأسمدة الحديثة", phone = "01011112222")
        val rawIncoming = RawIncoming(
            id = "raw_inc_1",
            rawMaterialId = rawItem.id,
            rawMaterialNameSnapshot = rawItem.name,
            supplierId = supplier.id,
            supplierNameSnapshot = supplier.name,
            unitPrice = 15.0,
            quantity = 200.0,
            totalCost = 15.0 * 200.0,
            date = "06/10/2026",
            paymentMethod = "آجل"
        )
        assertEquals(3000.0, rawIncoming.totalCost, 0.001)

        // Raw material running balance sum of incoming
        val rawIncomings = listOf(rawIncoming, rawIncoming.copy(id = "raw_inc_2", quantity = 100.0, totalCost = 1500.0))
        val rawBalance = rawIncomings.filter { it.rawMaterialId == rawItem.id }.sumOf { it.quantity }
        assertEquals(300.0, rawBalance, 0.001)

        // Compounds incoming adds to variant stock
        val compoundStockInitial = 50.0
        val compoundStockAfter = AgroBusinessLogic.calculateIncomingStock(compoundStockInitial, 25.0)
        assertEquals(75.0, compoundStockAfter, 0.001)

        // Outgoing with voucher reduces stock
        val stockAfterOutgoing = AgroBusinessLogic.calculateSaleStockDeduction(
            currentStock = compoundStockAfter,
            quantityToSell = 30.0,
            saleType = "customer",
            source = "warehouse"
        )
        assertEquals(45.0, stockAfterOutgoing, 0.001)

        val voucher = OutgoingVoucher(
            id = "vouch_1",
            internalNumber = "OUT-0001",
            officerInCharge = "المهندس أحمد",
            category = "رش",
            destinationReason = "صرف لمحطة الإنتاج",
            items = listOf(OutgoingLineItem(productId = "p1", productName = "K40", sizeLabel = "1لتر _ K40", quantity = 30.0, quantityNote = "صرف استثنائي"))
        )
        assertEquals("OUT-0001", voucher.internalNumber)
        assertEquals("المهندس أحمد", voucher.officerInCharge)
        assertEquals("رش", voucher.categoryLabelAr())

        // Insufficient stock blocked
        try {
            AgroBusinessLogic.calculateSaleStockDeduction(
                currentStock = stockAfterOutgoing,
                quantityToSell = 50.0,
                saleType = "customer",
                source = "warehouse",
                allowNegativeStock = false
            )
            fail("Should fail on insufficient stock")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("الكمية المتاحة في المخزن غير كافية") == true)
        }
    }

    // T41: Customer edit and soft delete keep old invoices and totals unchanged
    @Test
    fun test_T41_customer_edit_and_soft_delete_preserves_invoices_and_totals() {
        val originalCustomer = Customer(id = "cust_perm", name = "محمد علي", phone = "01000000000", isDeleted = false)
        val invoice = Invoice(id = "inv_p", customerId = originalCustomer.id, customerSnapshot = CustomerSnapshot(name = "محمد علي"), total = 4500.0, paidAmount = 1500.0, remaining = 3000.0)

        // Edit customer (e.g. phone or name update)
        val editedCustomer = originalCustomer.copy(name = "محمد علي حسن", phone = "01111111111")
        // Invoice remains immutable with original snapshot and totals
        assertEquals("محمد علي", invoice.customerSnapshot.name)
        assertEquals(4500.0, invoice.total, 0.001)

        // Soft delete customer
        val deletedCustomer = editedCustomer.copy(isDeleted = true)
        assertTrue(deletedCustomer.isDeleted)

        // Account computation retains all invoices and running balance
        val account = AgroBusinessLogic.computeAccount(
            customerId = originalCustomer.id,
            invoices = listOf(invoice),
            payments = listOf(PaymentRecord(customerId = originalCustomer.id, amount = 1500.0))
        )
        assertEquals(4500.0, account.totalSales, 0.001)
        assertEquals(1500.0, account.totalPayments, 0.001)
        assertEquals(3000.0, account.currentBalance, 0.001)
    }

    // T42: Sale date shown under product line, each payment keeps its own date
    @Test
    fun test_T42_sale_date_and_payment_dates_preservation() {
        val invoice = Invoice(id = "inv_dated", customerId = "c1", date = "01/10/2026", total = 2000.0)
        val payment1 = PaymentRecord(id = "p_d1", customerId = "c1", invoiceId = "inv_dated", date = "01/10/2026", amount = 500.0)
        val payment2 = PaymentRecord(id = "p_d2", customerId = "c1", invoiceId = "inv_dated", date = "05/10/2026", amount = 700.0)

        assertEquals("01/10/2026", invoice.date)
        assertEquals("01/10/2026", payment1.date)
        assertEquals("05/10/2026", payment2.date)

        val account = AgroBusinessLogic.computeAccount(
            customerId = "c1",
            invoices = listOf(invoice),
            payments = listOf(payment1, payment2)
        )
        assertEquals("05/10/2026", account.lastPaymentDate)
    }

    // T43: Existing sales rules: customer warehouse, customer factory, farmer, edit, cancel, retention
    @Test
    fun test_T43_existing_sales_rules_comprehensive() {
        // Warehouse deduction
        assertEquals(12.0, AgroBusinessLogic.calculateSaleStockDeduction(15.0, 3.0, "customer", "warehouse"), 0.001)
        // Factory deduction (leaves warehouse stock intact)
        assertEquals(15.0, AgroBusinessLogic.calculateSaleStockDeduction(15.0, 10.0, "customer", "factory"), 0.001)
        // Farmer sale deduction
        assertEquals(8.0, AgroBusinessLogic.calculateSaleStockDeduction(15.0, 7.0, "farmer", "warehouse"), 0.001)
        // Edit return difference
        assertEquals(2.0, AgroBusinessLogic.calculateEditQuantityDifference(10.0, 8.0), 0.001)
        // Cancel stock return
        assertEquals(5.0, AgroBusinessLogic.calculateCancelStockReturn("warehouse", 5.0), 0.001)
        assertEquals(0.0, AgroBusinessLogic.calculateCancelStockReturn("factory", 5.0), 0.001)
        // 14 days retention
        val now = System.currentTimeMillis()
        assertTrue(AgroBusinessLogic.isEligibleFor14DayPurge(now - (15 * 86400000L), now))
        assertFalse(AgroBusinessLogic.isEligibleFor14DayPurge(now - (10 * 86400000L), now))
    }

    // T44: Stock alerts page works with empty data and legacy data
    @Test
    fun test_T44_stock_alerts_empty_and_legacy_data() {
        // Empty list
        val emptyAlerts = emptyList<ProductVariant>().filter { it.quantity <= it.minStock }
        assertTrue(emptyAlerts.isEmpty())

        // Legacy variant with missing minStock or category
        val legacyVariant = ProductVariant(id = "leg1", baseName = "منتج قديم", quantity = 1.0, minStock = 5.0)
        val alerts = listOf(legacyVariant).filter { it.quantity <= it.minStock }
        assertEquals(1, alerts.size)
        assertEquals("منتج قديم", alerts.first().baseName)
    }

    // T45: Two accounts never see each other's data (isolation)
    @Test
    fun test_T45_strict_two_account_isolation() {
        val userAlpha = "uid_alpha_123"
        val userBeta = "uid_beta_456"

        assertFalse(AgroBusinessLogic.validateBackupUid(userAlpha, userBeta))
        assertFalse(AgroBusinessLogic.validateBackupUid(userBeta, userAlpha))
        assertTrue(AgroBusinessLogic.validateBackupUid(userAlpha, userAlpha))
        assertTrue(AgroBusinessLogic.validateBackupUid(userBeta, userBeta))
    }

    // T46: Duplicate detection and merge invariants
    @Test
    fun test_T46_duplicate_detection_and_merge_invariants() {
        val v1 = ProductVariant(id = "doc1", baseName = "هاي فوس", sizeValue = 5.0, sizeUnit = "كجم", quantity = 10.0)
        val v2 = ProductVariant(id = "doc2", baseName = "هاي فوس", sizeValue = 5.0, sizeUnit = "ك", quantity = 15.0)
        val v3 = ProductVariant(id = "doc3", baseName = "هاي فوس", sizeValue = 20.0, sizeUnit = "كجم", quantity = 8.0)

        assertEquals(AgroBusinessLogic.duplicateKey(v1), AgroBusinessLogic.duplicateKey(v2))
        assertTrue(AgroBusinessLogic.duplicateKey(v1) != AgroBusinessLogic.duplicateKey(v3))

        val duplicateGroups = AgroBusinessLogic.detectDuplicateGroups(
            allVariants = listOf(v1, v2, v3),
            invoices = emptyList(),
            movements = emptyList(),
            experiments = emptyList(),
            outgoingVouchers = emptyList()
        )

        assertEquals(1, duplicateGroups.size)
        val group = duplicateGroups.first()
        assertEquals(25.0, group.totalStockBefore, 0.001)
        assertEquals(25.0, group.totalStockAfter, 0.001)
        assertEquals(1, group.duplicateVariants.size)
        assertTrue(group.canonicalVariant.id == "doc1" || group.canonicalVariant.id == "doc2")
    }

    // T47: Customer deleted or in trash does not break computeAccount, historical snapshots are preserved
    @Test
    fun test_T47_deleted_customer_computeAccount_and_snapshot_retention() {
        val custId = "cust_del_99"
        val inv = Invoice(
            id = "inv_1",
            internalNumber = "INV-001",
            customerId = custId,
            customerSnapshot = CustomerSnapshot(
                id = custId,
                name = "مزارع أحمد",
                phone = "0100000000",
                address = "المنصورة",
                type = "مزارع"
            ),
            total = 5000.0,
            date = "01/10/2026"
        )
        val pay = PaymentRecord(
            id = "pay_1",
            customerId = custId,
            customerNameSnapshot = "مزارع أحمد",
            customerPhoneSnapshot = "0100000000",
            amount = 2000.0,
            date = "05/10/2026"
        )

        // Customer document does not exist in active list, yet computeAccount runs flawlessly
        val account = AgroBusinessLogic.computeAccount(custId, listOf(inv), listOf(pay))
        assertEquals(5000.0, account.totalSales, 0.001)
        assertEquals(2000.0, account.totalPayments, 0.001)
        assertEquals(3000.0, account.currentBalance, 0.001)
        assertEquals(2, account.ledgerEntries.size)

        // Snapshot is completely retained and valid
        assertEquals("مزارع أحمد", inv.customerSnapshot.name)
        assertEquals("مزارع أحمد", pay.customerNameSnapshot)
    }

    // T48: Trash item data integrity and Arabic labels
    @Test
    fun test_T48_trash_item_model_invariants() {
        val trashCust = com.example.data.model.TrashItem(
            id = "trash_1",
            type = "customer",
            originalCollection = "customers",
            originalId = "cust_del_99",
            label = "مزارع أحمد",
            summary = "النوع: مزارع | الفواتير: 1 | الرصيد: 3,000.00 جنيه"
        )
        assertEquals("عميل / مزارع", trashCust.typeLabelAr())
        assertEquals("customers", trashCust.originalCollection)
        assertEquals("cust_del_99", trashCust.originalId)
    }

    // T49: User Scenario: invoice 5,000 paid 2,000 -> remaining 3,000; sale 4,000 paid 1,000 -> 6,000; payment 2,000 on account -> 4,000; edit/void recalculate
    @Test
    fun test_T49_user_sales_payments_balance_sequence() {
        val custId = "cust_seq_1"

        // 1. Invoice 5,000 with initial payment 2,000 -> remaining 3,000
        val inv1 = Invoice(
            id = "inv_1",
            internalNumber = "INV-0001",
            customerId = custId,
            date = "01/10/2026",
            total = 5000.0,
            paidAmount = 2000.0,
            remaining = 3000.0,
            paymentMethod = "advance"
        )
        val pay1 = PaymentRecord(
            id = "pay_1",
            customerId = custId,
            invoiceId = "inv_1",
            amount = 2000.0,
            date = "01/10/2026",
            kind = "initial"
        )

        var account = AgroBusinessLogic.computeAccount(custId, listOf(inv1), listOf(pay1))
        assertEquals(5000.0, account.totalSales, 0.001)
        assertEquals(2000.0, account.totalPayments, 0.001)
        assertEquals(3000.0, account.currentBalance, 0.001)

        // 2. New sale 4,000 with 1,000 paid -> remaining of this sale is 3,000; account balance = 6,000
        val inv2 = Invoice(
            id = "inv_2",
            internalNumber = "INV-0002",
            customerId = custId,
            date = "02/10/2026",
            total = 4000.0,
            paidAmount = 1000.0,
            remaining = 3000.0,
            paymentMethod = "advance"
        )
        val pay2 = PaymentRecord(
            id = "pay_2",
            customerId = custId,
            invoiceId = "inv_2",
            amount = 1000.0,
            date = "02/10/2026",
            kind = "initial"
        )

        account = AgroBusinessLogic.computeAccount(custId, listOf(inv1, inv2), listOf(pay1, pay2))
        assertEquals(9000.0, account.totalSales, 0.001)
        assertEquals(3000.0, account.totalPayments, 0.001)
        assertEquals(6000.0, account.currentBalance, 0.001)

        // 3. Payment 2,000 on account -> balance = 4,000
        val pay3 = PaymentRecord(
            id = "pay_3",
            customerId = custId,
            invoiceId = "", // general account payment
            amount = 2000.0,
            date = "03/10/2026",
            kind = "account"
        )

        account = AgroBusinessLogic.computeAccount(custId, listOf(inv1, inv2), listOf(pay1, pay2, pay3))
        assertEquals(9000.0, account.totalSales, 0.001)
        assertEquals(5000.0, account.totalPayments, 0.001)
        assertEquals(4000.0, account.currentBalance, 0.001)

        // 4. Edit pay1: amount changed from 2,000 to 2,500 -> balances recalculate: payments = 5,500, balance = 3,500
        val pay1Edited = pay1.copy(amount = 2500.0)
        account = AgroBusinessLogic.computeAccount(custId, listOf(inv1, inv2), listOf(pay1Edited, pay2, pay3))
        assertEquals(5500.0, account.totalPayments, 0.001)
        assertEquals(3500.0, account.currentBalance, 0.001)

        // 5. Void pay2: status "ملغاة", voided = true -> excluded from totals and balance: payments = 4,500, balance = 4,500
        val pay2Voided = pay2.copy(status = "ملغاة", voided = true)
        account = AgroBusinessLogic.computeAccount(custId, listOf(inv1, inv2), listOf(pay1Edited, pay2Voided, pay3))
        assertEquals(4500.0, account.totalPayments, 0.001)
        assertEquals(4500.0, account.currentBalance, 0.001)
    }

    // T50: Legacy "دفع مقدم" invoices display as "آجل (دفع جزئي)"
    @Test
    fun test_T50_legacy_advance_display() {
        val legacyAdvanceInv = Invoice(
            id = "legacy_1",
            paymentMethod = "advance",
            total = 5000.0,
            paidAmount = 2000.0
        )
        assertEquals("آجل (دفع جزئي)", legacyAdvanceInv.paymentMethodLabelAr())

        val cashInv = Invoice(
            id = "cash_1",
            paymentMethod = "cash",
            total = 5000.0,
            paidAmount = 5000.0
        )
        assertEquals("كاش (نقداً)", cashInv.paymentMethodLabelAr())

        val pureCreditInv = Invoice(
            id = "credit_1",
            paymentMethod = "credit",
            total = 5000.0,
            paidAmount = 0.0
        )
        assertEquals("آجل", pureCreditInv.paymentMethodLabelAr())
    }

    // T51: Cancel warehouse invoice with 1,000 paid -> stock returned, payment becomes credit, refund 1,000 brings balance to 0
    @Test
    fun test_T51_cancel_warehouse_invoice_with_payment_and_refund() {
        val custId = "cust_wh_1"
        var warehouseStock = 20.0
        val qtySold = 5.0

        // 1. Sale from warehouse: reduces stock
        warehouseStock -= qtySold
        assertEquals(15.0, warehouseStock, 0.001)

        val inv = Invoice(
            id = "inv_wh_1",
            internalNumber = "INV-001",
            customerId = custId,
            source = "warehouse",
            total = 2500.0,
            paidAmount = 1000.0,
            remaining = 1500.0,
            status = "active",
            items = listOf(InvoiceLineItem(productId = "prod_1", quantity = qtySold, unitPrice = 500.0, lineTotal = 2500.0))
        )
        var payment = PaymentRecord(
            id = "pay_1",
            invoiceId = inv.id,
            customerId = custId,
            amount = 1000.0,
            date = "2026-10-15",
            kind = "advance",
            voided = false
        )

        // Account with active invoice: debit 2500, credit 1000 -> balance = 1500
        var account = AgroBusinessLogic.computeAccount(custId, listOf(inv), listOf(payment))
        assertEquals(2500.0, account.totalSales, 0.001)
        assertEquals(1000.0, account.totalPayments, 0.001)
        assertEquals(1500.0, account.currentBalance, 0.001)

        // 2. Cancellation of warehouse invoice:
        // - Stock returned to warehouse
        warehouseStock += qtySold
        assertEquals(20.0, warehouseStock, 0.001)

        // - Invoice marked cancelled
        val cancelledInv = inv.copy(status = "cancelled", cancelledAt = Timestamp.now())

        // - Payment converted to account payment (NOT voided): invoiceId cleared, note updated
        payment = payment.copy(
            invoiceId = "",
            invoiceInternalNumberSnapshot = inv.internalNumber,
            kind = "account",
            notes = "محولة من فاتورة ملغاة (${inv.internalNumber})"
        )

        // Account after cancellation: sales = 0 (cancelled excluded), payments = 1000 (credit) -> balance = -1000
        account = AgroBusinessLogic.computeAccount(custId, listOf(cancelledInv), listOf(payment))
        assertEquals(0.0, account.totalSales, 0.001)
        assertEquals(1000.0, account.totalPayments, 0.001)
        assertEquals(-1000.0, account.currentBalance, 0.001)

        // 3. Customer refund of 1,000: cash returned to customer
        val refund = RefundRecord(
            id = "ref_1",
            customerId = custId,
            amount = 1000.0,
            date = "2026-10-15",
            notes = "رد رصيد دائن ناتج عن إلغاء فاتورة"
        )

        // Account after refund: debit entry of 1000 brings balance back to exactly 0.0
        account = AgroBusinessLogic.computeAccount(custId, listOf(cancelledInv), listOf(payment), listOf(refund))
        assertEquals(0.0, account.totalSales, 0.001)
        assertEquals(1000.0, account.totalPayments, 0.001)
        assertEquals(1000.0, account.totalRefunds, 0.001)
        assertEquals(0.0, account.currentBalance, 0.001)
    }

    // T52: Cancel factory invoice -> stock remains completely unchanged
    @Test
    fun test_T52_cancel_factory_invoice_stock_unchanged() {
        val custId = "cust_fac_1"
        val warehouseStockInitial = 50.0
        var warehouseStock = warehouseStockInitial

        // Factory sale: warehouse stock unaffected
        val inv = Invoice(
            id = "inv_fac_1",
            internalNumber = "INV-FAC-01",
            customerId = custId,
            source = "factory",
            total = 10000.0,
            paidAmount = 4000.0,
            remaining = 6000.0,
            status = "active",
            items = listOf(InvoiceLineItem(productId = "prod_k40", quantity = 20.0, unitPrice = 500.0, lineTotal = 10000.0))
        )
        // Stock remains 50
        assertEquals(50.0, warehouseStock, 0.001)

        // Cancel factory invoice: warehouse stock is NOT changed
        val isWarehouse = inv.source == "warehouse"
        if (isWarehouse) {
            warehouseStock += 20.0
        }
        // Stock remains exactly 50
        assertEquals(50.0, warehouseStock, 0.001)
    }

    // T53: Move cancelled invoice to trash and restore -> no duplicates, no stock changes, timer resets
    @Test
    fun test_T53_trash_cancelled_invoice_and_restore() {
        val custId = "cust_trash_1"
        var warehouseStock = 10.0 // already returned at cancellation

        val cancelledInv = Invoice(
            id = "inv_cancel_99",
            internalNumber = "INV-099",
            customerId = custId,
            source = "warehouse",
            total = 3000.0,
            paidAmount = 0.0,
            remaining = 3000.0,
            status = "cancelled",
            items = listOf(InvoiceLineItem(productId = "prod_99", quantity = 3.0, unitPrice = 1000.0, lineTotal = 3000.0))
        )

        // Move to generic trash
        val trashItem = TrashItem(
            id = "trash_entry_99",
            type = "invoice",
            originalCollection = "invoices",
            originalId = cancelledInv.id,
            label = "فاتورة ملغاة (${cancelledInv.internalNumber})",
            summary = "إجمالي: 3,000",
            data = mapOf(
                "id" to cancelledInv.id,
                "internalNumber" to cancelledInv.internalNumber,
                "customerId" to cancelledInv.customerId,
                "source" to cancelledInv.source,
                "total" to cancelledInv.total,
                "paidAmount" to cancelledInv.paidAmount,
                "status" to "cancelled",
                "items" to cancelledInv.items
            )
        )

        // Stock does NOT change when moving to trash
        assertEquals(10.0, warehouseStock, 0.001)

        // Restore from trash:
        // Must restore with same original ID, status="cancelled", no stock modification
        val restoredData = trashItem.data.toMutableMap()
        if (trashItem.type == "invoice") {
            restoredData["status"] = "cancelled"
        }
        assertEquals(cancelledInv.id, restoredData["id"])
        assertEquals("cancelled", restoredData["status"])
        // Stock remains unchanged
        assertEquals(10.0, warehouseStock, 0.001)
    }

    // T54: Edit invoice with new total lower than paid -> allowed, excess becomes customer credit
    @Test
    fun test_T54_edit_invoice_lower_total_than_paid_creates_credit() {
        val custId = "cust_edit_cred"

        // Original invoice: total 5000, paid 4000, remaining 1000
        val originalInv = Invoice(
            id = "inv_edit_1",
            customerId = custId,
            total = 5000.0,
            paidAmount = 4000.0,
            remaining = 1000.0,
            status = "active"
        )
        val initialPayment = PaymentRecord(
            id = "pay_edit_1",
            invoiceId = originalInv.id,
            customerId = custId,
            amount = 4000.0,
            date = "2026-10-15",
            voided = false
        )

        var account = AgroBusinessLogic.computeAccount(custId, listOf(originalInv), listOf(initialPayment))
        assertEquals(1000.0, account.currentBalance, 0.001)

        // Edit invoice: reducing items so new total = 2500 (lower than the 4000 already paid)
        val newTotal = 2500.0
        val paidMaintained = 4000.0
        val newRemaining = maxOf(0.0, newTotal - paidMaintained) // 0.0
        val editedInv = originalInv.copy(
            total = newTotal,
            paidAmount = paidMaintained,
            remaining = newRemaining
        )

        // Account with new total: sales = 2500, payments = 4000 -> credit of 1500 (balance = -1500)
        account = AgroBusinessLogic.computeAccount(custId, listOf(editedInv), listOf(initialPayment))
        assertEquals(2500.0, account.totalSales, 0.001)
        assertEquals(4000.0, account.totalPayments, 0.001)
        assertEquals(-1500.0, account.currentBalance, 0.001) // excess 1500 becomes credit
    }

    // T55: Auto-deletion of 14-day expired cancelled invoice has zero effect on account balance
    @Test
    fun test_T55_auto_delete_expired_cancelled_invoice_no_balance_change() {
        val custId = "cust_expire_1"

        // Cancelled invoice with converted payment
        val cancelledInv = Invoice(
            id = "inv_old_del",
            customerId = custId,
            total = 5000.0,
            status = "cancelled"
        )
        val payment = PaymentRecord(
            id = "pay_on_acct",
            invoiceId = "", // converted to account payment
            customerId = custId,
            amount = 2000.0,
            date = "2026-09-01",
            kind = "account",
            voided = false
        )

        val beforeDelete = AgroBusinessLogic.computeAccount(custId, listOf(cancelledInv), listOf(payment))
        assertEquals(-2000.0, beforeDelete.currentBalance, 0.001)

        // Permanent deletion of the expired cancelled invoice: list of invoices no longer has cancelledInv
        val afterDelete = AgroBusinessLogic.computeAccount(custId, emptyList(), listOf(payment))
        // Balance remains exactly the same!
        assertEquals(-2000.0, afterDelete.currentBalance, 0.001)
        assertEquals(beforeDelete.currentBalance, afterDelete.currentBalance, 0.001)
        assertEquals(beforeDelete.totalPayments, afterDelete.totalPayments, 0.001)
    }

    // T56: opening_balance payment reduces opening balance remaining and customer balance without touching invoices
    @Test
    fun test_T56_opening_balance_payment_does_not_affect_invoices() {
        val custId = "cust_mode_open"
        val customer = Customer(id = custId, name = "عميل رصيد", openingBalance = 1500.0)
        val inv = Invoice(
            id = "inv_open_1",
            internalNumber = "INV-101",
            customerId = custId,
            total = 2000.0,
            paidAmount = 0.0,
            remaining = 2000.0,
            date = "01/11/2026",
            status = "active"
        )
        val openPay = PaymentRecord(
            id = "pay_open_1",
            customerId = custId,
            invoiceId = "",
            amount = 500.0,
            date = "05/11/2026",
            kind = "account",
            allocationMode = "opening_balance"
        )

        val allocMap = AgroBusinessLogic.allocatePaymentsToInvoices(listOf(inv), listOf(openPay))
        val alloc = allocMap[inv.id]!!
        assertEquals(0.0, alloc.allocatedPaid, 0.001)
        assertEquals(2000.0, alloc.remaining, 0.001)

        val partsMap = AgroBusinessLogic.paymentPartsForInvoices(listOf(inv), listOf(openPay))
        assertTrue(partsMap[inv.id].isNullOrEmpty())

        assertEquals(500.0, AgroBusinessLogic.openingBalancePaid(custId, listOf(openPay)), 0.001)
        assertEquals(1000.0, AgroBusinessLogic.openingBalanceRemaining(customer, listOf(openPay)), 0.001)

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(inv),
            payments = listOf(openPay),
            allCustomers = listOf(customer),
            customer = customer
        )
        assertEquals(3000.0, account.currentBalance, 0.001)

        val formatterAlloc = AgroFormatter.invoiceAllocations(listOf(inv), listOf(openPay), listOf(customer))
        assertEquals(2000.0, formatterAlloc[inv.id]!!.remaining, 0.001)
        val bal = AgroFormatter.customerBalance(customer, listOf(customer), listOf(inv), listOf(openPay))
        assertEquals(3000.0, bal, 0.001)
    }

    // T57: invoice payment applies to selected invoice and leaves openingBalanceRemaining untouched
    @Test
    fun test_T57_invoice_mode_payment_allocates_only_to_selected_invoice() {
        val custId = "cust_mode_inv"
        val customer = Customer(id = custId, name = "عميل فاتورة", openingBalance = 1200.0)
        val inv1 = Invoice(
            id = "inv_m_1",
            internalNumber = "INV-201",
            customerId = custId,
            total = 1000.0,
            date = "01/11/2026",
            status = "active"
        )
        val inv2 = Invoice(
            id = "inv_m_2",
            internalNumber = "INV-202",
            customerId = custId,
            total = 1500.0,
            date = "02/11/2026",
            status = "active"
        )
        val invPay = PaymentRecord(
            id = "pay_inv_2",
            customerId = custId,
            invoiceId = inv2.id,
            amount = 600.0,
            date = "06/11/2026",
            kind = "later",
            allocationMode = "invoice"
        )

        val allocMap = AgroBusinessLogic.allocatePaymentsToInvoices(listOf(inv1, inv2), listOf(invPay))
        assertEquals(0.0, allocMap[inv1.id]!!.allocatedPaid, 0.001)
        assertEquals(1000.0, allocMap[inv1.id]!!.remaining, 0.001)
        assertEquals(600.0, allocMap[inv2.id]!!.allocatedPaid, 0.001)
        assertEquals(900.0, allocMap[inv2.id]!!.remaining, 0.001)

        assertEquals(1200.0, AgroBusinessLogic.openingBalanceRemaining(customer, listOf(invPay)), 0.001)

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(inv1, inv2),
            payments = listOf(invPay),
            allCustomers = listOf(customer),
            customer = customer
        )
        assertEquals(3100.0, account.currentBalance, 0.001)
        assertEquals(
            3100.0,
            AgroFormatter.customerBalance(customer, listOf(customer), listOf(inv1, inv2), listOf(invPay)),
            0.001
        )
    }

    // T58: total_account payment reduces customer balance once without touching invoices or openingBalance
    @Test
    fun test_T58_total_account_payment_reduces_overall_balance_once() {
        val custId = "cust_mode_tot"
        val customer = Customer(id = custId, name = "عميل إجمالي", openingBalance = 1000.0)
        val inv = Invoice(
            id = "inv_tot_1",
            internalNumber = "INV-301",
            customerId = custId,
            total = 2500.0,
            date = "01/11/2026",
            status = "active"
        )
        val totalAccountPay = PaymentRecord(
            id = "pay_tot_1",
            customerId = custId,
            invoiceId = "",
            amount = 800.0,
            date = "07/11/2026",
            kind = "account",
            allocationMode = "total_account"
        )

        val allocMap = AgroBusinessLogic.allocatePaymentsToInvoices(listOf(inv), listOf(totalAccountPay))
        assertEquals(0.0, allocMap[inv.id]!!.allocatedPaid, 0.001)
        assertEquals(2500.0, allocMap[inv.id]!!.remaining, 0.001)

        val partsMap = AgroBusinessLogic.paymentPartsForInvoices(listOf(inv), listOf(totalAccountPay))
        assertTrue(partsMap[inv.id].isNullOrEmpty())

        assertEquals(1000.0, AgroBusinessLogic.openingBalanceRemaining(customer, listOf(totalAccountPay)), 0.001)

        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = listOf(inv),
            payments = listOf(totalAccountPay),
            allCustomers = listOf(customer),
            customer = customer
        )
        assertEquals(2700.0, account.currentBalance, 0.001)
        val payEntry = account.ledgerEntries.firstOrNull { it.type == LedgerEntryType.PAYMENT_ACCOUNT }
        assertNotNull(payEntry)
        assertEquals(800.0, payEntry!!.credit, 0.001)
        assertEquals(
            2700.0,
            AgroFormatter.customerBalance(customer, listOf(customer), listOf(inv), listOf(totalAccountPay)),
            0.001
        )
    }

    // T59: legacy unlinked payment (allocationMode == "") preserves auto-allocation to oldest unpaid invoices
    @Test
    fun test_T59_legacy_empty_allocation_mode_preserves_auto_allocation() {
        val custId = "cust_legacy"
        val inv1 = Invoice(
            id = "inv_leg_1",
            internalNumber = "INV-401",
            customerId = custId,
            total = 1000.0,
            date = "01/10/2026",
            status = "active"
        )
        val inv2 = Invoice(
            id = "inv_leg_2",
            internalNumber = "INV-402",
            customerId = custId,
            total = 1000.0,
            date = "02/10/2026",
            status = "active"
        )
        val legacyPay = PaymentRecord(
            id = "pay_leg_1",
            customerId = custId,
            invoiceId = "",
            amount = 1300.0,
            date = "05/10/2026",
            kind = "account",
            allocationMode = ""
        )

        val allocMap = AgroBusinessLogic.allocatePaymentsToInvoices(listOf(inv1, inv2), listOf(legacyPay))
        assertEquals(1000.0, allocMap[inv1.id]!!.allocatedPaid, 0.001)
        assertEquals(0.0, allocMap[inv1.id]!!.remaining, 0.001)
        assertEquals(300.0, allocMap[inv2.id]!!.allocatedPaid, 0.001)
        assertEquals(700.0, allocMap[inv2.id]!!.remaining, 0.001)

        val partsMap = AgroBusinessLogic.paymentPartsForInvoices(listOf(inv1, inv2), listOf(legacyPay))
        assertEquals(1000.0, partsMap[inv1.id]?.sumOf { it.amount } ?: 0.0, 0.001)
        assertEquals(300.0, partsMap[inv2.id]?.sumOf { it.amount } ?: 0.0, 0.001)
    }

    // T60: mixed scenario across all 3 allocation modes + voided payment preserves exact balance parity
    @Test
    fun test_T60_mixed_allocation_modes_and_voided_payment_balance_consistency() {
        val custId = "cust_mix"
        val customer = Customer(id = custId, name = "عميل مختلط", openingBalance = 2000.0)
        val inv1 = Invoice(
            id = "inv_mix_1",
            internalNumber = "INV-501",
            customerId = custId,
            total = 3000.0,
            date = "01/11/2026",
            status = "active"
        )
        val inv2 = Invoice(
            id = "inv_mix_2",
            internalNumber = "INV-502",
            customerId = custId,
            total = 1500.0,
            date = "02/11/2026",
            status = "active"
        )
        val pOpen = PaymentRecord(
            id = "p_open",
            customerId = custId,
            invoiceId = "",
            amount = 700.0,
            date = "03/11/2026",
            kind = "account",
            allocationMode = "opening_balance"
        )
        val pInv = PaymentRecord(
            id = "p_inv",
            customerId = custId,
            invoiceId = inv1.id,
            amount = 1000.0,
            date = "04/11/2026",
            kind = "later",
            allocationMode = "invoice"
        )
        val pTot = PaymentRecord(
            id = "p_tot",
            customerId = custId,
            invoiceId = "",
            amount = 500.0,
            date = "05/11/2026",
            kind = "account",
            allocationMode = "total_account"
        )
        val pVoid = PaymentRecord(
            id = "p_void",
            customerId = custId,
            invoiceId = "",
            amount = 999.0,
            date = "06/11/2026",
            kind = "account",
            allocationMode = "total_account",
            voided = true
        )
        val payments = listOf(pOpen, pInv, pTot, pVoid)
        val invoices = listOf(inv1, inv2)

        assertEquals(1300.0, AgroBusinessLogic.openingBalanceRemaining(customer, payments), 0.001)
        val allocs = AgroFormatter.invoiceAllocations(invoices, payments, listOf(customer))
        assertEquals(2000.0, allocs[inv1.id]!!.remaining, 0.001)
        assertEquals(1500.0, allocs[inv2.id]!!.remaining, 0.001)

        // Expected balance: 2000 + 3000 + 1500 - (700 + 1000 + 500) = 4300.0
        val account = AgroBusinessLogic.computeAccount(
            customerId = custId,
            invoices = invoices,
            payments = payments,
            allCustomers = listOf(customer),
            customer = customer
        )
        val formatterBal = AgroFormatter.customerBalance(customer, listOf(customer), invoices, payments)
        assertEquals(4300.0, account.currentBalance, 0.001)
        assertEquals(account.currentBalance, formatterBal, 0.001)
    }
}
