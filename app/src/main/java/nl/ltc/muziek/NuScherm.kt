package nl.ltc.muziek

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import nl.ltc.deel.Blad
import nl.ltc.deel.Knop
import nl.ltc.deel.Kop
import nl.ltc.deel.LtcKleuren
import nl.ltc.deel.Rij
import nl.ltc.deel.VolScherm
import nl.ltc.deel.duurTekst
import nl.ltc.deel.R as Deel

/** Waar het nummer is, een paar keer per seconde, en alleen zolang je kijkt. */
@Composable
fun plekNu(staat: Speelstaat): Long {
    var plek by remember { mutableLongStateOf(staat.plek) }
    val eigenaar = LocalLifecycleOwner.current
    LaunchedEffect(staat, staat.speelt, staat.id) {
        eigenaar.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            plek = staat.plek
            while (true) {
                delay(300)
                plek = staat.plek
            }
        }
    }
    return plek
}

@Composable
fun NuScherm(nummer: Nummer, staat: Speelstaat, opId: Map<Long, Nummer>, favoriet: Boolean, onFavoriet: () -> Unit, onMeer: () -> Unit, onSluit: () -> Unit) {
    var rijOpen by rememberSaveable { mutableStateOf(false) }
    var slaapOpen by remember { mutableStateOf(false) }
    val slaap by Slaap.tot.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(LtcKleuren.vlak0).clickable(enabled = false) {}) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            Kop("", onSluit) { Knop(Deel.drawable.ic_meer, "More", onMeer) }
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                    var weg = 0f
                    detectVerticalDragGestures(onDragStart = { weg = 0f }, onDragEnd = { if (weg > 80.dp.toPx()) onSluit() }) { _, stuk -> weg += stuk }
                },
            ) { Hoes(nummer, minOf(maxWidth - 52.dp, maxHeight - 12.dp)) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 26.dp, end = 14.dp, top = 18.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(nummer.titel, style = MaterialTheme.typography.headlineSmall, color = LtcKleuren.tekst, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(nummer.onder, style = MaterialTheme.typography.bodyLarge, color = LtcKleuren.neutraal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Knop(if (favoriet) Deel.drawable.ic_hart_vol else Deel.drawable.ic_hart, if (favoriet) "Remove from favourites" else "Add to favourites", onFavoriet, if (favoriet) LtcKleuren.accent else LtcKleuren.tekst)
            }
            SchuifTijd(staat)
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                GroteKnop(Deel.drawable.ic_vorige, "Previous", staat::vorige)
                IconButton(onClick = staat::speelOfPauze, modifier = Modifier.size(78.dp).background(LtcKleuren.accent, CircleShape)) {
                    Icon(painterResource(if (staat.speelt) Deel.drawable.ic_pauze else Deel.drawable.ic_afspelen), if (staat.speelt) "Pause" else "Play", tint = LtcKleuren.vlak0, modifier = Modifier.size(42.dp))
                }
                GroteKnop(Deel.drawable.ic_volgende, "Next", staat::volgende)
            }
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp)) {
                Knop(Deel.drawable.ic_husselen, "Shuffle the rest of the queue", staat::husselRest)
                Knop(
                    if (staat.herhaalt == Player.REPEAT_MODE_ONE) Deel.drawable.ic_herhaal_een else Deel.drawable.ic_herhaal,
                    when (staat.herhaalt) { Player.REPEAT_MODE_OFF -> "Repeat is off"; Player.REPEAT_MODE_ALL -> "Repeat the queue"; else -> "Repeat this song" },
                    staat::wisselHerhaal,
                    if (staat.herhaalt == Player.REPEAT_MODE_OFF) LtcKleuren.tekst else LtcKleuren.accent,
                )
                Knop(Deel.drawable.ic_maan, "Sleep timer", { slaapOpen = true }, if (slaap == null) LtcKleuren.tekst else LtcKleuren.accent)
                Knop(Deel.drawable.ic_wachtrij, "Queue", { rijOpen = true })
            }
        }
        if (rijOpen) {
            BackHandler { rijOpen = false }
            WachtrijScherm(staat, opId) { rijOpen = false }
        }
    }
    if (slaapOpen) SlaapBlad(slaap) { slaapOpen = false }
}

@Composable
private fun GroteKnop(icoon: Int, naam: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(60.dp)) { Icon(painterResource(icoon), naam, tint = LtcKleuren.tekst, modifier = Modifier.size(36.dp)) }
}

@Composable
private fun SchuifTijd(staat: Speelstaat) {
    val plek = plekNu(staat)
    var sleep by remember { mutableStateOf<Float?>(null) }
    var net by remember { mutableFloatStateOf(-1f) }
    val echt = if (staat.duur > 0) (plek.toFloat() / staat.duur).coerceIn(0f, 1f) else 0f
    // na het loslaten loopt de dienst even achter: laat de knop tot die tijd staan
    LaunchedEffect(net) { if (net >= 0) { delay(500); net = -1f } }
    val toon = sleep ?: net.takeIf { it >= 0 } ?: echt
    Column(Modifier.padding(horizontal = 22.dp, vertical = 6.dp)) {
        Slider(
            value = toon,
            onValueChange = { sleep = it },
            onValueChangeFinished = { sleep?.let { net = it; staat.naar((it * staat.duur).toLong()) }; sleep = null },
            enabled = staat.duur > 0,
            colors = SliderDefaults.colors(thumbColor = LtcKleuren.accent, activeTrackColor = LtcKleuren.accent, inactiveTrackColor = LtcKleuren.vlak4),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(duurTekst((toon * staat.duur).toLong()), style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal)
            Text(duurTekst(staat.duur), style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal)
        }
    }
}

@Composable
private fun WachtrijScherm(staat: Speelstaat, opId: Map<Long, Nummer>, onTerug: () -> Unit) {
    val lijst = rememberLazyListState(initialFirstVisibleItemIndex = (staat.welke - 1).coerceAtLeast(0))
    VolScherm("Queue", onTerug) {
        LazyColumn(state = lijst, modifier = Modifier.weight(1f)) {
            itemsIndexed(staat.rij) { i, id ->
                val nummer = opId[id] ?: return@itemsIndexed
                val nu = i == staat.welke
                Rij(
                    titel = nummer.titel,
                    onder = nummer.onder,
                    onClick = { staat.naarNummer(i) },
                    kleur = if (nu) LtcKleuren.accent else if (i < staat.welke) LtcKleuren.neutraal else LtcKleuren.tekst,
                    links = { Hoes(nummer, 44.dp) },
                    rechts = { if (!nu) Knop(Deel.drawable.ic_sluiten, "Remove from queue", { staat.haalWeg(i) }, LtcKleuren.neutraal) },
                )
            }
        }
    }
}

@Composable
private fun SlaapBlad(nu: Long?, onSluit: () -> Unit) {
    fun kies(tot: Long?) { Slaap.tot.value = tot; onSluit() }
    val over = when (nu) {
        null -> "Sleep timer"
        Slaap.NA_DIT_NUMMER -> "Stops after this song"
        else -> "Stops in ${((nu - System.currentTimeMillis()) / 60_000 + 1).coerceAtLeast(1)} min"
    }
    Blad(over, onSluit) {
        if (nu != null) Rij("Turn timer off", "", { kies(null) }, kleur = LtcKleuren.accent)
        for (min in listOf(15, 30, 45, 60)) Rij("$min minutes", "", { kies(System.currentTimeMillis() + min * 60_000L) })
        Rij("After this song", "", { kies(Slaap.NA_DIT_NUMMER) })
    }
}
