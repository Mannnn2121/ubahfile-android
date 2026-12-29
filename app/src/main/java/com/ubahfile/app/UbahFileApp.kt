package com.ubahfile.app

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.File
import kotlin.concurrent.thread

class UbahFileApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        cleanupOldCache()
    }

    private fun cleanupOldCache() {
        val cache = cacheDir
        thread(isDaemon = true, name = "cache-cleanup") {
            val cutoff = System.currentTimeMillis() - 12L * 60L * 60L * 1000L
            listOf("incoming", "converted").forEach { dirName ->
                val dir = File(cache, dirName)
                if (!dir.exists()) return@forEach
                dir.listFiles()?.forEach { child ->
                    if (child.lastModified() < cutoff) {
                        runCatching { child.deleteRecursively() }
                    }
                }
            }
        }
    }
}
