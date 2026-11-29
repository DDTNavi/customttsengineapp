package hu.ddt.navi.voice

import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/** Unpacks a zip into a folder. An entry that would land outside the folder is refused. */
object Unzip {
    fun extract(zip: File, into: File) {
        val root = into.canonicalFile
        if (!root.isDirectory && !root.mkdirs()) throw IOException("cannot create $into")
        ZipInputStream(zip.inputStream().buffered()).use { z ->
            while (true) {
                val entry = z.nextEntry ?: break
                val out = File(root, entry.name).canonicalFile
                if (out != root && !out.path.startsWith(root.path + File.separator)) throw IOException("bad entry ${entry.name}")
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { z.copyTo(it) }
                }
            }
        }
    }
}
