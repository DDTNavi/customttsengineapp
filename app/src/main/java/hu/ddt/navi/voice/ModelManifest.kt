package hu.ddt.navi.voice

import org.json.JSONObject

/** One file of a voice model, checked by size and SHA-256 before it is ever loaded. */
data class ModelFile(val name: String, val bytes: Long, val sha256: String, val unzip: Boolean = false) {
    /** The folder a zip is unpacked into: its name without ".zip". */
    val folder: String get() = name.removeSuffix(".zip")
}

/**
 * A voice model the server offers. [kind] picks the Sherpa-ONNX model family: "kokoro" or
 * "supertonic". [sids] maps each language the model speaks to its speaker id.
 */
data class VoiceModel(
    val id: String,
    val kind: String,
    val languages: List<String>,
    val sids: Map<String, Int>,
    val lang: String,
    val licence: String,
    val licenceUrl: String,
    val files: List<ModelFile>,
) {
    val totalBytes: Long get() = files.sumOf { it.bytes }
}

/**
 * Parses and validates `GET <MODELS_URL>`: `{"models":[{...}]}`. An entry that is malformed, names a
 * language this engine does not speak, a licence outside [ALLOWED_LICENCES], or a file name that
 * could leave the model's folder, is dropped, never repaired.
 */
object ModelManifest {
    // Meta MMS and any non-commercial licence are never offered; OpenRAIL-M is the owner's decision
    // for the Japanese Supertonic model.
    val ALLOWED_LICENCES = setOf("Apache-2.0", "MIT", "BSD-3-Clause", "OpenRAIL-M")
    private val ID = Regex("[a-z0-9][a-z0-9._-]{0,63}")
    private val FILE = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
    private val SHA = Regex("[0-9a-f]{64}")
    private val KINDS = setOf("kokoro", "supertonic")

    fun parse(json: String): List<VoiceModel> {
        val arr = runCatching { JSONObject(json).getJSONArray("models") }.getOrNull() ?: return emptyList()
        val out = ArrayList<VoiceModel>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            runCatching { entry(o) }.getOrNull()?.let { out += it }
        }
        return out.distinctBy { it.id }
    }

    private fun entry(o: JSONObject): VoiceModel? {
        val id = o.getString("id").takeIf { ID.matches(it) } ?: return null
        val kind = o.getString("kind").takeIf { it in KINDS } ?: return null
        val langs = o.getJSONArray("languages").let { a -> (0 until a.length()).map { a.getString(it) } }
        if (langs.isEmpty() || langs.any { it !in Languages.supported }) return null
        val sidObj = o.getJSONObject("sids")
        val sids = langs.associateWith { sidObj.getInt(it) }
        val licence = o.getString("licence").takeIf { it in ALLOWED_LICENCES } ?: return null
        val licenceUrl = o.getString("licenceUrl").takeIf { it.startsWith("https://") } ?: return null
        val fa = o.getJSONArray("files")
        val files = (0 until fa.length()).map {
            val f = fa.getJSONObject(it)
            val name = f.getString("name").takeIf { n -> FILE.matches(n) } ?: return null
            val bytes = f.getLong("bytes").takeIf { b -> b > 0 } ?: return null
            val sha = f.getString("sha256").takeIf { s -> SHA.matches(s) } ?: return null
            val unzip = f.optBoolean("unzip", false)
            if (unzip && !name.endsWith(".zip")) return null
            ModelFile(name, bytes, sha, unzip)
        }
        if (files.isEmpty() || files.map { it.name }.toSet().size != files.size) return null
        return VoiceModel(id, kind, langs, sids, o.optString("lang", ""), licence, licenceUrl, files)
    }
}
