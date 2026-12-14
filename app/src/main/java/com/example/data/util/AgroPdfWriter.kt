package android.print

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object AgroPdfWriter {
    fun write(adapter: PrintDocumentAdapter, file: File, onDone: (Boolean) -> Unit) {
        val finished = AtomicBoolean(false)

        fun finishOnce(success: Boolean, pfd: ParcelFileDescriptor? = null) {
            try {
                pfd?.close()
            } catch (_: Throwable) {
            }
            if (finished.compareAndSet(false, true)) {
                onDone(success)
            }
        }

        try {
            val attributes = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                .setMinMargins(PrintAttributes.Margins(400, 300, 400, 300))
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()

            adapter.onLayout(
                null,
                attributes,
                null,
                object : PrintDocumentAdapter.LayoutResultCallback() {
                    override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) {
                        var pfd: ParcelFileDescriptor? = null
                        try {
                            pfd = ParcelFileDescriptor.open(
                                file,
                                ParcelFileDescriptor.MODE_READ_WRITE or
                                    ParcelFileDescriptor.MODE_CREATE or
                                    ParcelFileDescriptor.MODE_TRUNCATE
                            )
                            adapter.onWrite(
                                arrayOf(PageRange.ALL_PAGES),
                                pfd,
                                CancellationSignal(),
                                object : PrintDocumentAdapter.WriteResultCallback() {
                                    override fun onWriteFinished(pages: Array<out PageRange>?) {
                                        finishOnce(true, pfd)
                                    }

                                    override fun onWriteFailed(error: CharSequence?) {
                                        finishOnce(false, pfd)
                                    }

                                    override fun onWriteCancelled() {
                                        finishOnce(false, pfd)
                                    }
                                }
                            )
                        } catch (_: Throwable) {
                            finishOnce(false, pfd)
                        }
                    }

                    override fun onLayoutFailed(error: CharSequence?) {
                        finishOnce(false)
                    }

                    override fun onLayoutCancelled() {
                        finishOnce(false)
                    }
                },
                Bundle()
            )
        } catch (_: Throwable) {
            finishOnce(false)
        }
    }
}
