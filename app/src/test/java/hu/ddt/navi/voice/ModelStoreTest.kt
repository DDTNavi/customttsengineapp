package hu.ddt.navi.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class ModelStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val data = ByteArray(200_000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    private val model = VoiceModel("m1", "kokoro", listOf("en"), mapOf("en" to 0), "", "Apache-2.0", "https://x",
        listOf(ModelFile("model.onnx", data.size.toLong(), sha)))

    /** A server that serves [bytes], honours ranges, and can be told to cut the stream once. */
    private class Fake(val bytes: ByteArray, var cutAfter: Int = -1) : ModelSource {
        val offsets = ArrayList<Long>()
        override fun open(url: String, offset: Long): Opened {
            offsets += offset
            val rest = bytes.copyOfRange(offset.toInt(), bytes.size)
            val body = if (cutAfter in 0 until rest.size) rest.copyOf(cutAfter).also { cutAfter = -1; cutNext = true } else rest
            val s = if (cutNext && body.size < rest.size) failing(body) else ByteArrayInputStream(body)
            cutNext = false
            return Opened(s, resumed = offset > 0) {}
        }
        var cutNext = false
        private fun failing(b: ByteArray) = object : java.io.InputStream() {
            var i = 0
            override fun read(): Int = if (i < b.size) b[i++].toInt() and 0xff else throw IOException("reset")
            override fun read(buf: ByteArray, off: Int, len: Int): Int {
                if (i >= b.size) throw IOException("reset")
                val n = minOf(len, b.size - i)
                System.arraycopy(b, i, buf, off, n); i += n
                return n
            }
        }
    }

    @Test fun downloadsAndVerifies() {
        val store = ModelStore(tmp.newFolder(), Fake(data))
        assertFalse(store.isComplete(model))
        assertEquals(DownloadOutcome.DONE, store.download(model, "https://s/m"))
        assertTrue(store.isComplete(model))
    }

    @Test fun resumesFromThePartFile() {
        val src = Fake(data, cutAfter = 70_000)
        val store = ModelStore(tmp.newFolder(), src)
        assertEquals(DownloadOutcome.NETWORK, store.download(model, "https://s/m"))
        assertFalse(store.isComplete(model))
        assertEquals(DownloadOutcome.DONE, store.download(model, "https://s/m"))
        assertEquals(listOf(0L, 70_000L), src.offsets)
        assertTrue(store.isComplete(model))
    }

    @Test fun aDamagedFileIsDiscarded() {
        val bad = data.copyOf().also { it[5] = 99 }
        val store = ModelStore(tmp.newFolder(), Fake(bad))
        assertEquals(DownloadOutcome.CHECKSUM, store.download(model, "https://s/m"))
        assertFalse(store.isComplete(model))
        assertFalse(File(store.dir(model), "model.onnx.part").exists())
    }

    @Test fun aChangedFileOnDiskIsNotComplete() {
        val store = ModelStore(tmp.newFolder(), Fake(data))
        store.download(model, "https://s/m")
        File(store.dir(model), "model.onnx").appendBytes(byteArrayOf(1))
        assertFalse(store.isComplete(model))
    }

    @Test fun cancelStops() {
        val store = ModelStore(tmp.newFolder(), Fake(data))
        assertEquals(DownloadOutcome.CANCELLED, store.download(model, "https://s/m", cancelled = { true }))
    }

    @Test fun removeDeletesTheFolder() {
        val store = ModelStore(tmp.newFolder(), Fake(data))
        store.download(model, "https://s/m")
        store.remove(model)
        assertFalse(store.dir(model).exists())
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            for ((name, text) in entries) { z.putNextEntry(java.util.zip.ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
        }
        return out.toByteArray()
    }

    private fun zipModel(bytes: ByteArray): VoiceModel {
        val s = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return VoiceModel("z1", "kokoro", listOf("en"), mapOf("en" to 0), "", "Apache-2.0", "https://x",
            listOf(ModelFile("espeak-ng-data.zip", bytes.size.toLong(), s, unzip = true)))
    }

    @Test fun aZipIsCheckedThenUnpackedIntoItsFolderAndDeleted() {
        val bytes = zipOf("espeak-ng-data/en_dict" to "a", "espeak-ng-data/voices/x" to "b")
        val m = zipModel(bytes)
        val store = ModelStore(tmp.newFolder(), Fake(bytes))
        assertEquals(DownloadOutcome.DONE, store.download(m, "https://s/m"))
        assertTrue(store.isComplete(m))
        assertEquals("b", File(store.dir(m), "espeak-ng-data/voices/x").readText())
        assertFalse(File(store.dir(m), "espeak-ng-data.zip").exists())
    }

    @Test fun anUnpackedFolderThatWasRemovedIsNotComplete() {
        val bytes = zipOf("espeak-ng-data/en_dict" to "a")
        val m = zipModel(bytes)
        val store = ModelStore(tmp.newFolder(), Fake(bytes))
        store.download(m, "https://s/m")
        File(store.dir(m), "espeak-ng-data").deleteRecursively()
        assertFalse(store.isComplete(m))
    }

    @Test fun aZipEntryThatWalksOutIsRefused() {
        val bytes = zipOf("../evil" to "x")
        val m = zipModel(bytes)
        val root = tmp.newFolder()
        val store = ModelStore(root, Fake(bytes))
        assertEquals(DownloadOutcome.STORAGE, store.download(m, "https://s/m"))
        assertFalse(File(root, "evil").exists())
        assertFalse(store.isComplete(m))
    }
}
