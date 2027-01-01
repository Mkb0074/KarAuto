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
        val grid = GridLayout(this).apply { columnCount = 2 }
        val tiles = listOf<Triple<Int, String, (() -> Unit)?>>(
            Triple(R.drawable.tile_karauto, "KarAuto", null),
            Triple(R.drawable.tile_video, "YouTube", { openUrl("https://www.youtube.com") }),
            Triple(R.drawable.tile_radio, "İnternet Radyosu", { showRadioDialog() }),
            Triple(R.drawable.tile_tv, "Canlı TV / IPTV", { showIptvDialog() }),
            Triple(R.drawable.tile_map, "Google Maps", { openMaps() }),
            Triple(R.drawable.tile_history, "Son oynatılanlar ve favoriler", { showHistory() })
        )
        tiles.forEach { (image, label, action) ->
            val tile = ImageView(this).apply {
                setImageResource(image)
                contentDescription = label
                adjustViewBounds = true
                if (action != null) setOnClickListener { action() }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            grid.addView(tile, lp)
        }
        root.addView(grid)
        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(root)
        })
    }

    private fun showHistory() {
        android.app.AlertDialog.Builder(this)
            .setItems(arrayOf("Son oynatılan", "Favoriler")) { _, i ->
                if (i == 0) resumeLast() else showFavorites()
            }.show()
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
