package hu.ddt.navi.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelManifestTest {
    private val sha = "a".repeat(64)

    private fun entry(
        id: String = "kokoro-en-zh",
        kind: String = "kokoro",
        languages: String = """["en","zh"]""",
        licence: String = "Apache-2.0",
        licenceUrl: String = "https://example.org/l",
        file: String = "model.onnx",
        bytes: Long = 10,
        sha256: String = sha,
    ) = """{"id":"$id","kind":"$kind","languages":$languages,"sids":{"en":0,"zh":3,"ja":0},"lang":"",
        "licence":"$licence","licenceUrl":"$licenceUrl",
        "files":[{"name":"$file","bytes":$bytes,"sha256":"$sha256"}]}"""

    private fun manifest(vararg e: String) = """{"models":[${e.joinToString(",")}]}"""

    @Test fun aGoodEntryParses() {
        val m = ModelManifest.parse(manifest(entry())).single()
        assertEquals("kokoro-en-zh", m.id)
        assertEquals(mapOf("en" to 0, "zh" to 3), m.sids)
        assertEquals(10L, m.totalBytes)
    }

    @Test fun badEntriesAreDroppedNotRepaired() {
        val bad = listOf(
            entry(id = "../x"),
            entry(kind = "mms"),
            entry(languages = """["de"]"""),
            entry(languages = "[]"),
            entry(licence = "CC-BY-NC-4.0"),
            entry(licenceUrl = "http://example.org/l"),
            entry(file = "../model.onnx"),
            entry(file = "a/b"),
            entry(bytes = 0),
            entry(sha256 = "xyz"),
        )
        for (b in bad) assertTrue(b, ModelManifest.parse(manifest(b)).isEmpty())
    }

    @Test fun oneBadEntryDoesNotHideAGoodOne() {
        assertEquals(1, ModelManifest.parse(manifest(entry(kind = "mms"), entry())).size)
    }

    @Test fun duplicateIdsKeepTheFirst() {
        assertEquals(1, ModelManifest.parse(manifest(entry(), entry())).size)
    }

    @Test fun anUnzipFlagNeedsAZipName() {
        val zip = manifest(entry(file = "data.zip").replace("\"sha256\"", "\"unzip\":true,\"sha256\""))
        assertTrue(ModelManifest.parse(zip).single().files.single().unzip)
        val notZip = manifest(entry().replace("\"sha256\"", "\"unzip\":true,\"sha256\""))
        assertTrue(ModelManifest.parse(notZip).isEmpty())
    }

    @Test fun garbageIsEmpty() {
        assertTrue(ModelManifest.parse("not json").isEmpty())
        assertTrue(ModelManifest.parse("{}").isEmpty())
    }
}
