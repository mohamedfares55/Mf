package com.example.data.util

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.print.AgroPdfWriter
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlin.math.max
import com.example.data.model.Customer
import com.example.data.model.Experiment
import com.example.data.model.ExperimentSample
import com.example.data.model.IncomingVoucher
import com.example.data.model.IncomingVoucherLineItem
import com.example.data.model.Invoice
import com.example.data.model.LedgerEntryType
import com.example.data.model.OutgoingVoucher
import com.example.data.model.PaymentRecord
import com.example.data.model.ProductVariant
import com.example.data.model.RawIncoming
import com.example.data.model.RefundRecord
import com.example.data.model.RawMaterial
import com.example.data.model.SalesReturn
import com.example.data.model.StockMovement
import com.example.data.model.StocktakeRecord
import com.example.data.model.Supplier
import com.example.data.model.UserSettings
import com.example.data.model.Visit
import com.example.data.model.visitCategoryLabel
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AgroExportAndPrintHelper {

    /**
     * Dedicated printed invoice HTML:
     * - ONLY in this order:
     * 1. Header: "أجرو كورتكس" / "AGRO CORTEX" / "الأسمدة والمخصبات الزراعية" and the two phone numbers from Settings (defaults 01200033651 and 01287755471)
     * 2. Title: "فاتورة مبيعات"
     * 3. Info block: العميل (name), التاريخ, العنوان, نوع البيع, and مصدر البيع (customer sales only)
     * 4. Items table with columns: م | الصنف | الوحدة | الكمية | السعر | إجمالي القيمة
     * 5. One total line at the bottom: "إجمالي العملية: XXXXX جنيه"
     * NOTE: Printed invoice must NOT show invoice number, previous balance, payment/advance, remaining balance, or any settlement box.
     */
    private fun toWesternDigits(input: String): String {
        val sb = StringBuilder()
        for (ch in input) {
            when (ch) {
                '٠' -> sb.append('0')
                '١' -> sb.append('1')
                '٢' -> sb.append('2')
                '٣' -> sb.append('3')
                '٤' -> sb.append('4')
                '٥' -> sb.append('5')
                '٦' -> sb.append('6')
                '٧' -> sb.append('7')
                '٨' -> sb.append('8')
                '٩' -> sb.append('9')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun stripTrailingSize(name: String): String {
        var cur = name
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()
        while (true) {
            val next = ProductVariant.deriveBaseName(cur).trim()
            if (next == cur || next.isEmpty()) break
            cur = next
        }
        return cur.trimEnd('-', '–', '—', '_', ' ').trim()
    }

    data class InvoiceItemDisplay(
        val nameOnly: String,
        val sizePartOnly: String
    )

    fun formatInvoiceItemDisplay(
        item: com.example.data.model.InvoiceLineItem,
        products: List<ProductVariant>
    ): InvoiceItemDisplay {
        val matchedProd = products.find { it.id.isNotBlank() && it.id == item.productId }
        if (matchedProd != null && matchedProd.sizeValue > 0.0 && matchedProd.sizeUnit.isNotBlank()) {
            val base = matchedProd.effectiveBaseName().ifBlank { stripTrailingSize(item.productName) }
            val nameOnly = AgroFormatter.formatBaseName(base.ifBlank { matchedProd.name })
            val sizePart = AgroFormatter.displaySizePart(matchedProd.sizeValue, matchedProd.sizeUnit)
            return InvoiceItemDisplay(nameOnly, sizePart)
        }

        val cleanSize = item.sizeLabel
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()
        val sizeMatch = Regex("""^([\d.]+)\s*(.*)$""").find(cleanSize)
        val num = sizeMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val unit = sizeMatch?.groupValues?.getOrNull(2)?.trim() ?: ""

        val cleanName = item.productName
            .replace("\u2067", "")
            .replace("\u2068", "")
            .replace("\u2069", "")
            .trim()
        val baseFromStored = stripTrailingSize(cleanName)
        val formattedBase = AgroFormatter.formatBaseName(baseFromStored.ifBlank { cleanName })

        return if (num != null && num > 0.0 && unit.isNotBlank()) {
            val sizePart = AgroFormatter.displaySizePart(num, unit)
            InvoiceItemDisplay(formattedBase, sizePart)
        } else if (cleanSize.isNotEmpty()) {
            InvoiceItemDisplay(formattedBase, cleanSize)
        } else {
            InvoiceItemDisplay(formattedBase, "-")
        }
    }

    private fun formatInvoiceItemProductName(
        item: com.example.data.model.InvoiceLineItem,
        products: List<ProductVariant>
    ): String {
        val disp = formatInvoiceItemDisplay(item, products)
        return if (disp.sizePartOnly.isNotBlank() && disp.sizePartOnly != "-") {
            "${disp.nameOnly} ${disp.sizePartOnly}".trim()
        } else {
            disp.nameOnly
        }
    }

    private fun stripInternalMeta(text: String): String {
        if (text.isBlank()) return ""
        val metaRegex = Regex("""\[META_[A-Z0-9_]+:.*?\]""")
        return text
            .lineSequence()
            .map { line -> metaRegex.replace(line, "").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()
    }

    private data class DocInfoCell(
        val iconSvg: String,
        val label: String,
        val value: String
    )

    private val DOC_TITLE_ICON_SVG = """<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#ffffff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>"""
    private val ICON_USER_GREEN = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>"""
    private val ICON_PHONE_GREEN = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>"""
    private val ICON_HASH_GREEN = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="4" y1="9" x2="20" y2="9"/><line x1="4" y1="15" x2="20" y2="15"/><line x1="10" y1="3" x2="8" y2="21"/><line x1="16" y1="3" x2="14" y2="21"/></svg>"""
    private val ICON_CALENDAR_GREEN = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>"""
    private val ICON_SUPPLIER_GREEN = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="1" y="3" width="15" height="13" rx="1"/><polygon points="16 8 20 8 23 11 23 16 16 16 16 8"/><circle cx="5.5" cy="18.5" r="2.5"/><circle cx="18.5" cy="18.5" r="2.5"/></svg>"""
    private val ICON_LOCATION_GREEN = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>"""
    private val ICON_PHONE_WHITE = """<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="#ffffff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>"""
    private val ICON_LIST_GREEN = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><line x1="3" y1="6" x2="3.01" y2="6"/><line x1="3" y1="12" x2="3.01" y2="12"/><line x1="3" y1="18" x2="3.01" y2="18"/></svg>"""
    private val ICON_BAR_CHART_WHITE = """<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#ffffff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>"""
    private val ICON_WALLET_GREEN = """<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="5" width="20" height="14" rx="2"/><path d="M16 12h4"/><circle cx="16.5" cy="12" r="0.8" fill="#065f1f"/></svg>"""
    private val ICON_CART_GREEN = """<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><circle cx="9" cy="21" r="1"/><circle cx="20" cy="21" r="1"/><path d="M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6"/></svg>"""
    private val ICON_RETURN_GREEN = """<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 14 4 9 9 4"/><path d="M20 20v-7a4 4 0 0 0-4-4H4"/></svg>"""
    private val ICON_COINS_GREEN = """<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><ellipse cx="12" cy="6" rx="8" ry="3"/><path d="M4 6v6c0 1.66 3.58 3 8 3s8-1.34 8-3V6"/><path d="M4 12v6c0 1.66 3.58 3 8 3s8-1.34 8-3v-6"/></svg>"""
    private val ICON_CHECK_CIRCLE_GREEN = """<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#065f1f" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>"""
    private val ICON_HOURGLASS_RED = """<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#b91c1c" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M5 22h14"/><path d="M5 2h14"/><path d="M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22"/><path d="M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2"/></svg>"""

    private data class ShellDensity(
        val bodyTopPad: String,
        val bodySidePad: String,
        val logoHeight: String,
        val infoMargin: String,
        val infoPad: String,
        val thPad: String,
        val tdPad: String,
        val tableFont: String,
        val tableLineHeight: String,
        val totalFont: String,
        val totalMargin: String,
        val payFont: String,
        val payPad: String,
        val sigGapBelowTitle: String,
        val sigPadBottom: String
    )

    private val VOUCHER_BANNER_CSS = """
.doc-banner{display:flex;align-items:center;justify-content:space-between;gap:12px;direction:rtl;width:100%;background:linear-gradient(90deg,#146C43,#1B7A4E);border-radius:18px;padding:12px 16px;box-sizing:border-box}
                .doc-banner .bn-logo{flex:0 0 auto}
                .doc-banner .bn-logo img{width:68px;height:68px;border-radius:50%;background:#fff;padding:5px;box-sizing:border-box;display:block}
                .doc-banner .bn-brand{flex:0 0 auto;text-align:center;line-height:1.3}
                .doc-banner .bn-name{display:block;font-family:'Cairo',sans-serif;font-size:21px;font-weight:800;color:#fff;white-space:nowrap;line-height:1.25;transform:scaleX(1.12);transform-origin:center}
                .doc-banner .bn-latin{display:block;font-family:'Cairo',sans-serif;font-size:13px;font-weight:700;letter-spacing:2px;color:rgba(255,255,255,.95);white-space:nowrap;line-height:1.45}
                .doc-banner .bn-tag{display:block;font-family:'Cairo',sans-serif;font-size:10px;font-weight:600;color:rgba(255,255,255,.86);white-space:nowrap;line-height:1.7;transform:scaleX(1.12);transform-origin:center}
                .doc-banner .bn-pill{flex:0 0 auto;border:1.5px solid rgba(255,255,255,.9);border-radius:999px;padding:5px 18px;font-family:'Cairo',sans-serif;font-size:15px;font-weight:800;color:#fff;white-space:nowrap}
                .doc-banner .bn-fields{flex:1 1 auto;min-width:0;max-width:250px;display:flex;flex-direction:column;gap:5px}
                .doc-banner .bn-field{background:#fff;border-radius:12px;padding:6px 10px;display:flex;align-items:center;gap:6px;font-size:12px;font-weight:700;color:#12331D;min-width:0}
                .doc-banner .bn-field .lbl{font-size:9px;font-weight:700;color:#7F9287;margin-inline-end:4px;flex:0 0 auto}
                .doc-banner .bn-field span:last-child{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
"""

    private fun buildUnifiedPageShell(
        pageTitle: String,
        pillTitle: String,
        infoCells: List<DocInfoCell>,
        mainBodyHtml: String,
        rightSigTitle: String,
        rightSigName: String,
        leftSigTitle: String,
        leftSigName: String,
        settings: UserSettings,
        density: ShellDensity,
        extraCss: String = "",
        signaturesAtBottom: Boolean = true,
        hideSignatures: Boolean = false
    ): String {
        val phone1 = toWesternDigits(settings.phone1.ifBlank { "01200033651" })
        val phone2 = toWesternDigits(settings.phone2.ifBlank { "01287755471" })

        // The block is the same artwork on every document. Only the printed words inside it
        // change: the sales invoice banner reads اسم العميل / رقم التليفون / رقم الفاتورة,
        // the incoming voucher banner reads اسم المورد / المصدر / رقم الوارد, and
        // كشف الحساب uses the statement banner.
        val customerNameCell = infoCells.firstOrNull {
            it.label.trim() == "اسم العميل" || it.label.trim() == "اسم المورد"
        }
        val customerPhoneCell = infoCells.firstOrNull {
            it.label.trim() == "رقم التليفون" || it.label.trim() == "المصدر" || it.label.trim() == "الوجهة"
        }
        val pillCells = infoCells.filterNot { it === customerNameCell || it === customerPhoneCell }

        val isIncomingBar = infoCells.any { it.label.contains("رقم الوارد") }
        val isOutgoingBar = infoCells.any { it.label.contains("رقم الإذن") }
        val isInvoiceBar = isIncomingBar || isOutgoingBar ||
            pillCells.any { it.label.contains("رقم الفاتورة") } ||
            pillCells.any { it.label.contains("عدد الأصناف") }
        val barClass = when {
            isIncomingBar || isOutgoingBar -> "inc"
            isInvoiceBar -> "inv"
            else -> "stmt"
        }

        fun cellVal(pred: (String) -> Boolean): String {
            val c = pillCells.firstOrNull { pred(it.label.trim()) } ?: return ""
            return escape(c.value.ifBlank { "—" })
        }

        var fromRaw = ""
        var toRaw = ""
        if (!isInvoiceBar) {
            val periodCell = pillCells.firstOrNull { it.label.contains("فترة") }
            val fromCell = pillCells.firstOrNull { it.label.trim() == "من" }
            val toCell = pillCells.firstOrNull { it.label.trim() == "إلى" || it.label.trim() == "الى" }
            if (periodCell != null) {
                val raw = periodCell.value.trim()
                if (raw.contains(" إلى ")) {
                    val parts = raw.split(" إلى ", limit = 2)
                    fromRaw = parts[0].removePrefix("من ").trim()
                    toRaw = parts.getOrNull(1).orEmpty().trim()
                } else {
                    fromRaw = raw.removePrefix("من ").trim()
                }
            }
            if (fromRaw.isBlank()) fromRaw = fromCell?.value.orEmpty().trim()
            if (toRaw.isBlank()) toRaw = toCell?.value.orEmpty().trim()
        }

        val v1 = if (isInvoiceBar) cellVal({ it == "رقم الفاتورة" || it == "رقم الوارد" || it == "رقم الإذن" }) else if (fromRaw.isBlank()) "" else escape(fromRaw)
        val v2 = if (isInvoiceBar) cellVal({ it == "التاريخ" }) else if (toRaw.isBlank()) "" else escape(toRaw)
        val v3 = if (isInvoiceBar) cellVal({ it.trim() == "المستلم" || it.contains("عدد الأصناف") }) else cellVal({ it.contains("حرك") })

        fun slashCell(cls: String, iconSvg: String, label: String, value: String, withIcon: Boolean): String {
            val iconPart = if (withIcon) """<span class="pi">$iconSvg</span>""" else ""
            return """<span class="$cls">$iconPart<span class="pl">${escape(label)}</span><span class="ps">/</span><span class="pv">${escape(value.ifBlank { "—" })}</span></span>"""
        }

        val numberCell = pillCells.firstOrNull { it.label.contains("رقم") }
        val dateCell = pillCells.firstOrNull { it.label.trim() == "التاريخ" }
        val receiverCell = pillCells.firstOrNull { it.label.trim() == "المستلم" }
        val otherCell = pillCells.firstOrNull { it !== numberCell && it !== dateCell && it !== receiverCell }
        val middleCell = receiverCell ?: dateCell
        val leftCell = if (receiverCell != null) dateCell else otherCell

        val stripCellsHtml = if (isInvoiceBar) listOfNotNull(
            numberCell?.let { slashCell("ds-cell", it.iconSvg, it.label, it.value, true) },
            middleCell?.let { slashCell("ds-cell", it.iconSvg, it.label, it.value, true) },
            leftCell?.let { slashCell("ds-cell", it.iconSvg, it.label, it.value, true) }
        ).joinToString("\n") else listOfNotNull(
            if (v1.isNotEmpty()) """<span class="ds-cell"><span class="pl">من</span><span class="ps">/</span><span class="pv">$v1</span></span>""" else null,
            if (v2.isNotEmpty()) """<span class="ds-cell"><span class="pl">إلى</span><span class="ps">/</span><span class="pv">$v2</span></span>""" else null,
            if (v3.isNotEmpty()) """<span class="ds-cell"><span class="pl">الحركات</span><span class="ps">/</span><span class="pv">$v3</span></span>""" else null
        ).joinToString("\n")

        val box1Label = if (isIncomingBar) "اسم المورد" else "اسم العميل"
        val box1Value = escape(customerNameCell?.value?.ifBlank { "—" } ?: "—")
        val box2Label = if (isIncomingBar) {
            "المصدر"
        } else if (isOutgoingBar) {
            "الوجهة"
        } else {
            customerPhoneCell?.label?.trim()?.ifBlank { "الوجهة" } ?: "الوجهة"
        }
        val box2Value = escape(customerPhoneCell?.value?.ifBlank { "—" } ?: "—")
        val bannerFieldsHtml = """
            <div class="bn-field"><span class="lbl">${escape(box1Label)}</span><span>$box1Value</span></div>
            <div class="bn-field"><span class="lbl">${escape(box2Label)}</span><span>$box2Value</span></div>
        """.trimIndent()

        val headerBannerHtml = """
            <div class="doc-banner bar-$barClass">
                <div class="bn-logo"><img class="logo-badge" src="${AgroPrintLogos.LOGO_RIGHT_DATA_URI}" alt="" /></div>
                <div class="bn-brand">
                    <div class="bn-name">أجرو كورتكس</div>
                    <div class="bn-latin">AGRO CORTEX</div>
                    <div class="bn-tag">للأسمدة والمخصبات الزراعية</div>
                </div>
                <div class="bn-pill">${escape(pillTitle)}</div>
                <div class="bn-fields">${bannerFieldsHtml}</div>
            </div>
            ${if (stripCellsHtml.isNotBlank()) """<div class="doc-strip">$stripCellsHtml</div>""" else ""}
        """.trimIndent()

        return """
        <!DOCTYPE html>
        <html dir="rtl" lang="ar">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>${escape(pageTitle)}</title>
            <style>
                @page {
                    size: A4 portrait;
                    margin: 0;
                }
                * {
                    box-sizing: border-box;
                    margin: 0;
                    padding: 0;
                }
                html, body {
                    width: 100%;
                    margin: 0;
                    padding: 0;
                    background: #ffffff;
                    color: #0f172a;
                    font-family: 'Cairo', 'Segoe UI', Tahoma, Arial, sans-serif;
                    direction: rtl;
                    text-align: right;
                    -webkit-print-color-adjust: exact;
                    print-color-adjust: exact;
                }
                .page-shell {
                    width: 100%;
                    min-height: 1122px;
                    display: flex;
                    flex-direction: column;
                    background: #ffffff;
                    page-break-inside: avoid;
                    break-inside: avoid;
                }
                .page-body {
                    flex: 1 0 auto;
                    padding: ${density.bodyTopPad} ${density.bodySidePad} 6px ${density.bodySidePad};
                }
                @font-face {
                    font-family: 'Cairo';
                    src: url(${AgroPrintLogos.CAIRO_FONT_DATA_URI}) format('woff2');
                    font-weight: 200 1000;
                    font-style: normal;
                    font-display: block;
                }
                ${VOUCHER_BANNER_CSS}
                .doc-strip{width:100%;background:linear-gradient(180deg,#f5fde6,#eafdc4);border:1px solid #9bd183;border-radius:999px;padding:6px 14px;margin:6px 0 8px 0;display:flex;flex-direction:row;align-items:center;direction:rtl}
                .ds-cell{flex:1;min-width:0;display:flex;flex-direction:row;align-items:center;justify-content:center;gap:3px;color:#195819;white-space:nowrap;overflow:hidden;padding:0 6px;border-left:1.5px solid #6fc06a;line-height:1}
                .ds-cell:last-child{border-left:none}
                .ds-cell .pi{flex:0 0 auto;line-height:0;display:block}
                .ds-cell .pi svg{width:11px;height:11px}
                .ds-cell .pl{font-size:8px;font-weight:800;flex:0 0 auto}
                .ds-cell .ps{font-size:9px;font-weight:700;opacity:0.45;flex:0 0 auto}
                .ds-cell .pv{font-size:12.5px;font-weight:800;flex:0 1 auto;overflow:hidden;text-overflow:ellipsis}
                /* Print legibility: heavier strokes and slightly larger type so the document
                   survives thermal and laser output instead of looking thin and washed out. */
                body, .items-table td, .payment-line, .summary-label, .summary-val, .info-value,
                .stmt-card-label, .stmt-card-val, .stmt-split-title-paid, .stmt-split-title-rem,
                .stmt-split-val-paid, .stmt-split-val-rem, .footer-company, .footer-phones {
                    font-weight: 700;
                }
                .items-table th, .invoice-total-bar, .payments-title, .stmt-section-strip,
                .stmt-grand-label, .stmt-grand-val, .stmt-inv-head, .stmt-inv-foot,
                .summary-row-total, .sig-title {
                    font-weight: 800;
                }
                .items-table td.col-total, .items-table td.col-qty { font-weight: 800; }
                /* The payments box must never collide with the table above it, however many
                   payment lines it holds: keep it whole and let it grow. */
                .payments-box { page-break-inside: avoid; break-inside: avoid; }
                .payments-right, .payments-left { page-break-inside: avoid; break-inside: avoid; }
                .invoice-debt-bar { margin: 0 0 6px 0; }
.items-table-wrap {
                    border-radius: 6px;
                    overflow: hidden;
                    border: 1px solid #d5e3d0;
                }
                .items-table-wrap.has-bottom-bar {
                    border-radius: 6px 6px 0 0;
                    border-bottom: none;
                }
                .invoice-total-bar {
                    width: 100%;
                    background: #065f1f;
                    color: #ffffff;
                    border-radius: 0;
                    display: flex;
                    justify-content: space-between;
                    align-items: center;
                    font-weight: 800;
                    margin-top: 0;
                    page-break-inside: avoid;
                    break-inside: avoid;
                }
                table.items-table {
                    width: 100%;
                    border-collapse: collapse;
                    font-size: ${density.tableFont};
                    line-height: ${density.tableLineHeight};
                }
                table.items-table th {
                    background-color: #065f1f;
                    color: #ffffff;
                    font-weight: 700;
                    padding: ${density.thPad};
                    text-align: center;
                    border-left: 1px solid rgba(255,255,255,0.16);
                }
                table.items-table th:last-child {
                    border-left: none;
                }
                table.items-table td {
                    padding: ${density.tdPad};
                    border-top: 1px solid #dde8d8;
                    border-left: 1px solid #e5ede2;
                    color: #0f172a;
                    vertical-align: middle;
                }
                table.items-table td:last-child {
                    border-left: none;
                }
                table.items-table tbody tr:nth-child(odd) {
                    background-color: #ffffff;
                }
                table.items-table tbody tr:nth-child(even) {
                    background-color: #f7fbf4;
                }
                .total-line {
                    margin: ${density.totalMargin};
                    font-size: ${density.totalFont};
                    font-weight: 800;
                    color: #065f1f;
                    text-align: right;
                }
                .payments-box {
                    display: flex;
                    justify-content: space-between;
                    align-items: flex-start;
                    gap: 14px;
                    background: #f1f8ec;
                    border: 1px solid #d5e6ca;
                    border-radius: 6px;
                    padding: ${density.payPad};
                    margin-top: 4px;
                    font-size: ${density.payFont};
                    line-height: 1.45;
                    page-break-inside: avoid;
                    break-inside: avoid;
                }
                .payments-right {
                    flex: 1.3;
                    text-align: right;
                    min-width: 0;
                }
                .payments-title {
                    font-weight: 800;
                    color: #065f1f;
                    margin-bottom: 4px;
                    font-size: ${density.payFont};
                }
                .payment-line {
                    margin: 2px 0;
                    color: #1e293b;
                }
                .pay-chip {
                    display: inline-block;
                    font-size: 8.5px;
                    font-weight: 700;
                    color: #92400e;
                    background: #fffbeb;
                    border: 1px solid #d97706;
                    border-radius: 4px;
                    padding: 0 5px;
                    margin-right: 5px;
                    vertical-align: middle;
                }
                .empty-text {
                    color: #64748b;
                    font-style: italic;
                }
                .payments-left {
                    min-width: 215px;
                    padding-right: 12px;
                    border-right: 1px solid #cde0c0;
                    text-align: right;
                }
                .summary-row {
                    display: flex;
                    justify-content: space-between;
                    align-items: center;
                    gap: 14px;
                    margin: 2px 0;
                }
                .summary-label {
                    color: #1e293b;
                    font-weight: 600;
                }
                .summary-val {
                    color: #0f172a;
                    font-weight: 700;
                    white-space: nowrap;
                }
                .summary-row-total {
                    margin-top: 4px;
                    padding-top: 3px;
                    border-top: 1px dashed #b9d4aa;
                    font-size: 11.5px;
                    font-weight: 800;
                    color: #b91c1c;
                }
                .summary-row-total .summary-label,
                .summary-row-total .summary-val {
                    color: #b91c1c;
                    font-weight: 800;
                }
                .bottom-section {
                    margin-top: auto;
                    width: 100%;
                    page-break-inside: avoid;
                    break-inside: avoid;
                }
                .signatures-row {
                    display: flex;
                    justify-content: space-between;
                    align-items: flex-start;
                    padding: 8px 46px ${density.sigPadBottom} 46px;
                    page-break-inside: avoid;
                    break-inside: avoid;
                }
                .signatures-row-inline {
                    margin-top: 14px;
                    padding: 6px 46px ${density.sigPadBottom} 46px;
                }
                .sig-box {
                    width: 180px;
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                    text-align: center;
                }
                .sig-title {
                    font-size: 12px;
                    font-weight: 800;
                    color: #0f172a;
                    line-height: 1.3;
                    margin-bottom: ${density.sigGapBelowTitle};
                }
                .sig-line {
                    width: 100%;
                    border-bottom: 1.2px dotted #94a3b8;
                    margin-bottom: 5px;
                }
                .sig-name {
                    font-size: 11px;
                    font-weight: 700;
                    color: #1e293b;
                    min-height: 15px;
                    line-height: 15px;
                }
                .footer-bar {
                    width: 100%;
                    background: #065f1f;
                    color: #ffffff;
                    padding: 9px 22px;
                    display: flex;
                    justify-content: space-between;
                    align-items: center;
                    gap: 16px;
                    font-size: 11px;
                    font-weight: 700;
                    border: none;
                }
                .footer-company {
                    white-space: nowrap;
                }
                .footer-phones {
                    display: inline-flex;
                    align-items: center;
                    gap: 7px;
                    direction: ltr;
                    font-weight: 700;
                    white-space: nowrap;
                }
                $extraCss
                @media print {
                    html, body {
                        width: 210mm;
                        height: 296.5mm;
                        margin: 0 !important;
                        padding: 0 !important;
                    }
                    .page-shell {
                        width: 210mm;
                        min-height: 296.5mm;
                    }
                }
            </style>
        </head>
        <body class="agro-unified-doc">
            <div class="page-shell">
                <div class="page-body">
                    $headerBannerHtml

                    $mainBodyHtml

                    ${if (!signaturesAtBottom) """
                    <div class="signatures-row signatures-row-inline">
                        <div class="sig-box">
                            <div class="sig-title">${escape(rightSigTitle)}</div>
                            <div class="sig-line"></div>
                            <div class="sig-name">${if (rightSigName.isNotBlank()) "<bdi dir=\"auto\">${escape(rightSigName)}</bdi>" else "&nbsp;"}</div>
                        </div>
                        <div class="sig-box">
                            <div class="sig-title">${escape(leftSigTitle)}</div>
                            <div class="sig-line"></div>
                            <div class="sig-name">${if (leftSigName.isNotBlank()) "<bdi dir=\"auto\">${escape(leftSigName)}</bdi>" else "&nbsp;"}</div>
                        </div>
                    </div>
                    """.trimIndent() else ""}
                </div>

                <div class="bottom-section">
                    ${if (signaturesAtBottom && !hideSignatures) """
                    <div class="signatures-row">
                        <div class="sig-box">
                            <div class="sig-title">${escape(rightSigTitle)}</div>
                            <div class="sig-line"></div>
                            <div class="sig-name">${if (rightSigName.isNotBlank()) "<bdi dir=\"auto\">${escape(rightSigName)}</bdi>" else "&nbsp;"}</div>
                        </div>
                        <div class="sig-box">
                            <div class="sig-title">${escape(leftSigTitle)}</div>
                            <div class="sig-line"></div>
                            <div class="sig-name">${if (leftSigName.isNotBlank()) "<bdi dir=\"auto\">${escape(leftSigName)}</bdi>" else "&nbsp;"}</div>
                        </div>
                    </div>
                    """.trimIndent() else ""}

                    <div class="footer-bar">
                        <div class="footer-company">شركة أجرو كورتكس للأسمدة والمخصبات الزراعية</div>
                        <div class="footer-phones">
                            <span>${escape(phone1)} - ${escape(phone2)}</span>
                            $ICON_PHONE_WHITE
                        </div>
                    </div>
                </div>
            </div>
        </body>
        <script>
            (function(){
                // The page is laid out twice: once here at the WebView's width and once more by
                // the print adapter at the printer's own width, which can be up to ~10% narrower.
                // So every value is fitted against the narrowest width we design for (REF), not
                // against whatever width happens to be on screen right now.
                var REF = 680;
                var SAFETY = 0.97;
                function textWidth(el) {
                    var r = document.createRange();
                    r.selectNodeContents(el);
                    var w = r.getBoundingClientRect().width;
                    if (r.detach) { r.detach(); }
                    return w;
                }
                function slotWidth(el) {
                    var cs = window.getComputedStyle(el);
                    var pw = el.parentNode ? el.parentNode.clientWidth : 0;
                    if (!pw) { return 0; }
                    var base;
                    if (cs.maxWidth && cs.maxWidth !== 'none') {
                        // a shrink-to-fit cell is bounded by its max-width, not by its current width
                        base = cs.maxWidth.indexOf('%') >= 0
                            ? parseFloat(cs.maxWidth) / 100 * pw
                            : parseFloat(cs.maxWidth);
                    } else {
                        base = el.clientWidth;
                    }
                    if (!base) { return 0; }
                    return base * Math.min(1, REF / pw);
                }
                function fitOne(el) {
                    if (!el.textContent || !el.textContent.replace(/\s+/g, '').length) { return; }
                    var base = parseFloat(el.getAttribute('data-fit-size') || '0');
                    if (!base) {
                        base = parseFloat(window.getComputedStyle(el).fontSize) || 9;
                        el.setAttribute('data-fit-size', base);
                    }
                    el.style.fontSize = base + 'px';
                    var slot = slotWidth(el);
                    if (!slot) { return; }
                    var w = textWidth(el);
                    if (w <= slot * SAFETY) { return; }
                    var fs = base * (slot * SAFETY) / w;
                    if (fs < base * 0.5) { fs = base * 0.5; }
                    el.style.fontSize = fs.toFixed(2) + 'px';
                }
                function fitAll() {
                    var els = document.querySelectorAll('.ov');
                    for (var i = 0; i < els.length; i++) { fitOne(els[i]); }
                }
                window.__agroFit = fitAll;
                fitAll();
                if (document.fonts && document.fonts.ready) { document.fonts.ready.then(fitAll); }
                window.addEventListener('resize', fitAll);
            })();
        </script>

        </html>
        """.trimIndent()
    }

    private fun buildUnifiedDocumentHtml(
        title: String,
        infoCells: List<DocInfoCell>,
        tableHeadersHtml: String,
        tableRowsHtml: String,
        rowCount: Int,
        totalLineText: String,
        middleExtraHtml: String,
        rightSigTitle: String,
        rightSigName: String,
        leftSigTitle: String,
        leftSigName: String,
        settings: UserSettings,
        extraLineCount: Int = 0,
        totalBarRightText: String = "",
        totalBarLeftText: String = "",
        topExtraHtml: String = "",
        customBodyHtml: String = "",
        extraCss: String = "",
        hideSignatures: Boolean = false
    ): String {
        val isUltraDense = rowCount > 28 || (rowCount + extraLineCount) > 34
        val isDense = !isUltraDense && (rowCount > 20 || (rowCount + extraLineCount) > 26)
        val isCompact = !isUltraDense && !isDense && (rowCount > 13 || (rowCount + extraLineCount) > 18)

        val density = ShellDensity(
            bodyTopPad = when {
                isUltraDense -> "4px"
                isDense -> "5px"
                isCompact -> "6px"
                else -> "8px"
            },
            bodySidePad = when {
                isUltraDense -> "16px"
                isDense -> "18px"
                else -> "22px"
            },
            logoHeight = when {
                isUltraDense -> "36px"
                isDense -> "40px"
                isCompact -> "44px"
                else -> "50px"
            },
            infoMargin = when {
                isUltraDense -> "5px 0 6px 0"
                isDense -> "6px 0 8px 0"
                isCompact -> "8px 0 9px 0"
                else -> "10px 0 12px 0"
            },
            infoPad = when {
                isUltraDense -> "4px 8px"
                isDense -> "5px 10px"
                else -> "7px 12px"
            },
            thPad = when {
                isUltraDense -> "3px 4px"
                isDense -> "4px 5px"
                isCompact -> "5px 6px"
                else -> "7px 8px"
            },
            tdPad = when {
                isUltraDense -> "2px 4px"
                isDense -> "3px 5px"
                isCompact -> "4px 6px"
                else -> "6px 8px"
            },
            tableFont = when {
                isUltraDense -> "9.5px"
                isDense -> "10.5px"
                isCompact -> "11px"
                else -> "12px"
            },
            tableLineHeight = when {
                isUltraDense -> "1.15"
                isDense -> "1.2"
                else -> "1.35"
            },
            totalFont = when {
                isUltraDense -> "11px"
                isDense -> "11.5px"
                isCompact -> "12.5px"
                else -> "13.5px"
            },
            totalMargin = when {
                isUltraDense -> "4px 0 5px 0"
                isDense -> "5px 0 6px 0"
                else -> "8px 0 10px 0"
            },
            payFont = when {
                isUltraDense -> "9px"
                isDense -> "9.5px"
                isCompact -> "10px"
                else -> "10.5px"
            },
            payPad = when {
                isUltraDense -> "5px 10px"
                isDense -> "6px 11px"
                else -> "9px 14px"
            },
            sigGapBelowTitle = when {
                isUltraDense -> "8px"
                isDense -> "12px"
                isCompact -> "16px"
                else -> "20px"
            },
            sigPadBottom = when {
                isUltraDense -> "6px"
                isDense -> "8px"
                else -> "12px"
            }
        )

        val hasTotalBar = totalBarRightText.isNotBlank() || totalBarLeftText.isNotBlank()
        val totalBarPad = when {
            isUltraDense -> "4px 10px"
            isDense -> "5px 10px"
            else -> "6px 12px"
        }
        val totalBarBottomMargin = when {
            isUltraDense -> "4px"
            isDense -> "5px"
            else -> "8px"
        }
        val totalBarBlock = if (hasTotalBar) {
            """
            <div class="invoice-total-bar" style="font-size: ${density.totalFont}; padding: $totalBarPad; margin-bottom: $totalBarBottomMargin;">
                <span>${escape(totalBarRightText)}</span>
                <span style="white-space: nowrap;">${escape(totalBarLeftText)}</span>
            </div>
            """.trimIndent()
        } else ""

        val totalLineBlock = if (!hasTotalBar && totalLineText.isNotBlank()) {
            """<div class="total-line">${escape(totalLineText)}</div>"""
        } else ""

        val tableWrapClass = if (hasTotalBar) "items-table-wrap has-bottom-bar" else "items-table-wrap"

        val mainBodyHtml = if (customBodyHtml.isNotBlank()) customBodyHtml else """
            $topExtraHtml
            <div class="$tableWrapClass">
                <table class="items-table">
                    <thead>
                        <tr>
                            $tableHeadersHtml
                        </tr>
                    </thead>
                    <tbody>
                        $tableRowsHtml
                    </tbody>
                </table>
            </div>
            $totalBarBlock
            $totalLineBlock
            $middleExtraHtml
        """.trimIndent()

        return buildUnifiedPageShell(
            pageTitle = title,
            pillTitle = title,
            infoCells = infoCells,
            mainBodyHtml = mainBodyHtml,
            rightSigTitle = rightSigTitle,
            rightSigName = rightSigName,
            leftSigTitle = leftSigTitle,
            leftSigName = leftSigName,
            settings = settings,

            extraCss = extraCss,
            density = density,
            hideSignatures = hideSignatures
        )
    }

    fun buildInvoiceHtml(
        invoice: Invoice,
        settings: UserSettings,
        payments: List<PaymentRecord> = emptyList(),
        products: List<ProductVariant> = emptyList(),
        effectivePaid: Double? = null,
        effectiveRemaining: Double? = null,
        allocatedAccountParts: List<Triple<String, Double, String>>? = null,
        customerOpeningBalance: Double = 0.0,
        returns: List<SalesReturn> = emptyList()
    ): String {
        val itemsRows = invoice.items.mapIndexed { idx, item ->
            val display = formatInvoiceItemDisplay(item, products)
            """
            <tr>
                <td style="text-align: center;">${idx + 1}</td>
                <td style="text-align: right; font-weight: 700;"><bdi dir="rtl">${escape(display.nameOnly)}</bdi></td>
                <td style="text-align: center;"><bdi dir="rtl">${escape(display.sizePartOnly)}</bdi></td>
                <td style="text-align: center; font-weight: 600;">${AgroFormatter.formatQuantity(item.quantity)}</td>
                <td style="text-align: center;">${AgroFormatter.formatMoney(item.unitPrice)}</td>
                <td style="text-align: center; font-weight: 700;">${AgroFormatter.formatMoney(item.lineTotal)}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val currency = if (settings.currencyLabel.isNotBlank()) settings.currencyLabel else "جنيه"

        // Build payments section for THIS invoice
        val nonVoidedPayments = payments.filter {
            it.invoiceId.isNotBlank() && it.invoiceId == invoice.id && !it.isVoided()
        }
        val invoiceReturns = returns.filter {
            it.invoiceId.isBlank() || it.invoiceId == invoice.id
        }
        val returnsTotal = AgroFormatter.roundTo2(invoiceReturns.sumOf { it.total })

        val paidOnInvoice = AgroFormatter.roundTo2(nonVoidedPayments.sumOf { it.amount })
        val paidOnAccount = if (allocatedAccountParts != null) {
            AgroFormatter.roundTo2(allocatedAccountParts.sumOf { it.second })
        } else if (effectivePaid != null) {
            AgroFormatter.roundTo2(Math.max(0.0, effectivePaid - paidOnInvoice))
        } else {
            0.0
        }

        val totalPaidOnInvoice = AgroFormatter.roundTo2(paidOnInvoice + paidOnAccount)
        val remainingFromInvoice = AgroFormatter.roundTo2(invoice.total - totalPaidOnInvoice - returnsTotal)
        val hasOpeningBalance = customerOpeningBalance > 0.0
        val remainingFromOpening = if (hasOpeningBalance) {
            AgroFormatter.roundTo2(customerOpeningBalance)
        } else {
            0.0
        }
        val totalRemaining = if (hasOpeningBalance) {
            AgroFormatter.roundTo2(remainingFromInvoice + remainingFromOpening)
        } else {
            remainingFromInvoice
        }

        val combinedLines = mutableListOf<Pair<Long, String>>()
        for (p in nonVoidedPayments) {
            val rawDate = p.effectiveDate().ifBlank { invoice.date }
            val dateStr = toWesternDigits(rawDate)
            val amountStr = AgroFormatter.formatMoney(p.amount)
            val sortMs = AgroBusinessLogic.parseDateToMillis(rawDate)
            combinedLines.add(
                sortMs to """<div class="payment-line">دفعة بتاريخ $dateStr بمبلغ $amountStr $currency <span class="pay-chip">على الفاتورة</span></div>"""
            )
        }
        if (allocatedAccountParts != null) {
            for ((partDate, partAmount, _) in allocatedAccountParts) {
                val rawDate = partDate.ifBlank { invoice.date }
                val dateStr = toWesternDigits(rawDate)
                val amountStr = AgroFormatter.formatMoney(partAmount)
                val sortMs = AgroBusinessLogic.parseDateToMillis(rawDate)
                combinedLines.add(
                    sortMs to """<div class="payment-line">دفعة بتاريخ $dateStr بمبلغ $amountStr $currency <span class="pay-chip">على الحساب</span></div>"""
                )
            }
        } else if (paidOnAccount > 0.01) {
            val sortMs = AgroBusinessLogic.parseDateToMillis(invoice.date)
            combinedLines.add(
                sortMs to """<div class="payment-line">دفعات موزعة على هذه الفاتورة: ${AgroFormatter.formatMoney(paidOnAccount)} $currency <span class="pay-chip">على الحساب</span></div>"""
            )
        }
        for (ret in invoiceReturns) {
            val rawDate = ret.date.ifBlank { invoice.date }
            val dateStr = toWesternDigits(rawDate)
            val amountStr = AgroFormatter.formatMoney(ret.total)
            val sortMs = AgroBusinessLogic.parseDateToMillis(rawDate)
            combinedLines.add(
                sortMs to """<div class="payment-line">مرتجع بتاريخ $dateStr بمبلغ $amountStr $currency <span class="pay-chip">مرتجع</span></div>"""
            )
        }
        val paymentLinesHtml = if (combinedLines.isEmpty()) {
            """<div class="payment-line empty-text">لا توجد دفعات مسجلة على هذه الفاتورة.</div>"""
        } else {
            combinedLines.sortedBy { it.first }.joinToString("\n") { it.second }
        }

        val openingSummaryRowHtml = if (hasOpeningBalance) {
            """
            <div class="summary-row">
                <span class="summary-label">المديونية السابقة</span>
                <span class="summary-val">${AgroFormatter.formatMoney(remainingFromOpening)} $currency</span>
            </div>
            """.trimIndent()
        } else ""

        val paymentsSectionHtml = """
            <div class="payments-box">
                <div class="payments-right">
                    <div class="payments-title">سجل مدفوعات الفاتورة</div>
                    $paymentLinesHtml
                </div>
                <div class="payments-left">
                    <div class="summary-row">
                        <span class="summary-label">المدفوع على الفاتورة</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(totalPaidOnInvoice)} $currency</span>
                    </div>
                    <div class="summary-row">
                        <span class="summary-label">المرتجعات</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(returnsTotal)} $currency</span>
                    </div>
                    <div class="summary-row">
                        <span class="summary-label">المتبقي من الفاتورة</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(remainingFromInvoice)} $currency</span>
                    </div>
                    $openingSummaryRowHtml
                    <div class="summary-row summary-row-total">
                        <span class="summary-label">المتبقي الكلي</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(totalRemaining)} $currency</span>
                    </div>
                </div>
            </div>
        """.trimIndent()

        // Previous debt, invoice amount and what the customer owes now, as one full-width bar
        // above the items table, styled like the إجمالي العملية bar.
        val previousDebtBarHtml = """
            <div class="invoice-total-bar invoice-debt-bar" style="font-size: 12.5px; padding: 6px 12px;">
                <span>مديونية سابقة</span>
                <span style="white-space: nowrap;">${AgroFormatter.formatMoney(remainingFromOpening)} $currency</span>
                <span>المتبقي من الفاتورة</span>
                <span style="white-space: nowrap;">${AgroFormatter.formatMoney(remainingFromInvoice)} $currency</span>
                <span>الإجمالي المستحق</span>
                <span style="white-space: nowrap;">${AgroFormatter.formatMoney(totalRemaining)} $currency</span>
            </div>
        """.trimIndent()

        val infoCells = listOf(
            DocInfoCell(ICON_USER_GREEN, "اسم العميل", invoice.customerSnapshot.name.ifBlank { "—" }),
            DocInfoCell(ICON_PHONE_GREEN, "رقم التليفون", toWesternDigits(invoice.customerSnapshot.phone).ifBlank { "—" }),
            DocInfoCell(ICON_HASH_GREEN, "رقم الفاتورة", toWesternDigits(invoice.internalNumber.ifBlank { invoice.id }).ifBlank { "—" }),
            DocInfoCell(ICON_CALENDAR_GREEN, "التاريخ", toWesternDigits(invoice.date).ifBlank { "—" }),
            // feeds the third value in the invoice header bar (عدد الأصناف)
            DocInfoCell(ICON_LIST_GREEN, "عدد الأصناف", invoice.items.size.toString())
        )

        val headersHtml = """
            <th style="width: 6%;">م</th>
            <th style="width: 38%;">الصنف</th>
            <th style="width: 15%;">الوحدة</th>
            <th style="width: 11%;">الكمية</th>
            <th style="width: 14%;">سعر الوحدة</th>
            <th style="width: 16%;">إجمالي القيمة</th>
        """.trimIndent()

        return buildUnifiedDocumentHtml(
            title = "فاتورة مبيعات",
            infoCells = infoCells,
            tableHeadersHtml = headersHtml,
            tableRowsHtml = itemsRows,
            rowCount = invoice.items.size,
            totalLineText = "",
            middleExtraHtml = paymentsSectionHtml,
            rightSigTitle = "توقيع المسؤول",
            rightSigName = "",
            leftSigTitle = "توقيع العميل",
            leftSigName = "",
            settings = settings,
            extraLineCount = combinedLines.size,
            totalBarRightText = "إجمالي العملية",
            totalBarLeftText = "${AgroFormatter.formatMoney(invoice.total)} $currency",
            topExtraHtml = previousDebtBarHtml
        )
    }

    fun buildMergedInvoicesHtml(
        invoices: List<Invoice>,
        settings: UserSettings,
        payments: List<PaymentRecord> = emptyList(),
        products: List<ProductVariant> = emptyList(),
        customerOpeningBalance: Double = 0.0,
        allocatedAccountParts: List<Triple<String, Double, String>>? = null,
        returns: List<SalesReturn> = emptyList()
    ): String {
        val currency = if (settings.currencyLabel.isNotBlank()) settings.currencyLabel else "جنيه"

        val firstInv = invoices.firstOrNull() ?: Invoice()
        val todayStr = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())
        val mergedNumbers = invoices.joinToString(", ") { it.internalNumber.ifBlank { it.id } }

        class MergedItemAcc(
            val nameOnly: String,
            val sizePartOnly: String,
            var quantity: Double = 0.0,
            var lineTotal: Double = 0.0,
            val unitPrices: MutableSet<Double> = mutableSetOf()
        )
        val mergedItemsMap = LinkedHashMap<Pair<String, String>, MergedItemAcc>()
        for (inv in invoices) {
            for (item in inv.items) {
                val display = formatInvoiceItemDisplay(item, products)
                val key = Pair(display.nameOnly.trim(), display.sizePartOnly.trim())
                val acc = mergedItemsMap.getOrPut(key) {
                    MergedItemAcc(display.nameOnly, display.sizePartOnly)
                }
                acc.quantity += item.quantity
                acc.lineTotal += item.lineTotal
                acc.unitPrices.add(AgroFormatter.roundTo2(item.unitPrice))
            }
        }

        val mergedList = mergedItemsMap.values.toList()
        val itemsRows = mergedList.mapIndexed { idx, acc ->
            val unitPriceStr = if (acc.unitPrices.size == 1) {
                AgroFormatter.formatMoney(acc.unitPrices.first())
            } else {
                "-"
            }
            """
            <tr>
                <td style="text-align: center;">${idx + 1}</td>
                <td style="text-align: right; font-weight: 700;"><bdi dir="rtl">${escape(acc.nameOnly)}</bdi></td>
                <td style="text-align: center;"><bdi dir="rtl">${escape(acc.sizePartOnly)}</bdi></td>
                <td style="text-align: center; font-weight: 600;">${AgroFormatter.formatQuantity(acc.quantity)}</td>
                <td style="text-align: center;">$unitPriceStr</td>
                <td style="text-align: center; font-weight: 700;">${AgroFormatter.formatMoney(AgroFormatter.roundTo2(acc.lineTotal))}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val mergedTotal = AgroFormatter.roundTo2(invoices.sumOf { it.total })
        val mergedInvoiceIds = invoices.map { it.id }.filter { it.isNotBlank() }.toSet()
        val nonVoidedPayments = payments.filter {
            it.invoiceId.isNotBlank() && it.invoiceId in mergedInvoiceIds && !it.isVoided()
        }
        val mergedReturns = returns.filter {
            it.invoiceId.isNotBlank() && it.invoiceId in mergedInvoiceIds
        }
        val returnsTotal = AgroFormatter.roundTo2(mergedReturns.sumOf { it.total })

        val paidOnInvoice = AgroFormatter.roundTo2(nonVoidedPayments.sumOf { it.amount })
        val paidOnAccount = AgroFormatter.roundTo2(allocatedAccountParts.orEmpty().sumOf { it.second })
        val totalPaidOnInvoice = AgroFormatter.roundTo2(paidOnInvoice + paidOnAccount)

        val remainingFromInvoice = AgroFormatter.roundTo2(mergedTotal - totalPaidOnInvoice - returnsTotal)
        val hasOpeningBalance = customerOpeningBalance > 0.0
        val remainingFromOpening = if (hasOpeningBalance) {
            AgroFormatter.roundTo2(customerOpeningBalance)
        } else {
            0.0
        }
        val totalRemaining = if (hasOpeningBalance) {
            AgroFormatter.roundTo2(remainingFromInvoice + remainingFromOpening)
        } else {
            remainingFromInvoice
        }

        val combinedLines = mutableListOf<Pair<Long, String>>()
        for (p in nonVoidedPayments) {
            val rawDate = p.effectiveDate().ifBlank { todayStr }
            val dateStr = toWesternDigits(rawDate)
            val amountStr = AgroFormatter.formatMoney(p.amount)
            val sortMs = AgroBusinessLogic.parseDateToMillis(rawDate)
            combinedLines.add(
                sortMs to """<div class="payment-line">دفعة بتاريخ $dateStr بمبلغ $amountStr $currency <span class="pay-chip">على الفاتورة</span></div>"""
            )
        }
        for ((partDate, partAmount, _) in allocatedAccountParts.orEmpty()) {
            val rawDate = partDate.ifBlank { todayStr }
            val dateStr = toWesternDigits(rawDate)
            val amountStr = AgroFormatter.formatMoney(partAmount)
            val sortMs = AgroBusinessLogic.parseDateToMillis(rawDate)
            combinedLines.add(
                sortMs to """<div class="payment-line">دفعة بتاريخ $dateStr بمبلغ $amountStr $currency <span class="pay-chip">على الحساب</span></div>"""
            )
        }
        for (ret in mergedReturns) {
            val rawDate = ret.date.ifBlank { todayStr }
            val dateStr = toWesternDigits(rawDate)
            val amountStr = AgroFormatter.formatMoney(ret.total)
            val sortMs = AgroBusinessLogic.parseDateToMillis(rawDate)
            combinedLines.add(
                sortMs to """<div class="payment-line">مرتجع بتاريخ $dateStr بمبلغ $amountStr $currency <span class="pay-chip">مرتجع</span></div>"""
            )
        }
        val paymentLinesHtml = if (combinedLines.isEmpty()) {
            """<div class="payment-line empty-text">لا توجد دفعات مسجلة على هذه الفاتورة.</div>"""
        } else {
            combinedLines.sortedBy { it.first }.joinToString("\n") { it.second }
        }

        val openingSummaryRowHtml = if (hasOpeningBalance) {
            """
            <div class="summary-row">
                <span class="summary-label">المديونية السابقة</span>
                <span class="summary-val">${AgroFormatter.formatMoney(remainingFromOpening)} $currency</span>
            </div>
            """.trimIndent()
        } else ""

        val paymentsSectionHtml = """
            <div class="payments-box">
                <div class="payments-right">
                    <div class="payments-title">سجل مدفوعات الفاتورة</div>
                    $paymentLinesHtml
                </div>
                <div class="payments-left">
                    <div class="summary-row">
                        <span class="summary-label">المدفوع على الفاتورة</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(totalPaidOnInvoice)} $currency</span>
                    </div>
                    <div class="summary-row">
                        <span class="summary-label">المرتجعات</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(returnsTotal)} $currency</span>
                    </div>
                    <div class="summary-row">
                        <span class="summary-label">المتبقي من الفاتورة</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(remainingFromInvoice)} $currency</span>
                    </div>
                    $openingSummaryRowHtml
                    <div class="summary-row summary-row-total">
                        <span class="summary-label">المتبقي الكلي</span>
                        <span class="summary-val">${AgroFormatter.formatMoney(totalRemaining)} $currency</span>
                    </div>
                </div>
            </div>
        """.trimIndent()

        val infoCells = listOf(
            DocInfoCell(ICON_USER_GREEN, "اسم العميل", firstInv.customerSnapshot.name.ifBlank { "—" }),
            DocInfoCell(ICON_PHONE_GREEN, "رقم التليفون", toWesternDigits(firstInv.customerSnapshot.phone).ifBlank { "—" }),
            DocInfoCell(ICON_HASH_GREEN, "رقم الفاتورة", toWesternDigits(mergedNumbers).ifBlank { "—" }),
            DocInfoCell(ICON_CALENDAR_GREEN, "التاريخ", toWesternDigits(todayStr).ifBlank { "—" })
        )

        val headersHtml = """
            <th style="width: 6%;">م</th>
            <th style="width: 38%;">الصنف</th>
            <th style="width: 15%;">الوحدة</th>
            <th style="width: 11%;">الكمية</th>
            <th style="width: 14%;">سعر الوحدة</th>
            <th style="width: 16%;">إجمالي القيمة</th>
        """.trimIndent()

        return buildUnifiedDocumentHtml(
            title = "فاتورة مبيعات",
            infoCells = infoCells,
            tableHeadersHtml = headersHtml,
            tableRowsHtml = itemsRows,
            rowCount = mergedList.size,
            totalLineText = "",
            middleExtraHtml = paymentsSectionHtml,
            rightSigTitle = "توقيع المسؤول",
            rightSigName = "",
            leftSigTitle = "توقيع العميل",
            leftSigName = "",
            settings = settings,
            extraLineCount = combinedLines.size,
            totalBarRightText = "إجمالي العملية",
            totalBarLeftText = "${AgroFormatter.formatMoney(mergedTotal)} $currency"
        )
    }

    /**
     * Builds incoming compound voucher HTML using the shared A4 print shell.
     * Table columns: م | الصنف | الوحدة | الكمية | ملاحظات الصنف.
     */
    fun buildIncomingVoucherHtml(
        voucher: IncomingVoucher,
        settings: UserSettings,
        products: List<ProductVariant> = emptyList()
    ): String {
        var metaResp = ""
        var metaRecv = ""
        val metaMatch = Regex("""\[META_SIG:(.*?)\]""").find(voucher.notes)
        if (metaMatch != null) {
            for (part in metaMatch.groupValues[1].split("|")) {
                if (part.startsWith("RESP=")) metaResp = part.substring(5).trim()
                if (part.startsWith("RECV=")) metaRecv = part.substring(5).trim()
            }
        }
        val effectiveResponsible = stripInternalMeta(voucher.responsibleName.ifBlank { metaResp })
        val effectiveReceiver = stripInternalMeta(voucher.receiverName.ifBlank { metaRecv })
        val deliveryOfficer = effectiveResponsible.ifBlank { effectiveReceiver }.ifBlank { "—" }

        // The split needs a type per line, and the line itself does not carry one: the product's
        // category decides, and when the product is missing or unclassified the voucher's own
        // classification stands in, so a pesticides voucher still lands in the pesticides table.
        val voucherKind = when (voucher.classification.trim().lowercase()) {
            "fertilizer" -> "fert"
            "spray", "insecticide", "fungicide", "herbicide" -> "spray"
            else -> ""
        }
        val kindOrder = listOf("fert", "spray")
        val kindTitles = mapOf("fert" to "أسمدة", "spray" to "مبيدات")
        val kindSubs = mapOf(
            "fert" to "إجمالي الكمية الواردة للأسمدة",
            "spray" to "إجمالي الكمية الواردة للمبيدات"
        )
        val rowsByKind = kindOrder.associateWith { mutableListOf<String>() }.toMutableMap()
        val qtyByKind = kindOrder.associateWith { 0.0 }.toMutableMap()
        val flatRows = mutableListOf<String>()

        voucher.lines.forEachIndexed { idx, item ->
            val matchedProd = products.find { it.id.isNotBlank() && it.id == item.productId }
            val baseName = if (matchedProd != null && matchedProd.baseName.isNotBlank()) {
                matchedProd.effectiveBaseName()
            } else if (item.baseName.isNotBlank()) {
                item.baseName
            } else {
                stripTrailingSize(item.productName)
            }
            val nameOnly = AgroFormatter.formatBaseName(baseName.ifBlank { item.productName })

            val sizePartOnly = if (matchedProd != null && matchedProd.sizeValue > 0.0 && matchedProd.sizeUnit.isNotBlank()) {
                AgroFormatter.displaySizePart(matchedProd.sizeValue, matchedProd.sizeUnit)
            } else if (item.sizeValue > 0.0 && item.sizeUnit.isNotBlank()) {
                AgroFormatter.displaySizePart(item.sizeValue, item.sizeUnit)
            } else if (item.sizeUnit.isNotBlank()) {
                val cleanSize = item.sizeUnit
                    .replace("\u2067", "")
                    .replace("\u2068", "")
                    .replace("\u2069", "")
                    .trim()
                val sizeMatch = Regex("""^([\d.]+)\s*(.*)$""").find(cleanSize)
                val num = sizeMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
                val unit = sizeMatch?.groupValues?.getOrNull(2)?.trim() ?: ""
                if (num != null && num > 0.0 && unit.isNotBlank()) {
                    AgroFormatter.displaySizePart(num, unit)
                } else {
                    cleanSize
                }
            } else {
                "—"
            }

            val qtyStr = toWesternDigits(AgroFormatter.formatQuantity(item.quantity))
            val cleanItemNote = stripInternalMeta(item.notes).ifBlank { "—" }

            flatRows.add("""
            <tr>
                <td style="text-align: center;">${idx + 1}</td>
                <td style="text-align: right; font-weight: 700;"><bdi dir="rtl">${escape(nameOnly)}</bdi></td>
                <td style="text-align: center;"><bdi dir="rtl">${escape(sizePartOnly)}</bdi></td>
                <td style="text-align: center; font-weight: 600;">$qtyStr عبوة</td>
                <td style="text-align: center;"><bdi dir="auto">${escape(cleanItemNote)}</bdi></td>
            </tr>
            """.trimIndent())

            // Every line has to land in one of the two tables the office prints. The product
            // category decides, then the voucher classification, and a line carrying neither
            // falls to أسمدة rather than opening a third table.
            // التصنيف الجديد (mainCategory) هو المرجع للمربع، والقديم بيتحول عنه تلقائيًا،
            // وتصنيف الإذن بيبقى الاحتياطي لما الصنف نفسه مش متصنف.
            val kind = when (matchedProd?.effectiveMainCategory()) {
                "fertilizer" -> "fert"
                "pesticide" -> "spray"
                else -> voucherKind.ifBlank { "fert" }
            }
            val bucket = rowsByKind.getValue(kind)
            val rowNo = bucket.size + 1
            bucket.add("""
            <tr>
                <td style="text-align: center;">$rowNo</td>
                <td class="vname"><bdi dir="rtl">${escape(nameOnly)}</bdi></td>
                <td style="text-align: center;"><bdi dir="rtl">${escape(sizePartOnly)}</bdi></td>
                <td style="text-align: center;">$qtyStr عبوة</td>
            </tr>
            """.trimIndent())
            qtyByKind[kind] = qtyByKind.getValue(kind) + item.quantity
        }

        val itemsRows = flatRows.joinToString("\n")

        val totalQty = voucher.lines.sumOf { it.quantity }
        val totalLineText = "إجمالي الكمية الواردة: ${toWesternDigits(AgroFormatter.formatQuantity(totalQty))} عبوة"

        // المصدر is one field in the form ("المصدر / جهة التوريد"). When it holds a place
        // ("من المصنع", "من المخزن") it belongs in the المصدر slot; when it holds a supplier
        // name it belongs in اسم المورد. Nothing is invented, so the other slot stays "—".
        val sourceText = stripInternalMeta(voucher.source).trim().ifBlank { "من المصنع" }
        val sourceIsPlace = sourceText.startsWith("من ")
        val supplierName = if (sourceIsPlace) "—" else sourceText
        val sourcePlace = if (sourceIsPlace) sourceText else "—"

        val infoCells = listOf(
            DocInfoCell(ICON_HASH_GREEN, "رقم الوارد", toWesternDigits(voucher.internalNumber.ifBlank { voucher.number }).ifBlank { "—" }),
            DocInfoCell(ICON_CALENDAR_GREEN, "التاريخ", toWesternDigits(voucher.date).ifBlank { "—" }),
            DocInfoCell(ICON_USER_GREEN, "المستلم", effectiveReceiver.ifBlank { "—" }),
            DocInfoCell(ICON_SUPPLIER_GREEN, "اسم المورد", effectiveResponsible.ifBlank { supplierName }),
            DocInfoCell(ICON_LOCATION_GREEN, "المصدر", sourceText)
        )

        val headersHtml = """
            <th style="width: 6%;">م</th>
            <th style="width: 34%;">الصنف</th>
            <th style="width: 16%;">حجم العبوة</th>
            <th style="width: 16%;">الكمية</th>
            <th style="width: 28%;">ملاحظات الصنف</th>
        """.trimIndent()

        fun kindTable(kind: String, full: Boolean = false): String {
            val rows = rowsByKind.getValue(kind)
            val subTotal = toWesternDigits(AgroFormatter.formatQuantity(qtyByKind.getValue(kind)))
            val count = toWesternDigits(rows.size.toString())
            return """
            <div class="vgrp${if (full) " full" else ""}">
                <div class="vgrp-h"><span>${kindTitles.getValue(kind)}</span><span class="vn">$count أصناف</span></div>
                <table class="vtable">
                    <thead>
                        <tr>
                            <th style="width: 9%;">م</th>
                            <th style="width: 45%;">الصنف</th>
                            <th style="width: 22%;">حجم العبوة</th>
                            <th style="width: 24%;">الكمية</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${rows.joinToString("\n")}
                    </tbody>
                </table>
                <div class="vsub">${kindSubs.getValue(kind)}: $subTotal عبوة</div>
            </div>
            """.trimIndent()
        }

        // Two tables side by side when the voucher holds both kinds, one full width when it
        // holds only one. Anything unclassified gets its own full-width table underneath, and
        // a voucher whose products are all unclassified keeps the single original table.
        val fertRows = rowsByKind.getValue("fert")
        val sprayRows = rowsByKind.getValue("spray")
        val onlyOneKind = fertRows.isEmpty() || sprayRows.isEmpty()
        val splitBodyHtml = if (fertRows.isEmpty() && sprayRows.isEmpty()) "" else buildString {
            append("<div class=\"vcols\">\n")
            if (fertRows.isNotEmpty()) append(kindTable("fert", onlyOneKind))
            if (sprayRows.isNotEmpty()) append(kindTable("spray", onlyOneKind))
            append("\n</div>\n")
            append("<div class=\"vtotal\">$totalLineText</div>")
        }

        val splitCss = """
            .vcols { display: table; width: 100%; table-layout: fixed; border-spacing: 10px 0; }
            .vgrp { display: table-cell; width: 50%; vertical-align: top; }
            .vgrp.full { width: 100%; }
            .vgrp-h { background: #065f1f; color: #ffffff; font-weight: 800; font-size: 10.5px; padding: 5px 9px; border-radius: 6px 6px 0 0; display: flex; justify-content: space-between; align-items: center; }
            .vgrp-h .vn { font-weight: 700; font-size: 8.5px; opacity: 0.92; }
            .vtable { width: 100%; border-collapse: collapse; font-size: 9.6px; border: 1px solid #d5e3d0; border-top: none; }
            .vtable th { background: #0b7a2b; color: #ffffff; font-weight: 700; padding: 4px 2px; text-align: center; font-size: 9px; }
            .vtable td { padding: 5px 3px; border-top: 1px solid #dde8d8; text-align: center; font-weight: 700; }
            .vtable td.vname { text-align: right; font-weight: 800; }
            .vsub { margin: 6px 2px 0; font-size: 10px; font-weight: 800; color: #065f1f; text-align: right; background: #f2fbee; border: 1px solid #dcebd5; border-top: none; border-radius: 0 0 6px 6px; padding: 4px 8px; }
            .vtotal { margin: 9px 2px 0; padding-top: 7px; border-top: 2px solid #065f1f; font-size: 11px; font-weight: 800; color: #065f1f; text-align: right; }
        """.trimIndent()

        return buildUnifiedDocumentHtml(
            title = "فاتورة وارد",
            infoCells = infoCells,
            tableHeadersHtml = headersHtml,
            tableRowsHtml = itemsRows,
            rowCount = voucher.lines.size,
            totalLineText = if (splitBodyHtml.isBlank()) totalLineText else "",
            middleExtraHtml = "",
            rightSigTitle = "توقيع المسؤول",
            rightSigName = effectiveResponsible,
            leftSigTitle = "توقيع المستلم",
            leftSigName = effectiveReceiver,
            settings = settings,
            hideSignatures = true,
            customBodyHtml = splitBodyHtml,
            extraCss = splitCss
        )
    }

    fun buildVisitsReportHtml(
        visits: List<Visit>,
        dayLabel: String,
        settings: UserSettings
    ): String {
        val phone1 = settings.phone1.ifBlank { "01200033651" }
        val phone2 = settings.phone2.ifBlank { "01287755471" }

        val sortedVisits = visits.sortedWith(
            compareBy<Visit>({ it.visitTime }, { it.createdAt?.seconds ?: 0L })
        )
        val totalCount = sortedVisits.size
        val newCount = sortedVisits.count { it.firstVisit }
        val existingCount = sortedVisits.count { !it.firstVisit }

        val currentCount = sortedVisits.count { it.category == "current" }
        val targetCount = sortedVisits.count { it.category == "target" }
        val notTargetCount = sortedVisits.count { it.category == "not_target" }
        val notPossibleCount = sortedVisits.count { it.category == "not_possible" }

        val rowsHtml = sortedVisits.mapIndexed { idx, v ->
            val visitTypeLabel = if (v.firstVisit) "جديد" else "قديم"
            val phoneStr = toWesternDigits(v.phone.trim()).ifBlank { "-" }
            val areaStr = v.area.trim().ifBlank { "-" }
            val catStr = visitCategoryLabel(v.category)
            val notesStr = v.notes.trim().ifBlank { "-" }
            val locCellHtml = if (v.latitude != null && v.longitude != null) {
                val latStr = toWesternDigits(String.format(Locale.US, "%.5f", v.latitude))
                val lngStr = toWesternDigits(String.format(Locale.US, "%.5f", v.longitude))
                """
                <div><a href="https://www.google.com/maps?q=$latStr,$lngStr" style="color:#1565c0;text-decoration:none;font-weight:700;">فتح الموقع</a></div>
                <div style="font-size:8.5px;color:#64748b;direction:ltr;margin-top:2px;">$latStr, $lngStr</div>
                """.trimIndent()
            } else {
                "-"
            }

            """
            <tr>
                <td style="text-align: center;">${idx + 1}</td>
                <td style="font-weight: 600;"><bdi dir="rtl">${escape(toWesternDigits(v.customerName.ifBlank { "-" }))}</bdi></td>
                <td style="text-align: center;">${escape(visitTypeLabel)}</td>
                <td style="text-align: center; direction: ltr;">${escape(phoneStr)}</td>
                <td><bdi dir="rtl">${escape(toWesternDigits(areaStr))}</bdi></td>
                <td style="text-align: center;">${escape(catStr)}</td>
                <td><bdi dir="rtl">${escape(toWesternDigits(notesStr))}</bdi></td>
                <td style="text-align: center;">$locCellHtml</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        return """
        <!DOCTYPE html>
        <html dir="rtl" lang="ar">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>كشف زيارات</title>
            <style>
                @page {
                    size: A4 portrait;
                    margin: 8mm 10mm;
                }
                * {
                    box-sizing: border-box;
                }
                body {
                    font-family: 'Cairo', 'Segoe UI', Tahoma, Arial, sans-serif;
                    margin: 0;
                    padding: 4px;
                    color: #0f172a;
                    direction: rtl;
                    text-align: right;
                    background: #ffffff;
                    font-size: 12.5px;
                }
                .header-row {
                    display: flex;
                    justify-content: space-between;
                    align-items: center;
                    border-bottom: 2px solid #14532d;
                    padding-bottom: 6px;
                    margin-bottom: 8px;
                }
                .company-block {
                    display: flex;
                    align-items: center;
                    gap: 8px;
                    text-align: right;
                }
                .company-text h1 {
                    margin: 0;
                    font-size: 16px;
                    color: #14532d;
                    font-weight: 800;
                    line-height: 1.2;
                }
                .company-text h2 {
                    margin: 1px 0 0 0;
                    font-size: 10px;
                    color: #15803d;
                    letter-spacing: 1.5px;
                    font-family: sans-serif;
                    font-weight: 700;
                }
                .company-text p.tagline {
                    margin: 1px 0 0 0;
                    font-size: 10px;
                    color: #475569;
                    font-weight: 600;
                }
                .company-text .phones {
                    margin-top: 2px;
                    font-size: 10px;
                    color: #1e293b;
                    font-weight: bold;
                    direction: ltr;
                }
                .title-block {
                    text-align: left;
                }
                .voucher-title {
                    font-size: 19px;
                    font-weight: 800;
                    color: #14532d;
                    border: 1.5px solid #14532d;
                    padding: 4px 14px;
                    border-radius: 6px;
                    background: #f0fdf4;
                    display: inline-block;
                    letter-spacing: 0.5px;
                }
                .info-bar {
                    display: flex;
                    flex-wrap: wrap;
                    justify-content: space-between;
                    align-items: center;
                    background: #f8fafc;
                    border: 1px solid #cbd5e1;
                    border-radius: 5px;
                    padding: 5px 10px;
                    margin-bottom: 8px;
                    font-size: 12px;
                    gap: 6px;
                }
                .info-item {
                    display: inline-block;
                }
                table {
                    width: 100%;
                    border-collapse: collapse;
                    margin-bottom: 6px;
                    font-size: 12px;
                }
                thead {
                    display: table-header-group;
                }
                tr {
                    page-break-inside: avoid;
                    break-inside: avoid;
                }
                th, td {
                    border: 1px solid #64748b;
                    padding: 7px 6px;
                    vertical-align: middle;
                }
                th {
                    background-color: #f1f5f9;
                    color: #14532d;
                    font-weight: 700;
                    font-size: 12px;
                    text-align: center;
                }
                .summary-line {
                    margin-top: 6px;
                    font-size: 11px;
                    font-weight: 700;
                    color: #14532d;
                    background: #f8fafc;
                    padding: 5px 10px;
                    border-radius: 5px;
                    border: 1px solid #cbd5e1;
                    direction: rtl;
                }
                @media print {
                    body {
                        padding: 0;
                    }
                    th {
                        background-color: #f1f5f9 !important;
                        -webkit-print-color-adjust: exact;
                        print-color-adjust: exact;
                    }
                    .info-bar, .summary-line {
                        background: #f8fafc !important;
                        -webkit-print-color-adjust: exact;
                        print-color-adjust: exact;
                    }
                    .voucher-title {
                        background: #f0fdf4 !important;
                        -webkit-print-color-adjust: exact;
                        print-color-adjust: exact;
                    }
                }
            </style>
        </head>
        <body>
            <div class="header-row">
                <div class="company-block">
                    <img src="${AgroPrintLogos.LOGO_RIGHT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                    <div class="company-text">
                        <h1>أجرو كورتكس</h1>
                        <h2>AGRO CORTEX</h2>
                        <p class="tagline">الأسمدة والمخصبات الزراعية</p>
                        <div class="phones">هاتف: ${escape(toWesternDigits(phone1))} &bull; ${escape(toWesternDigits(phone2))}</div>
                    </div>
                </div>
                <div class="title-block">
                    <div class="voucher-title">كشف زيارات</div>
                </div>
                <div>
                    <img src="${AgroPrintLogos.LOGO_LEFT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                </div>
            </div>

            <div class="info-bar">
                <div class="info-item"><strong>اليوم:</strong> ${escape(toWesternDigits(dayLabel))}</div>
                <div class="info-item"><strong>عدد الزيارات:</strong> $totalCount</div>
                <div class="info-item"><strong>جديد:</strong> $newCount - <strong>قديم:</strong> $existingCount</div>
            </div>

            <table>
                <thead>
                    <tr>
                        <th style="width: 4%;">م</th>
                        <th style="width: 15%;">العميل</th>
                        <th style="width: 7%;">النوع</th>
                        <th style="width: 12%;">الهاتف</th>
                        <th style="width: 12%;">المنطقة</th>
                        <th style="width: 12%;">التصنيف</th>
                        <th style="width: 24%;">ملاحظات</th>
                        <th style="width: 14%;">الموقع</th>
                    </tr>
                </thead>
                <tbody>
                    $rowsHtml
                </tbody>
            </table>

            <div class="summary-line">
                عميل حالي: $currentCount - مستهدف: $targetCount - غير مستهدف: $notTargetCount - لا يمكن التعامل: $notPossibleCount
            </div>
        </body>
        </html>
        """.trimIndent()
    }

    /**
     * Builds the outgoing voucher (فاتورة صادر) HTML with its own dedicated header:
     * company block, invoice number, date, officer, destination, and a
     * م | الصنف | حجم العبوة | الكمية | ملاحظة table.
     */
    fun buildOutgoingVoucherHtml(
        voucher: OutgoingVoucher,
        settings: UserSettings,
        products: List<ProductVariant> = emptyList()
    ): String {
        val currency = if (settings.currencyLabel.isNotBlank()) settings.currencyLabel else "جنيه"
        val phone1 = toWesternDigits(settings.phone1.ifBlank { "01200033651" })
        val phone2 = toWesternDigits(settings.phone2.ifBlank { "01287755471" })

        // The line does not carry a type, so the linked product's category decides it. When the
        // product is missing the voucher's own category label stands in, and anything still
        // unknown gets its own "أصناف أخرى" table so no line is hidden.
        val voucherKindLabel = voucher.categoryLabelAr()
        val voucherKind = when {
            voucherKindLabel.contains("مبيد") -> "spray"
            voucherKindLabel.contains("سماد") || voucherKindLabel.contains("أسمدة") -> "fert"
            else -> ""
        }
        val kindOrder = listOf("fert", "spray", "other")
        val kindTitles = mapOf("fert" to "صادر أسمدة", "spray" to "صادر مبيدات")
        val kindSubs = mapOf(
            "fert" to "إجمالي الكمية المصدرة للأسمدة",
            "spray" to "إجمالي الكمية المصدرة للمبيدات"
        )
        val rowsByKind = kindOrder.associateWith { mutableListOf<String>() }.toMutableMap()
        val qtyByKind = kindOrder.associateWith { 0.0 }.toMutableMap()
        val flatRows = mutableListOf<String>()

        voucher.items.forEachIndexed { idx, item ->
            val cleanName = item.productName
                .replace("\u2067", "")
                .replace("\u2068", "")
                .replace("\u2069", "")
                .trim()
            val baseName = AgroFormatter.formatBaseName(stripTrailingSize(cleanName).ifBlank { cleanName })

            val cleanSize = item.sizeLabel
                .replace("\u2067", "")
                .replace("\u2068", "")
                .replace("\u2069", "")
                .trim()
            val sizeMatch = Regex("""^([\d.]+)\s*(.*)$""").find(cleanSize)
            val num = sizeMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val unit = sizeMatch?.groupValues?.getOrNull(2)?.trim() ?: ""
            val formattedSize = if (num != null && num > 0.0 && unit.isNotBlank()) {
                AgroFormatter.displaySizePart(num, unit)
            } else {
                cleanSize.ifBlank { "—" }
            }

            val qtyStr = toWesternDigits(AgroFormatter.formatQuantity(item.quantity))

            val rawNoteText = buildString {
                if (item.quantityNote.isNotBlank()) append(item.quantityNote)
                if (item.notes.isNotBlank()) {
                    if (isNotEmpty()) append(" - ")
                    append(item.notes)
                }
            }
            val cleanNote = stripInternalMeta(rawNoteText).ifBlank { "—" }

            flatRows.add("""
            <tr>
                <td style="text-align: center;">${idx + 1}</td>
                <td style="text-align: right; font-weight: 700;"><bdi dir="rtl">${escape(baseName)}</bdi></td>
                <td style="text-align: center;"><bdi dir="rtl">${escape(formattedSize)}</bdi></td>
                <td style="text-align: center; font-weight: 600;">$qtyStr عبوة</td>
                <td style="text-align: center;"><bdi dir="auto">${escape(cleanNote)}</bdi></td>
            </tr>
            """.trimIndent())

            val matchedProd = products.find { it.id.isNotBlank() && it.id == item.productId }
            // التصنيف الجديد (mainCategory) هو المرجع للمربع، والقديم بيتحول عنه تلقائيًا،
            // وتصنيف الإذن بيبقى الاحتياطي لما الصنف نفسه مش متصنف.
            val kind = when (matchedProd?.effectiveMainCategory()) {
                "fertilizer" -> "fert"
                "pesticide" -> "spray"
                else -> voucherKind.ifBlank { "fert" }
            }
            val bucket = rowsByKind.getValue(kind)
            val rowNo = bucket.size + 1
            bucket.add("""
            <tr>
                <td style="text-align: center;">$rowNo</td>
                <td class="vname"><bdi dir="rtl">${escape(baseName)}</bdi></td>
                <td style="text-align: center;"><bdi dir="rtl">${escape(formattedSize)}</bdi></td>
                <td style="text-align: center;">$qtyStr عبوة</td>
            </tr>
            """.trimIndent())
            qtyByKind[kind] = qtyByKind.getValue(kind) + item.quantity
        }

        val itemsRows = flatRows.joinToString("\n")

        val docNumber = toWesternDigits(voucher.internalNumber).ifBlank { "—" }
        val dateStr = toWesternDigits(voucher.date).ifBlank { "—" }
        val customerName = stripInternalMeta(voucher.customerName).ifBlank { "—" }
        val destinationText = stripInternalMeta(voucher.destinationReason).ifBlank { "—" }
        val receiverName = stripInternalMeta(voucher.receiverName).ifBlank { "—" }

        val totalQty = voucher.items.sumOf { it.quantity }
        val totalLineText = "إجمالي الكمية المصدرة: ${toWesternDigits(AgroFormatter.formatQuantity(totalQty))} عبوة"
        val computedTotalValue = voucher.items.sumOf { item ->
            val matched = products.find { it.id.isNotBlank() && it.id == item.productId }
            (matched?.customerPrice ?: 0.0) * item.quantity
        }
        val grandTotalText = "إجمالي قيمة الصادر: ${AgroFormatter.formatMoney(computedTotalValue)} $currency"

        val notesHtml = if (voucher.notes.isNotBlank()) {
            """
            <div class="vnotes"><b>ملاحظات:</b> <bdi dir="auto">${escape(stripInternalMeta(voucher.notes))}</bdi></div>
            """.trimIndent()
        } else {
            ""
        }

        val infoCells = listOf(
            DocInfoCell(ICON_HASH_GREEN, "رقم الإذن", docNumber),
            DocInfoCell(ICON_CALENDAR_GREEN, "التاريخ", dateStr),
            DocInfoCell(ICON_USER_GREEN, "اسم العميل", customerName),
            DocInfoCell(ICON_LOCATION_GREEN, "الوجهة", destinationText),
            DocInfoCell(ICON_LIST_GREEN, "المستلم", receiverName)
        )

        val headersHtml = """
            <th style="width: 6%;">م</th>
            <th style="width: 34%;">الصنف</th>
            <th style="width: 16%;">حجم العبوة</th>
            <th style="width: 16%;">الكمية</th>
            <th style="width: 28%;">ملاحظات الصنف</th>
        """.trimIndent()

        fun kindTable(kind: String): String {
            val rows = rowsByKind.getValue(kind)
            val subTotal = toWesternDigits(AgroFormatter.formatQuantity(qtyByKind.getValue(kind)))
            val count = toWesternDigits(rows.size.toString())
            return """
            <div class="vgrp">
                <div class="vgrp-h"><span>${kindTitles.getValue(kind)}</span><span class="vn">$count أصناف</span></div>
                <table class="vtable">
                    <thead>
                        <tr>
                            <th style="width: 9%;">م</th>
                            <th style="width: 45%;">الصنف</th>
                            <th style="width: 22%;">حجم العبوة</th>
                            <th style="width: 24%;">الكمية</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${rows.joinToString("\n")}
                    </tbody>
                </table>
                <div class="vsub">${kindSubs.getValue(kind)}: $subTotal عبوة</div>
            </div>
            """.trimIndent()
        }

        val hasTypedRows = rowsByKind.getValue("fert").isNotEmpty() || rowsByKind.getValue("spray").isNotEmpty()
        val splitBodyHtml = if (!hasTypedRows) "" else buildString {
            append("<div class=\"vcols\">\n")
            if (rowsByKind.getValue("fert").isNotEmpty()) append(kindTable("fert"))
            if (rowsByKind.getValue("spray").isNotEmpty()) append(kindTable("spray"))
            append("\n</div>\n")
            if (rowsByKind.getValue("other").isNotEmpty()) {
                append("<div class=\"vcols\">")
                append(kindTable("other"))
                append("</div>\n")
            }
            if (totalLineText.isNotBlank()) append("<div class=\"vtotal\">$totalLineText</div>")
            if (grandTotalText.isNotBlank()) append("<div class=\"vtotal\">$grandTotalText</div>")
            append(notesHtml)
        }

        val splitCss = """
            .vcols { display: flex; gap: 10px; align-items: flex-start; }
            .vgrp { flex: 1; min-width: 0; }
            .vgrp-h { background: #065f1f; color: #ffffff; font-weight: 800; font-size: 10.5px; padding: 5px 9px; border-radius: 6px 6px 0 0; display: flex; justify-content: space-between; align-items: center; }
            .vgrp-h .vn { font-weight: 700; font-size: 8.5px; opacity: 0.92; }
            .vtable { width: 100%; border-collapse: collapse; font-size: 9.6px; border: 1px solid #d5e3d0; border-top: none; }
            .vtable th { background: #0b7a2b; color: #ffffff; font-weight: 700; padding: 4px 2px; text-align: center; font-size: 9px; }
            .vtable td { padding: 5px 3px; border-top: 1px solid #dde8d8; text-align: center; font-weight: 700; }
            .vtable td.vname { text-align: right; font-weight: 800; }
            .vsub { margin: 6px 2px 0; font-size: 10px; font-weight: 800; color: #065f1f; text-align: right; background: #f2fbee; border: 1px solid #dcebd5; border-top: none; border-radius: 0 0 6px 6px; padding: 4px 8px; }
            .vtotal { margin: 9px 2px 0; padding-top: 7px; border-top: 2px solid #065f1f; font-size: 11px; font-weight: 800; color: #065f1f; text-align: right; }
            .vnotes { margin: 7px 2px 0; font-size: 10px; color: #334155; background: #f8fafc; border-right: 3px solid #16a34a; padding: 4px 8px; }
        """.trimIndent()

        return buildUnifiedDocumentHtml(
            title = "فاتورة صادر",
            infoCells = infoCells,
            tableHeadersHtml = headersHtml,
            tableRowsHtml = itemsRows,
            rowCount = voucher.items.size,
            totalLineText = if (splitBodyHtml.isBlank()) totalLineText else "",
            middleExtraHtml = "",
            rightSigTitle = "",
            rightSigName = "",
            leftSigTitle = "توقيع المستلم",
            leftSigName = receiverName,
            settings = settings,
            hideSignatures = true,
            customBodyHtml = splitBodyHtml,
            extraCss = splitCss
        )
    }

    /**
     * Builds Customer Account Statement HTML (كشف حساب) using the shared unified A4 shell.
     */
    fun buildCustomerAccountStatementHtml(
        customer: Customer,
        invoices: List<Invoice>,
        payments: List<PaymentRecord>,
        settings: UserSettings,
        refunds: List<RefundRecord> = emptyList(),
        products: List<ProductVariant> = emptyList(),
        fromDate: String? = null,
        toDate: String? = null,
        allCustomers: List<Customer> = emptyList(),
        salesReturns: List<SalesReturn> = emptyList()
    ): String {
        val currency = if (settings.currencyLabel.isNotBlank()) settings.currencyLabel else "جنيه"

        val computation = AgroBusinessLogic.computeAccount(
            customerId = customer.id,
            invoices = invoices,
            payments = payments,
            refunds = refunds,
            fromDate = fromDate,
            toDate = toDate,
            allCustomers = allCustomers,
            customer = customer,
            salesReturns = salesReturns
        )

        // Separate opening balance entry into الرصيد السابق so running balances and summary cards match cleanly
        val openingSum = AgroFormatter.roundTo2(
            computation.ledgerEntries
                .filter { !it.isCancelled && it.type == LedgerEntryType.OPENING_BALANCE }
                .sumOf { it.debit }
        )
        val displayPrevBalance = AgroFormatter.roundTo2(computation.previousBalance + openingSum)
        val displayEntries = computation.ledgerEntries.filter { it.type != LedgerEntryType.OPENING_BALANCE }

        val displaySales = AgroFormatter.roundTo2(
            displayEntries.filter { !it.isCancelled && it.type == LedgerEntryType.INVOICE }.sumOf { it.debit }
        )
        val displayReturns = AgroFormatter.roundTo2(
            displayEntries.filter { !it.isCancelled && it.type == LedgerEntryType.SALES_RETURN }.sumOf { it.credit }
        )
        val displayPayments = AgroFormatter.roundTo2(
            displayEntries.filter {
                !it.isCancelled && (
                    it.type == LedgerEntryType.PAYMENT_AT_SALE ||
                        it.type == LedgerEntryType.PAYMENT_INVOICE ||
                        it.type == LedgerEntryType.PAYMENT_ACCOUNT
                    )
            }.sumOf { it.credit }
        )
        var runningDisplay = displayPrevBalance
        val entryRunningBalances = displayEntries.map { entry ->
            if (!entry.isCancelled) {
                runningDisplay = AgroFormatter.roundTo2(runningDisplay + entry.debit - entry.credit)
            }
            runningDisplay
        }
        val displayCurrentBalance = AgroFormatter.roundTo2(
            entryRunningBalances.lastOrNull() ?: displayPrevBalance
        )

        val displayedInvoices = displayEntries.mapNotNull { entry ->
            if (entry.type == LedgerEntryType.INVOICE && !entry.isCancelled) {
                entry.relatedInvoice ?: invoices.find { it.id.isNotBlank() && it.id == entry.relatedInvoiceId && it.isActive() }
            } else {
                null
            }
        }.distinctBy { it.id.ifBlank { "${it.internalNumber}_${it.date}_${it.total}" } }

        val todayFormatted = toWesternDigits(AgroFormatter.currentDateString())
        val firstMovementDate = displayEntries.firstOrNull { it.date.isNotBlank() }?.date
            ?: displayedInvoices.minByOrNull { AgroBusinessLogic.parseDateToMillis(it.date) }?.date
            ?: customer.createdAt?.let { SimpleDateFormat("dd/MM/yyyy", Locale.US).format(it.toDate()) }
            ?: todayFormatted
        val lastMovementDate = displayEntries.lastOrNull { it.date.isNotBlank() }?.date
            ?: displayedInvoices.maxByOrNull { AgroBusinessLogic.parseDateToMillis(it.date) }?.date
            ?: todayFormatted

        val effectiveFromDate = if (!fromDate.isNullArchivesBlank()) {
            toWesternDigits(fromDate!!.trim())
        } else {
            toWesternDigits(firstMovementDate.trim().ifBlank { todayFormatted })
        }
        val effectiveToDate = if (!toDate.isNullArchivesBlank()) {
            toWesternDigits(toDate!!.trim())
        } else {
            toWesternDigits(lastMovementDate.trim().ifBlank { todayFormatted })
        }
        val periodText = "من $effectiveFromDate إلى $effectiveToDate"

        val infoCells = listOf(
            DocInfoCell(ICON_USER_GREEN, "اسم العميل", customer.name.ifBlank { "—" }),
            DocInfoCell(ICON_PHONE_GREEN, "رقم التليفون", toWesternDigits(customer.phone).ifBlank { "—" }),
            DocInfoCell(ICON_CALENDAR_GREEN, "الفترة", periodText),
            DocInfoCell(ICON_LIST_GREEN, "عدد الحركات", displayEntries.size.toString())
        )

        // Estimate vertical density so the entire statement fits on one single A4 page
        val ledgerVisualRows = displayEntries.size.coerceAtLeast(1) + 2
        val invoiceCardVisualRows = when {
            displayedInvoices.isEmpty() -> 0
            displayedInvoices.size == 1 -> displayedInvoices[0].items.size.coerceAtLeast(1) + 4
            else -> displayedInvoices.chunked(2).sumOf { pair ->
                pair.maxOf { it.items.size.coerceAtLeast(1) } + 2
            } + 2
        }
        val totalVisualRows = ledgerVisualRows + invoiceCardVisualRows

        val isMicro = totalVisualRows > 52
        val isUltraDense = !isMicro && totalVisualRows > 38
        val isDense = !isMicro && !isUltraDense && totalVisualRows > 28
        val isCompact = !isMicro && !isUltraDense && !isDense && totalVisualRows > 18

        val density = ShellDensity(
            bodyTopPad = when {
                isMicro -> "3px"
                isUltraDense -> "4px"
                isDense -> "5px"
                isCompact -> "6px"
                else -> "8px"
            },
            bodySidePad = when {
                isMicro -> "14px"
                isUltraDense -> "16px"
                isDense -> "18px"
                else -> "22px"
            },
            logoHeight = when {
                isMicro -> "32px"
                isUltraDense -> "36px"
                isDense -> "40px"
                isCompact -> "44px"
                else -> "48px"
            },
            infoMargin = when {
                isMicro -> "4px 0 4px 0"
                isUltraDense -> "5px 0 5px 0"
                isDense -> "6px 0 6px 0"
                isCompact -> "7px 0 7px 0"
                else -> "9px 0 9px 0"
            },
            infoPad = when {
                isMicro -> "3px 8px"
                isUltraDense -> "4px 8px"
                isDense -> "5px 10px"
                else -> "6px 12px"
            },
            thPad = when {
                isMicro -> "2px 3px"
                isUltraDense -> "2.5px 4px"
                isDense -> "3.5px 5px"
                isCompact -> "4.5px 6px"
                else -> "6px 7px"
            },
            tdPad = when {
                isMicro -> "1.5px 3px"
                isUltraDense -> "2px 4px"
                isDense -> "2.5px 5px"
                isCompact -> "3.5px 6px"
                else -> "4.5px 7px"
            },
            tableFont = when {
                isMicro -> "8.5px"
                isUltraDense -> "9px"
                isDense -> "10px"
                isCompact -> "10.5px"
                else -> "11.5px"
            },
            tableLineHeight = when {
                isMicro -> "1.1"
                isUltraDense -> "1.15"
                isDense -> "1.2"
                else -> "1.3"
            },
            totalFont = "12px",
            totalMargin = "6px 0",
            payFont = "10px",
            payPad = "7px 12px",
            sigGapBelowTitle = when {
                isMicro -> "6px"
                isUltraDense -> "8px"
                isDense -> "12px"
                isCompact -> "15px"
                else -> "18px"
            },
            sigPadBottom = when {
                isMicro -> "4px"
                isUltraDense -> "5px"
                isDense -> "7px"
                else -> "10px"
            }
        )

        val sectionGap = when {
            isMicro -> "4px"
            isUltraDense -> "5px"
            isDense -> "6px"
            isCompact -> "7px"
            else -> "9px"
        }
        val summaryCardPad = when {
            isMicro -> "4px 6px"
            isUltraDense -> "5px 7px"
            isDense -> "5.5px 8px"
            else -> "6.5px 9px"
        }
        val summaryValueFont = when {
            isMicro -> "10px"
            isUltraDense -> "10.5px"
            isDense -> "11.5px"
            else -> "12.5px"
        }
        val summaryLabelFont = when {
            isMicro -> "7.5px"
            isUltraDense -> "8px"
            else -> "8.5px"
        }
        val miniTableFont = when {
            isMicro -> "7.5px"
            isUltraDense -> "8px"
            isDense -> "9px"
            isCompact -> "9.5px"
            else -> "10px"
        }
        val miniHeadFont = when {
            isMicro -> "7.5px"
            isUltraDense -> "8px"
            isDense -> "8.5px"
            else -> "9.5px"
        }
        val miniCellPad = when {
            isMicro -> "1.5px 2px"
            isUltraDense -> "2px 2.5px"
            isDense -> "2.5px 3px"
            isCompact -> "3px 4px"
            else -> "3.5px 4px"
        }
        val barPad = when {
            isMicro -> "4px 8px"
            isUltraDense -> "4.5px 10px"
            isDense -> "5px 11px"
            else -> "6px 12px"
        }
        val barFont = when {
            isMicro -> "8.5px"
            isUltraDense -> "9px"
            isDense -> "10px"
            else -> "11px"
        }

        val summaryCardsHtml = """
            <div class="stmt-summary-grid">
                <div class="stmt-card">
                    <div class="stmt-card-meta">
                        <div class="stmt-card-label">مديونية سابقة</div>
                        <div class="stmt-card-val">${AgroFormatter.formatMoney(displayPrevBalance)} ${escape(currency)}</div>
                    </div>
                    <div class="stmt-card-icon">$ICON_COINS_GREEN</div>
                </div>
                <div class="stmt-card">
                    <div class="stmt-card-meta">
                        <div class="stmt-card-label">إجمالي المبيعات</div>
                        <div class="stmt-card-val">${AgroFormatter.formatMoney(displaySales)} ${escape(currency)}</div>
                    </div>
                    <div class="stmt-card-icon">$ICON_CART_GREEN</div>
                </div>
                <div class="stmt-card">
                    <div class="stmt-card-meta">
                        <div class="stmt-card-label">المرتجعات</div>
                        <div class="stmt-card-val">${AgroFormatter.formatMoney(displayReturns)} ${escape(currency)}</div>
                    </div>
                    <div class="stmt-card-icon">$ICON_RETURN_GREEN</div>
                </div>
                <div class="stmt-card">
                    <div class="stmt-card-meta">
                        <div class="stmt-card-label">إجمالي المدفوعات</div>
                        <div class="stmt-card-val">${AgroFormatter.formatMoney(displayPayments)} ${escape(currency)}</div>
                    </div>
                    <div class="stmt-card-icon">$ICON_WALLET_GREEN</div>
                </div>
                <div class="stmt-card stmt-card-dark">
                    <div class="stmt-card-meta">
                        <div class="stmt-card-label">الرصيد الحالي</div>
                        <div class="stmt-card-val">${AgroFormatter.formatMoney(displayCurrentBalance)} ${escape(currency)}</div>
                    </div>
                    <div class="stmt-card-icon">$ICON_BAR_CHART_WHITE</div>
                </div>
            </div>
        """.trimIndent()

        val ledgerRowsHtml = if (displayEntries.isEmpty()) {
            """
            <tr>
                <td colspan="8" style="text-align: center; color: #64748b; padding: 10px;">لا توجد حركات مالية مسجلة في هذه الفترة</td>
            </tr>
            """.trimIndent()
        } else {
            displayEntries.mapIndexed { idx, entry ->
                val inv = entry.relatedInvoice ?: invoices.find { it.id.isNotBlank() && it.id == entry.relatedInvoiceId }
                val typeLabel = when (entry.type) {
                    LedgerEntryType.INVOICE -> "فاتورة بيع"
                    LedgerEntryType.PAYMENT_AT_SALE,
                    LedgerEntryType.PAYMENT_INVOICE -> "تحصيل"
                    LedgerEntryType.PAYMENT_ACCOUNT -> "دفعة"
                    LedgerEntryType.SALES_RETURN -> "مرتجع"
                    LedgerEntryType.REFUND -> "رد مبلغ"
                    LedgerEntryType.CANCELLED_INVOICE -> "ملغاة"
                    LedgerEntryType.OPENING_BALANCE -> "مديونية سابقة"
                }

                val matchedReturn = if (entry.type == LedgerEntryType.SALES_RETURN) {
                    val srId = entry.id.removePrefix("sr_")
                    salesReturns.firstOrNull { it.id == srId }
                } else null

                val docNumber = when (entry.type) {
                    LedgerEntryType.INVOICE,
                    LedgerEntryType.CANCELLED_INVOICE ->
                        inv?.internalNumber?.ifBlank { inv.id }?.ifBlank { "—" } ?: "—"
                    LedgerEntryType.PAYMENT_AT_SALE,
                    LedgerEntryType.PAYMENT_INVOICE ->
                        entry.relatedPayment?.invoiceInternalNumberSnapshot?.ifBlank { inv?.internalNumber ?: "" }?.ifBlank { "—" }
                            ?: (inv?.internalNumber?.ifBlank { "—" } ?: "—")
                    LedgerEntryType.SALES_RETURN ->
                        matchedReturn?.invoiceNumber?.ifBlank { inv?.internalNumber ?: "" }?.ifBlank { "—" }
                            ?: (inv?.internalNumber?.ifBlank { "—" } ?: "—")
                    else -> "—"
                }

                val cleanPayNote = stripInternalMeta(entry.relatedPayment?.notes ?: "")
                val descText = when (entry.type) {
                    LedgerEntryType.INVOICE -> {
                        if (inv != null && inv.items.isNotEmpty()) {
                            val unitWord = if (inv.items.size in 3..10) "أصناف" else "صنف"
                            "فاتورة مبيعات (${inv.items.size} $unitWord)"
                        } else {
                            stripInternalMeta(entry.title).ifBlank { "فاتورة مبيعات" }
                        }
                    }
                    LedgerEntryType.CANCELLED_INVOICE ->
                        stripInternalMeta(entry.title).ifBlank { "فاتورة ملغاة" }
                    LedgerEntryType.PAYMENT_AT_SALE ->
                        if (cleanPayNote.isNotBlank()) "تحصيل نقدي - $cleanPayNote" else "تحصيل نقدي"
                    LedgerEntryType.PAYMENT_INVOICE ->
                        if (cleanPayNote.isNotBlank()) "تحصيل نقدي - $cleanPayNote" else "تحصيل نقدي"
                    LedgerEntryType.PAYMENT_ACCOUNT ->
                        if (cleanPayNote.isNotBlank()) "دفعة على الحساب - $cleanPayNote" else "دفعة على الحساب"
                    LedgerEntryType.SALES_RETURN -> {
                        val retNote = stripInternalMeta(matchedReturn?.notes ?: "")
                        if (retNote.isNotBlank()) "مرتجع مبيعات - $retNote" else "مرتجع مبيعات"
                    }
                    LedgerEntryType.REFUND -> {
                        val refDesc = stripInternalMeta(entry.description)
                        if (refDesc.isNotBlank() && refDesc != "رد مبلغ للعميل") "رد مبلغ - $refDesc" else "رد مبلغ"
                    }
                    LedgerEntryType.OPENING_BALANCE -> "مديونية سابقة"
                }

                val debitStr = if (entry.debit > 0.0001) AgroFormatter.formatMoney(entry.debit) else "—"
                val creditStr = if (entry.credit > 0.0001) AgroFormatter.formatMoney(entry.credit) else "—"
                val balanceStr = AgroFormatter.formatMoney(entryRunningBalances.getOrElse(idx) { entry.runningBalance })
                val rowStyle = if (entry.isCancelled) """ style="color: #9ca3af; text-decoration: line-through;"""" else ""

                """
                <tr$rowStyle>
                    <td style="text-align: center; font-weight: 600;">${idx + 1}</td>
                    <td style="text-align: center;"><bdi dir="ltr">${escape(toWesternDigits(entry.date))}</bdi></td>
                    <td style="text-align: center; font-weight: 600;">${escape(typeLabel)}</td>
                    <td style="text-align: center; font-weight: 600;"><bdi dir="ltr">${escape(toWesternDigits(docNumber))}</bdi></td>
                    <td style="text-align: right; font-weight: 700;"><bdi dir="auto">${escape(descText)}</bdi></td>
                    <td style="text-align: center; font-weight: 600;">$debitStr</td>
                    <td style="text-align: center; font-weight: 600;">$creditStr</td>
                    <td style="text-align: center; font-weight: 800;">$balanceStr</td>
                </tr>
                """.trimIndent()
            }.joinToString("\n")
        }

        val ledgerTableHtml = """
            <div class="stmt-ledger-wrap">
                <div class="stmt-section-strip">
                    $DOC_TITLE_ICON_SVG
                    <span>سجل الحركات المالية</span>
                </div>
                <table class="items-table stmt-ledger-table">
                    <thead>
                        <tr>
                            <th style="width: 4%;">م</th>
                            <th style="width: 11%;">التاريخ</th>
                            <th style="width: 13%;">نوع الحركة</th>
                            <th style="width: 11%;">رقم المستند</th>
                            <th style="text-align: right;">البيان</th>
                            <th style="width: 10%;">مدين</th>
                            <th style="width: 10%;">دائن</th>
                            <th style="width: 13%;">الرصيد بعد الحركة</th>
                        </tr>
                    </thead>
                    <tbody>
                        $ledgerRowsHtml
                    </tbody>
                </table>
            </div>
        """.trimIndent()

        val invoiceDetailsHtml = if (displayedInvoices.isNotEmpty()) {
            val gridClass = if (displayedInvoices.size == 1) "stmt-inv-grid single-col" else "stmt-inv-grid"
            val hasOrphanLast = displayedInvoices.size >= 3 && displayedInvoices.size % 2 == 1

            val cardsHtml = displayedInvoices.mapIndexed { invIdx, inv ->
                val spanClass = if (hasOrphanLast && invIdx == displayedInvoices.lastIndex) "stmt-inv-card span-full" else "stmt-inv-card"
                val invNumber = toWesternDigits(inv.internalNumber.ifBlank { inv.id }.ifBlank { "—" })
                val invDate = toWesternDigits(inv.date.ifBlank { "—" })
                val invCardTotal = AgroFormatter.roundTo2(inv.total)

                val itemRowsHtml = if (inv.items.isEmpty()) {
                    """
                    <tr>
                        <td colspan="6" style="text-align: center; color: #64748b;">لا توجد أصناف مسجلة</td>
                    </tr>
                    """.trimIndent()
                } else {
                    inv.items.mapIndexed { itemIdx, item ->
                        val disp = formatInvoiceItemDisplay(item, products)
                        val nameText = disp.nameOnly.ifBlank { item.productName.ifBlank { "—" } }
                        val sizeText = disp.sizePartOnly.ifBlank { "—" }
                        val qtyText = toWesternDigits(AgroFormatter.formatQuantity(item.quantity)).ifBlank { "0" }
                        val unitPriceText = toWesternDigits(AgroFormatter.formatMoney(item.unitPrice)).ifBlank { "0" }
                        val lineTotalText = toWesternDigits(AgroFormatter.formatMoney(item.lineTotal)).ifBlank { "0" }
                        """
                        <tr>
                            <td class="col-idx">${itemIdx + 1}</td>
                            <td class="col-name"><bdi dir="rtl">${escape(nameText)}</bdi></td>
                            <td class="col-unit"><bdi dir="rtl">${escape(sizeText)}</bdi></td>
                            <td class="col-qty">$qtyText</td>
                            <td class="col-price">$unitPriceText</td>
                            <td class="col-total">$lineTotalText</td>
                        </tr>
                        """.trimIndent()
                    }.joinToString("\n")
                }

                """
                <div class="$spanClass">
                    <div class="stmt-inv-head">
                        <span>تفاصيل الفاتورة رقم: <bdi dir="ltr">${escape(invNumber)}</bdi></span>
                        <span>التاريخ: <bdi dir="ltr">${escape(invDate)}</bdi></span>
                        <span>عدد الأصناف: ${inv.items.size}</span>
                    </div>
                    <table class="items-table stmt-inv-table">
                        <colgroup>
                            <col style="width: 7%;" />
                            <col style="width: 33%;" />
                            <col style="width: 15%;" />
                            <col style="width: 11%;" />
                            <col style="width: 16%;" />
                            <col style="width: 18%;" />
                        </colgroup>
                        <thead>
                            <tr>
                                <th>م</th>
                                <th>الصنف</th>
                                <th>الوحدة</th>
                                <th>الكمية</th>
                                <th>سعر الوحدة</th>
                                <th>إجمالي القيمة</th>
                            </tr>
                        </thead>
                        <tbody>
                            $itemRowsHtml
                        </tbody>
                    </table>
                    <div class="stmt-inv-foot">
                        <span>إجمالي الفاتورة</span>
                        <span>${AgroFormatter.formatMoney(invCardTotal)} ${escape(currency)}</span>
                    </div>
                </div>
                """.trimIndent()
            }.joinToString("\n")

            val displayedInvoicesTotal = AgroFormatter.roundTo2(
                displayedInvoices.sumOf { AgroFormatter.roundTo2(it.total) }
            )
            val paidForSummaryBar = displayPayments
            // the grand bar shows what the customer owes now; this row stays invoice-only,
            // so المدفوع + المتبقي here describe the invoice cards, not the account
            val remainingForSummaryBar = AgroFormatter.roundTo2(displayedInvoicesTotal - paidForSummaryBar)
            // what the customer owes in total: a credit balance is not a debt, so it floors at zero
            val totalDebtForBar = AgroFormatter.roundTo2(maxOf(0.0, displayCurrentBalance))

            """
            <div class="$gridClass">
                $cardsHtml
            </div>

            <div class="stmt-grand-bar">
                <div class="stmt-grand-label">
                    $DOC_TITLE_ICON_SVG
                    <span>الإجمالي الكلي</span>
                </div>
                <div class="stmt-grand-val">${AgroFormatter.formatMoney(displayCurrentBalance)} ${escape(currency)}</div>
            </div>

            <div class="stmt-split-bar">
                <div class="stmt-split-half stmt-split-right">
                    <span class="stmt-split-title-paid">
                        $ICON_CHECK_CIRCLE_GREEN
                        <span>المدفوع على الفاتورة</span>
                    </span>
                    <span class="stmt-split-val-paid">${AgroFormatter.formatMoney(paidForSummaryBar)} ${escape(currency)}</span>
                </div>
                <div class="stmt-split-half stmt-split-left">
                    <span class="stmt-split-title-rem">
                        $ICON_HOURGLASS_RED
                        <span>المتبقي من الفاتورة</span>
                    </span>
                    <span class="stmt-split-val-rem">${AgroFormatter.formatMoney(remainingForSummaryBar)} ${escape(currency)}</span>
                </div>
            </div>

            <div class="stmt-debt-bar">
                <div class="stmt-debt-label">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#b91c1c" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><ellipse cx="12" cy="6" rx="8" ry="3"/><path d="M4 6v6c0 1.66 3.58 3 8 3s8-1.34 8-3V6"/><path d="M4 12v6c0 1.66 3.58 3 8 3s8-1.34 8-3v-6"/></svg>
                    <span>المديونية الكلية</span>
                </div>
                <div class="stmt-debt-val">${AgroFormatter.formatMoney(totalDebtForBar)} ${escape(currency)}</div>
            </div>
            """.trimIndent()
        } else {
            ""
        }

        val extraCss = """
            .info-bar {
                display: grid;
                grid-template-columns: repeat(4, minmax(0, 1fr));
                gap: 10px;
                align-items: stretch;
                padding-right: 14px;
                padding-left: 14px;
            }
            .info-cell {
                display: flex;
                align-items: center;
                justify-content: center;
                gap: 4px;
                min-width: 0;
                padding: 0 2px;
                text-align: center;
            }
            .info-icon {
                flex-shrink: 0;
                display: flex;
                align-items: center;
                justify-content: center;
            }
            .info-meta {
                min-width: 0;
                display: flex;
                flex-direction: column;
                align-items: center;
                justify-content: center;
                text-align: center;
            }
            .info-label {
                font-size: 8.5px;
                line-height: 1.2;
                white-space: nowrap;
            }
            .info-value {
                font-size: 9px;
                line-height: 1.25;
                overflow-wrap: break-word;
                word-break: normal;
            }
            .stmt-summary-grid {
                display: grid;
                grid-template-columns: repeat(5, minmax(0, 1fr));
                gap: 6px;
                margin-bottom: $sectionGap;
            }
            .stmt-card {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 4px;
                background: #f1f8ec;
                border: 1px solid #d2ecc2;
                border-radius: 7px;
                padding: $summaryCardPad;
                min-width: 0;
            }
            .stmt-card-dark {
                background: #065f1f;
                border-color: #065f1f;
                color: #ffffff;
            }
            .stmt-card-meta {
                min-width: 0;
                text-align: right;
                /* takes back the 3px of air added under the caption, so every card keeps
                   exactly the height it has today */
                margin-top: -1.5px;
                margin-bottom: -1.5px;
            }
            .stmt-card-label {
                font-size: $summaryLabelFont;
                color: #4b5e4b;
                font-weight: 800;
                line-height: 1.2;
                white-space: nowrap;
                margin-bottom: 3px;
            }
            .stmt-card-dark .stmt-card-label {
                color: rgba(255,255,255,0.92);
            }
            .stmt-card-val {
                font-size: $summaryValueFont;
                font-weight: 800;
                color: #0f172a;
                line-height: 1.25;
                white-space: nowrap;
            }
            .stmt-card-dark .stmt-card-val {
                color: #ffffff;
            }
            .stmt-card-icon {
                flex-shrink: 0;
                display: flex;
                align-items: center;
                justify-content: center;
            }
            .stmt-ledger-wrap {
                border-radius: 6px;
                overflow: hidden;
                border: 1px solid #d5e3d0;
            }
            .stmt-section-strip {
                background: #065f1f;
                color: #ffffff;
                font-weight: 800;
                font-size: $barFont;
                padding: $barPad;
                display: flex;
                align-items: center;
                gap: 6px;
                border-bottom: 1px solid rgba(255,255,255,0.22);
            }
            .stmt-inv-grid {
                display: grid;
                grid-template-columns: repeat(2, minmax(0, 1fr));
                gap: 8px;
                margin-top: $sectionGap;
            }
            .stmt-inv-grid.single-col {
                grid-template-columns: minmax(0, 1fr);
            }
            .stmt-inv-card {
                min-width: 0;
                width: 100%;
                border: 1px solid #d5e3d0;
                border-radius: 6px;
                overflow: hidden;
                display: flex;
                flex-direction: column;
                background: #ffffff;
                page-break-inside: avoid;
                break-inside: avoid;
            }
            .stmt-inv-card.span-full {
                grid-column: 1 / -1;
            }
            .stmt-inv-head {
                background: #065f1f;
                color: #ffffff;
                font-weight: 700;
                font-size: $miniHeadFont;
                padding: 4px 7px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                gap: 4px;
                border-bottom: 1px solid rgba(255,255,255,0.22);
                white-space: nowrap;
            }
            table.stmt-inv-table {
                width: 100%;
                table-layout: fixed;
                font-size: $miniTableFont;
                line-height: 1.2;
                flex: 1 0 auto;
            }
            table.stmt-inv-table th {
                padding: $miniCellPad;
                font-size: $miniTableFont;
                white-space: nowrap;
                overflow: hidden;
            }
            table.stmt-inv-table td {
                padding: $miniCellPad;
                overflow-wrap: anywhere;
                word-break: break-word;
            }
            table.stmt-inv-table td.col-idx {
                text-align: center;
                font-weight: 600;
                white-space: nowrap;
            }
            table.stmt-inv-table td.col-name {
                text-align: right;
                font-weight: 700;
            }
            table.stmt-inv-table td.col-unit {
                text-align: center;
            }
            table.stmt-inv-table td.col-qty {
                text-align: center;
                font-weight: 600;
                white-space: nowrap;
            }
            table.stmt-inv-table td.col-price {
                text-align: center;
                white-space: nowrap;
            }
            table.stmt-inv-table td.col-total {
                text-align: center;
                font-weight: 700;
                white-space: nowrap;
            }
            .stmt-inv-foot {
                background: #065f1f;
                color: #ffffff;
                font-weight: 800;
                font-size: $barFont;
                padding: 4px 8px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                margin-top: auto;
            }
            .stmt-grand-bar {
                background: #065f1f;
                color: #ffffff;
                border-radius: 6px;
                padding: $barPad;
                margin-top: $sectionGap;
                display: flex;
                justify-content: space-between;
                align-items: center;
                font-size: $barFont;
                font-weight: 800;
            }
            .stmt-grand-label {
                display: inline-flex;
                align-items: center;
                gap: 6px;
            }
            .stmt-grand-val {
                white-space: nowrap;
            }
            .stmt-split-bar {
                background: #f1f8ec;
                border: 1px solid #d2ecc2;
                border-radius: 6px;
                padding: $barPad;
                margin-top: 5px;
                display: grid;
                grid-template-columns: 1fr 1fr;
                align-items: center;
                font-size: $barFont;
                font-weight: 800;
            }
            .stmt-split-half {
                display: flex;
                justify-content: space-between;
                align-items: center;
                gap: 8px;
            }
            .stmt-split-right {
                padding-left: 16px;
                border-left: 1px solid #cde0c0;
            }
            .stmt-split-left {
                padding-right: 16px;
            }
            .stmt-split-title-paid {
                display: inline-flex;
                align-items: center;
                gap: 5px;
                color: #065f1f;
            }
            .stmt-split-val-paid {
                color: #0f172a;
                white-space: nowrap;
            }
            .stmt-split-title-rem {
                display: inline-flex;
                align-items: center;
                gap: 5px;
                color: #b91c1c;
            }
            .stmt-split-val-rem {
                color: #b91c1c;
                white-space: nowrap;
            }
            /* what he still owes reads exactly like المتبقي من الفاتورة: light ground, red type */
            .stmt-debt-bar {
                background: #f1f8ec;
                border: 1px solid #d2ecc2;
                border-radius: 6px;
                padding: $barPad;
                margin-top: 5px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                font-size: $barFont;
                font-weight: 800;
                color: #b91c1c;
            }
            .stmt-debt-label {
                display: inline-flex;
                align-items: center;
                gap: 6px;
                color: #b91c1c;
                font-weight: 800;
            }
            .stmt-debt-val {
                white-space: nowrap;
                color: #b91c1c;
                font-weight: 800;
            }
            /* a long البيان must take the squeeze, not the one-word movement type:
               with three rows (opening + invoice + payment) فاتورة بيع used to break in two */
            .stmt-ledger-table th:nth-child(3),
            .stmt-ledger-table td:nth-child(3) {
                white-space: nowrap;
            }
        """.trimIndent()

        val mainBodyHtml = """
            $summaryCardsHtml
            $ledgerTableHtml
            $invoiceDetailsHtml
        """.trimIndent()

        return buildUnifiedPageShell(
            pageTitle = "كشف حساب - ${customer.name}",
            pillTitle = "كشف حساب",
            infoCells = infoCells,
            mainBodyHtml = mainBodyHtml,
            rightSigTitle = "توقيع المسؤول",
            rightSigName = "",
            leftSigTitle = "توقيع العميل",
            leftSigName = "",
            settings = settings,
            density = density,
            extraCss = extraCss,
            signaturesAtBottom = false
        )
    }

    private fun String?.isNullArchivesBlank(): Boolean = this == null || this.isBlank()

    /**
     * Builds generic printable report HTML with company header, title, filters applied, table and totals.
     */
    fun buildReportHtml(
        reportTitle: String,
        filterSummary: String,
        headers: List<String>,
        rows: List<List<String>>,
        totalsSummary: String,
        settings: UserSettings
    ): String {
        val phone1 = settings.phone1.ifBlank { "01200033651" }
        val phone2 = settings.phone2.ifBlank { "01287755471" }

        val thHtml = headers.joinToString("") { "<th>${escape(it)}</th>" }
        val tbodyHtml = rows.joinToString("\n") { row ->
            "<tr>" + row.joinToString("") { "<td>${escape(it)}</td>" } + "</tr>"
        }

        return """
        <!DOCTYPE html>
        <html dir="rtl" lang="ar">
        <head>
            <meta charset="UTF-8">
            <title>$reportTitle</title>
            <style>
                @page { size: A4; margin: 12mm; }
                body {
                    font-family: 'Cairo', 'Segoe UI', Tahoma, Arial, sans-serif;
                    margin: 0;
                    padding: 8px;
                    color: #0f172a;
                    direction: rtl;
                    text-align: right;
                }
                .header {
                    text-align: center;
                    border-bottom: 2px solid #14532d;
                    padding-bottom: 10px;
                    margin-bottom: 12px;
                }
                .header h1 { margin: 0; font-size: 22px; color: #14532d; }
                .header h2 { margin: 2px 0 0 0; font-size: 13px; color: #15803d; letter-spacing: 2px; }
                .header p.tagline { margin: 2px 0 0 0; font-size: 12px; color: #475569; }
                .report-title {
                    text-align: center;
                    font-size: 18px;
                    font-weight: bold;
                    color: #14532d;
                    margin: 10px 0 4px 0;
                }
                .filters-summary {
                    font-size: 11px;
                    color: #475569;
                    text-align: center;
                    margin-bottom: 12px;
                    background: #f1f5f9;
                    padding: 6px;
                    border-radius: 4px;
                }
                table {
                    width: 100%;
                    border-collapse: collapse;
                    margin-bottom: 14px;
                    font-size: 11px;
                }
                th, td {
                    border: 1px solid #cbd5e1;
                    padding: 6px 8px;
                    text-align: center;
                }
                th {
                    background-color: #f8fafc;
                    color: #14532d;
                    font-weight: bold;
                }
                .totals-box {
                    font-size: 14px;
                    font-weight: bold;
                    color: #14532d;
                    border-top: 2px solid #14532d;
                    padding-top: 8px;
                    margin-top: 10px;
                    text-align: left;
                }
            </style>
        </head>
        <body>
            <div class="header" style="display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #14532d; padding-bottom: 8px; margin-bottom: 12px;">
                <div>
                    <img src="${AgroPrintLogos.LOGO_RIGHT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                </div>
                <div style="text-align: center; flex: 1;">
                    <h1 style="margin: 0; font-size: 20px; color: #14532d;">${escape(settings.companyNameAr)}</h1>
                    <h2 style="margin: 2px 0 0 0; font-size: 13px; color: #475569; letter-spacing: 1.5px;">${escape(settings.companyNameEn)}</h2>
                    <p class="tagline" style="margin: 2px 0 0 0; font-size: 12px; color: #16a34a;">${escape(settings.tagline)} &bull; هاتف: $phone1 &bull; $phone2</p>
                </div>
                <div>
                    <img src="${AgroPrintLogos.LOGO_LEFT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                </div>
            </div>
            <div class="report-title">${escape(reportTitle)}</div>
            ${if (filterSummary.isNotBlank()) "<div class=\"filters-summary\">$filterSummary</div>" else ""}
            <table>
                <thead><tr>$thHtml</tr></thead>
                <tbody>$tbodyHtml</tbody>
            </table>
            ${if (totalsSummary.isNotBlank()) "<div class=\"totals-box\">$totalsSummary</div>" else ""}
        </body>
        </html>
        """.trimIndent()
    }

    /**
     * Triggers Android PrintManager via off-screen WebView.
     * Supports Print and Save as PDF.
     */
    fun printHtml(context: Context, htmlContent: String, jobName: String) {
        val mainHandler = Handler(Looper.getMainLooper())
        mainHandler.post {
            try {
                val webView = WebView(context)
                // JavaScript must be on: the header banner's auto-fit script sizes the
                // overlaid values to their slots. Without it the values overflow.
                webView.settings.javaScriptEnabled = true
                webView.setBackgroundColor(android.graphics.Color.WHITE)

                // The WebView is never attached to a window, so give it a real layout
                // (A4 at the device density) before the print adapter renders it.
                val density = context.resources.displayMetrics.density
                val viewWidth = (794 * density).toInt()
                val viewHeight = (1123 * density).toInt()
                webView.measure(
                    View.MeasureSpec.makeMeasureSpec(viewWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(viewHeight, View.MeasureSpec.EXACTLY)
                )
                webView.layout(0, 0, viewWidth, viewHeight)

                var pageFinishedHandled = false
                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (pageFinishedHandled) return
                        pageFinishedHandled = true
                        // Handler, not View.postDelayed: a detached View queues the runnable
                        // until it is attached, which never happens here.
                        mainHandler.postDelayed({
                            fun startPrintJob() {
                                try {
                                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                                    if (printManager == null) {
                                        Toast.makeText(
                                            context,
                                            "خدمة الطباعة غير متاحة على هذا الجهاز",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        return
                                    }
                                    val printAdapter = webView.createPrintDocumentAdapter(jobName)
                                    val printAttributes = PrintAttributes.Builder()
                                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                        .build()
                                    printManager.print(jobName, printAdapter, printAttributes)
                                } catch (t: Throwable) {
                                    Toast.makeText(
                                        context,
                                        "تعذر بدء الطباعة: " + (t.message ?: "خطأ غير معروف"),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                            // Size the header values one last time, now that the fonts and the
                            // layout are final, and only then hand the page to the print adapter.
                            try {
                                webView.evaluateJavascript(
                                    "(function(){try{if(window.__agroFit){window.__agroFit();}}catch(e){}return 'ok';})()"
                                ) { startPrintJob() }
                            } catch (t: Throwable) {
                                startPrintJob()
                            }
                        }, 500L)
                    }
                }
                webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
            } catch (t: Throwable) {
                Toast.makeText(
                    context,
                    "تعذر بدء الطباعة: " + (t.message ?: "خطأ غير معروف"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    /**
     * Shares HTML document as a real PDF file (falling back to bitmap PDF, then HTML if needed).
     */
    fun shareDocument(context: Context, htmlContent: String, title: String) {
        val mainHandler = Handler(Looper.getMainLooper())
        fun runOnMain(block: () -> Unit) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                block()
            } else {
                mainHandler.post(block)
            }
        }

        val safeTitle = title.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "document" }
        val file = File(context.cacheDir, "$safeTitle.pdf")

        fun shareHtmlFallback() {
            runOnMain {
                Toast.makeText(context, "تعذر إنشاء PDF، تمت مشاركة نسخة HTML", Toast.LENGTH_SHORT).show()
                try {
                    val htmlFile = File(context.cacheDir, "$safeTitle.html")
                    FileOutputStream(htmlFile).use { out ->
                        out.write(htmlContent.toByteArray(StandardCharsets.UTF_8))
                    }
                    val uri: Uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        htmlFile
                    )
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        type = "text/html"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(sendIntent, "مشاركة المستند").apply {
                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                } catch (_: Exception) {
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, htmlContent)
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        type = "text/plain"
                    }
                    val chooser = Intent.createChooser(sendIntent, "مشاركة المستند").apply {
                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                }
            }
        }

        fun sharePdfSuccess() {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                type = "application/pdf"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "مشاركة المستند").apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }

        runOnMain {
            Toast.makeText(context, "جاري تجهيز ملف PDF...", Toast.LENGTH_SHORT).show()
        }

        renderHtmlToPdfFile(context, htmlContent, file) { pdfCreated ->
            if (pdfCreated) {
                runOnMain {
                    try {
                        sharePdfSuccess()
                    } catch (_: Throwable) {
                        shareHtmlFallback()
                    }
                }
            } else {
                renderHtmlToBitmap(context, htmlContent) { bitmap ->
                    if (bitmap == null) {
                        shareHtmlFallback()
                    } else {
                        CoroutineScope(Dispatchers.IO).launch {
                            val bmpPdfOk = try {
                                writePdfFromBitmap(bitmap, file)
                            } catch (_: Throwable) {
                                false
                            } finally {
                                try {
                                    bitmap.recycle()
                                } catch (_: Throwable) {
                                }
                            }
                            withContext(Dispatchers.Main) {
                                if (bmpPdfOk && file.exists() && file.length() > 0L) {
                                    try {
                                        sharePdfSuccess()
                                    } catch (_: Throwable) {
                                        shareHtmlFallback()
                                    }
                                } else {
                                    shareHtmlFallback()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun renderHtmlToPdfFile(
        context: Context,
        html: String,
        outFile: File,
        onDone: (Boolean) -> Unit
    ) {
        val finished = AtomicBoolean(false)
        val mainHandler = Handler(Looper.getMainLooper())
        var activeWebView: WebView? = null

        fun finishOnce(success: Boolean) {
            mainHandler.post {
                try {
                    activeWebView?.destroy()
                } catch (_: Throwable) {
                }
                activeWebView = null
            }
            if (finished.compareAndSet(false, true)) {
                onDone(success)
            }
        }

        mainHandler.post {
            try {
                val webView = WebView(context)
                activeWebView = webView
                webView.settings.javaScriptEnabled = true
                webView.setBackgroundColor(android.graphics.Color.WHITE)

                var pageFinishedHandled = false
                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (pageFinishedHandled) return
                        pageFinishedHandled = true
                        mainHandler.postDelayed({
                            try {
                                val currentView = activeWebView ?: view
                                if (currentView == null) {
                                    finishOnce(false)
                                    return@postDelayed
                                }
                                val jobName = outFile.nameWithoutExtension.ifBlank { "document" }
                                val adapter = currentView.createPrintDocumentAdapter(jobName)
                                AgroPdfWriter.write(adapter, outFile) { ok ->
                                    mainHandler.post {
                                        try {
                                            activeWebView?.destroy()
                                        } catch (_: Throwable) {
                                        }
                                        activeWebView = null
                                        val valid = try {
                                            ok && outFile.exists() && outFile.length() > 0L
                                        } catch (_: Throwable) {
                                            false
                                        }
                                        if (finished.compareAndSet(false, true)) {
                                            onDone(valid)
                                        }
                                    }
                                }
                            } catch (_: Throwable) {
                                finishOnce(false)
                            }
                        }, 500L)
                    }
                }
                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            } catch (_: Throwable) {
                finishOnce(false)
            }
        }
    }

    private fun renderHtmlToBitmap(
        context: Context,
        html: String,
        onBitmap: (Bitmap?) -> Unit
    ) {
        val finished = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        var activeWebView: WebView? = null

        fun finishOnce(bitmap: Bitmap?) {
            handler.post {
                try {
                    activeWebView?.destroy()
                } catch (_: Throwable) {
                }
                activeWebView = null
            }
            if (finished.compareAndSet(false, true)) {
                onBitmap(bitmap)
            } else {
                try {
                    bitmap?.recycle()
                } catch (_: Throwable) {
                }
            }
        }

        handler.post {
            try {
                val width = 794
                val minHeight = 1123

                val bodyPaddingCss = if (html.contains("agro-unified-doc")) "0" else "24px 32px"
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
                                padding: $bodyPaddingCss !important;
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
                                finishOnce(null)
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

                                    finishOnce(bitmap)
                                } catch (_: Throwable) {
                                    finishOnce(null)
                                }
                            }
                        }, 500L)
                    }
                }

                webView.loadDataWithBaseURL("file:///android_asset/", imageHtml, "text/html", "UTF-8", null)
            } catch (_: Throwable) {
                finishOnce(null)
            }
        }
    }

    private fun writePdfFromBitmap(bitmap: Bitmap, outFile: File): Boolean {
        val pageWidth = 595
        val pageHeight = 842
        val sliceHeightPx = bitmap.width * 842f / 595f
        if (bitmap.width <= 0 || bitmap.height <= 0 || sliceHeightPx <= 0f) return false

        fun isRegionAllWhite(bmp: Bitmap, startY: Int, endY: Int): Boolean {
            val row = IntArray(bmp.width)
            for (y in startY until endY) {
                bmp.getPixels(row, 0, bmp.width, 0, y, bmp.width, 1)
                for (px in row) {
                    val alpha = px ushr 24
                    if (alpha != 0 && (px and 0x00FFFFFF) != 0x00FFFFFF) {
                        return false
                    }
                }
            }
            return true
        }

        val pdfDocument = PdfDocument()
        try {
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val widthScale = pageWidth.toFloat() / bitmap.width.toFloat()
            var top = 0f
            var pageNumber = 1

            while (top < bitmap.height) {
                val srcTop = top.toInt()
                val srcBottom = minOf(bitmap.height, ceil((top + sliceHeightPx).toDouble()).toInt())
                val sliceH = srcBottom - srcTop
                if (sliceH <= 0) break

                val isLastSlice = srcBottom >= bitmap.height
                if (pageNumber > 1 && isLastSlice && isRegionAllWhite(bitmap, srcTop, srcBottom)) {
                    break
                }

                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                page.canvas.drawColor(android.graphics.Color.WHITE)

                val srcRect = Rect(0, srcTop, bitmap.width, srcBottom)
                val dstRect = RectF(0f, 0f, pageWidth.toFloat(), sliceH * widthScale)
                page.canvas.drawBitmap(bitmap, srcRect, dstRect, paint)
                pdfDocument.finishPage(page)

                top += sliceHeightPx
                pageNumber++
            }

            FileOutputStream(outFile).use { out ->
                pdfDocument.writeTo(out)
                out.flush()
            }
            return outFile.exists() && outFile.length() > 0L
        } finally {
            try {
                pdfDocument.close()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Renders invoice HTML into a Bitmap via offscreen WebView and saves as PNG
     * into MediaStore gallery under Pictures/AgroCortex (no runtime permission needed on Android 10+).
     */
    fun saveInvoiceAsImage(
        context: Context,
        html: String,
        invoiceNumber: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        val safeNum = invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "inv" }
        val filename = "invoice_${safeNum}.png"
        renderAndSaveHtmlAsImage(context, html, filename, onResult)
    }

    fun saveMergedInvoicesAsImage(
        context: Context,
        html: String,
        customerName: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        val safeName = customerName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "customer" }
        val filename = "فواتير_${safeName}.png"
        renderAndSaveHtmlAsImage(context, html, filename, onResult)
    }

    /**
     * Renders customer account statement HTML into a Bitmap via offscreen WebView and saves as PNG
     * into MediaStore gallery under Pictures/AgroCortex with name statement_<customer name>.png
     */
    fun saveStatementAsImage(
        context: Context,
        html: String,
        customerName: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        val safeName = customerName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "customer" }
        val filename = "statement_${safeName}.png"
        renderAndSaveHtmlAsImage(context, html, filename, onResult)
    }

    /**
     * Renders customer account statement HTML into a Bitmap via offscreen WebView,
     * writes it as a PNG into context.cacheDir, and shares it via Android FileProvider share sheet.
     */
    fun shareStatementAsImage(
        context: Context,
        html: String,
        customerName: String
    ) {
        val mainHandler = Handler(Looper.getMainLooper())
        fun runOnMain(block: () -> Unit) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                block()
            } else {
                mainHandler.post(block)
            }
        }

        val safeName = customerName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "customer" }
        val outFile = File(context.cacheDir, "statement_${safeName}.png")

        runOnMain {
            Toast.makeText(context, "جاري تجهيز صورة كشف الحساب...", Toast.LENGTH_SHORT).show()
        }

        renderHtmlToBitmap(context, html) { bitmap ->
            if (bitmap == null) {
                runOnMain {
                    Toast.makeText(context, "تعذر تجهيز صورة كشف الحساب", Toast.LENGTH_SHORT).show()
                }
                return@renderHtmlToBitmap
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
                                putExtra(Intent.EXTRA_SUBJECT, "كشف حساب $customerName")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = Intent.createChooser(sendIntent, "كشف حساب $customerName").apply {
                                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(chooser)
                        } catch (_: Throwable) {
                            Toast.makeText(context, "تعذر مشاركة صورة كشف الحساب", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, "تعذر حفظ صورة كشف الحساب للمشاركة", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    fun saveVisitsReportAsImage(
        context: Context,
        html: String,
        dateLabel: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        val safeDate = toWesternDigits(dateLabel.trim())
            .replace("/", "-")
            .replace(Regex("""[\\:*?"<>|]"""), "_")
            .ifBlank { "report" }
        val filename = "visits_${safeDate}.png"
        renderAndSaveHtmlAsImage(context, html, filename, onResult)
    }

    private fun renderAndSaveHtmlAsImage(
        context: Context,
        html: String,
        filename: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        val handler = Handler(Looper.getMainLooper())
        handler.post {
            try {
                val width = 794
                val minHeight = 1123

                // Inject A4 fixed viewport & width override without modifying the original print/PDF HTML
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

                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        handler.postDelayed({
                            val currentView = view ?: return@postDelayed
                            currentView.evaluateJavascript("Math.max(document.body.scrollHeight, document.documentElement.scrollHeight)") { heightStr ->
                                try {
                                    val parsedHeight = heightStr?.replace("\"", "")?.toDoubleOrNull()?.toInt()
                                    val measuredHeight = currentView.measuredHeight
                                    val contentHeight = Math.max(minHeight, Math.max(parsedHeight ?: 0, measuredHeight))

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

                                    CoroutineScope(Dispatchers.IO).launch {
                                        var uri: Uri? = null
                                        try {
                                            val contentValues = ContentValues().apply {
                                                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                                                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AgroCortex")
                                                    put(MediaStore.Images.Media.IS_PENDING, 1)
                                                }
                                            }
                                            val resolver = context.contentResolver
                                            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                                            if (uri != null) {
                                                resolver.openOutputStream(uri)?.use { out ->
                                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                                                    out.flush()
                                                }
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                    contentValues.clear()
                                                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                                                    resolver.update(uri, contentValues, null, null)
                                                }
                                                withContext(Dispatchers.Main) {
                                                    onResult(true, null)
                                                }
                                            } else {
                                                withContext(Dispatchers.Main) {
                                                    onResult(false, "تعذر إنشاء ملف الصورة")
                                                }
                                            }
                                        } catch (e: Exception) {
                                            if (uri != null) {
                                                try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                                            }
                                            withContext(Dispatchers.Main) {
                                                onResult(false, e.localizedMessage ?: "حدث خطأ أثناء حفظ الصورة")
                                            }
                                        } finally {
                                            bitmap.recycle()
                                        }
                                    }
                                } catch (e: Exception) {
                                    onResult(false, e.localizedMessage ?: "حدث خطأ أثناء رسم الصورة")
                                }
                            }
                        }, 500)
                    }
                }

                webView.loadDataWithBaseURL("file:///android_asset/", imageHtml, "text/html", "UTF-8", null)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "تعذر تهيئة عرض الصورة")
            }
        }
    }

    /**
     * Excel CSV Export with UTF-8 BOM, RTL Arabic column headers,
     * cleanly openable directly in Microsoft Excel without encoding problems.
     */
    fun exportToExcelCsv(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): Uri {
        val file = File(context.cacheDir, "$fileName.csv")
        FileOutputStream(file).use { fos ->
            // Write UTF-8 BOM
            fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            val headerLine = headers.joinToString(",") { escapeCsv(it) } + "\n"
            fos.write(headerLine.toByteArray(StandardCharsets.UTF_8))
            for (row in rows) {
                val rowLine = row.joinToString(",") { escapeCsv(it) } + "\n"
                fos.write(rowLine.toByteArray(StandardCharsets.UTF_8))
            }
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Full Multi-Sheet Excel SpreadsheetML Workbook (.xls/.xlsx compatible):
     * Exports products, inventory, sales, customers, payments, debts, incoming, outgoing.
     * Contains <DisplayRightToLeft/> so sheets open in Arabic RTL mode in Microsoft Excel.
     */
    fun exportComprehensiveExcelWorkbook(
        context: Context,
        products: List<ProductVariant>,
        invoices: List<Invoice>,
        customers: List<Customer>,
        payments: List<PaymentRecord>,
        movements: List<StockMovement>,
        settings: UserSettings,
        experiments: List<Experiment> = emptyList(),
        rawMaterials: List<RawMaterial> = emptyList(),
        suppliers: List<Supplier> = emptyList(),
        rawIncoming: List<RawIncoming> = emptyList(),
        outgoingVouchers: List<OutgoingVoucher> = emptyList()
    ): Uri {
        val currency = if (settings.currencyLabel.isNotBlank()) settings.currencyLabel else "جنيه"
        val activeInvoices = invoices.filter { it.isActive() }

        // Sheet 1: الأصناف (Products)
        val productsSheet = buildXmlWorksheet(
            name = "الأصناف",
            headers = listOf("الصنف", "الحجم", "التصنيف", "الرصيد بالمخزن", "الحد الأدنى", "سعر العميل ($currency)", "سعر المزارع ($currency)", "حالة المخزون"),
            rows = products.map { p ->
                listOf(
                    AgroFormatter.formatVariantLabel(p),
                    p.sizeLabel(),
                    p.category,
                    p.quantity.toString(),
                    p.minStock.toString(),
                    p.customerPrice.toString(),
                    p.farmerPrice.toString(),
                    p.stockStatus().labelAr
                )
            }
        )

        // Sheet 2: المخزون (Inventory)
        val inventorySheet = buildXmlWorksheet(
            name = "المخزون",
            headers = listOf("الصنف", "الحجم", "الرصيد الفعلي بالمخزن", "الحد الأدنى", "الحالة", "إجمالي قيمة المخزون بسعر العميل ($currency)"),
            rows = products.map { p ->
                listOf(
                    AgroFormatter.formatVariantLabel(p),
                    p.sizeLabel(),
                    p.quantity.toString(),
                    p.minStock.toString(),
                    p.stockStatus().labelAr,
                    (p.quantity * p.customerPrice).toString()
                )
            }
        )

        // Sheet 3: المبيعات (Sales)
        val salesSheet = buildXmlWorksheet(
            name = "المبيعات",
            headers = listOf("رقم الفاتورة", "التاريخ", "العميل", "الهاتف", "نوع البيع", "المصدر", "إجمالي الفاتورة ($currency)", "المدفوع ($currency)", "المتبقي ($currency)", "طريقة السداد"),
            rows = activeInvoices.map { inv ->
                listOf(
                    inv.internalNumber,
                    inv.date,
                    inv.customerSnapshot.name,
                    inv.customerSnapshot.phone,
                    inv.saleTypeLabelAr(),
                    inv.sourceLabelAr(),
                    inv.total.toString(),
                    inv.paidAmount.toString(),
                    inv.remaining.toString(),
                    inv.paymentMethodLabelAr()
                )
            }
        )

        // Sheet 4: العملاء (Customers)
        val customersSheet = buildXmlWorksheet(
            name = "العملاء",
            headers = listOf("الاسم", "النوع", "الهاتف", "العنوان", "إجمالي المشتريات ($currency)", "إجمالي المدفوع ($currency)", "المديونية المتبقية ($currency)"),
            rows = customers.map { c ->
                val custInvs = activeInvoices.filter { it.customerId == c.id }
                val sales = custInvs.sumOf { it.total }
                val paid = custInvs.sumOf { it.paidAmount }
                val debt = custInvs.sumOf { it.remaining }
                listOf(
                    c.name,
                    c.type,
                    c.phone,
                    c.address,
                    sales.toString(),
                    paid.toString(),
                    debt.toString()
                )
            }
        )

        // Sheet 5: المدفوعات (Payments)
        val paymentsSheet = buildXmlWorksheet(
            name = "المدفوعات",
            headers = listOf("العميل", "التاريخ", "رقم الفاتورة", "المبلغ ($currency)", "النوع", "ملاحظات السداد"),
            rows = payments.filter { !it.voided }.map { p ->
                listOf(
                    p.customerNameSnapshot,
                    p.date,
                    p.invoiceInternalNumberSnapshot,
                    p.amount.toString(),
                    p.kindLabelAr(),
                    p.methodNote
                )
            }
        )

        // Sheet 6: المديونيات (Debts)
        val debtsList = customers.mapNotNull { c ->
            val custInvs = activeInvoices.filter { it.customerId == c.id }
            val debt = custInvs.sumOf { it.remaining }
            if (debt > 0) {
                listOf(c.name, c.type, c.phone, c.address, debt.toString())
            } else null
        }
        val debtsSheet = buildXmlWorksheet(
            name = "المديونيات",
            headers = listOf("اسم العميل", "النوع", "الهاتف", "العنوان", "المديونية المستحقة ($currency)"),
            rows = debtsList
        )

        // Sheet 7: الوارد (Incoming)
        val incomingMovements = movements.filter { it.type == "incoming" }
        val incomingSheet = buildXmlWorksheet(
            name = "الوارد",
            headers = listOf("الصنف", "الحجم", "الكمية الواردة", "التاريخ", "المورد / الجهة", "الرصيد قبل", "الرصيد بعد", "ملاحظات"),
            rows = incomingMovements.map { m ->
                listOf(
                    AgroFormatter.formatVariantLabelFromSnapshot(m.productName, m.sizeLabel),
                    m.sizeLabel,
                    m.quantityChange.toString(),
                    m.date,
                    m.party,
                    m.quantityBefore.toString(),
                    m.quantityAfter.toString(),
                    m.notes
                )
            }
        )

        // Sheet 8: الصادر (Outgoing)
        val outgoingMovements = movements.filter { it.type == "outgoing" }
        val outgoingSheet = buildXmlWorksheet(
            name = "الصادر",
            headers = listOf("الصنف", "الحجم", "الكمية الصادرة", "التاريخ", "الجهة / الوجهة", "الرصيد قبل", "الرصيد بعد", "ملاحظات"),
            rows = outgoingMovements.map { m ->
                listOf(
                    AgroFormatter.formatVariantLabelFromSnapshot(m.productName, m.sizeLabel),
                    m.sizeLabel,
                    m.quantityChange.toString(),
                    m.date,
                    m.party,
                    m.quantityBefore.toString(),
                    m.quantityAfter.toString(),
                    m.notes
                )
            }
        )

        // Sheet 9: التجارب الحقلية (Experiments)
        val experimentsSheet = if (experiments.isNotEmpty()) {
            buildXmlWorksheet(
                name = "التجارب الحقلية",
                headers = listOf("رقم التجربة", "النوع", "المصدر", "صاحب التجربة", "رقم المعاملة", "المحصول", "المكان", "المساحة", "التاريخ", "العينات المستخدمة", "ملاحظات"),
                rows = experiments.map { exp ->
                    val samplesStr = exp.samples.joinToString(" | ") { "${AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel)} (${AgroFormatter.formatQuantity(it.quantity)} عبوة)" }
                    listOf(
                        exp.internalNumber,
                        exp.type,
                        exp.source,
                        exp.ownerName,
                        exp.treatmentNumber,
                        exp.cropType,
                        exp.location,
                        exp.areaLabel(),
                        exp.date,
                        samplesStr,
                        exp.notes
                    )
                }
            )
        } else ""

        // Sheet 10: المواد الخام (Raw Materials & Balances)
        val rawMaterialsSheet = if (rawMaterials.isNotEmpty()) {
            buildXmlWorksheet(
                name = "المواد الخام",
                headers = listOf("المادة الخام", "الوحدة", "إجمالي الوارد المسجل", "ملاحظات"),
                rows = rawMaterials.map { rm ->
                    val totalQty = rawIncoming.filter { it.rawMaterialId == rm.id }.sumOf { it.quantity }
                    listOf(
                        rm.name,
                        rm.unit,
                        totalQty.toString(),
                        rm.notes
                    )
                }
            )
        } else ""

        // Sheet 11: الموردين (Suppliers)
        val suppliersSheet = if (suppliers.isNotEmpty()) {
            buildXmlWorksheet(
                name = "الموردين",
                headers = listOf("اسم المورد", "الهاتف", "إجمالي التوريدات ($currency)", "الآجل غير المسدد ($currency)", "ملاحظات"),
                rows = suppliers.map { s ->
                    val purchases = s.totalPurchases(rawIncoming)
                    val credit = s.totalCredit(rawIncoming)
                    listOf(
                        s.name,
                        s.phone,
                        purchases.toString(),
                        credit.toString(),
                        s.notes
                    )
                }
            )
        } else ""

        // Sheet 12: وارد المواد الخام (Raw Incoming)
        val rawIncomingSheet = if (rawIncoming.isNotEmpty()) {
            buildXmlWorksheet(
                name = "وارد المواد الخام",
                headers = listOf("المادة الخام", "المورد", "هاتف المورد", "الكمية", "سعر الوحدة ($currency)", "إجمالي التكلفة ($currency)", "التاريخ", "طريقة الدفع", "ملاحظات"),
                rows = rawIncoming.map { r ->
                    listOf(
                        r.rawMaterialNameSnapshot,
                        r.supplierNameSnapshot,
                        r.supplierPhoneSnapshot,
                        r.quantity.toString(),
                        r.unitPrice.toString(),
                        r.totalCost.toString(),
                        r.date,
                        r.paymentMethod,
                        r.notes
                    )
                }
            )
        } else ""

        // Sheet 13: أذونات الصادر (Outgoing Vouchers)
        val outgoingVouchersSheet = if (outgoingVouchers.isNotEmpty()) {
            buildXmlWorksheet(
                name = "أذونات الصادر",
                headers = listOf("رقم الإذن", "التاريخ", "المسؤول عن العملية", "نوع الصادر", "الوجهة / السبب", "الأصناف المنصرفة", "قيمة العملية ($currency)", "ملاحظات"),
                rows = outgoingVouchers.map { ov ->
                    val itemsStr = ov.items.joinToString(" | ") { "${AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel)} x ${AgroFormatter.formatQuantity(it.quantity)}${if (it.quantityNote.isNotBlank()) " [${it.quantityNote}]" else ""}" }
                    listOf(
                        ov.internalNumber,
                        ov.date,
                        ov.officerInCharge,
                        ov.categoryLabelAr(),
                        ov.destinationReason,
                        itemsStr,
                        if (ov.totalValue > 0) ov.totalValue.toString() else "—",
                        ov.notes
                    )
                }
            )
        } else ""

        val fullXml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <?mso-application progid="Excel.Sheet"?>
        <Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
         xmlns:o="urn:schemas-microsoft-com:office:office"
         xmlns:x="urn:schemas-microsoft-com:office:excel"
         xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet"
         xmlns:html="http://www.w3.org/TR/REC-html40">
         <Styles>
          <Style ss:ID="Default" ss:Name="Normal">
           <Alignment ss:Vertical="Center"/>
           <Font ss:FontName="Segoe UI" ss:Size="11" ss:Color="#000000"/>
          </Style>
          <Style ss:ID="Header">
           <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
           <Font ss:FontName="Segoe UI" ss:Size="11" ss:Color="#FFFFFF" ss:Bold="1"/>
           <Interior ss:Color="#14532D" ss:Pattern="Solid"/>
          </Style>
          <Style ss:ID="Cell">
           <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
           <Font ss:FontName="Segoe UI" ss:Size="10" ss:Color="#0F172A"/>
          </Style>
         </Styles>
         $productsSheet
         $inventorySheet
         $salesSheet
         $customersSheet
         $paymentsSheet
         $debtsSheet
         $incomingSheet
         $outgoingSheet
         $experimentsSheet
         $rawMaterialsSheet
         $suppliersSheet
         $rawIncomingSheet
         $outgoingVouchersSheet
        </Workbook>
        """.trimIndent()

        val file = File(context.cacheDir, "سجلات_أجرو_كورتكس_شامل.xls")
        FileOutputStream(file).use { out ->
            out.write(fullXml.toByteArray(StandardCharsets.UTF_8))
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun buildXmlWorksheet(name: String, headers: List<String>, rows: List<List<String>>): String {
        val headerCells = headers.joinToString("") {
            """<Cell ss:StyleID="Header"><Data ss:Type="String">${escapeXml(it)}</Data></Cell>"""
        }
        val headerRow = "<Row ss:Height=\"24\">$headerCells</Row>"

        val dataRows = rows.joinToString("\n") { row ->
            val cells = row.joinToString("") { cellVal ->
                val isNum = cellVal.toDoubleOrNull() != null
                if (isNum) {
                    """<Cell ss:StyleID="Cell"><Data ss:Type="Number">$cellVal</Data></Cell>"""
                } else {
                    """<Cell ss:StyleID="Cell"><Data ss:Type="String">${escapeXml(cellVal)}</Data></Cell>"""
                }
            }
            "<Row ss:Height=\"20\">$cells</Row>"
        }

        return """
        <Worksheet ss:Name="${escapeXml(name)}">
         <WorksheetOptions xmlns="urn:schemas-microsoft-com:office:excel">
          <DisplayRightToLeft/>
         </WorksheetOptions>
         <Table>
          $headerRow
          $dataRows
         </Table>
        </Worksheet>
        """.trimIndent()
    }

    fun buildExperimentSheetHtml(experiment: Experiment, settings: UserSettings): String {
        val phone1 = settings.phone1.ifBlank { "01200033651" }
        val phone2 = settings.phone2.ifBlank { "01287755471" }

        val samplesRows = experiment.samples.mapIndexed { idx, item ->
            val formattedProduct = AgroFormatter.formatVariantLabelFromSnapshot(item.productName, item.sizeLabel)
            """
            <tr>
                <td style="text-align: center; font-weight: bold;">${idx + 1}</td>
                <td style="font-weight: 600;"><bdi dir="rtl">${escape(formattedProduct)}</bdi></td>
                <td style="text-align: center;">${escape(item.sizeLabel)}</td>
                <td style="text-align: center; font-weight: bold;">${AgroFormatter.formatQuantity(item.quantity)}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        return """
        <!DOCTYPE html>
        <html dir="rtl" lang="ar">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>استمارة تجربة حقلية - ${escape(experiment.internalNumber)}</title>
            <style>
                @page { 
                    size: A4 portrait; 
                    margin: 15mm; 
                }
                * { box-sizing: border-box; }
                body {
                    font-family: 'Cairo', 'Segoe UI', Tahoma, Arial, sans-serif;
                    margin: 0;
                    padding: 12px;
                    color: #0f172a;
                    direction: rtl;
                    text-align: right;
                    background: #ffffff;
                }
                .header {
                    text-align: center;
                    border-bottom: 2.5px solid #14532d;
                    padding-bottom: 12px;
                    margin-bottom: 16px;
                }
                .header img.logo {
                    height: 52px;
                    width: 52px;
                    object-fit: contain;
                    margin-bottom: 6px;
                    border-radius: 8px;
                }
                .header h1 {
                    margin: 0;
                    font-size: 24px;
                    color: #14532d;
                    font-weight: 800;
                }
                .header h2 {
                    margin: 2px 0 0 0;
                    font-size: 14px;
                    color: #15803d;
                    letter-spacing: 2px;
                    font-weight: 700;
                }
                .header p.tagline {
                    margin: 4px 0 0 0;
                    font-size: 13px;
                    color: #475569;
                    font-weight: 600;
                }
                .header .phones {
                    margin-top: 6px;
                    font-size: 13px;
                    color: #1e293b;
                    font-weight: bold;
                    direction: ltr;
                    display: inline-block;
                }
                .title {
                    text-align: center;
                    font-size: 20px;
                    font-weight: 800;
                    color: #14532d;
                    margin: 14px 0 16px 0;
                    text-decoration: underline;
                    letter-spacing: 1px;
                }
                .info-grid {
                    background: #f8fafc;
                    border: 1.5px solid #cbd5e1;
                    border-radius: 8px;
                    padding: 14px 18px;
                    margin-bottom: 20px;
                    display: grid;
                    grid-template-columns: 1fr 1fr;
                    gap: 10px;
                }
                .info-item {
                    font-size: 14px;
                    line-height: 1.6;
                }
                .info-item strong {
                    color: #14532d;
                }
                table {
                    width: 100%;
                    border-collapse: collapse;
                    margin-top: 14px;
                    font-size: 14px;
                }
                th, td {
                    border: 1.5px solid #94a3b8;
                    padding: 10px 12px;
                }
                th {
                    background-color: #14532d;
                    color: #ffffff;
                    font-weight: 700;
                    text-align: center;
                }
                tr:nth-child(even) { background-color: #f8fafc; }
                .notes-box {
                    margin-top: 20px;
                    border: 1px dashed #94a3b8;
                    padding: 12px;
                    border-radius: 6px;
                    font-size: 13px;
                    background: #fbfcfd;
                }
                .signatures {
                    margin-top: 40px;
                    display: flex;
                    justify-content: space-between;
                    padding: 0 40px;
                    font-weight: bold;
                    color: #334155;
                }
            </style>
        </head>
        <body>
            <div class="header" style="display: flex; justify-content: space-between; align-items: center; border-bottom: 2.5px solid #14532d; padding-bottom: 8px; margin-bottom: 12px;">
                <div>
                    <img src="${AgroPrintLogos.LOGO_RIGHT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                </div>
                <div style="text-align: center; flex: 1;">
                    <h1 style="margin: 0; font-size: 20px; color: #14532d;">${escape(settings.companyNameAr.ifBlank { "أجرو كورتكس للأسمدة والمخصبات الزراعية" })}</h1>
                    <h2 style="margin: 2px 0 0 0; font-size: 13px; color: #475569; letter-spacing: 1.5px;">${escape(settings.companyNameEn.ifBlank { "AGRO CORTEX" })}</h2>
                    <p class="tagline" style="margin: 2px 0 0 0; font-size: 12px; color: #16a34a;">${escape(settings.tagline.ifBlank { "الأسمدة والمخصبات الزراعية" })}</p>
                    <div class="phones" style="margin-top: 3px; font-size: 11px; color: #64748b;">$phone1 &nbsp;|&nbsp; $phone2</div>
                </div>
                <div>
                    <img src="${AgroPrintLogos.LOGO_LEFT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                </div>
            </div>

            <div class="title">استمارة تنفيذ تجربة حقلية (${escape(experiment.internalNumber)})</div>

            <div class="info-grid">
                <div class="info-item"><strong>رقم التجربة:</strong> ${escape(experiment.internalNumber)}</div>
                <div class="info-item"><strong>نوع التجربة:</strong> ${escape(experiment.type)}</div>
                <div class="info-item"><strong>مصدر العينات:</strong> ${escape(experiment.source)}</div>
                <div class="info-item"><strong>التاريخ:</strong> ${escape(experiment.date)}</div>
                <div class="info-item"><strong>المكان:</strong> ${escape(experiment.location)}</div>
                <div class="info-item"><strong>المساحة:</strong> ${escape(experiment.areaLabel())}</div>
                <div class="info-item"><strong>نوع المحصول:</strong> ${escape(experiment.cropType)}</div>
                <div class="info-item"><strong>صاحب التجربة:</strong> ${escape(experiment.ownerName)}</div>
                <div class="info-item"><strong>رقم المعاملة:</strong> ${escape(experiment.treatmentNumber.ifBlank { "-" })}</div>
            </div>

            <h3 style="color: #14532d; margin-top: 18px; margin-bottom: 6px;">العينات المستخدمة في التجربة:</h3>
            <table>
                <thead>
                    <tr>
                        <th style="width: 8%;">م</th>
                        <th>الصنف</th>
                        <th style="width: 24%;">الوحدة</th>
                        <th style="width: 20%;">الكمية</th>
                    </tr>
                </thead>
                <tbody>
                    $samplesRows
                </tbody>
            </table>

            ${if (experiment.notes.isNotBlank()) """
            <div class="notes-box">
                <strong>ملاحظات التجربة:</strong> ${escape(experiment.notes)}
            </div>
            """ else ""}

            <div class="signatures">
                <div>توقيع المشرف الفني: ....................</div>
                <div>توقيع صاحب التجربة / المزارع: ....................</div>
            </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun buildExperimentsReportHtml(experiments: List<Experiment>, settings: UserSettings): String {
        val phone1 = settings.phone1.ifBlank { "01200033651" }
        val phone2 = settings.phone2.ifBlank { "01287755471" }

        val rows = experiments.mapIndexed { idx, exp ->
            val samplesSummary = exp.samples.joinToString("<br>") { "<bdi dir=\"rtl\">${escape(AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel))}</bdi> (${AgroFormatter.formatQuantity(it.quantity)} عبوة)" }
            """
            <tr>
                <td style="text-align: center;">${idx + 1}</td>
                <td style="font-weight: bold; text-align: center;">${escape(exp.internalNumber)}</td>
                <td style="text-align: center;">${escape(exp.type)}</td>
                <td style="text-align: center;">${escape(exp.source)}</td>
                <td>${escape(exp.ownerName)}</td>
                <td>${escape(exp.cropType)}</td>
                <td>${escape(exp.location)}</td>
                <td style="text-align: center;">${escape(exp.areaLabel())}</td>
                <td style="text-align: center;">${escape(exp.date)}</td>
                <td>$samplesSummary</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        return """
        <!DOCTYPE html>
        <html dir="rtl" lang="ar">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>تقرير التجارب الحقلية الشامل</title>
            <style>
                @page { size: A4 landscape; margin: 12mm; }
                * { box-sizing: border-box; }
                body {
                    font-family: 'Cairo', 'Segoe UI', Tahoma, Arial, sans-serif;
                    margin: 0; padding: 12px; color: #0f172a; direction: rtl; text-align: right; background: #ffffff;
                }
                .header { text-align: center; border-bottom: 2px solid #14532d; padding-bottom: 10px; margin-bottom: 14px; }
                .header img.logo { height: 48px; width: 48px; object-fit: contain; margin-bottom: 4px; border-radius: 8px; }
                .header h1 { margin: 0; font-size: 22px; color: #14532d; }
                .header h2 { margin: 2px 0 0 0; font-size: 13px; color: #15803d; letter-spacing: 2px; }
                .header p.tagline { margin: 4px 0 0 0; font-size: 12px; color: #475569; }
                .report-title { text-align: center; font-size: 18px; font-weight: 800; color: #14532d; margin-bottom: 14px; }
                table { width: 100%; border-collapse: collapse; font-size: 12px; }
                th, td { border: 1px solid #cbd5e1; padding: 6px 8px; }
                th { background: #14532d; color: #ffffff; text-align: center; }
                tr:nth-child(even) { background: #f8fafc; }
            </style>
        </head>
        <body>
            <div class="header" style="display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #14532d; padding-bottom: 8px; margin-bottom: 12px;">
                <div>
                    <img src="${AgroPrintLogos.LOGO_RIGHT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                </div>
                <div style="text-align: center; flex: 1;">
                    <h1 style="margin: 0; font-size: 20px; color: #14532d;">${escape(settings.companyNameAr)}</h1>
                    <h2 style="margin: 2px 0 0 0; font-size: 13px; color: #475569; letter-spacing: 1.5px;">${escape(settings.companyNameEn)}</h2>
                    <p class="tagline" style="margin: 2px 0 0 0; font-size: 12px; color: #16a34a;">${escape(settings.tagline)} &bull; هاتف: $phone1 &bull; $phone2</p>
                </div>
                <div>
                    <img src="${AgroPrintLogos.LOGO_LEFT_DATA_URI}" style="height: 55px; width: auto; object-fit: contain;" alt="Agro Cortex" />
                </div>
            </div>
            <div class="report-title">تقرير التجارب الحقلية الشامل (عدد التجارب: ${experiments.size})</div>
            <table>
                <thead>
                    <tr>
                        <th>م</th>
                        <th>رقم التجربة</th>
                        <th>النوع</th>
                        <th>المصدر</th>
                        <th>صاحب التجربة</th>
                        <th>المحصول</th>
                        <th>المكان</th>
                        <th>المساحة</th>
                        <th>التاريخ</th>
                        <th>العينات المستخدمة</th>
                    </tr>
                </thead>
                <tbody>
                    $rows
                </tbody>
            </table>
        </body>
        </html>
        """.trimIndent()
    }

    fun exportExperimentsExcel(context: Context, experiments: List<Experiment>): Uri {
        val fileName = "agro-cortex-experiments-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.ENGLISH).format(Date())}.xls"
        val file = File(context.cacheDir, fileName)

        val columns = listOf(
            "رقم التجربة", "النوع", "المصدر", "صاحب التجربة", "رقم المعاملة",
            "المحصول", "المكان", "المساحة", "التاريخ", "العينات المستخدمة", "ملاحظات"
        )
        val rows = experiments.map { exp ->
            val samplesStr = exp.samples.joinToString(" | ") { "${AgroFormatter.formatVariantLabelFromSnapshot(it.productName, it.sizeLabel)} (${AgroFormatter.formatQuantity(it.quantity)} عبوة)" }
            listOf(
                exp.internalNumber,
                exp.type,
                exp.source,
                exp.ownerName,
                exp.treatmentNumber,
                exp.cropType,
                exp.location,
                exp.areaLabel(),
                exp.date,
                samplesStr,
                exp.notes
            )
        }

        val sheet = buildXmlWorksheet("التجارب الحقلية", columns, rows)
        val workbook = """
        <?xml version="1.0" encoding="UTF-8"?>
        <?mso-application progid="Excel.Sheet"?>
        <Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
         xmlns:o="urn:schemas-microsoft-com:office:office"
         xmlns:x="urn:schemas-microsoft-com:office:excel"
         xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet"
         xmlns:html="http://www.w3.org/TR/REC-html40">
         <Styles>
          <Style ss:ID="Default" ss:Name="Normal">
           <Alignment ss:Vertical="Center"/>
           <Font ss:FontName="Segoe UI" ss:Size="11" ss:Color="#000000"/>
          </Style>
          <Style ss:ID="Header">
           <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
           <Font ss:FontName="Segoe UI" ss:Size="11" ss:Color="#FFFFFF" ss:Bold="1"/>
           <Interior ss:Color="#14532D" ss:Pattern="Solid"/>
          </Style>
          <Style ss:ID="Cell">
           <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
           <Font ss:FontName="Segoe UI" ss:Size="10" ss:Color="#0F172A"/>
          </Style>
         </Styles>
         $sheet
        </Workbook>
        """.trimIndent()
        FileOutputStream(file).use { out ->
            out.write(workbook.toByteArray(StandardCharsets.UTF_8))
        }

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareExportedFile(context: Context, uri: Uri, title: String) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            type = if (uri.toString().endsWith(".csv")) "text/csv" else "application/vnd.ms-excel"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "تصدير ومشاركة Excel"))
    }

    private fun escape(text: String): String {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }

    private fun escapeXml(text: String): String {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(",") || escaped.contains("\n") || escaped.contains("\"")) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
