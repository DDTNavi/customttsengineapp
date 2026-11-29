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

    fun isComplete(model: VoiceModel): Boolean = model.files.all { present(dir(model), it) }

    /**
     * A plain file is present when its size and SHA-256 match. A zip is present when it was unpacked:
     * its marker holds the zip's SHA-256 and the folder exists (the zip itself is deleted after).
     */
    private fun present(d: File, spec: ModelFile): Boolean {
        if (spec.unzip) {
            val marker = File(d, "." + spec.name + ".ok")
            return marker.isFile && marker.readText().trim() == spec.sha256 && File(d, spec.folder).isDirectory
        }
        val f = File(d, spec.name)
        return f.isFile && f.length() == spec.bytes && sha256(f) == spec.sha256
    }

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
        var done = model.files.filter { present(d, it) }.sumOf { it.bytes }
        onProgress(done, model.totalBytes)
        for (spec in model.files) {
            val target = File(d, spec.name)
            if (present(d, spec)) continue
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
            if (spec.unzip && !unpack(d, spec)) return DownloadOutcome.STORAGE
            done += spec.bytes
            onProgress(done, model.totalBytes)
        }
        return DownloadOutcome.DONE
    }

    /** Unpacks a checked zip into its folder (never outside it), writes its marker, deletes the zip. */
    private fun unpack(d: File, spec: ModelFile): Boolean = try {
        val target = File(d, spec.folder)
        target.deleteRecursively()
        // The zip carries its folder as the top entry (espeak-ng-data/...), so it unpacks into the model folder.
        Unzip.extract(File(d, spec.name), d)
        File(d, "." + spec.name + ".ok").writeText(spec.sha256)
        File(d, spec.name).delete()
        true
    } catch (e: IOException) {
        File(d, spec.folder).deleteRecursively()
        false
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
