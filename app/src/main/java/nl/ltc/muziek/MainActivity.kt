package nl.ltc.muziek

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import nl.ltc.deel.LtcActivity
import nl.ltc.deel.MapKeuze
import nl.ltc.deel.MetRecht
import nl.ltc.deel.toonLtc
import nl.ltc.deel.wijzigingen

class MainActivity : LtcActivity() {
    private var toonNu by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        toonNu = savedInstanceState == null && intent.getBooleanExtra(NU, false)
        toonLtc {
            MetRecht(Manifest.permission.READ_MEDIA_AUDIO, "LTC Music", "The app plays the music on your phone. It needs access to your music for that. Your music never leaves your phone.") {
                MuziekApp(toonNu, onNuGezien = { toonNu = false })
            }
        }
    }

    /** Getikt op de melding: meteen naar wat er speelt. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(NU, false)) toonNu = true
    }

    companion object { const val NU = "nu" }
}

class MuziekModel(app: Application) : AndroidViewModel(app) {
    /** null zolang er nog niet gelezen is */
    val alles = MutableStateFlow<List<Nummer>?>(null)
    val keuze = MapKeuze(app, STANDAARD_MAPPEN)
    val lijsten = Lijsten(app)
    val staat = Speelstaat(app)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val lezer = app.contentResolver
            alles.value = lezer.leesNummers()
            lezer.wijzigingen(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI).collect { alles.value = lezer.leesNummers() }
        }
    }

    override fun onCleared() = staat.sluit()
}
