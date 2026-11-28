package hu.ddt.navi.voice

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.Formatter
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.content.Intent
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The engine's settings screen: one row per voice model with its size and licence, a download
 * button, and the GPL notice with the source link. Plain views, no extra dependencies.
 */
class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val cancel = AtomicBoolean(false)
    private lateinit var catalog: VoiceCatalog
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    @Volatile private var busyId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        catalog = VoiceCatalog(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        root.addView(TextView(this).apply { setText(R.string.app_name); textSize = 22f })
        root.addView(TextView(this).apply { setText(R.string.intro); setPadding(0, pad / 2, 0, pad / 2) })
        status = TextView(this)
        root.addView(status)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        root.addView(TextView(this).apply { setText(R.string.licence_notice); setPadding(0, pad, 0, pad / 2) })
        root.addView(link(R.string.source_code, SOURCE_URL))
        setContentView(ScrollView(this).apply { addView(root) })
        render(catalog.models())
        io.execute { val m = catalog.refresh(); main.post { render(m) } }
    }

    override fun onDestroy() {
        cancel.set(true)
        io.shutdown()
        super.onDestroy()
    }

    private fun link(text: Int, url: String) = Button(this).apply {
        setText(text)
        setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    private fun render(models: List<VoiceModel>) {
        list.removeAllViews()
        status.setText(if (models.isEmpty()) R.string.no_models else R.string.models_ready)
        for (m in models) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 16, 0, 16) }
            val names = m.languages.joinToString(", ") { java.util.Locale(it).getDisplayLanguage() }
            val size = Formatter.formatShortFileSize(this, m.totalBytes)
            row.addView(TextView(this).apply { text = getString(R.string.model_title, names, size, m.licence); textSize = 16f })
            row.addView(link(R.string.model_licence, m.licenceUrl))
            val have = catalog.store.isComplete(m)
            row.addView(Button(this).apply {
                gravity = Gravity.START
                text = getString(if (have) R.string.remove else R.string.download)
                isEnabled = busyId == null
                setOnClickListener { if (have) remove(m) else download(m) }
            })
            list.addView(row)
        }
    }

    private fun remove(m: VoiceModel) {
        catalog.store.remove(m)
        render(catalog.models())
    }

    private fun download(m: VoiceModel) {
        busyId = m.id
        cancel.set(false)
        render(catalog.models())
        io.execute {
            val base = BuildConfig.MODELS_URL
            val result = catalog.store.download(m, base, { cancel.get() }) { done, total ->
                main.post { status.text = getString(R.string.downloading, (done * 100 / total.coerceAtLeast(1)).toInt()) }
            }
            main.post {
                busyId = null
                status.setText(
                    when (result) {
                        DownloadOutcome.DONE -> R.string.done
                        DownloadOutcome.CHECKSUM -> R.string.checksum_failed
                        DownloadOutcome.STORAGE -> R.string.storage_failed
                        DownloadOutcome.CANCELLED -> R.string.models_ready
                        DownloadOutcome.NETWORK -> R.string.network_failed
                    },
                )
                render(catalog.models())
            }
        }
    }


    private companion object {
        const val SOURCE_URL = "https://github.com/DDTNavi/customttsengineapp"
    }
}
