package com.example.data.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.AuditLogEntry
import com.example.data.model.Customer
import com.example.data.model.CustomerSnapshot
import com.example.data.model.Experiment
import com.example.data.model.ExperimentSample
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.OutgoingLineItem
import com.example.data.model.OutgoingVoucher
import com.example.data.model.PackageSize
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RawIncoming
import com.example.data.model.RawMaterial
import com.example.data.model.StockMovement
import com.example.data.model.StocktakeRecord
import com.example.data.model.Supplier
import com.example.data.model.UserSettings
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class BackupValidationResult {
    data class Success(
        val backupData: AgroBackupPayload,
        val countsSummary: String
    ) : BackupValidationResult()

    data class MismatchedUid(
        val foundUid: String,
        val currentUid: String
    ) : BackupValidationResult()

    data class InvalidFormat(val reason: String) : BackupValidationResult()
}

data class AgroBackupPayload(
    val appVersion: String,
    val exportDate: String,
    val uid: String,
    val userEmail: String,
    val settings: UserSettings,
    val products: List<ProductVariant>,
    val stockMovements: List<StockMovement>,
    val customers: List<Customer>,
    val invoices: List<Invoice>,
    val payments: List<PaymentRecord>,
    val stocktakes: List<StocktakeRecord>,
    val auditLog: List<AuditLogEntry>,
    val experiments: List<Experiment> = emptyList(),
    val rawMaterials: List<RawMaterial> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val rawIncoming: List<RawIncoming> = emptyList(),
    val outgoingVouchers: List<OutgoingVoucher> = emptyList()
)

object AgroBackupHelper {

    /**
     * Serializes all user collections into a single JSON file.
     * Filename format: agro-cortex-backup-YYYY-MM-DD.json
     */
    fun exportBackup(
        context: Context,
        uid: String,
        userEmail: String,
        settings: UserSettings,
        products: List<ProductVariant>,
        stockMovements: List<StockMovement>,
        customers: List<Customer>,
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        stocktakes: List<StocktakeRecord>,
        auditLog: List<AuditLogEntry>,
        experiments: List<Experiment> = emptyList(),
        rawMaterials: List<RawMaterial> = emptyList(),
        suppliers: List<Supplier> = emptyList(),
        rawIncoming: List<RawIncoming> = emptyList(),
        outgoingVouchers: List<OutgoingVoucher> = emptyList()
    ): Uri {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())
        val fileName = "agro-cortex-backup-$dateStr.json"

        val root = JSONObject()
        root.put("appVersion", "1.0.0")
        root.put("exportDate", dateStr)
        root.put("uid", uid)
        root.put("userEmail", userEmail)

        // Counts object
        val counts = JSONObject()
        counts.put("products", products.size)
        counts.put("stockMovements", stockMovements.size)
        counts.put("customers", customers.size)
        counts.put("invoices", invoices.size)
        counts.put("payments", payments.size)
        counts.put("stocktakes", stocktakes.size)
        counts.put("auditLog", auditLog.size)
        counts.put("experiments", experiments.size)
        counts.put("rawMaterials", rawMaterials.size)
        counts.put("suppliers", suppliers.size)
        counts.put("rawIncoming", rawIncoming.size)
        counts.put("outgoingVouchers", outgoingVouchers.size)
        root.put("counts", counts)

        // 1. Settings
        val settingsObj = JSONObject()
        settingsObj.put("companyNameAr", settings.companyNameAr)
        settingsObj.put("companyNameEn", settings.companyNameEn)
        settingsObj.put("tagline", settings.tagline)
        settingsObj.put("phone1", settings.phone1)
        settingsObj.put("phone2", settings.phone2)
        settingsObj.put("currencyLabel", settings.currencyLabel)
        settingsObj.put("allowNegativeStock", settings.allowNegativeStock)
        settingsObj.put("invoiceCounter", settings.invoiceCounter)
        settingsObj.put("sequentialInvoiceNumbers", settings.sequentialInvoiceNumbers)
        val packageSizesArr = JSONArray()
        settings.parsedPackageSizes().forEach { ps ->
            val pObj = JSONObject()
            pObj.put("value", ps.value)
            pObj.put("unit", ps.unit)
            packageSizesArr.put(pObj)
        }
        settingsObj.put("packageSizes", packageSizesArr)
        root.put("settings", settingsObj)

        // 2. Products
        val productsArr = JSONArray()
        products.forEach { p ->
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("sizeValue", p.sizeValue)
            obj.put("sizeUnit", p.sizeUnit)
            obj.put("category", p.category)
            obj.put("quantity", p.quantity)
            obj.put("minStock", p.minStock)
            obj.put("customerPrice", p.customerPrice)
            obj.put("farmerPrice", p.farmerPrice)
            productsArr.put(obj)
        }
        root.put("products", productsArr)

        // 3. StockMovements
        val movementsArr = JSONArray()
        stockMovements.forEach { m ->
            val obj = JSONObject()
            obj.put("id", m.id)
            obj.put("type", m.type)
            obj.put("productId", m.productId)
            obj.put("productName", m.productName)
            obj.put("sizeLabel", m.sizeLabel)
            obj.put("quantityChange", m.quantityChange)
            obj.put("quantityBefore", m.quantityBefore)
            obj.put("quantityAfter", m.quantityAfter)
            obj.put("date", m.date)
            obj.put("party", m.party)
            obj.put("notes", m.notes)
            obj.put("relatedInvoiceId", m.relatedInvoiceId)
            movementsArr.put(obj)
        }
        root.put("stockMovements", movementsArr)

        // 4. Customers
        val customersArr = JSONArray()
        customers.forEach { c ->
            val obj = JSONObject()
            obj.put("id", c.id)
            obj.put("name", c.name)
            obj.put("phone", c.phone)
            obj.put("address", c.address)
            obj.put("type", c.type)
            customersArr.put(obj)
        }
        root.put("customers", customersArr)

        // 5. Invoices
        val invoicesArr = JSONArray()
        invoices.forEach { inv ->
            val obj = JSONObject()
            obj.put("id", inv.id)
            obj.put("internalNumber", inv.internalNumber)
            obj.put("invoiceSequence", inv.invoiceSequence)
            obj.put("customerId", inv.customerId)
            obj.put("saleType", inv.saleType)
            obj.put("source", inv.source)
            obj.put("date", inv.date)
            obj.put("paymentMethod", inv.paymentMethod)
            obj.put("total", inv.total)
            obj.put("paidAmount", inv.paidAmount)
            obj.put("remaining", inv.remaining)
            obj.put("status", inv.status)
            obj.put("notes", inv.notes)
            inv.cancelledAt?.let { obj.put("cancelledAtSeconds", it.seconds) }
            inv.createdAt?.let { obj.put("createdAtSeconds", it.seconds) }

            // Customer Snapshot
            val custSnap = JSONObject()
            custSnap.put("id", inv.customerSnapshot.id)
            custSnap.put("name", inv.customerSnapshot.name)
            custSnap.put("phone", inv.customerSnapshot.phone)
            custSnap.put("address", inv.customerSnapshot.address)
            obj.put("customerSnapshot", custSnap)

            // Items
            val itemsArr = JSONArray()
            inv.items.forEach { item ->
                val itmObj = JSONObject()
                itmObj.put("productId", item.productId)
                itmObj.put("productName", item.productName)
                itmObj.put("sizeLabel", item.sizeLabel)
                itmObj.put("quantity", item.quantity)
                itmObj.put("unitPrice", item.unitPrice)
                itmObj.put("lineTotal", item.lineTotal)
                itemsArr.put(itmObj)
            }
            obj.put("items", itemsArr)

            invoicesArr.put(obj)
        }
        root.put("invoices", invoicesArr)

        // 6. Payments
        val paymentsArr = JSONArray()
        payments.forEach { pay ->
            val obj = JSONObject()
            obj.put("id", pay.id)
            obj.put("invoiceId", pay.invoiceId)
            obj.put("customerId", pay.customerId)
            obj.put("customerNameSnapshot", pay.customerNameSnapshot)
            obj.put("invoiceInternalNumberSnapshot", pay.invoiceInternalNumberSnapshot)
            obj.put("amount", pay.amount)
            obj.put("date", pay.date)
            obj.put("methodNote", pay.methodNote)
            obj.put("kind", pay.kind)
            obj.put("allocationMode", pay.allocationMode)
            obj.put("voided", pay.voided)
            paymentsArr.put(obj)
        }
        root.put("payments", paymentsArr)

        // 7. Stocktakes
        val stocktakesArr = JSONArray()
        stocktakes.forEach { st ->
            val obj = JSONObject()
            obj.put("id", st.id)
            obj.put("date", st.date)
            obj.put("productId", st.productId)
            obj.put("name", st.name)
            obj.put("size", st.size)
            obj.put("previousQuantity", st.previousQuantity)
            obj.put("actualQuantity", st.actualQuantity)
            obj.put("difference", st.difference)
            obj.put("note", st.note)
            obj.put("userEmail", st.userEmail)
            stocktakesArr.put(obj)
        }
        root.put("stocktakes", stocktakesArr)

        // 8. Audit Log
        val auditArr = JSONArray()
        auditLog.forEach { a ->
            val obj = JSONObject()
            obj.put("id", a.id)
            obj.put("actionType", a.actionType)
            obj.put("description", a.description)
            obj.put("relatedType", a.relatedType)
            obj.put("relatedId", a.relatedId)
            obj.put("relatedLabel", a.relatedLabel)
            obj.put("userEmail", a.userEmail)
            auditArr.put(obj)
        }
        root.put("auditLog", auditArr)

        // 8. Experiments
        val expArr = JSONArray()
        experiments.forEach { exp ->
            val obj = JSONObject()
            obj.put("id", exp.id)
            obj.put("internalNumber", exp.internalNumber)
            obj.put("type", exp.type)
            obj.put("source", exp.source)
            obj.put("location", exp.location)
            obj.put("areaValue", exp.areaValue)
            obj.put("areaUnit", exp.areaUnit)
            obj.put("date", exp.date)
            obj.put("cropType", exp.cropType)
            obj.put("ownerName", exp.ownerName)
            obj.put("treatmentNumber", exp.treatmentNumber)
            obj.put("notes", exp.notes)
            val samplesArr = JSONArray()
            exp.samples.forEach { s ->
                val sObj = JSONObject()
                sObj.put("productId", s.productId)
                sObj.put("productName", s.productName)
                sObj.put("sizeLabel", s.sizeLabel)
                sObj.put("quantity", s.quantity)
                samplesArr.put(sObj)
            }
            obj.put("samples", samplesArr)
            expArr.put(obj)
        }
        root.put("experiments", expArr)

        // Raw Materials
        val rawMatArr = JSONArray()
        rawMaterials.forEach { rm ->
            val obj = JSONObject()
            obj.put("id", rm.id)
            obj.put("name", rm.name)
            obj.put("unit", rm.unit)
            obj.put("notes", rm.notes)
            rawMatArr.put(obj)
        }
        root.put("rawMaterials", rawMatArr)

        // Suppliers
        val supArr = JSONArray()
        suppliers.forEach { s ->
            val obj = JSONObject()
            obj.put("id", s.id)
            obj.put("name", s.name)
            obj.put("phone", s.phone)
            obj.put("notes", s.notes)
            supArr.put(obj)
        }
        root.put("suppliers", supArr)

        // Raw Incoming
        val rawIncArr = JSONArray()
        rawIncoming.forEach { r ->
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("rawMaterialId", r.rawMaterialId)
            obj.put("rawMaterialNameSnapshot", r.rawMaterialNameSnapshot)
            obj.put("supplierId", r.supplierId)
            obj.put("supplierNameSnapshot", r.supplierNameSnapshot)
            obj.put("supplierPhoneSnapshot", r.supplierPhoneSnapshot)
            obj.put("unitPrice", r.unitPrice)
            obj.put("quantity", r.quantity)
            obj.put("totalCost", r.totalCost)
            obj.put("date", r.date)
            obj.put("paymentMethod", r.paymentMethod)
            obj.put("notes", r.notes)
            rawIncArr.put(obj)
        }
        root.put("rawIncoming", rawIncArr)

        // Outgoing Vouchers
        val outVouchArr = JSONArray()
        outgoingVouchers.forEach { v ->
            val obj = JSONObject()
            obj.put("id", v.id)
            obj.put("internalNumber", v.internalNumber)
            obj.put("date", v.date)
            obj.put("officerInCharge", v.officerInCharge)
            obj.put("category", v.category)
            obj.put("categoryOther", v.categoryOther)
            obj.put("destinationReason", v.destinationReason)
            obj.put("notes", v.notes)
            val itemsArr = JSONArray()
            v.items.forEach { item ->
                val itmObj = JSONObject()
                itmObj.put("productId", item.productId)
                itmObj.put("productName", item.productName)
                itmObj.put("sizeLabel", item.sizeLabel)
                itmObj.put("quantity", item.quantity)
                itmObj.put("quantityNote", item.quantityNote)
                itmObj.put("notes", item.notes)
                itemsArr.put(itmObj)
            }
            obj.put("items", itemsArr)
            outVouchArr.put(obj)
        }
        root.put("outgoingVouchers", outVouchArr)

        val file = File(context.cacheDir, fileName)
        FileOutputStream(file).use { out ->
            out.write(root.toString(2).toByteArray(StandardCharsets.UTF_8))
        }

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Validates and parses backup JSON:
     * - Must be valid JSON
     * - UID in file must match currentUid strictly (reject otherwise)
     */
    fun validateAndParseBackup(jsonString: String, currentUid: String): BackupValidationResult {
        return try {
            val root = JSONObject(jsonString)

            if (!root.has("uid")) {
                return BackupValidationResult.InvalidFormat("ملف النسخة الاحتياطية غير صالح: لا يحتوي على معرف المستخدم.")
            }

            val fileUid = root.getString("uid")
            if (fileUid != currentUid) {
                return BackupValidationResult.MismatchedUid(foundUid = fileUid, currentUid = currentUid)
            }

            val appVersion = root.optString("appVersion", "1.0.0")
            val exportDate = root.optString("exportDate", "غير محدد")
            val userEmail = root.optString("userEmail", "")

            // Parse settings
            val settingsObj = root.optJSONObject("settings")
            val settings = if (settingsObj != null) {
                val packageSizesList = mutableListOf<Map<String, Any>>()
                val psArr = settingsObj.optJSONArray("packageSizes")
                if (psArr != null) {
                    for (i in 0 until psArr.length()) {
                        val p = psArr.getJSONObject(i)
                        packageSizesList.add(mapOf("value" to p.optDouble("value", 0.0), "unit" to p.optString("unit", "")))
                    }
                }
                UserSettings(
                    companyNameAr = settingsObj.optString("companyNameAr", "أجرو كورتكس للأسمدة والمخصبات الزراعية"),
                    companyNameEn = settingsObj.optString("companyNameEn", "AGRO CORTEX"),
                    tagline = settingsObj.optString("tagline", "الأسمدة والمخصبات الزراعية"),
                    phone1 = settingsObj.optString("phone1", "01200033651"),
                    phone2 = settingsObj.optString("phone2", "01287755471"),
                    currencyLabel = settingsObj.optString("currencyLabel", "جنيه"),
                    allowNegativeStock = settingsObj.optBoolean("allowNegativeStock", false),
                    invoiceCounter = settingsObj.optLong("invoiceCounter", 0L),
                    sequentialInvoiceNumbers = settingsObj.optBoolean("sequentialInvoiceNumbers", false),
                    packageSizes = if (packageSizesList.isNotEmpty()) packageSizesList else UserSettings.defaultPackageSizesMaps()
                )
            } else UserSettings()

            // Parse products
            val productsList = mutableListOf<ProductVariant>()
            val prodArr = root.optJSONArray("products") ?: JSONArray()
            for (i in 0 until prodArr.length()) {
                val obj = prodArr.getJSONObject(i)
                productsList.add(
                    ProductVariant(
                        id = obj.optString("id", ""),
                        name = obj.optString("name", ""),
                        category = obj.optString("category", ""),
                        sizeValue = obj.optDouble("sizeValue", 0.0),
                        sizeUnit = obj.optString("sizeUnit", "L"),
                        quantity = obj.optDouble("quantity", 0.0),
                        minStock = obj.optDouble("minStock", 0.0),
                        customerPrice = obj.optDouble("customerPrice", 0.0),
                        farmerPrice = obj.optDouble("farmerPrice", 0.0)
                    )
                )
            }

            // Parse movements
            val movementsList = mutableListOf<StockMovement>()
            val movArr = root.optJSONArray("stockMovements") ?: JSONArray()
            for (i in 0 until movArr.length()) {
                val obj = movArr.getJSONObject(i)
                movementsList.add(
                    StockMovement(
                        id = obj.optString("id", ""),
                        type = obj.optString("type", ""),
                        productId = obj.optString("productId", ""),
                        productName = obj.optString("productName", ""),
                        sizeLabel = obj.optString("sizeLabel", ""),
                        quantityChange = obj.optDouble("quantityChange", 0.0),
                        quantityBefore = obj.optDouble("quantityBefore", 0.0),
                        quantityAfter = obj.optDouble("quantityAfter", 0.0),
                        date = obj.optString("date", ""),
                        party = obj.optString("party", ""),
                        notes = obj.optString("notes", ""),
                        relatedInvoiceId = obj.optString("relatedInvoiceId", "")
                    )
                )
            }

            // Parse customers
            val customersList = mutableListOf<Customer>()
            val custArr = root.optJSONArray("customers") ?: JSONArray()
            for (i in 0 until custArr.length()) {
                val obj = custArr.getJSONObject(i)
                customersList.add(
                    Customer(
                        id = obj.optString("id", ""),
                        name = obj.optString("name", ""),
                        phone = obj.optString("phone", ""),
                        address = obj.optString("address", ""),
                        type = obj.optString("type", "عميل")
                    )
                )
            }

            // Parse invoices
            val invoicesList = mutableListOf<Invoice>()
            val invArr = root.optJSONArray("invoices") ?: JSONArray()
            for (i in 0 until invArr.length()) {
                val obj = invArr.getJSONObject(i)
                val itemsList = mutableListOf<InvoiceLineItem>()
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                for (j in 0 until itemsArr.length()) {
                    val itmObj = itemsArr.getJSONObject(j)
                    itemsList.add(
                        InvoiceLineItem(
                            productId = itmObj.optString("productId", ""),
                            productName = itmObj.optString("productName", ""),
                            sizeLabel = itmObj.optString("sizeLabel", ""),
                            quantity = itmObj.optDouble("quantity", 0.0),
                            unitPrice = itmObj.optDouble("unitPrice", 0.0),
                            lineTotal = itmObj.optDouble("lineTotal", 0.0)
                        )
                    )
                }

                val snapObj = obj.optJSONObject("customerSnapshot")
                val custSnapshot = if (snapObj != null) {
                    CustomerSnapshot(
                        id = snapObj.optString("id", ""),
                        name = snapObj.optString("name", ""),
                        phone = snapObj.optString("phone", ""),
                        address = snapObj.optString("address", "")
                    )
                } else CustomerSnapshot()

                val cancelledSec = if (obj.has("cancelledAtSeconds")) obj.getLong("cancelledAtSeconds") else null

                invoicesList.add(
                    Invoice(
                        id = obj.optString("id", ""),
                        internalNumber = obj.optString("internalNumber", ""),
                        invoiceSequence = obj.optLong("invoiceSequence", 0L),
                        customerId = obj.optString("customerId", ""),
                        customerSnapshot = custSnapshot,
                        saleType = obj.optString("saleType", "customer"),
                        source = obj.optString("source", "warehouse"),
                        date = obj.optString("date", ""),
                        items = itemsList,
                        paymentMethod = obj.optString("paymentMethod", "cash"),
                        total = obj.optDouble("total", 0.0),
                        paidAmount = obj.optDouble("paidAmount", 0.0),
                        remaining = obj.optDouble("remaining", 0.0),
                        status = obj.optString("status", "active"),
                        cancelledAt = cancelledSec?.let { Timestamp(it, 0) },
                        createdAt = if (obj.has("createdAtSeconds")) Timestamp(obj.getLong("createdAtSeconds"), 0) else null,
                        notes = obj.optString("notes", "")
                    )
                )
            }

            // Parse payments
            val paymentsList = mutableListOf<PaymentRecord>()
            val payArr = root.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until payArr.length()) {
                val obj = payArr.getJSONObject(i)
                paymentsList.add(
                    PaymentRecord(
                        id = obj.optString("id", ""),
                        invoiceId = obj.optString("invoiceId", ""),
                        customerId = obj.optString("customerId", ""),
                        customerNameSnapshot = obj.optString("customerNameSnapshot", ""),
                        invoiceInternalNumberSnapshot = obj.optString("invoiceInternalNumberSnapshot", ""),
                        amount = obj.optDouble("amount", 0.0),
                        date = obj.optString("date", ""),
                        methodNote = obj.optString("methodNote", ""),
                        kind = obj.optString("kind", "initial"),
                        allocationMode = obj.optString("allocationMode", ""),
                        voided = obj.optBoolean("voided", false)
                    )
                )
            }

            // Parse stocktakes
            val stocktakesList = mutableListOf<StocktakeRecord>()
            val stArr = root.optJSONArray("stocktakes") ?: JSONArray()
            for (i in 0 until stArr.length()) {
                val obj = stArr.getJSONObject(i)
                stocktakesList.add(
                    StocktakeRecord(
                        id = obj.optString("id", ""),
                        date = obj.optString("date", ""),
                        productId = obj.optString("productId", ""),
                        name = obj.optString("name", ""),
                        size = obj.optString("size", ""),
                        previousQuantity = obj.optDouble("previousQuantity", 0.0),
                        actualQuantity = obj.optDouble("actualQuantity", 0.0),
                        difference = obj.optDouble("difference", 0.0),
                        note = obj.optString("note", ""),
                        userEmail = obj.optString("userEmail", "")
                    )
                )
            }

            // Parse auditLog
            val auditList = mutableListOf<AuditLogEntry>()
            val audArr = root.optJSONArray("auditLog") ?: JSONArray()
            for (i in 0 until audArr.length()) {
                val obj = audArr.getJSONObject(i)
                auditList.add(
                    AuditLogEntry(
                        id = obj.optString("id", ""),
                        actionType = obj.optString("actionType", ""),
                        description = obj.optString("description", ""),
                        relatedType = obj.optString("relatedType", ""),
                        relatedId = obj.optString("relatedId", ""),
                        relatedLabel = obj.optString("relatedLabel", ""),
                        userEmail = obj.optString("userEmail", "")
                    )
                )
            }

            // Parse experiments
            val experimentsList = mutableListOf<Experiment>()
            val expArr = root.optJSONArray("experiments") ?: JSONArray()
            for (i in 0 until expArr.length()) {
                val obj = expArr.getJSONObject(i)
                val samplesList = mutableListOf<ExperimentSample>()
                val samplesArr = obj.optJSONArray("samples") ?: JSONArray()
                for (j in 0 until samplesArr.length()) {
                    val sObj = samplesArr.getJSONObject(j)
                    samplesList.add(
                        ExperimentSample(
                            productId = sObj.optString("productId", ""),
                            productName = sObj.optString("productName", ""),
                            sizeLabel = sObj.optString("sizeLabel", ""),
                            quantity = sObj.optDouble("quantity", 0.0)
                        )
                    )
                }
                experimentsList.add(
                    Experiment(
                        id = obj.optString("id", ""),
                        internalNumber = obj.optString("internalNumber", ""),
                        type = obj.optString("type", "تجربة مزرعة"),
                        source = obj.optString("source", "من المخزن"),
                        location = obj.optString("location", ""),
                        areaValue = obj.optDouble("areaValue", 1.0),
                        areaUnit = obj.optString("areaUnit", "فدان"),
                        date = obj.optString("date", ""),
                        cropType = obj.optString("cropType", ""),
                        samples = samplesList,
                        ownerName = obj.optString("ownerName", ""),
                        treatmentNumber = obj.optString("treatmentNumber", ""),
                        notes = obj.optString("notes", "")
                    )
                )
            }

            // Parse rawMaterials
            val rawMaterialsList = mutableListOf<RawMaterial>()
            val rawMatArr = root.optJSONArray("rawMaterials") ?: JSONArray()
            for (i in 0 until rawMatArr.length()) {
                val obj = rawMatArr.getJSONObject(i)
                rawMaterialsList.add(
                    RawMaterial(
                        id = obj.optString("id", ""),
                        name = obj.optString("name", ""),
                        unit = obj.optString("unit", "كجم"),
                        notes = obj.optString("notes", "")
                    )
                )
            }

            // Parse suppliers
            val suppliersList = mutableListOf<Supplier>()
            val supArr = root.optJSONArray("suppliers") ?: JSONArray()
            for (i in 0 until supArr.length()) {
                val obj = supArr.getJSONObject(i)
                suppliersList.add(
                    Supplier(
                        id = obj.optString("id", ""),
                        name = obj.optString("name", ""),
                        phone = obj.optString("phone", ""),
                        notes = obj.optString("notes", "")
                    )
                )
            }

            // Parse rawIncoming
            val rawIncomingList = mutableListOf<RawIncoming>()
            val rawIncArr = root.optJSONArray("rawIncoming") ?: JSONArray()
            for (i in 0 until rawIncArr.length()) {
                val obj = rawIncArr.getJSONObject(i)
                rawIncomingList.add(
                    RawIncoming(
                        id = obj.optString("id", ""),
                        rawMaterialId = obj.optString("rawMaterialId", ""),
                        rawMaterialNameSnapshot = obj.optString("rawMaterialNameSnapshot", ""),
                        supplierId = obj.optString("supplierId", ""),
                        supplierNameSnapshot = obj.optString("supplierNameSnapshot", ""),
                        supplierPhoneSnapshot = obj.optString("supplierPhoneSnapshot", ""),
                        unitPrice = obj.optDouble("unitPrice", 0.0),
                        quantity = obj.optDouble("quantity", 0.0),
                        totalCost = obj.optDouble("totalCost", 0.0),
                        date = obj.optString("date", ""),
                        paymentMethod = obj.optString("paymentMethod", "مقدمًا"),
                        notes = obj.optString("notes", "")
                    )
                )
            }

            // Parse outgoingVouchers
            val outgoingVouchersList = mutableListOf<OutgoingVoucher>()
            val outVouchArr = root.optJSONArray("outgoingVouchers") ?: JSONArray()
            for (i in 0 until outVouchArr.length()) {
                val obj = outVouchArr.getJSONObject(i)
                val itemsList = mutableListOf<OutgoingLineItem>()
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                for (j in 0 until itemsArr.length()) {
                    val itm = itemsArr.getJSONObject(j)
                    itemsList.add(
                        OutgoingLineItem(
                            productId = itm.optString("productId", ""),
                            productName = itm.optString("productName", ""),
                            sizeLabel = itm.optString("sizeLabel", ""),
                            quantity = itm.optDouble("quantity", 0.0),
                            quantityNote = itm.optString("quantityNote", ""),
                            notes = itm.optString("notes", "")
                        )
                    )
                }
                outgoingVouchersList.add(
                    OutgoingVoucher(
                        id = obj.optString("id", ""),
                        internalNumber = obj.optString("internalNumber", ""),
                        date = obj.optString("date", ""),
                        officerInCharge = obj.optString("officerInCharge", ""),
                        category = obj.optString("category", "رش"),
                        categoryOther = obj.optString("categoryOther", ""),
                        destinationReason = obj.optString("destinationReason", ""),
                        items = itemsList,
                        notes = obj.optString("notes", "")
                    )
                )
            }

            val payload = AgroBackupPayload(
                appVersion = appVersion,
                exportDate = exportDate,
                uid = fileUid,
                userEmail = userEmail,
                settings = settings,
                products = productsList,
                stockMovements = movementsList,
                customers = customersList,
                invoices = invoicesList,
                payments = paymentsList,
                stocktakes = stocktakesList,
                auditLog = auditList,
                experiments = experimentsList,
                rawMaterials = rawMaterialsList,
                suppliers = suppliersList,
                rawIncoming = rawIncomingList,
                outgoingVouchers = outgoingVouchersList
            )

            val summary = """
                - الأصناف والعبوات: ${productsList.size}
                - العملاء والمزارعين: ${customersList.size}
                - الفواتير: ${invoicesList.size}
                - المدفوعات والتحصيلات: ${paymentsList.size}
                - حركات المخزن: ${movementsList.size}
                - فواتير الصادر: ${outgoingVouchersList.size}
                - المواد الخام: ${rawMaterialsList.size}
                - الموردين: ${suppliersList.size}
                - وارد المواد الخام: ${rawIncomingList.size}
                - عمليات الجرد: ${stocktakesList.size}
                - سجل العمليات: ${auditList.size}
                - التجارب الحقلية: ${experimentsList.size}
            """.trimIndent()

            BackupValidationResult.Success(payload, summary)
        } catch (e: Exception) {
            BackupValidationResult.InvalidFormat("خطأ في قراءة ملف النسخة الاحتياطية: ${e.localizedMessage}")
        }
    }

    fun shareBackupFile(context: Context, uri: Uri) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "نسخة احتياطية - أجرو كورتكس")
            type = "application/json"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "مشاركة وحفظ النسخة الاحتياطية"))
    }
}
