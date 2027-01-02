package com.karauto.player

import android.app.Activity
import android.content.ActivityNotFoundException
import java.net.URL
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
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
import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.Geocoder
import java.util.Locale
import android.os.Looper
import org.json.JSONObject
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ScrollView
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.content.Context

class MainActivity : Activity() {
    private var locationManager: LocationManager? = null
    private var weatherText: TextView? = null
    private var batteryText: BatteryIndicatorView? = null
    private val batteryReceiver = object : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val level = intent?.getIntExtra(
            android.os.BatteryManager.EXTRA_LEVEL, 0
        ) ?: 0

        val status = intent?.getIntExtra(
            android.os.BatteryManager.EXTRA_STATUS, -1
        )

        val charging =
            status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
            status == android.os.BatteryManager.BATTERY_STATUS_FULL

        batteryText?.setBattery(level, charging)
    }
}
    inner class BatteryIndicatorView(context: Context) : View(context) {

    private var level = 100
    private var charging = false

    private val paint = android.graphics.Paint(
        android.graphics.Paint.ANTI_ALIAS_FLAG
    )

    fun setBattery(value: Int, isCharging: Boolean) {
        level = value.coerceIn(0, 100)
        charging = isCharging
        invalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)

        val color = if (charging) Color.GREEN else blue

        paint.color = color
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = dp(2).toFloat()

        val top = dp(17).toFloat()
        val width = dp(42).toFloat()
        val height = dp(23).toFloat()

        canvas.drawRoundRect(
            0f, top, width, top + height,
            dp(4).toFloat(), dp(4).toFloat(), paint
        )

        paint.style = android.graphics.Paint.Style.FILL

        canvas.drawRoundRect(
            width, top + dp(7).toFloat(),
            width + dp(5), top + dp(16).toFloat(),
            dp(2).toFloat(), dp(2).toFloat(), paint
        )

        canvas.drawRoundRect(
            dp(3).toFloat(),
            top + dp(3).toFloat(),
            dp(3 + 36 * level / 100).toFloat(),
            top + height - dp(3).toFloat(),
            dp(2).toFloat(), dp(2).toFloat(), paint
        )

        paint.textSize = dp(14).toFloat()
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD

        canvas.drawText(
            if (charging) "⚡ %$level"
else "%$level",
            dp(56).toFloat(),
            dp(34).toFloat(),
            paint
        )
    }
}
    private var locationListener: LocationListener? = null
    private var lastWeatherLocation: Location? = null
    private var youtubeWebView: WebView? = null
    private var youtubeRoot: View? = null
    private var youtubeCustomView: View? = null
    private var youtubeCustomViewCallback: WebChromeClient.CustomViewCallback? = null
    private val weatherHandler = android.os.Handler(Looper.getMainLooper())

private val weatherRefresh = object : Runnable {
    override fun run() {
        startWeatherLocation()
        weatherHandler.postDelayed(this, 30 * 60 * 1000L)
    }
}
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val bg = Color.rgb(16, 24, 39)
    private val panel = Color.rgb(31, 43, 62)
    private val blue = Color.rgb(72, 167, 255)
    private val prefs by lazy { getSharedPreferences("karauto", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
startWeatherLocation()
weatherHandler.postDelayed(weatherRefresh, 30 * 60 * 1000L)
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
        



private fun startWeatherLocation() {
    locationManager = getSystemService(LOCATION_SERVICE) as LocationManager

    val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    if (!fine && !coarse) {
        requestPermissions(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ), 1001
        )
        return
    }

    try {
        val manager = locationManager!!

        locationListener?.let { manager.removeUpdates(it) }

        val providers = manager.getProviders(true).filter {
            it == LocationManager.GPS_PROVIDER ||
            it == LocationManager.NETWORK_PROVIDER
        }

        for (provider in providers) {
            val lastLocation = try {
                manager.getLastKnownLocation(provider)
            } catch (e: SecurityException) {
                null
            }

            if (lastLocation != null) {
                if (lastWeatherLocation == null ||
                    lastWeatherLocation!!.distanceTo(lastLocation) >= 1000f) {
                    lastWeatherLocation = lastLocation
                    getWeather(lastLocation.latitude, lastLocation.longitude)
                }
            }
        }

        if (providers.isEmpty()) {
            weatherText?.text = "Konum servislerini açın"
            return
        }

        var locationFound = false

        locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                locationFound = true

                val previous = lastWeatherLocation

                if (previous == null || previous.distanceTo(location) >= 1000f) {
                    lastWeatherLocation = location
                    getWeather(location.latitude, location.longitude)
                }
            }
        }

        for (provider in providers) {
            manager.requestLocationUpdates(
                provider,
                5 * 60 * 1000L,
                1000f,
                locationListener!!,
                Looper.getMainLooper()
            )
        }

        android.os.Handler(Looper.getMainLooper()).postDelayed({
            if (!locationFound && lastWeatherLocation == null) {
                weatherText?.text = "Konum bulunamadı. Tekrar deneyin."
            }
        }, 20000)

    } catch (e: Exception) {
        weatherText?.text = "Konum alınamadı"
    }
}

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 1001) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
                startWeatherLocation()
            } else {
                weatherText?.text = "Konum izni verilmedi"
            }
        }
    }

    override fun onResume() {
    super.onResume()

    val filter = android.content.IntentFilter(
        Intent.ACTION_BATTERY_CHANGED
    )

    if (android.os.Build.VERSION.SDK_INT >= 33) {
        registerReceiver(
            batteryReceiver,
            filter,
            Context.RECEIVER_EXPORTED
        )
    } else {
        registerReceiver(batteryReceiver, filter)
    }
}

override fun onPause() {
    unregisterReceiver(batteryReceiver)
    super.onPause()
}
    override fun onDestroy() {
    weatherHandler.removeCallbacks(weatherRefresh)
    locationListener?.let {
        locationManager?.removeUpdates(it)
    }
    controllerFuture?.let { MediaController.releaseFuture(it) }
    super.onDestroy()
}
override fun onBackPressed() {

    if (youtubeCustomView != null) {
        val decor = window.decorView as android.view.ViewGroup

        youtubeCustomView?.let {
            decor.removeView(it)
        }

        youtubeCustomView = null
        youtubeCustomViewCallback?.onCustomViewHidden()
        youtubeCustomViewCallback = null

        youtubeRoot?.visibility = View.VISIBLE
        window.decorView.systemUiVisibility = 0
        return
    }

    if (youtubeWebView?.canGoBack() == true) {
        youtubeWebView?.goBack()

    } else if (youtubeWebView != null) {
        youtubeWebView?.stopLoading()
        youtubeWebView?.webChromeClient = null
        youtubeWebView?.destroy()
        youtubeWebView = null
        youtubeRoot = null
        showHome()

    } else {
        super.onBackPressed()
    }
}
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun showYouTube() {
    requestedOrientation =
        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(12), dp(16), dp(12))
        setBackgroundColor(Color.rgb(16, 24, 39))
    }

    val header = TextView(this).apply {
        text = "▶ KarAuto YouTube"
        textSize = 24f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER_VERTICAL
    }
    root.addView(header)

    val searchRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val searchInput = EditText(this).apply {
        hint = "YouTube'da video ara..."
        setSingleLine(true)
        textSize = 16f
        setTextColor(Color.WHITE)
        setHintTextColor(Color.LTGRAY)
        imeOptions = EditorInfo.IME_ACTION_SEARCH
        setBackgroundColor(Color.rgb(38, 52, 73))
    }

    val searchButton = Button(this).apply {
        text = "ARA"
        setOnClickListener {
            val query = searchInput.text.toString().trim()
            if (query.isNotEmpty()) {
                youtubeWebView?.loadUrl(
                    "https://m.youtube.com/results?search_query=" +
                        android.net.Uri.encode(query)
                )
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(searchInput.windowToken, 0)
            }
        }
    }

    searchRow.addView(
        searchInput,
        LinearLayout.LayoutParams(0, dp(52), 1f)
    )
    searchRow.addView(searchButton)
    root.addView(searchRow)

    val webView = WebView(this).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.mediaPlaybackRequiresUserGesture = true

    webViewClient = WebViewClient()

    webChromeClient = object : WebChromeClient() {

        override fun onShowCustomView(
            view: View,
            callback: CustomViewCallback
        ) {
            if (youtubeCustomView != null) {
                callback.onCustomViewHidden()
                return
            }

            youtubeCustomView = view
            youtubeCustomViewCallback = callback
            root.visibility = View.GONE

            val decor = window.decorView as android.view.ViewGroup

            decor.addView(
                view,
                android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            window.decorView.systemUiVisibility =
                (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        }

        override fun onHideCustomView() {
            val decor = window.decorView as android.view.ViewGroup

            youtubeCustomView?.let {
                decor.removeView(it)
            }

            youtubeCustomView = null
            youtubeCustomViewCallback?.onCustomViewHidden()
            youtubeCustomViewCallback = null

            root.visibility = View.VISIBLE
            window.decorView.systemUiVisibility = 0
        }
    }

    loadUrl("https://m.youtube.com")
}

    youtubeWebView = webView

    root.addView(
        webView,
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
    )

    youtubeRoot = root
    setContentView(root)
}

 private fun getWeather(latitude: Double, longitude: Double) {
    weatherText?.text = "Hava durumu yükleniyor..."

    Thread {
        try {
            val address = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&timezone=auto"

            val connection = URL(address).openConnection() as java.net.HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val current = JSONObject(response).getJSONObject("current")
            val temperature = current.getDouble("temperature_2m").toInt()
            val code = current.getInt("weather_code")
            val place = try {
    val addresses = Geocoder(
        this@MainActivity,
        Locale("tr", "TR")
    ).getFromLocation(latitude, longitude, 1)

    addresses?.firstOrNull()?.let {
        it.subLocality ?: it.locality ?: it.subAdminArea ?: it.adminArea
    } ?: "Konum bilinmiyor"
} catch (e: Exception) {
    "Konum bilinmiyor"
}

            val condition = when (code) {
                0 -> "Açık"
                1, 2 -> "Az bulutlu"
                3 -> "Bulutlu"
                45, 48 -> "Sisli"
                51, 53, 55, 56, 57 -> "Çiseleme"
                61, 63, 65, 66, 67 -> "Yağmurlu"
                71, 73, 75, 77 -> "Karlı"
                80, 81, 82 -> "Sağanak yağış"
                85, 86 -> "Kar yağışı"
                95, 96, 99 -> "Fırtınalı"
                else -> "Hava durumu"
            }
            val weatherIcon = when (code) {
    0 -> "☀️"
    1, 2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    51, 53, 55, 56, 57 -> "🌦️"
    61, 63, 65, 66, 67 -> "🌧️"
    71, 73, 75, 77, 85, 86 -> "❄️"
    80, 81, 82 -> "🌧️"
    95, 96, 99 -> "⛈️"
    else -> "🌤️"
}

            runOnUiThread {
                weatherText?.text = "📍 $place\n$weatherIcon  $condition\n🌡️ $temperature°C"
            }

        } catch (e: Exception) {
            runOnUiThread {
                weatherText?.text = "Hava durumu alınamadı"
            }
        }
    }.start()
}   
private fun showHome() {
    requestedOrientation =
    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(20), dp(18), dp(18))
        setBackgroundColor(bg)
    }

    // Üst bölüm: KarAuto ve saat
    val header = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val titleBox = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
    }

    titleBox.addView(TextView(this).apply {
        text = "KARAUTO"
        textSize = 25f
        setTextColor(Color.WHITE)
        setTypeface(null, android.graphics.Typeface.BOLD)
    })

    titleBox.addView(TextView(this).apply {
        text = "Yolculuğun kontrolü"
        textSize = 12f
        setTextColor(blue)
    })

    header.addView(titleBox)

    header.addView(TextClock(this).apply {
        format12Hour = "HH:mm"
        format24Hour = "HH:mm"
        textSize = 32f
        setTextColor(Color.WHITE)
        setTypeface(null, android.graphics.Typeface.BOLD)
    })

    root.addView(header)

    // Hava durumu ve pil paneli
    val info = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(panel)
            cornerRadius = dp(18).toFloat()
        }
    }

    weatherText = TextView(this).apply {
    text = "☀  HAVA DURUMU\nKonum bekleniyor..."
    textSize = 13f
    setTextColor(Color.WHITE)
    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
}

info.addView(weatherText)

    val batteryStatus = registerReceiver(
    null,
    android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)
)

val battery = batteryStatus?.getIntExtra(
    android.os.BatteryManager.EXTRA_LEVEL, 0
) ?: 0

val charging = batteryStatus?.getIntExtra(
    android.os.BatteryManager.EXTRA_STATUS, -1
) == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
    batteryStatus?.getIntExtra(
        android.os.BatteryManager.EXTRA_STATUS, -1
    ) == android.os.BatteryManager.BATTERY_STATUS_FULL

batteryText = BatteryIndicatorView(this).apply {
    layoutParams = LinearLayout.LayoutParams(dp(110), dp(58))
}
info.addView(batteryText!!)

    val infoParams = LinearLayout.LayoutParams(-1, -2)
    infoParams.topMargin = dp(22)
    root.addView(info, infoParams)

    // Uygulama kutuları
    val grid = GridLayout(this).apply {
        columnCount = 2
        useDefaultMargins = false
    }

    val tiles = listOf(
        Triple(R.drawable.tile_video, "YouTube", { showYouTube() }),
        Triple(R.drawable.tile_radio, "İnternet Radyosu", { showRadioDialog() }),
        Triple(R.drawable.tile_tv, "Canlı TV / IPTV", { showIptvDialog() }),
        Triple(R.drawable.tile_map, "Google Maps", { openMaps() }),
        Triple(R.drawable.tile_history, "Son oynatılanlar", { resumeLast() }),
        Triple(R.drawable.tile_karauto, "Favoriler", { showFavorites() })
    )

    tiles.forEach { (image, label, action) ->
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(14), dp(10), dp(14))
            minimumHeight = dp(145)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(panel)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(48, 68, 92))
            }
            setOnClickListener { action() }
        }

        card.addView(ImageView(this).apply {
            setImageResource(image)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(82), dp(82))
        })

        card.addView(TextView(this).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
        })

        val params = GridLayout.LayoutParams().apply {
            width = 0
            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins(dp(6), dp(6), dp(6), dp(6))
        }

        grid.addView(card, params)
    }

    val gridParams = LinearLayout.LayoutParams(-1, -2)
    gridParams.topMargin = dp(14)
    root.addView(grid, gridParams)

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
