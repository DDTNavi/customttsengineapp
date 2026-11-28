package hu.ddt.navi.voice

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/** What a download source must offer: the bytes of one URL from a byte offset. */
fun interface ModelSource {
    /** Opens [url] from [offset]. Must throw [IOException] on any failure, including a non-2xx answer. */
    fun open(url: String, offset: Long): Opened
}

class Opened(val stream: InputStream, val resumed: Boolean, val close: () -> Unit)

enum class DownloadOutcome { DONE, NETWORK, CHECKSUM, STORAGE, CANCELLED }

/**
 * Models live in `<root>/<model id>/<file>`. A file counts as present only when its size and
 * SHA-256 match the manifest, so a half-written or tampered file is never loaded. Downloads write
 * `<file>.part`, resume from its length, and rename into place only after the checksum passes.
 */
class ModelStore(private val root: File, private val source: ModelSource) {

    fun dir(model: VoiceModel) = File(root, model.id)

    fun isComplete(model: VoiceModel): Boolean = model.files.all { present(File(dir(model), it.name), it) }

    private fun present(f: File, spec: ModelFile) = f.isFile && f.length() == spec.bytes && sha256(f) == spec.sha256

    /**
     * Fetches whatever [model] is missing from [baseUrl]/<id>/<file>. [onProgress] gets bytes done and
     * total across all files. Returns how it ended; never throws.
     */
    fun download(
        model: VoiceModel,
        baseUrl: String,
        cancelled: () -> Boolean = { false },
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): DownloadOutcome {
        val d = dir(model)
        if (!d.isDirectory && !d.mkdirs()) return DownloadOutcome.STORAGE
        var done = model.files.filter { present(File(d, it.name), it) }.sumOf { it.bytes }
        onProgress(done, model.totalBytes)
        for (spec in model.files) {
            val target = File(d, spec.name)
            if (present(target, spec)) continue
            val part = File(d, spec.name + ".part")
            if (part.length() > spec.bytes) part.delete()
            val url = baseUrl.trimEnd('/') + "/" + model.id + "/" + spec.name
            try {
                val have = part.length()
                val opened = source.open(url, have)
                opened.use2 {
                    val append = opened.resumed && have > 0
                    if (!append) part.delete()
                    RandomAccessFile(part, "rw").use { out ->
                        out.seek(if (append) have else 0)
                        var fileDone = if (append) have else 0L
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (cancelled()) return DownloadOutcome.CANCELLED
                            val n = opened.stream.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            fileDone += n
                            onProgress(done + fileDone.coerceAtMost(spec.bytes), model.totalBytes)
                        }
                    }
                }
            } catch (e: IOException) {
                return if (isStorage(e)) DownloadOutcome.STORAGE else DownloadOutcome.NETWORK
            }
            if (part.length() != spec.bytes || sha256(part) != spec.sha256) {
                part.delete()
                return DownloadOutcome.CHECKSUM
            }
            if (!part.renameTo(target)) return DownloadOutcome.STORAGE
            done += spec.bytes
            onProgress(done, model.totalBytes)
        }
        return DownloadOutcome.DONE
    }

    fun remove(model: VoiceModel) {
        dir(model).deleteRecursively()
    }

    private fun isStorage(e: IOException) = e.message?.contains("ENOSPC", true) == true ||
        e.message?.contains("No space", true) == true

    private inline fun Opened.use2(block: () -> Unit) {
        try { block() } finally { close() }
    }

    companion object {
        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { s ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
