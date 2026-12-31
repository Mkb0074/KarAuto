package com.karauto.player

import android.app.Activity
import android.content.ActivityNotFoundException
import java.net.URL
import android.content.ComponentName
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.widget.*
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.content.res.Configuration

class MainActivity : Activity() {
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val bg = Color.rgb(16, 24, 39)
    private val panel = Color.rgb(31, 43, 62)
    private val blue = Color.rgb(72, 167, 255)
    private val prefs by lazy { getSharedPreferences("karauto", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
        val token = SessionToken(this, ComponentName(this, RadioPlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (!future.isCancelled) controller = future.get().also {
                it.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        Toast.makeText(this@MainActivity, "Yayın açılamadı.", Toast.LENGTH_SHORT).show()
                    }
                })
            }
        }, Executor { runOnUiThread(it) })
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(18))
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = TextView(this).apply {
            text = "🚘  KARAUTO"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val theme = TextView(this).apply {
            text = if (prefs.getBoolean("light", false)) "☀" else "☾"
            textSize = 25f
            setTextColor(blue)
            gravity = Gravity.END
            setOnClickListener {
                prefs.edit().putBoolean("light", !prefs.getBoolean("light", false)).apply()
                showHome()
            }
        }
        header.addView(logo, LinearLayout.LayoutParams(0, dp(52), 1f))
        header.addView(theme, LinearLayout.LayoutParams(dp(48), dp(52)))
        root.addView(header)

        val subtitle = TextView(this).apply {
            text = "Eğlence ve medya merkezi"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(18))
        }
        root.addView(subtitle)

        val grid = GridLayout(this).apply { columnCount = 2 }
        val actions = listOf(
            "▶  YouTube" to { openUrl("https://www.youtube.com") },
            "▣  Canlı TV / IPTV" to { showIptvDialog() },
            "♫  İnternet Radyosu" to { showRadioDialog() },
            "♥  Favoriler" to { showFavorites() },
            "⌖  Google Maps" to { openMaps() },
            "↻  Son oynatılan" to { resumeLast() }
        )
        actions.forEach { (label, action) ->
            val button = TextView(this).apply {
                text = label
                textSize = 16f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setBackgroundColor(panel)
                setPadding(dp(8), dp(22), dp(8), dp(22))
                setOnClickListener { action() }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(105)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            grid.addView(button, lp)
        }
        root.addView(grid)

        val note = TextView(this).apply {
            text = "Not: Video oynatma telefonda açılır. Android Auto ekranında video gösterimi standart Android Auto kurallarıyla desteklenmez."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(dp(4), dp(18), dp(4), 0)
        }
        root.addView(note)
        setContentView(root)
    }

    private fun openUrl(url: String) {
        prefs.edit().putString("last", url).apply()
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun openMaps() {
        val uri = Uri.parse("geo:0,0?q=")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (intent.resolveActivity(packageManager) == null) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com")))
        } else {
            startActivity(intent.setPackage("com.google.android.apps.maps"))
        }
    }

    private fun showIptvDialog() {
        val input = EditText(this).apply {
            hint = "M3U bağlantısını yapıştır"
            setText(prefs.getString("m3u", ""))
        }
        AlertDialogBuilder(this, "IPTV / M3U", input) {
            val url = input.text.toString().trim()
            if (url.isNotEmpty()) {
                prefs.edit().putString("m3u", url).putString("last", url).apply()
                loadChannels(url)
            }
        }
    }

    private fun loadChannels(url: String) {
        Toast.makeText(this, "Kanal listesi yükleniyor...", Toast.LENGTH_SHORT).show()
        Thread {
            val result = runCatching {
                val connection = URL(url).openConnection()
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.getInputStream().bufferedReader().use { parseM3u(it.lineSequence()) }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val channels = result.getOrNull()
                if (channels.isNullOrEmpty()) {
                    Toast.makeText(this, "Kanal listesi okunamadı.", Toast.LENGTH_LONG).show()
                } else showChannels(channels)
            }
        }.start()
    }

    // Her kanal: ad -> adres. En fazla 2000 kanal okunur.
    private fun parseM3u(lines: Sequence<String>): List<Pair<String, String>> {
        var name: String? = null
        return lines.map { it.trim() }.mapNotNull { line ->
            if (line.startsWith("#EXTINF")) {
                name = line.substring(line.lastIndexOf('"') + 1).substringAfter(',').trim()
                null
            } else if (line.startsWith("http")) {
                val channel = name?.let { it to line }
                name = null
                channel
            } else null
        }.take(2000).toList()
    }

    private fun showChannels(channels: List<Pair<String, String>>) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Kanallar")
            .setItems(channels.map { it.first }.toTypedArray()) { _, i -> openChannel(channels[i].second) }
            .setNegativeButton("Kapat", null).show()
    }

    private fun openChannel(url: String) {
        controller?.stop()
        prefs.edit().putString("last", url).apply()
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*"))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Video oynatıcı bulunamadı.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showRadioDialog() {
        val stations = Stations.all(this).toList()
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("İnternet Radyosu (silmek için basılı tut)")
            .setItems(stations.map { it.second }.toTypedArray()) { _, i -> play(stations[i].first) }
            .setPositiveButton("İstasyon ekle") { _, _ -> showAddStation() }
            .setNeutralButton("Durdur") { _, _ -> controller?.stop() }
            .setNegativeButton("Kapat", null).create()
        dialog.show()
        dialog.listView.setOnItemLongClickListener { _, _, i, _ ->
            dialog.dismiss()
            confirmDelete(stations[i].first, stations[i].second)
            true
        }
    }

    private fun confirmDelete(url: String, name: String) {
        android.app.AlertDialog.Builder(this)
            .setTitle("$name silinsin mi?")
            .setPositiveButton("Sil") { _, _ ->
                Stations.remove(this, url)
                showRadioDialog()
            }
            .setNegativeButton("İptal", null).show()
    }

    private fun showAddStation() {
        val name = EditText(this).apply { hint = "İstasyon adı" }
        val url = EditText(this).apply { hint = "Yayın adresi (https://...)" }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(name)
            addView(url)
        }
        AlertDialogBuilder(this, "İstasyon ekle", box) {
            val address = url.text.toString().trim()
            if (address.startsWith("http")) {
                Stations.add(this, name.text.toString().trim().ifEmpty { address }, address)
                play(address)
            } else Toast.makeText(this, "Geçerli bir yayın adresi gir.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun play(url: String) {
        val player = controller
        if (player == null) {
            Toast.makeText(this, "Oynatıcı hazırlanıyor, tekrar dene.", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.edit().putString("last", url).apply()
        player.setMediaItem(Stations.item(url, Stations.all(this)[url] ?: url))
        player.prepare()
        player.play()
    }

    private fun showFavorites() = showRadioDialog()

    private fun resumeLast() {
        val last = prefs.getString("last", null)
        if (last.isNullOrBlank()) Toast.makeText(this, "Henüz oynatma geçmişi yok.", Toast.LENGTH_SHORT).show()
        else if (Stations.all(this).containsKey(last)) play(last)
        else openUrl(last)
    }

    private fun AlertDialogBuilder(activity: Activity, title: String, view: View, onOk: () -> Unit) {
        android.app.AlertDialog.Builder(activity)
            .setTitle(title).setView(view)
            .setPositiveButton("Aç") { _, _ -> onOk() }
            .setNegativeButton("İptal", null).show()
    }
}
