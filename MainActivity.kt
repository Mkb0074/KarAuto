package com.karauto.player

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup

class MainActivity : Activity() {
    private val bg = Color.rgb(16, 24, 39)
    private val panel = Color.rgb(31, 43, 62)
    private val blue = Color.rgb(72, 167, 255)
    private val prefs by lazy { getSharedPreferences("karauto", MODE_PRIVATE) }

    private data class HomeAction(
        val title: String,
        val drawableName: String,
        val fallbackIcon: String,
        val action: () -> Unit
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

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
            typeface = Typeface.DEFAULT_BOLD
        }

        val theme = TextView(this).apply {
            text = if (prefs.getBoolean("light", false)) "☀" else "☾"
            textSize = 25f
            setTextColor(blue)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setOnClickListener {
                prefs.edit()
                    .putBoolean("light", !prefs.getBoolean("light", false))
                    .apply()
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

        val grid = GridLayout(this).apply {
            columnCount = 2
            useDefaultMargins = false
        }

        val actions = listOf(
            HomeAction("YouTube", "tile_video", "▶") {
                openUrl("https://www.youtube.com")
            },
            HomeAction("Canlı TV / IPTV", "tile_tv", "▣") {
                showIptvDialog()
            },
            HomeAction("İnternet Radyosu", "tile_radio", "♫") {
                showRadioDialog()
            },
            HomeAction("Google Maps", "tile_map", "⌖") {
                openMaps()
            },
            HomeAction("Favoriler", "tile_favorites", "♥") {
                showFavorites()
            },
            HomeAction("Son oynatılan", "tile_recent", "↻") {
                resumeLast()
            }
        )

        actions.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(12), dp(8), dp(12))
                background = GradientDrawable().apply {
                    setColor(panel)
                    cornerRadius = dp(16).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { item.action() }
            }

            val iconId = resources.getIdentifier(
                item.drawableName,
                "drawable",
                packageName
            )

            if (iconId != 0) {
                val icon = ImageView(this).apply {
                    setImageResource(iconId)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = item.title
                }
                card.addView(
                    icon,
                    LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                        bottomMargin = dp(8)
                    }
                )
            } else {
                val fallback = TextView(this).apply {
                    text = item.fallbackIcon
                    textSize = 38f
                    gravity = Gravity.CENTER
                    setTextColor(blue)
                }
                card.addView(
                    fallback,
                    LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                        bottomMargin = dp(8)
                    }
                )
            }

            val title = TextView(this).apply {
                text = item.title
                textSize = 14f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 2
            }
            card.addView(
                title,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(126)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            grid.addView(card, params)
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
        val mapsIntent = Intent(
            Intent.ACTION_VIEW,
            uri
        ).setPackage("com.google.android.apps.maps")

        startActivity(
            if (mapsIntent.resolveActivity(packageManager) == null) {
                Intent(Intent.ACTION_VIEW, uri)
            } else {
                mapsIntent
            }
        )
    }

    private fun showIptvDialog() {
        val input = EditText(this).apply {
            hint = "M3U bağlantısını yapıştır"
            setText(prefs.getString("m3u", ""))
        }

        AlertDialogBuilder(this, "IPTV / M3U", input) {
            val url = input.text.toString().trim()
            if (url.isNotEmpty()) {
                prefs.edit()
                    .putString("m3u", url)
                    .putString("last", url)
                    .apply()
                openUrl(url)
            }
        }
    }

    private fun showRadioDialog() {
        val input = EditText(this).apply {
            hint = "Radyo yayın adresi (https://...)"
        }

        AlertDialogBuilder(this, "İnternet Radyosu", input) {
            val url = input.text.toString().trim()
            if (url.startsWith("http")) {
                prefs.edit().putString("last", url).apply()
                openUrl(url)
            } else {
                Toast.makeText(
                    this,
                    "Geçerli bir yayın adresi gir.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun showFavorites() {
        val saved = prefs.getString("favorite", null)
        if (saved.isNullOrBlank()) {
            Toast.makeText(
                this,
                "Henüz favori eklenmedi.",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            openUrl(saved)
        }
    }

    private fun resumeLast() {
        val last = prefs.getString("last", null)
        if (last.isNullOrBlank()) {
            Toast.makeText(
                this,
                "Henüz oynatma geçmişi yok.",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            openUrl(last)
        }
    }

    private fun AlertDialogBuilder(
        activity: Activity,
        title: String,
        view: View,
        onOk: () -> Unit
    ) {
        android.app.AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(view)
            .setPositiveButton("Aç") { _, _ -> onOk() }
            .setNegativeButton("İptal", null)
            .show()
    }
}
