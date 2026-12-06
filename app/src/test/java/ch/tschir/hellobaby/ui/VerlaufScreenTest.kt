package ch.tschir.hellobaby.ui

import ch.tschir.hellobaby.data.DataSourceMode
import ch.tschir.hellobaby.kDiaries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Der Reiter „Verlauf“: Schlüssel des Zwischenspeichers und die mitgelieferten
 * Beispielantworten des lokalen Modus (erfundene Zahlen).
 */
class VerlaufScreenTest {

    @Test
    fun `Schluessel trennt Zugang Tagebuch und Zeitraum`() {
        val schluessel = buildSet {
            for (modus in listOf(DataSourceMode.API_KEY, DataSourceMode.MTLS, DataSourceMode.CLOUDFLARE)) {
                for (server in listOf("https://eins.example", "https://zwei.example")) {
                    for (diary in kDiaries.keys) {
                        for (zeitraum in VERLAUF_ZEITRAEUME) add(verlaufSchluessel(modus, server, diary, zeitraum))
                    }
                }
            }
        }
        assertEquals(3 * 2 * kDiaries.size * VERLAUF_ZEITRAEUME.size, schluessel.size)
        // Die Adresse selbst steht nicht im Schlüssel.
        assertTrue(schluessel.none { "example" in it })
    }

    @Test
    fun `Standard ist ein Jahr`() {
        assertEquals("1j", VERLAUF_STANDARD)
        assertEquals(listOf("6m", "1j", "alles"), VERLAUF_ZEITRAEUME)
    }

    @Test
    fun `fuer jedes Tagebuch und jeden Zeitraum liegt ein Beispiel nach Vertrag bei`() {
        // Unit-Tests laufen im Modulordner; die Beispiele sind die Assets der App.
        val assets = File("src/main/assets")
        for (diary in kDiaries.values) {
            val messfelder = diary.fields.filter { it.numeric }.map { it.label }
            for (zeitraum in VERLAUF_ZEITRAEUME) {
                val datei = File(assets, verlaufBeispielPfad(diary.id, zeitraum))
                assertTrue("fehlt: $datei", datei.isFile)
                val antwort = VerlaufLeser.lesen(datei.readText())
                assertEquals(VERLAUF_VERSION, antwort.version)
                assertEquals("hellobaby", antwort.app)
                assertEquals(zeitraum, antwort.zeitraum)
                assertEquals("kein", antwort.buendel)
                assertTrue(antwort.achse.isEmpty())
                // Je Messfeld des Tagebuchs eine zeitgetreue Kurve und eine Kennzahl „… zuletzt“.
                assertEquals(messfelder, antwort.diagramme.map { it.titel })
                assertTrue(antwort.diagramme.all { it.art == "kurve" && it.zeitgetreu && !VerlaufMass.istLeer(it) })
                assertEquals(messfelder.map { "$it zuletzt" }, antwort.zusammenfassung.map { it.name })
            }
        }
        // Mehr liegt nicht bei: nichts Verwaistes im Paket.
        assertEquals(kDiaries.size * VERLAUF_ZEITRAEUME.size, File(assets, "verlauf").list()!!.size)
    }
}
