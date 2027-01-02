package nl.ltc.muziek

import android.net.Uri
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import nl.ltc.deel.Balk
import nl.ltc.deel.UpdateRegel
import nl.ltc.deel.Blad
import nl.ltc.deel.HoofdKnop
import nl.ltc.deel.Knop
import nl.ltc.deel.Kop
import nl.ltc.deel.Leeg
import nl.ltc.deel.LtcKleuren
import nl.ltc.deel.MappenScherm
import nl.ltc.deel.MenuBlad
import nl.ltc.deel.MenuRegel
import nl.ltc.deel.Plaatje
import nl.ltc.deel.Rij
import nl.ltc.deel.StilleKnop
import nl.ltc.deel.TabBalk
import nl.ltc.deel.TabKnop
import nl.ltc.deel.TekstVeld
import nl.ltc.deel.VolScherm
import nl.ltc.deel.ZoekKop
import nl.ltc.deel.deel
import nl.ltc.deel.duurTekst
import nl.ltc.deel.kaal
import nl.ltc.deel.magMap
import nl.ltc.deel.mapNaam
import nl.ltc.deel.mapPad
import nl.ltc.deel.past
import nl.ltc.deel.rememberPrullenbak
import nl.ltc.deel.R as Deel

private enum class Tab { NUMMERS, MAPPEN, ARTIESTEN, LIJSTEN }

private val TABS = listOf(
    TabKnop(Tab.NUMMERS, "Songs", Deel.drawable.ic_muziek),
    TabKnop(Tab.MAPPEN, "Folders", Deel.drawable.ic_map),
    TabKnop(Tab.ARTIESTEN, "Artists", Deel.drawable.ic_persoon),
    TabKnop(Tab.LIJSTEN, "Playlists", Deel.drawable.ic_lijst),
)

private fun aantal(n: Int) = if (n == 1) "1 song" else "$n songs"

/** Een korte melding onderaan, met eventueel een knop om het ongedaan te maken. */
private class Bericht(val tekst: String, val knop: String? = null, val doe: () -> Unit = {})

@Composable
fun MuziekApp(toonNu: Boolean, onNuGezien: () -> Unit, model: MuziekModel = viewModel()) {
    val context = LocalContext.current
    val staat = model.staat
    val alles by model.alles.collectAsStateWithLifecycle()
    val regels by model.keuze.regels.collectAsStateWithLifecycle()
    val lijsten by model.lijsten.alle.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.NUMMERS) }
    // de open map, artiest of lijst, samen met de tab waar hij bij hoort
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var zoekt by rememberSaveable { mutableStateOf<String?>(null) }
    var opNaam by rememberSaveable { mutableStateOf(false) }
    var mappenOpen by rememberSaveable { mutableStateOf(false) }
    var nuOpen by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf<Nummer?>(null) }
    var voorLijst by remember { mutableStateOf<Nummer?>(null) }
    var bericht by remember { mutableStateOf<Bericht?>(null) }
    var weggooien: (List<Uri>) -> Unit = {}
    val prullenbak = rememberPrullenbak { wat, weg -> bericht = if (weg) Bericht("Moved to trash", "Undo") { weggooien(wat) } else null }
    weggooien = { prullenbak.terug(it) }
    LaunchedEffect(bericht) { if (bericht != null) { delay(6_000); bericht = null } }
    LaunchedEffect(toonNu) { if (toonNu) { nuOpen = true; onNuGezien() } }

    val zichtbaar = remember(alles, regels) { alles.orEmpty().filter { magMap(it.map, regels) } }
    val opId = remember(alles) { alles.orEmpty().associateBy { it.id } }
    val opSleutel = remember(alles) { alles.orEmpty().associateBy { it.sleutel } }
    val nummers = remember(zichtbaar, opNaam, zoekt) {
        val vraag = zoekt.orEmpty()
        zichtbaar.filter { vraag.isBlank() || past(vraag, it.titel, it.artiest, it.album) }
            .let { lijst -> if (opNaam) lijst.sortedBy { it.titel.kaal() } else lijst.sortedByDescending { it.toegevoegd } }
    }
    val huidig = staat.id?.let { opId[it] }
    val schermen = rememberSaveableStateHolder()

    BackHandler(tab != Tab.NUMMERS) { tab = Tab.NUMMERS }
    BackHandler(zoekt != null) { zoekt = null }

    Box(Modifier.fillMaxSize().background(LtcKleuren.vlak0)) {
        Column {
            Box(Modifier.weight(1f)) {
                when {
                    alles == null -> Unit
                    zichtbaar.isEmpty() -> Column {
                        Kop("Music") { Knop(Deel.drawable.ic_instellingen, "Settings", { mappenOpen = true }) }
                        UpdateRegel()
                        Leeg("No music yet", "Put music on your phone, for example in Downloads or Music, and it shows up here.", "Choose folders") { mappenOpen = true }
                    }
                    else -> schermen.SaveableStateProvider(tab.name) {
                        when (tab) {
                            Tab.NUMMERS -> Column {
                                if (zoekt != null) ZoekKop(zoekt.orEmpty(), "Search for a song or artist", { zoekt = it }, { zoekt = null })
                                else Kop("Music") {
                                    Knop(Deel.drawable.ic_zoeken, "Search", { zoekt = "" })
                                    Knop(Deel.drawable.ic_sorteren, if (opNaam) "Newest first" else "By name", { opNaam = !opNaam; bericht = Bericht(if (opNaam) "By name" else "Newest first") })
                                    Knop(Deel.drawable.ic_instellingen, "Settings", { mappenOpen = true })
                                }
                                UpdateRegel()
                                NummerLijst(nummers, staat, metKnoppen = zoekt == null) { menu = it }
                            }
                            Tab.MAPPEN -> Groepen("Folders", remember(zichtbaar) { zichtbaar.groupBy { it.map }.toList().sortedBy { mapNaam(it.first).kaal() } }, Deel.drawable.ic_map, { mapNaam(it) }, { map, n -> "${aantal(n)} · ${mapPad(map)}" }) { open = it }
                            Tab.ARTIESTEN -> Groepen("Artists", remember(zichtbaar) { zichtbaar.groupBy { it.onder }.toList().sortedBy { it.first.kaal() } }, Deel.drawable.ic_persoon, { it }, { _, n -> aantal(n) }) { open = it }
                            Tab.LIJSTEN -> {
                                var nieuw by rememberSaveable { mutableStateOf(false) }
                                Groepen("Playlists", lijsten.map { (naam, inhoud) -> naam to inhoud.mapNotNull { opSleutel[it] } }, Deel.drawable.ic_lijst, { it }, { _, n -> aantal(n) }, { Knop(Deel.drawable.ic_plus, "New playlist", { nieuw = true }) }) { open = it }
                                if (nieuw) NieuweLijst(lijsten.keys, { nieuw = false }) { model.lijsten.voegToe(it, emptyList()); nieuw = false }
                            }
                        }
                    }
                }
                Melding(bericht, { bericht = null }, Modifier.align(Alignment.BottomCenter))
            }
            if (huidig != null) MiniBalk(huidig, staat) { nuOpen = true }
            TabBalk(TABS, tab) {
                if (tab == it) open = null
                zoekt = null
                tab = it
            }
        }
        open?.let { naam ->
            BackHandler { open = null }
            val inhoud = remember(tab, naam, zichtbaar, lijsten) {
                when (tab) {
                    Tab.MAPPEN -> zichtbaar.filter { it.map == naam }.sortedBy { it.bestand.kaal() }
                    Tab.ARTIESTEN -> zichtbaar.filter { it.onder == naam }.sortedWith(compareBy({ it.album.kaal() }, { it.bestand.kaal() }))
                    else -> lijsten[naam].orEmpty().mapNotNull { opSleutel[it] }
                }
            }
            Column(Modifier.fillMaxSize().background(LtcKleuren.vlak0)) {
                Box(Modifier.weight(1f)) {
                    Column {
                        Kop(if (tab == Tab.MAPPEN) mapNaam(naam) else naam, { open = null }) {
                            if (tab == Tab.LIJSTEN && naam != FAVORIETEN) Knop(Deel.drawable.ic_verwijderen, "Delete playlist", {
                                val oud = lijsten[naam].orEmpty()
                                model.lijsten.gooiWeg(naam)
                                open = null
                                bericht = Bericht("Playlist $naam deleted", "Undo") { model.lijsten.zetTerug(naam, oud) }
                            })
                        }
                        if (inhoud.isEmpty()) Leeg("Still empty", if (naam == FAVORIETEN) "Tap the heart on a song you like." else "Press and hold a song and choose Add to playlist.")
                        else NummerLijst(inhoud, staat, metKnoppen = true) { menu = it }
                    }
                    Melding(bericht, { bericht = null }, Modifier.align(Alignment.BottomCenter).then(if (huidig == null) Modifier.navigationBarsPadding() else Modifier))
                }
                if (huidig != null) MiniBalk(huidig, staat, Modifier.navigationBarsPadding()) { nuOpen = true }
            }
        }
        if (nuOpen && huidig != null) {
            BackHandler { nuOpen = false }
            NuScherm(huidig, staat, opId, favoriet = huidig.sleutel in lijsten[FAVORIETEN].orEmpty(), onFavoriet = { model.lijsten.wissel(FAVORIETEN, huidig.sleutel) }, onMeer = { menu = huidig }) { nuOpen = false }
            // boven in beeld, over de hoes: onderaan zitten hier de knoppen
            Melding(bericht, { bericht = null }, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp))
        }
        if (mappenOpen) {
            BackHandler { mappenOpen = false }
            val aantallen = remember(alles) { alles.orEmpty().groupingBy { it.map }.eachCount() }
            MappenScherm(model.keuze, aantallen, "song" to "songs", "The app only shows music from folders that are on. Ringtones, recordings and WhatsApp are off by default.", metVerwijderRecht = true) { mappenOpen = false }
        }
    }

    menu?.let { nummer ->
        val eigenLijst = open?.takeIf { tab == Tab.LIJSTEN && !nuOpen && nummer.sleutel in lijsten[it].orEmpty() }
        MenuBlad(nummer.titel, { menu = null }, buildList {
            if (nummer.id != staat.id) add(MenuRegel("Play next", Deel.drawable.ic_wachtrij) { staat.speelHierna(nummer); bericht = Bericht("Plays next") })
            add(MenuRegel("Add to queue", Deel.drawable.ic_lijst) { staat.achteraan(nummer); bericht = Bericht("Added to the queue") })
            val mooi = nummer.sleutel in lijsten[FAVORIETEN].orEmpty()
            add(MenuRegel(if (mooi) "Remove from favourites" else "Add to favourites", if (mooi) Deel.drawable.ic_hart_vol else Deel.drawable.ic_hart) { model.lijsten.wissel(FAVORIETEN, nummer.sleutel) })
            add(MenuRegel("Add to playlist", Deel.drawable.ic_plus) { voorLijst = nummer })
            if (eigenLijst != null && eigenLijst != FAVORIETEN) add(MenuRegel("Remove from this playlist", Deel.drawable.ic_sluiten) { model.lijsten.haalUit(eigenLijst, nummer.sleutel) })
            add(MenuRegel("Share", Deel.drawable.ic_delen) { context.deel(nummer.uri, "audio/*") })
            add(MenuRegel("Move to trash", Deel.drawable.ic_verwijderen) { prullenbak.weg(listOf(nummer.uri)) })
        })
    }
    voorLijst?.let { nummer ->
        var nieuw by remember { mutableStateOf(false) }
        val klaar: (String) -> Unit = { model.lijsten.voegToe(it, listOf(nummer.sleutel)); voorLijst = null; bericht = Bericht("Added to $it") }
        if (nieuw) NieuweLijst(lijsten.keys, { voorLijst = null }, klaar)
        else Blad("Add to playlist", { voorLijst = null }) {
            Rij("New playlist", "", { nieuw = true }, links = { Icon(painterResource(Deel.drawable.ic_plus), null, tint = LtcKleuren.accent) })
            for ((naam, inhoud) in lijsten) Rij(naam, aantal(inhoud.size), { klaar(naam) }, links = { Icon(painterResource(Deel.drawable.ic_lijst), null, tint = LtcKleuren.neutraal) })
        }
    }
}

/** Staat in elke laag (hoofdscherm, open lijst, speler), want een laag eroverheen verbergt hem. */
@Composable
private fun Melding(bericht: Bericht?, onWeg: () -> Unit, modifier: Modifier) {
    if (bericht != null) Balk(bericht.tekst, bericht.knop, modifier) { bericht.doe(); onWeg() }
}

@Composable
private fun NieuweLijst(bestaande: Set<String>, onSluit: () -> Unit, onMaak: (String) -> Unit) {
    var naam by rememberSaveable { mutableStateOf("") }
    val bestaat = naam.trim() in bestaande
    val maak = { if (naam.isNotBlank() && !bestaat) onMaak(naam.trim()) }
    Blad("New playlist", onSluit) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 22.dp)) {
            TekstVeld(naam, { naam = it }, "Name", meteen = true, onKlaar = maak)
            if (bestaat) Text("This playlist already exists", style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.neutraal)
            HoofdKnop("Create", maak, Modifier.fillMaxWidth(), aan = naam.isNotBlank() && !bestaat)
        }
    }
}

@Composable
private fun Groepen(titel: String, groepen: List<Pair<String, List<Nummer>>>, icoon: Int, naam: (String) -> String, onder: (String, Int) -> String, knoppen: @Composable () -> Unit = {}, onOpen: (String) -> Unit) {
    Column {
        Kop(titel) { knoppen() }
        LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
            items(groepen, key = { it.first }) { (sleutel, inhoud) ->
                Rij(naam(sleutel), onder(sleutel, inhoud.size), { onOpen(sleutel) }, links = { Icon(painterResource(icoon), null, tint = LtcKleuren.accent) })
            }
        }
    }
}

@Composable
private fun NummerLijst(nummers: List<Nummer>, staat: Speelstaat, metKnoppen: Boolean, onMeer: (Nummer) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
        if (metKnoppen) item(key = "knoppen") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                HoofdKnop("Play", { staat.speel(nummers, 0) })
                StilleKnop("Shuffle", { staat.hussel(nummers) })
                Text(aantal(nummers.size), style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (nummers.isEmpty()) item { Text("Nothing found", style = MaterialTheme.typography.bodyMedium, color = LtcKleuren.neutraal, modifier = Modifier.padding(18.dp)) }
        itemsIndexed(nummers, key = { _, n -> n.id }) { i, nummer ->
            Rij(
                titel = nummer.titel,
                onder = "${nummer.onder} · ${duurTekst(nummer.duur)}",
                onClick = { staat.speel(nummers, i) },
                onMeer = { onMeer(nummer) },
                kleur = if (nummer.id == staat.id) LtcKleuren.accent else LtcKleuren.tekst,
                links = { Hoes(nummer, 48.dp) },
            )
        }
    }
}

@Composable
fun Hoes(nummer: Nummer, maat: Dp, modifier: Modifier = Modifier) {
    val punten = if (maat > 100.dp) 900 else 160
    Plaatje(
        "${nummer.id}-$punten",
        modifier.size(maat).clip(RoundedCornerShape(if (maat > 100.dp) 20.dp else 9.dp)),
        anders = { Icon(painterResource(Deel.drawable.ic_muziek), null, tint = LtcKleuren.neutraal, modifier = Modifier.size(maat / 2.2f)) },
    ) { it.contentResolver.loadThumbnail(nummer.uri, Size(punten, punten), null) }
}

@Composable
private fun MiniBalk(nummer: Nummer, staat: Speelstaat, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val plek = plekNu(staat)
    Column(modifier.fillMaxWidth().background(LtcKleuren.vlak3).clickable(onClick = onOpen)) {
        Box(Modifier.fillMaxWidth(if (staat.duur > 0) (plek.toFloat() / staat.duur).coerceIn(0f, 1f) else 0f).height(2.dp).background(LtcKleuren.accent))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
            Hoes(nummer, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(nummer.titel, style = MaterialTheme.typography.labelLarge, color = LtcKleuren.tekst, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(nummer.onder, style = MaterialTheme.typography.labelMedium, color = LtcKleuren.neutraal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Knop(if (staat.speelt) Deel.drawable.ic_pauze else Deel.drawable.ic_afspelen, if (staat.speelt) "Pause" else "Play", staat::speelOfPauze)
            Knop(Deel.drawable.ic_volgende, "Next", staat::volgende)
        }
    }
}
