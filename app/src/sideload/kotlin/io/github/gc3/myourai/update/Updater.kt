package io.github.gc3.myourai.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import io.github.gc3.myourai.R
import io.github.gc3.myourai.providers.parseJson
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val LATEST = "https://api.github.com/repos/g-c-3/bionic/releases/latest"

/** Runs only on a tap (connection register 2). Never part of the Play build. */
internal object Updater {
    /** Blocks; call off the main thread. Returns the message to show. */
    fun run(context: Context): Int {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            )
            context.startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return R.string.update_allow
        }
        return try {
            val release = open(LATEST) { parseJson(it.bufferedReader().readText()) } as Map<*, *>
            val code = releaseCode(release["tag_name"] as String) ?: throw IOException("tag")
            val installed = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
            if (code <= installed) return R.string.update_current
            val apk = (release["assets"] as List<*>)
                .map { (it as Map<*, *>)["browser_download_url"] as String }
                .first { it.endsWith(".apk") }
            install(context, apk)
            R.string.update_confirm
        } catch (e: Exception) {
            R.string.update_failed
        }
    }

    /** Android refuses the file unless it is signed with the same key as this app. */
    private fun install(context: Context, url: String) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                open(url) { input ->
                    session.openWrite("update.apk", 0, -1).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                val status = PendingIntent.getBroadcast(
                    context,
                    id,
                    Intent(context, InstallReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or mutable,
                )
                session.commit(status.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    private fun <T> open(url: String, read: (java.io.InputStream) -> T): T {
        if (!url.startsWith("https://")) throw IOException("HTTPS only")
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("User-Agent", "Myour-AI")
            if (connection.responseCode != 200) throw IOException("status ${connection.responseCode}")
            return connection.inputStream.use(read)
        } finally {
            connection.disconnect()
        }
    }
}
