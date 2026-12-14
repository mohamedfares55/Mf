package com.example.data.util

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.AgroApplication
import java.util.concurrent.ConcurrentHashMap

/**
 * Data URIs for the images and the font embedded in every printed / exported document.
 *
 * The artwork lives in `app/src/main/assets/print/` as real files. Each data URI is
 * built once, at runtime, by Base64-encoding the asset bytes and is then cached.
 * No image is a Kotlin string literal any more: the two header banners were ~400 KB of
 * base64 each, far past the JVM limit of 65,535 bytes per string constant, which is
 * what stopped the build with "UTF-8 string too large".
 *
 * The public property names are unchanged, so [AgroExportAndPrintHelper] keeps working
 * exactly as before.
 */
object AgroPrintLogos {

    private const val TAG = "AgroPrintLogos"
    private const val ASSET_DIR = "print/"

    private const val FILE_BANNER_STATEMENT = "header_banner_statement.png"
    private const val FILE_BANNER_INVOICE = "header_banner_invoice.png"
    private const val FILE_LOGO_RIGHT = "logo_right.png"
    private const val FILE_LOGO_LEFT = "logo_left.png"
    private const val FILE_CAIRO_FONT = "cairo.woff2"

    private const val MIME_PNG = "image/png"
    private const val MIME_WOFF2 = "font/woff2"

    /** Each asset is encoded once and reused; a page embeds up to two banners and two logos. */
    private val cache = ConcurrentHashMap<String, String>()

    /** Header banner artwork for كشف الحساب and the other documents (1592x248). Text is overlaid in HTML. */
    val HEADER_BANNER_STMT_DATA_URI: String
        get() = dataUri(FILE_BANNER_STATEMENT, MIME_PNG)

    /** Header banner artwork for الفواتير (1592x248). Text is overlaid in HTML. */
    val HEADER_BANNER_INV_DATA_URI: String
        get() = dataUri(FILE_BANNER_INVOICE, MIME_PNG)

    /** IMAGE 2: lab flask with leaves and English text ("BUILDING PLANT" & "PROFESIONAL QUALITY"). */
    val LOGO_RIGHT_DATA_URI: String
        get() = dataUri(FILE_LOGO_RIGHT, MIME_PNG)

    /** IMAGE 1: company swirl emblem with Arabic text ("أجرو كورتكس"). */
    val LOGO_LEFT_DATA_URI: String
        get() = dataUri(FILE_LOGO_LEFT, MIME_PNG)

    /** Cairo variable font (weights 200-1000) embedded so printing never depends on the device font. */
    val CAIRO_FONT_DATA_URI: String
        get() = dataUri(FILE_CAIRO_FONT, MIME_WOFF2)

    private fun dataUri(fileName: String, mime: String): String {
        cache[fileName]?.let { return it }

        val context = appContext()
        if (context == null) {
            Log.e(TAG, "No application context, printing without $fileName")
            return ""
        }

        val bytes = try {
            context.assets.open(ASSET_DIR + fileName).use { it.readBytes() }
        } catch (t: Throwable) {
            Log.e(TAG, "Cannot read print asset $fileName", t)
            return ""
        }

        // NO_WRAP keeps the payload on one line, which is what a data URI in HTML/CSS needs.
        val uri = "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        cache[fileName] = uri
        return uri
    }

    private fun appContext(): Context? = try {
        AgroApplication.instanceOrNull
    } catch (t: Throwable) {
        null
    }
}
