package app.phonedive

/** TaroDive fork: update discovery is intentionally local/manual. No vendor server is contacted. */
object Updates {
    const val APK_URL = ""
    const val CHECK_EVERY_MS = Long.MAX_VALUE
    suspend fun latest(): String? = null
    fun versionIn(location: String?): String? = null
    fun isNewer(latest: String?, current: String): Boolean = false
}
