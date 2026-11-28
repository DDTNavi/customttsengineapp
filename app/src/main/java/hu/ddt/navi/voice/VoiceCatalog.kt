package hu.ddt.navi.voice

import android.content.Context
import java.io.File
import java.net.URL

/** The manifest fetched from the server, cached on disk so the engine works offline afterwards. */
class VoiceCatalog(context: Context) {
    private val app = context.applicationContext
    private val cache = File(app.filesDir, "models.json")
    val store = ModelStore(File(app.filesDir, "models"), HttpModelSource())

    /** The cached manifest, or empty before the first successful [refresh]. */
    fun models(): List<VoiceModel> =
        runCatching { ModelManifest.parse(cache.readText()) }.getOrDefault(emptyList())

    /** Fetches the manifest. Blocking: call off the main thread. Returns the fresh list, or the cached one. */
    fun refresh(): List<VoiceModel> {
        runCatching {
            val c = URL(BuildConfig.MODELS_URL).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = false
            if (c.responseCode == 200) {
                val text = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                if (ModelManifest.parse(text).isNotEmpty()) cache.writeText(text)
            }
            c.disconnect()
        }
        return models()
    }

    /** The installed model that speaks [language], or null. */
    fun installedFor(language: String): VoiceModel? =
        models().firstOrNull { language in it.languages && store.isComplete(it) }

    fun installedLanguages(): Set<String> =
        models().filter { store.isComplete(it) }.flatMap { it.languages }.toSet()
}
