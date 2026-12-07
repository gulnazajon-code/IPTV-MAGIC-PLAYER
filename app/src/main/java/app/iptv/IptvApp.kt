package app.iptv

import android.app.Application
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class IptvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val version = try {
                    packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"
                } catch (_: Exception) { "unknown" }
                val report = buildString {
                    appendLine("IPTV MAGIC PLAYER crash report")
                    appendLine("Date: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                    appendLine("App: $version")
                    appendLine("Device: ${Build.MODEL}")
                    appendLine("Manufacturer: ${Build.MANUFACTURER}")
                    appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${thread.name}")
                    appendLine()
                    appendLine(error.stackTraceToString())
                    var cause = error.cause
                    var depth = 0
                    while (cause != null && depth < 5) {
                        appendLine()
                        appendLine("Caused by:")
                        appendLine(cause.stackTraceToString())
                        cause = cause.cause
                        depth++
                    }
                }
                File(filesDir, "last_crash.txt").writeText(report)
            } catch (_: Exception) { }
            previous?.uncaughtException(thread, error)
        }
    }
}
