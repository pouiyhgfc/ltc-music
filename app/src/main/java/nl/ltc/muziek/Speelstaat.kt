package nl.ltc.muziek

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Wat er speelt, bijgewerkt vanuit de dienst. Alle knoppen gaan hierlangs. */
class Speelstaat(context: Context) : Player.Listener {
    private val wens = MediaController.Builder(context, SessionToken(context, ComponentName(context, SpeelDienst::class.java))).buildAsync()
    private var speler: MediaController? = null

    var id by mutableStateOf<Long?>(null)
        private set
    var speelt by mutableStateOf(false)
        private set
    var duur by mutableLongStateOf(0L)
        private set
    var herhaalt by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var welke by mutableIntStateOf(0)
        private set
    /** De nummers in de rij, in de volgorde waarin ze staan. */
    var rij by mutableStateOf<List<Long>>(emptyList())
        private set

    init {
        wens.addListener({
            speler = runCatching { wens.get() }.getOrNull()?.also {
                it.addListener(this)
                leesRij(it)
                lees(it)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    val plek: Long get() = speler?.currentPosition ?: 0

    override fun onEvents(p: Player, wat: Player.Events) {
        if (wat.contains(Player.EVENT_TIMELINE_CHANGED)) leesRij(p)
        lees(p)
    }

    private fun leesRij(p: Player) { rij = List(p.mediaItemCount) { p.getMediaItemAt(it).mediaId.toLongOrNull() ?: 0 } }

    private fun lees(p: Player) {
        id = p.currentMediaItem?.mediaId?.toLongOrNull()
        speelt = p.playWhenReady && p.playbackState != Player.STATE_ENDED && p.playbackState != Player.STATE_IDLE
        duur = p.duration.coerceAtLeast(0)
        herhaalt = p.repeatMode
        welke = p.currentMediaItemIndex
    }

    fun speel(nummers: List<Nummer>, vanaf: Int) = doe {
        it.setMediaItems(nummers.map(Nummer::alsItem), vanaf, 0)
        it.prepare()
        it.play()
    }

    /** Gewoon een andere volgorde: dan klopt wat je in de wachtrij ziet ook met wat er komt. */
    fun hussel(nummers: List<Nummer>) { if (nummers.isNotEmpty()) speel(nummers.shuffled(), 0) }

    fun speelHierna(nummer: Nummer) = doe { it.addMediaItem(if (it.mediaItemCount == 0) 0 else it.currentMediaItemIndex + 1, nummer.alsItem()) }

    fun achteraan(nummer: Nummer) = doe { it.addMediaItem(nummer.alsItem()) }

    fun speelOfPauze() = doe {
        if (it.playbackState == Player.STATE_ENDED) it.seekToDefaultPosition(0)
        if (speelt) it.pause() else {
            it.prepare()
            it.play()
        }
    }

    fun volgende() = doe { it.seekToNextMediaItem() }
    /** Halverwege een nummer eerst terug naar het begin, zoals overal. */
    fun vorige() = doe { it.seekToPrevious() }
    fun naar(ms: Long) = doe { it.seekTo(ms) }
    fun naarNummer(plek: Int) = doe { it.seekTo(plek, 0); it.prepare(); it.play() }
    fun haalWeg(plek: Int) = doe { it.removeMediaItem(plek) }

    /** Zet de rest van de rij door elkaar; wat nu speelt, blijft spelen. */
    fun husselRest() = doe { s ->
        val na = (s.currentMediaItemIndex + 1 until s.mediaItemCount).map { s.getMediaItemAt(it) }
        if (na.size > 1) s.replaceMediaItems(s.currentMediaItemIndex + 1, s.mediaItemCount, na.shuffled())
    }

    fun wisselHerhaal() = doe {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    private fun doe(wat: (MediaController) -> Unit) { speler?.let(wat) }

    fun sluit() {
        speler?.removeListener(this)
        MediaController.releaseFuture(wens)
    }
}
