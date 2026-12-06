package ch.tschir.hellobaby.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import ch.tschir.hellobaby.data.ApiService
import ch.tschir.hellobaby.data.AppSettings
import ch.tschir.hellobaby.data.DataSourceMode
import ch.tschir.hellobaby.data.Netzfehler
import ch.tschir.hellobaby.data.meldung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ── Reiter „Verlauf“ ────────────────────────────────────────────────────────

/** Zeiträume der Ansicht „Verlauf“, wie der Server sie für HelloBaby kennt. */
val VERLAUF_ZEITRAEUME = listOf("6m", "1j", "alles")

/** Zeitraum beim ersten Öffnen. */
const val VERLAUF_STANDARD = "1j"

/**
 * Schlüssel für den letzten Stand im Zwischenspeicher: je Zugang (Modus +
 * Server-Adresse, gehasht), Tagebuch und Zeitraum. So erscheint nach einem
 * Serverwechsel nie ein fremder Stand.
 */
internal fun verlaufSchluessel(modus: DataSourceMode, serverBase: String, diary: String, zeitraum: String): String =
    "${"${modus.gespeichert}|$serverBase".hashCode()}/$diary/$zeitraum"

/** Mitgelieferte Beispielantwort für den lokalen Modus (erfundene Zahlen). */
internal fun verlaufBeispielPfad(diary: String, zeitraum: String): String =
    "verlauf/hellobaby-$diary-$zeitraum.json"

private fun beispielText(kontext: Context, diary: String, zeitraum: String): String? = runCatching {
    kontext.assets.open(verlaufBeispielPfad(diary, zeitraum)).bufferedReader().use { it.readText() }
}.getOrNull()

/**
 * Diagramme der Messwerte des gewählten Tagebuchs. Der Server rechnet alles
 * aus, die App zeichnet nur:
 * - Lokaler Modus: fest mitgelieferte Beispielantwort, als Beispiel gekennzeichnet.
 * - Ohne Verbindung: letzte geladene Antwort dieses Zeitraums mit „Stand: …“.
 *
 * Lädt neu, wenn Tagebuch, Zeitraum oder [schluessel] wechseln.
 */
@Composable
fun VerlaufInhalt(
    settings: AppSettings,
    api: ApiService,
    aktivesDiary: String,
    schluessel: String,
    zeitraum: String,
    onZeitraum: (String) -> Unit,
) {
    val kontext = LocalContext.current.applicationContext
    val ablage = remember(kontext) { VerlaufSpeicher(kontext) }
    var zustand by remember { mutableStateOf<VerlaufZustand>(VerlaufZustand.Laedt) }
    var erneut by remember { mutableIntStateOf(0) }

    LaunchedEffect(aktivesDiary, zeitraum, schluessel, erneut) {
        zustand = VerlaufZustand.Laedt
        val modus = settings.mode
        zustand = if (modus == DataSourceMode.LOCAL) {
            beispielVerlauf(withContext(Dispatchers.IO) { beispielText(kontext, aktivesDiary, zeitraum) })
        } else {
            ladeVerlaufVomServer(
                schluessel = verlaufSchluessel(modus, settings.serverBase, aktivesDiary, zeitraum),
                ablage = ablage,
                istNetzfehler = { Netzfehler.aus(it) != null },
                fehlertext = { it.meldung() },
            ) { api.getVerlauf(zeitraum, aktivesDiary) }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Mh.rand)
            .padding(top = Mh.abstand4, bottom = Mh.abstand8),
    ) {
        MhVerlaufAnsicht(
            zustand = zustand,
            zeitraeume = VERLAUF_ZEITRAEUME,
            zeitraum = zeitraum,
            onZeitraum = onZeitraum,
            onErneut = { erneut++ },
        )
    }
}
