package nl.ltc.muziek

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

const val FAVORIETEN = "Favourites"

/** In versie 1 heette de lijst nog "Favorieten"; de nummers daarin verhuizen mee. */
fun metNieuweNaam(alle: Map<String, List<String>>): Map<String, List<String>> {
    val oud = alle["Favorieten"] ?: return alle
    return alle - "Favorieten" + (FAVORIETEN to (alle[FAVORIETEN].orEmpty() + oud).distinct())
}

/** Afspeellijsten: naam met de sleutels van de nummers, in volgorde. Favorieten is altijd de eerste. */
class Lijsten(context: Context) {
    private val bewaard = context.getSharedPreferences("lijsten", Context.MODE_PRIVATE)
    private val _alle = MutableStateFlow(lees())
    val alle: StateFlow<Map<String, List<String>>> = _alle

    fun wissel(lijst: String, sleutel: String) {
        val nu = _alle.value[lijst].orEmpty()
        bewaar(_alle.value + (lijst to if (sleutel in nu) nu - sleutel else nu + sleutel))
    }

    fun voegToe(lijst: String, sleutels: List<String>) = bewaar(_alle.value + (lijst to (_alle.value[lijst].orEmpty() + sleutels).distinct()))

    fun haalUit(lijst: String, sleutel: String) = bewaar(_alle.value + (lijst to _alle.value[lijst].orEmpty() - sleutel))

    fun gooiWeg(lijst: String) = bewaar(_alle.value - lijst)

    fun zetTerug(lijst: String, inhoud: List<String>) = bewaar(_alle.value + (lijst to inhoud))

    private fun bewaar(nieuw: Map<String, List<String>>) {
        _alle.value = mapOf(FAVORIETEN to nieuw[FAVORIETEN].orEmpty()) + nieuw
        bewaard.edit { putString("alle", JSONObject(nieuw.mapValues { JSONArray(it.value) }).toString()).putBoolean("verhuisd", true) }
    }

    private fun lees(): Map<String, List<String>> {
        val json = runCatching { JSONObject(bewaard.getString("alle", null) ?: "{}") }.getOrDefault(JSONObject())
        val ruw = json.keys().asSequence().associateWith { naam -> json.getJSONArray(naam).let { l -> List(l.length()) { l.getString(it) } } }
        // maar één keer, anders verdwijnt een lijst die je zelf "Favorieten" noemt
        val alle = if (bewaard.getBoolean("verhuisd", false)) ruw else metNieuweNaam(ruw)
        return mapOf(FAVORIETEN to alle[FAVORIETEN].orEmpty()) + alle
    }
}

/** De rij van de vorige keer, zodat je verder kunt waar je was. */
class Onthouden(context: Context) {
    private val bewaard = context.getSharedPreferences("wachtrij", Context.MODE_PRIVATE)

    fun rij(ids: List<String>) = bewaard.edit { putString("rij", ids.joinToString(",")) }

    fun plek(welke: Int, ms: Long) = bewaard.edit { putInt("welke", welke).putLong("ms", ms) }

    fun lees(): Triple<List<Long>, Int, Long> =
        Triple(bewaard.getString("rij", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }, bewaard.getInt("welke", 0), bewaard.getLong("ms", 0))
}

/** Waar je was, als er intussen nummers uit de rij verdwenen zijn. Is het nummer zelf weg, dan begint het volgende vooraan. */
fun <T> herstelRij(rij: List<T>, welke: Int, ms: Long, bestaat: (T) -> Boolean): Triple<List<T>, Int, Long> {
    val over = rij.filter(bestaat)
    val nieuw = rij.take(welke).count(bestaat).coerceIn(0, (over.size - 1).coerceAtLeast(0))
    val zelfde = rij.getOrNull(welke)?.let(bestaat) == true
    return Triple(over, nieuw, if (zelfde) ms else 0)
}
