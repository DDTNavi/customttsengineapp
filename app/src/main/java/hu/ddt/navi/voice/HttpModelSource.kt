package hu.ddt.navi.voice

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** [ModelSource] over HTTPS with `Range` resume. Only https URLs are followed. */
class HttpModelSource : ModelSource {
    override fun open(url: String, offset: Long): Opened {
        if (!url.startsWith("https://")) throw IOException("not https: $url")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = false
        if (offset > 0) c.setRequestProperty("Range", "bytes=$offset-")
        val code = c.responseCode
        if (code != 200 && code != 206) {
            c.disconnect()
            throw IOException("HTTP $code")
        }
        return Opened(c.inputStream, resumed = code == 206) { c.disconnect() }
    }
}
