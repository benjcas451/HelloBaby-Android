package ch.tschir.hellobaby.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import ch.tschir.hellobaby.ui.VerlaufAblage
import ch.tschir.hellobaby.ui.VerlaufLeser
import ch.tschir.hellobaby.ui.VerlaufZustand
import ch.tschir.hellobaby.ui.ladeVerlaufVomServer
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * Der Abruf für die Ansicht „Verlauf“ über den echten [ApiService] gegen
 * einen nachgestellten Server: richtige Adresse, Schutz wie bei den übrigen
 * Aufrufen, Fehler als Meldung, fehlende Verbindung als Netzwerkfehler.
 * Die Antwort ist ein erfundenes Beispiel nach Vertrag.
 */
class VerlaufAbrufTest {
    private lateinit var server: MockWebServer
    private val kontext = KontextAttrappe()
    private val beispiel = javaClass.getResource("/verlauf/hellobaby-entwicklung-1j.json")!!.readText()

    @Before fun start() { server = MockWebServer().apply { start() } }
    @After fun stopp() { server.shutdown() }

    private fun dienst(modus: DataSourceMode = DataSourceMode.API_KEY): ApiService {
        AppSettings(kontext).apply {
            mode = modus
            serverBase = server.url("/hellobaby/").toString()
            apiKey = "test-schluessel"
            cfAccessClientId = "test-kennung.access"
            cfAccessClientSecret = "test-geheimnis"
        }
        return ApiService(kontext)
    }

    private fun antwort() = MockResponse().setHeader("Content-Type", "application/json").setBody(beispiel)

    @Test
    fun `fragt den Verlauf mit Zeitraum Tagebuch und Schluessel ab`() = runBlocking {
        server.enqueue(antwort())
        val text = dienst().getVerlauf("1j", "entwicklung")
        val anfrage = server.takeRequest()
        assertEquals("GET", anfrage.method)
        assertEquals("/hellobaby/api/stats.php?verlauf=1j&diary=entwicklung", anfrage.path)
        assertEquals("test-schluessel", anfrage.getHeader("X-API-Key"))
        // Ohne Cloudflare-Modus geht kein Service Token hinaus.
        assertNull(anfrage.getHeader(CloudflareServiceToken.HEADER_ID))
        // Rohtext, unverändert durchgereicht.
        assertEquals(beispiel, text)
        val gelesen = VerlaufLeser.lesen(text)
        assertEquals("hellobaby", gelesen.app)
        assertEquals("kein", gelesen.buendel)
        assertTrue(gelesen.achse.isEmpty())
        assertEquals(listOf("Gewicht", "Größe", "Kopfumfang"), gelesen.diagramme.map { it.titel })
        assertTrue(gelesen.diagramme.all { it.art == "kurve" && it.zeitgetreu })
    }

    @Test
    fun `Zeitraum alles und das andere Tagebuch stehen in der Adresse`() = runBlocking {
        server.enqueue(antwort())
        dienst().getVerlauf("alles", "schwangerschaft")
        assertEquals("/hellobaby/api/stats.php?verlauf=alles&diary=schwangerschaft", server.takeRequest().path)
    }

    @Test
    fun `im Cloudflare-Modus geht das Service Token mit`() = runBlocking {
        server.enqueue(antwort())
        dienst(DataSourceMode.CLOUDFLARE).getVerlauf("6m", "entwicklung")
        val anfrage = server.takeRequest()
        assertEquals("test-kennung.access", anfrage.getHeader(CloudflareServiceToken.HEADER_ID))
        assertEquals("test-geheimnis", anfrage.getHeader(CloudflareServiceToken.HEADER_SECRET))
        assertEquals("test-schluessel", anfrage.getHeader("X-API-Key"))
    }

    @Test
    fun `Fehler des Servers kommt als Meldung mit Statuscode`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"Unbekannter Zeitraum"}"""))
        try {
            dienst().getVerlauf("9x", "entwicklung")
            fail("Fehler erwartet")
        } catch (e: ApiException) {
            assertEquals(400, e.statusCode)
            assertTrue(e.message.orEmpty().contains("Unbekannter Zeitraum"))
            assertNull(Netzfehler.aus(e))
        }
    }

    @Test
    fun `fehlende Verbindung ist ein Netzwerkfehler`() = runBlocking {
        val dienst = dienst()
        server.shutdown()
        try {
            dienst.getVerlauf("1j", "entwicklung")
            fail("Fehler erwartet")
        } catch (e: Exception) {
            assertNotNull(Netzfehler.aus(e))
        }
    }

    @Test
    fun `ohne Verbindung erscheint der letzte Stand statt einer alten Antwort als frisch`() = runBlocking {
        val dienst = dienst()
        val ablage = AblageAttrappe()
        suspend fun lade() = ladeVerlaufVomServer(
            schluessel = "zugang/entwicklung/1j",
            ablage = ablage,
            istNetzfehler = { Netzfehler.aus(it) != null },
            fehlertext = { it.meldung() },
        ) { dienst.getVerlauf("1j", "entwicklung") }

        server.enqueue(antwort())
        val frisch = lade() as VerlaufZustand.Daten
        assertNull(frisch.stand)

        server.shutdown()
        val alt = lade() as VerlaufZustand.Daten
        assertNotNull(alt.stand)
        assertEquals(frisch.antwort, alt.antwort)
    }

    @Test
    fun `die lokale Ablage fragt keinen Server`() = runBlocking {
        try {
            dienst(DataSourceMode.LOCAL).getVerlauf("1j", "entwicklung")
            fail("Fehler erwartet")
        } catch (e: ApiException) {
            assertEquals(0, server.requestCount)
        }
    }
}

private class AblageAttrappe : VerlaufAblage {
    private val eintraege = mutableMapOf<String, Pair<String, Long>>()
    override fun speichern(schluessel: String, json: String, jetzt: Long) { eintraege[schluessel] = json to jetzt }
    override fun laden(schluessel: String) = eintraege[schluessel]
}

/**
 * Gerade so viel Android, wie [ApiService] und [AppSettings] für einen
 * Server-Abruf brauchen: Einstellungen im Arbeitsspeicher, sonst nichts.
 */
private class KontextAttrappe : ContextWrapper(null) {
    private val prefs = mutableMapOf<String, SharedPreferences>()
    override fun getApplicationContext(): Context = this
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        prefs.getOrPut(name) { PrefsAttrappe() }
}

private class PrefsAttrappe : SharedPreferences {
    private val werte = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = werte.toMutableMap()
    override fun getString(key: String, defValue: String?): String? = werte[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        werte[key] as? MutableSet<String> ?: defValues
    override fun getInt(key: String, defValue: Int): Int = werte[key] as? Int ?: defValue
    override fun getLong(key: String, defValue: Long): Long = werte[key] as? Long ?: defValue
    override fun getFloat(key: String, defValue: Float): Float = werte[key] as? Float ?: defValue
    override fun getBoolean(key: String, defValue: Boolean): Boolean = werte[key] as? Boolean ?: defValue
    override fun contains(key: String): Boolean = key in werte
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = apply { werte[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?) = apply { werte[key] = values }
        override fun putInt(key: String, value: Int) = apply { werte[key] = value }
        override fun putLong(key: String, value: Long) = apply { werte[key] = value }
        override fun putFloat(key: String, value: Float) = apply { werte[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { werte[key] = value }
        override fun remove(key: String) = apply { werte.remove(key) }
        override fun clear() = apply { werte.clear() }
        override fun commit(): Boolean = true
        override fun apply() = Unit
    }
}
