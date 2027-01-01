package nl.ltc.muziek

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Slaaptimer: het moment waarop de muziek stopt, [NA_DIT_NUMMER], of null. */
object Slaap {
    const val NA_DIT_NUMMER = -1L
    val tot = MutableStateFlow<Long?>(null)
}

/** Speelt de muziek, ook met het scherm uit. Android toont zelf de bediening op het vergrendelscherm. */
@OptIn(UnstableApi::class)
class SpeelDienst : MediaSessionService() {
    private var sessie: MediaSession? = null
    private val onthouden by lazy { Onthouden(this) }
    private val werk: CoroutineScope = MainScope()
    private var foutenOpRij = 0

    override fun onCreate() {
        super.onCreate()
        val speler = ExoPlayer.Builder(this)
            .setRenderersFactory(NextRenderersFactory(this).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        speler.addListener(Luisteraar(speler))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).putExtra(MainActivity.NU, true), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        sessie = MediaSession.Builder(this, speler).setSessionActivity(open).setCallback(Terugroep()).build()
        werk.launch {
            val (items, welke, ms) = vorigeRij()
            if (speler.mediaItemCount == 0 && items.isNotEmpty()) speler.setMediaItems(items, welke, ms)
        }
        werk.launch {
            // af en toe, zodat je ook na een lege batterij ongeveer verder kunt waar je was
            while (true) {
                delay(15_000)
                if (speler.isPlaying) onthouden.plek(speler.currentMediaItemIndex, speler.currentPosition)
            }
        }
        werk.launch {
            Slaap.tot.collectLatest { tot ->
                speler.pauseAtEndOfMediaItems = tot == Slaap.NA_DIT_NUMMER
                if (tot == null || tot == Slaap.NA_DIT_NUMMER) return@collectLatest
                delay((tot - System.currentTimeMillis()).coerceAtLeast(0))
                speler.pause()
                Slaap.tot.value = null
            }
        }
    }

    private suspend fun vorigeRij(): Triple<List<MediaItem>, Int, Long> = withContext(Dispatchers.IO) {
        val (ids, welke, ms) = onthouden.lees()
        if (ids.isEmpty()) return@withContext Triple(emptyList(), 0, 0L)
        val alle = runCatching { contentResolver.leesNummers() }.getOrDefault(emptyList()).associateBy { it.id }
        val (over, nieuw, plek) = herstelRij(ids, welke, ms) { it in alle }
        Triple(over.mapNotNull { alle[it]?.alsItem() }, nieuw, plek)
    }

    private inner class Luisteraar(private val speler: ExoPlayer) : Player.Listener {
        override fun onEvents(p: Player, wat: Player.Events) {
            if (speler.mediaItemCount == 0) return
            if (wat.contains(Player.EVENT_TIMELINE_CHANGED)) onthouden.rij(List(speler.mediaItemCount) { speler.getMediaItemAt(it).mediaId })
            if (wat.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY)) onthouden.plek(speler.currentMediaItemIndex, speler.currentPosition)
        }

        override fun onIsPlayingChanged(speelt: Boolean) {
            if (speelt) foutenOpRij = 0
        }

        override fun onPlayWhenReadyChanged(aan: Boolean, reden: Int) {
            if (reden == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) Slaap.tot.value = null
        }

        /** Eén kapot of verdwenen bestand houdt de rest niet tegen; zijn het er veel, dan stopt hij. */
        override fun onPlayerError(fout: PlaybackException) {
            if (++foutenOpRij > 5 || !speler.hasNextMediaItem()) return
            speler.seekToNextMediaItem()
            speler.prepare()
        }
    }

    private inner class Terugroep : MediaSession.Callback {
        /** Uit de app komt alleen het nummer mee; hier wordt dat weer een bestand. */
        override fun onAddMediaItems(s: MediaSession, wie: MediaSession.ControllerInfo, items: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(items.mapNotNull { item -> item.mediaId.toLongOrNull()?.let { item.buildUpon().setUri(uriVan(it)).build() } }.toMutableList())

        /** De knop op je oordopjes of op het vergrendelscherm, terwijl de app niet meer draait. */
        override fun onPlaybackResumption(s: MediaSession, wie: MediaSession.ControllerInfo, omTeSpelen: Boolean): ListenableFuture<MediaItemsWithStartPosition> {
            val straks = SettableFuture.create<MediaItemsWithStartPosition>()
            werk.launch {
                val (items, welke, ms) = vorigeRij()
                if (items.isEmpty()) straks.setException(UnsupportedOperationException("Nothing played yet")) else straks.set(MediaItemsWithStartPosition(items, welke, ms))
            }
            return straks
        }
    }

    override fun onGetSession(wie: MediaSession.ControllerInfo): MediaSession? = sessie

    /** App weggeveegd terwijl er niets speelt: dan hoeft er ook niets te blijven staan. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val speler = sessie?.player
        if (speler == null || !speler.playWhenReady || speler.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        sessie?.run {
            if (player.mediaItemCount > 0) onthouden.plek(player.currentMediaItemIndex, player.currentPosition)
            player.release()
            release()
        }
        sessie = null
        werk.cancel()
        super.onDestroy()
    }
}
