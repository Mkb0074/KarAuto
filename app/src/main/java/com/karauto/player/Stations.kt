package com.karauto.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

object Stations {
    private fun prefs(c: Context) = c.getSharedPreferences("karauto", Context.MODE_PRIVATE)

    // Adres -> ad
    fun all(c: Context): Map<String, String> {
        val result = linkedMapOf("https://ice1.somafm.com/groovesalad-128-mp3" to "SomaFM Groove Salad")
        prefs(c).getStringSet("stations", emptySet())!!.sorted().forEach {
            result[it.substringAfter('\n')] = it.substringBefore('\n')
        }
        return result
    }

    fun add(c: Context, name: String, url: String) {
        val saved = prefs(c).getStringSet("stations", emptySet())!!
            .filterNot { it.substringAfter('\n') == url }.toMutableSet()
        saved.add("$name\n$url")
        prefs(c).edit().putStringSet("stations", saved).apply()
    }

    fun remove(c: Context, url: String) {
        val saved = prefs(c).getStringSet("stations", emptySet())!!
            .filterNot { it.substringAfter('\n') == url }.toSet()
        prefs(c).edit().putStringSet("stations", saved).apply()
    }

    fun item(url: String, name: String) = MediaItem.Builder()
        .setMediaId(url)
        .setUri(Uri.parse(url))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(name)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                .build()
        ).build()
}
