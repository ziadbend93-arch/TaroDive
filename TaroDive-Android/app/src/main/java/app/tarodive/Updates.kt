package app.tarodive

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

/** Updates come from the releases of the TaroDive repository on GitHub, and from nowhere else. */
object Updates {
    const val REPO_URL = "https://github.com/ziadbend93-arch/TaroDive"
    const val APK_URL = "$REPO_URL/releases/latest/download/TaroDive.apk"
    private const val LATEST_API = "https://api.github.com/repos/ziadbend93-arch/TaroDive/releases/latest"
    const val CHECK_EVERY_MS = 6 * 60 * 60_000L

    /** The version of the latest release, or null when GitHub gives no answer. */
    suspend fun latest(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(LATEST_API).header("Accept", "application/vnd.github+json").build()
            val call = Http.cloud.newCall(request)
            call.timeout().timeout(15, java.util.concurrent.TimeUnit.SECONDS)
            call.execute().use { res ->
                if (!res.isSuccessful) null else versionIn(JSONObject(res.body.string()).optString("tag_name"))
            }
        }.getOrNull()
    }

    /** "v1.2.0" gives "1.2.0". A tag that is not a version gives null. */
    fun versionIn(tag: String?): String? = tag?.trim()?.removePrefix("v")?.takeIf { it.matches(Regex("\\d+(\\.\\d+)*")) }

    fun isNewer(latest: String?, current: String): Boolean {
        val a = versionIn(latest)?.split('.')?.map { it.toInt() } ?: return false
        val b = versionIn(current)?.split('.')?.map { it.toInt() } ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /**
     * Downloads the APK of the latest release into an install session. Android then asks the user,
     * and accepts the file only when it has the same signature as the installed app.
     */
    suspend fun downloadAndInstall(context: Context): Boolean = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        var session = -1
        runCatching {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            session = installer.createSession(params)
            installer.openSession(session).use { open ->
                Http.cloud.newCall(Request.Builder().url(APK_URL).build()).execute().use { res ->
                    check(res.isSuccessful) { "HTTP ${res.code}" }
                    open.openWrite("TaroDive.apk", 0, -1).use { out ->
                        res.body.byteStream().copyTo(out)
                        open.fsync(out)
                    }
                }
                val done = PendingIntent.getBroadcast(
                    context, session, Intent(context, UpdateInstallReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
                )
                open.commit(done.intentSender)
            }
        }.onFailure {
            L.w("TaroDive", "update failed: ${it.message}")
            if (session >= 0) runCatching { installer.abandonSession(session) }
        }.isSuccess
    }
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> Toast.makeText(context, R.string.update_failed, Toast.LENGTH_LONG).show()
        }
    }
}
