package com.example.crash

import android.content.Context
import android.util.Log
import java.io.File

object CrashStore {
    fun save(context: Context, t: Throwable) {
        try {
            val text = "EXCEPTION: " + t.javaClass.name + "\nMESSAGE: " + (t.message ?: "(none)") + "\n\n" + Log.getStackTraceString(t)
            File(context.filesDir, "last_crash.txt").writeText(text, Charsets.UTF_8)
        } catch (e: Throwable) {
            Log.e("CrashStore", "Failed to save crash log", e)
        }
    }

    fun read(context: Context): String? {
        return try {
            val file = File(context.filesDir, "last_crash.txt")
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        } catch (e: Throwable) {
            Log.e("CrashStore", "Failed to read crash log", e)
            null
        }
    }
}
