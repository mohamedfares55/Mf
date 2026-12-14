package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class AgroApplication : Application() {
    companion object {
        lateinit var instance: AgroApplication
            private set

        val instanceOrNull: AgroApplication?
            get() = if (::instance.isInitialized) instance else null
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        try {
            org.osmdroid.config.Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
            org.osmdroid.config.Configuration.getInstance().userAgentValue = packageName
        } catch (e: Exception) { }

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            com.example.crash.CrashStore.save(this, throwable)
            try {
                startActivity(
                    android.content.Intent(this, com.example.crash.CrashActivity::class.java)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {}
            try {
                Thread.sleep(600)
            } catch (_: Exception) {}
            android.os.Process.killProcess(android.os.Process.myPid())
        }

        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
                Log.d("AgroApplication", "FirebaseApp initialized successfully")
            }
        } catch (e: Exception) {
            Log.e("AgroApplication", "Error initializing FirebaseApp: ${e.message}", e)
        }
    }
}
