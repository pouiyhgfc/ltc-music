package nl.ltc.muziek

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class Nummer(val id: Long, val titel: String, val artiest: String, val album: String, val map: String, val bestand: String, val duur: Long, val toegevoegd: Long) {
    val uri: Uri get() = uriVan(id)

    /** Het pad, niet het nummer van Android: dat verandert als de telefoon zijn media opnieuw inleest. */
    val sleutel: String get() = map + bestand

    val onder: String get() = artiest.ifEmpty { "Unknown artist" }
}

fun uriVan(id: Long): Uri = ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, id)

/** Mappen die vanzelf uit staan: daar zit geluid in, maar geen muziek. */
val STANDAARD_MAPPEN = mapOf("" to true) +
    listOf("Android/", "Recordings/", "Ringtones/", "Notifications/", "Alarms/", "MIUI/", "WhatsApp/", "Telegram/Telegram Audio/").associateWith { false }

fun ContentResolver.leesNummers(): List<Nummer> {
    val velden = arrayOf(Media._ID, Media.TITLE, Media.ARTIST, Media.ALBUM, Media.RELATIVE_PATH, Media.DISPLAY_NAME, Media.DURATION, Media.DATE_ADDED)
    return query(Media.EXTERNAL_CONTENT_URI, velden, null, null, null)?.use { c ->
        buildList(c.count) {
            while (c.moveToNext()) {
                val bestand = c.getString(5).orEmpty()
                add(
                    Nummer(
                        id = c.getLong(0),
                        titel = c.getString(1).echt().ifEmpty { bestand.substringBeforeLast('.') },
                        artiest = c.getString(2).echt(),
                        album = c.getString(3).echt(),
                        map = c.getString(4).orEmpty(),
                        bestand = bestand,
                        duur = c.getLong(6),
                        toegevoegd = c.getLong(7) * 1000,
                    ),
                )
            }
        }
    }.orEmpty()
}

private fun String?.echt(): String = if (this == null || this == MediaStore.UNKNOWN_STRING) "" else trim()

/** Wat de speler nodig heeft. De plek van het bestand gaat niet mee naar de dienst; die maakt hem zelf uit het nummer. */
fun Nummer.alsItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder().setTitle(titel).setArtist(onder).setAlbumTitle(album.ifEmpty { null }).setDurationMs(duur)
            .setIsBrowsable(false).setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build(),
    )
    .build()
