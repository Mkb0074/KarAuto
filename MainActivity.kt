package com.karauto.player

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup

class MainActivity : Activity() {
    private val bg = Color.rgb(12, 19, 32)
    private val panel = Color.rgb(25, 36, 54)
    private val blue = Color.rgb(65, 155, 255)
    private val prefs by lazy { getSharedPreferences("karauto", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showHome()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 22): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun showHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setBackgroundColor(bg)
        }

        // Header: KarAuto mark, live clock and phone battery.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "🚘  KarAuto"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        val spacer = View(this)
        val clock = TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "h:mm a"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra("level", -1) ?: -1
        val scale = batteryIntent?.getIntExtra("scale", -1) ?: -1
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val battery = TextView(this).apply {
            text = if (percent >= 0) "▰ $percent%" else "▰ --"
            textSize = 13f
            setTextColor(Color.rgb(160, 205, 255))
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(48), 1f))
        header.addView(clock, LinearLayout.LayoutParams(dp(78), dp(48)))
        header.addView(battery, LinearLayout.LayoutParams(dp(66), dp(48)))
        root.addView(header)

        val subtitle = TextView(this).apply {
            text = "Yolculuk ve medya merkezi"
            textSize = 13f
            setTextColor(Color.rgb(155, 170, 190))
            setPadding(dp(2), 0, 0, dp(14))
        }
        root.addView(subtitle)

        val grid = GridLayout(this).apply {
            columnCount = 2
            useDefaultMargins = false
        }

        data class Tile(val icon: String, val title: String, val color: Int, val action: () -> Unit)
        val tiles = listOf(
            Tile("▶", "YouTube", Color.rgb(220, 48, 55)) { openUrl("https://www.youtube.com") },
            Tile("▣", "Canlı TV / IPTV", Color.rgb(45, 125, 220)) { showIptvDialog() },
            Tile("♫", "İnternet Radyosu", Color.rgb(20, 155, 150)) { showRadioDialog() },
            Tile("★", "Favoriler", Color.rgb(205, 145, 35)) { showFavorites() },
            Tile("⌖", "Google Maps", Color.rgb(45, 155, 105)) { openMaps() },
            Tile("◷", "Son Oynatılanlar", Color.rgb(105, 100, 205)) { resumeLast() },
            Tile("☀", "Hava Durumu", Color.rgb(35, 135, 190)) { openUrl("https://www.google.com/search?q=weather+near+me") },
            Tile("⚙", "Ayarlar", Color.rgb(90, 110, 135)) { showSettings() }
        )

        tiles.forEach { tile ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackground(rounded(panel, 20))
                isClickable = true
                isFocusable = true
                setPadding(dp(8), dp(10), dp(8), dp(10))
                setOnClickListener { tile.action() }
            }
            val icon = TextView(this).apply {
                text = tile.icon
                textSize = 31f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                background = rounded(tile.color, 18)
                val p = dp(15)
                setPadding(p, dp(7), p, dp(7))
            }
            val label = TextView(this).apply {
                text = tile.title
                textSize = 14f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(9), 0, 0)
            }
            card.addView(icon, LinearLayout.LayoutParams(dp(66), dp(58)))
            card.addView(label, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32)))
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(116)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            grid.addView(card, lp)
        }
        root.addView(grid)

        val footer = TextView(this).apply {
            text = "Güvenli yolculuklar"
            textSize = 12f
            setTextColor(Color.rgb(105, 125, 150))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        root.addView(footer)
        setContentView(root)
    }

    private fun openUrl(url: String) {
        prefs.edit().putString("last", url).apply()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Açılacak uygulama bulunamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openMaps() {
        val uri = Uri.parse("geo:0,0?q=")
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps")
        try {
            startActivity(if (mapsIntent.resolveActivity(packageManager) == null) Intent(Intent.ACTION_VIEW, uri) else mapsIntent)
        } catch (_: Exception) {
            Toast.makeText(this, "Harita uygulaması bulunamadı.", Toast.LENGTH_SHORT).show()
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
                prefs.edit().putString("m3u", url).apply()
                openUrl(url)
            }
        }
    }

    private fun showRadioDialog() {
        val input = EditText(this).apply { hint = "Radyo yayın adresi (https://...)" }
        AlertDialogBuilder(this, "İnternet Radyosu", input) {
            val url = input.text.toString().trim()
            if (url.startsWith("http://") || url.startsWith("https://")) openUrl(url)
            else Toast.makeText(this, "Geçerli bir yayın adresi gir.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showFavorites() {
        val saved = prefs.getString("favorite", null)
        if (saved.isNullOrBlank()) Toast.makeText(this, "Henüz favori eklenmedi.", Toast.LENGTH_SHORT).show()
        else openUrl(saved)
    }

    private fun resumeLast() {
        val last = prefs.getString("last", null)
        if (last.isNullOrBlank()) Toast.makeText(this, "Henüz oynatma geçmişi yok.", Toast.LENGTH_SHORT).show()
        else openUrl(last)
    }

    private fun showSettings() {
        val input = EditText(this).apply {
            hint = "Favori bağlantısını gir (https://...)"
            setText(prefs.getString("favorite", ""))
        }
        AlertDialogBuilder(this, "Favori bağlantısı", input) {
            val value = input.text.toString().trim()
            if (value.startsWith("http://") || value.startsWith("https://")) {
                prefs.edit().putString("favorite", value).apply()
                Toast.makeText(this, "Favori kaydedildi.", Toast.LENGTH_SHORT).show()
            } else Toast.makeText(this, "Geçerli bir bağlantı gir.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun AlertDialogBuilder(activity: Activity, title: String, view: View, onOk: () -> Unit) {
        android.app.AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(view)
            .setPositiveButton("Kaydet / Aç") { _, _ -> onOk() }
            .setNegativeButton("İptal", null)
            .show()
    }
}
