package ch.tschir.hellobaby.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ch.tschir.hellobaby.R
import ch.tschir.hellobaby.data.ApiService
import ch.tschir.hellobaby.data.AppSettings
import ch.tschir.hellobaby.data.CertSource
import ch.tschir.hellobaby.data.DataSourceMode
import ch.tschir.hellobaby.data.LocalApiImportService
import ch.tschir.hellobaby.data.LocalBackupService
import kotlinx.coroutines.launch

/** Beschreibung der REST-API (für den Dialog "Aufbau API"). */
private const val API_INFO_TEXT = """
Kurz gesagt

Mit dem Datenspeicher "Lokal auf diesem Gerät" bleibt alles auf diesem Gerät. Dann ist diese Seite nicht nötig.

Mit dem Datenspeicher "Server" liegen Einträge, Fotos und Videos auf einem eigenen Server, damit mehrere Geräte dasselbe Tagebuch sehen. Dafür braucht der Server eine Schnittstelle (API), die die Aufrufe unten beantwortet. Diese Schnittstelle gehört nicht zur App, man richtet sie selbst ein.

Eigenen Server einrichten

Ein HelloBaby-Server ist deutlich aufwendiger als der Server eines einfachen Trackers: Er speichert Fotos und Videos, erzeugt Vorschaubilder und nimmt große Dateien in Stücken an.

1. Man braucht einen Server oder Webspace mit HTTPS, PHP und einer MariaDB- oder MySQL-Datenbank. Dazu kommen genug Speicherplatz für Fotos und Videos und ein Programm, das Bilder verkleinert und aus Videos ein Standbild macht. Der Server der Entwickler nutzt dafür ffmpeg. Vorher prüfen, ob das eigene Hosting-Paket so ein Programm erlaubt.
2. In der Datenbank zwei Tabellen anlegen, eine je Tagebuch. Die Spalten stehen unter "Aufbau der Datenbank".
3. Einen Ordner anlegen, zum Beispiel https://example.org/hellobaby/, und darin den Unterordner api mit den Dateien stats.php, entries.php, favorite.php, gallery.php, media.php und thumb.php. Sie beantworten die Aufrufe unten. Diese Seite enthält alles, was ein Entwickler oder eine KI braucht, um die Dateien zu schreiben.
4. Einen Ordner uploads für Fotos und Videos anlegen, in den der Server schreiben darf. Die App ruft Dateien nie direkt aus diesem Ordner ab, sondern immer über media.php und thumb.php.
5. Einen langen, zufälligen API-Key festlegen. Der Server antwortet nur, wenn die Anfrage ihn im Header "X-API-Key" mitbringt, sonst mit dem Status 401.
6. In der App den Datenspeicher "Server" und die Anmeldung "API-Key" wählen. Als Server-Adresse den Ordner ohne "/api" eintragen (https://example.org/hellobaby) und den Key hinterlegen. "/api/..." hängt die App selbst an.

Für den Anfang genügen die Gruppen "Einträge" und "Medien". Upload in Stücken, Papierkorb und Verlauf kann ein eigener Server zunächst weglassen. Was die App dann tut, steht bei der jeweiligen Gruppe.

Grundregeln

• Alle Aufrufe liegen unter <Server-Adresse>/api/.
• Antworten sind JSON. Ausnahme: media.php, thumb.php und die Papierkorb-Vorschau liefern Dateien.
• Fehler kommen als {"error": "Text"} mit passendem HTTP-Status: 400 bei falscher Eingabe, 401 bei fehlendem oder falschem Key, 404, wenn es etwas nicht gibt. Den Text zeigt die App an.
• Das Tagebuch steht im Parameter "diary": schwangerschaft oder entwicklung. Fehlt er, nimmt der Server der Entwickler schwangerschaft.
• Ein Tag ist immer JJJJ-MM-TT, zum Beispiel 2026-06-10.

Felder der Tagebücher

• schwangerschaft: gewicht (kg), bauchumfang (cm), empfinden (Pflichtfeld), gelueste, sonstiges
• entwicklung: gewicht (kg), groesse (cm), kopfumfang (cm), notiz (Pflichtfeld), sonstiges

Alle Werte sind Text. Messwerte schickt die App so, wie sie eingetippt wurden, mit Komma oder Punkt (6,71 oder 6.71).

So sieht ein Eintrag in den Antworten aus (hier Tagebuch entwicklung):

{"id": 42, "kalender_datum": "2026-06-10", "bilder": "uploads/20260610_143000_ab12cd", "von_name": "Anna", "favorit": 0, "created_at": "2026-06-10 14:30:00", "gewicht": "6,71", "groesse": "62", "kopfumfang": "", "notiz": "Erstes Lachen", "sonstiges": ""}

• "bilder" ist der Medienordner des Eintrags, leer ohne Medien. Er darf nicht mit "/" beginnen, sonst hält die App ihn für einen Ordner auf dem Gerät.
• "von_name" ist die Person, die den Eintrag angelegt hat.
• "favorit" ist 0 oder 1.
• "created_at" ist der Zeitpunkt des Anlegens. Die App zeigt daraus die Uhrzeit.

Diese Aufrufe braucht die App

Einträge

• GET <Server-Adresse>/api/stats.php?diary=entwicklung
  Füllt die Startseite.
  Antwort: {"first": "24.03.2026", "last": "10.06.2026", "random_date": "2026-05-02"}
  "first" und "last" sind der erste und der letzte Tag mit Eintrag. Die App versteht TT.MM.JJJJ und JJJJ-MM-TT. Aus "last" liest sie, welche Monate sie für die letzten Einträge abfragt. "random_date" ist ein zufälliger Tag mit Eintrag, für "Stöbern".
  Ohne Einträge liefert der Server der Entwickler in "first" und "last" den Text "Keine Einträge" und in "random_date" das heutige Datum.
  Die Android-App hängt beim Zufallstag "&exclude_date=2026-05-02" an. Diesen Tag soll der Server nicht noch einmal liefern, solange es mehrere Tage mit Einträgen gibt.

• GET <Server-Adresse>/api/entries.php?date=2026-06-10&diary=entwicklung
  Einträge eines Tages, neueste zuerst.
  Antwort: eine Liste von Einträgen (Aufbau siehe oben). Gibt es keine, kommt [].

• GET <Server-Adresse>/api/entries.php?year=2026&month=6&diary=entwicklung
  Einträge eines Monats, älteste zuerst.

• GET <Server-Adresse>/api/entries.php?favorites=1&diary=entwicklung
  Alle Favoriten, neueste zuerst.

• GET <Server-Adresse>/api/entries.php?images=1&diary=entwicklung
  Alle Einträge mit Medien, neueste zuerst. Jeder Eintrag hat hier zusätzlich "bilder_files", die Dateinamen im Medienordner: ["a1.jpg", "b2.mp4"].
  Bringt ein Eintrag "bilder_files" mit, zeigt die App Vorschaubilder direkt am Eintrag. Sonst zeigt sie "Fotos ansehen" und holt die Dateinamen über gallery.php.
  Fehlt jeder dieser Filter, antwortet der Server mit 400.

• POST <Server-Adresse>/api/entries.php
  Legt einen Eintrag an. Die Angaben kommen als Formular: diary, kalender_datum, von_name und die Felder des Tagebuchs. Android sendet multipart/form-data, iOS application/x-www-form-urlencoded. Der Server muss beide Formen lesen.
  Pflicht sind kalender_datum und das Pflichtfeld des Tagebuchs. Fehlt etwas, kommt 400 mit {"error": "Required fields missing: notiz"}.
  Medien nennt die App im Feld "uploads[]" (siehe "Upload in Stücken") oder schickt sie als Dateien im Feld "images[]".
  Antwort: {"success": true, "id": 42}
  Uhrzeit und Nummer vergibt der Server.

• DELETE <Server-Adresse>/api/entries.php?id=42&diary=entwicklung
  Löscht einen Eintrag samt Medien.
  Antwort: {"success": true}. Bei ungültiger Nummer kommt 400.
  Der Server der Entwickler löscht nicht sofort: Eintrag und Medien liegen 30 Tage im Papierkorb.

• POST <Server-Adresse>/api/favorite.php
  Schaltet den Favoriten um.
  Body als JSON: {"id": 42, "diary": "entwicklung"}
  Antwort: {"success": true, "favorit": 1}. "favorit" ist der neue Wert. Gibt es den Eintrag nicht, kommt 404.

Medien

• GET <Server-Adresse>/api/gallery.php?folder=uploads/20260610_143000_ab12cd
  Dateien eines Medienordners.
  Antwort: {"files": ["a1.jpg", "b2.mp4"]}. Gibt es den Ordner nicht, kommt {"files": []}.
  Die App zeigt als Bild: jpg, jpeg, png, gif, webp. Als Video: mp4, mov, m4v, webm. Dateien, deren Name mit einem Punkt beginnt, blendet sie aus.

• GET <Server-Adresse>/api/thumb.php?file=uploads/20260610_143000_ab12cd/a1.jpg&w=400
  Vorschaubild als JPEG, höchstens w Pixel breit. Bei Videos ein Standbild. Die App fragt immer w=400 an.

• GET <Server-Adresse>/api/media.php?file=uploads/20260610_143000_ab12cd/b2.mp4
  Die Datei selbst, mit dem passenden Content-Type. Mit "&download=1" kommt sie als Download (Content-Disposition: attachment).
  Der Server der Entwickler beantwortet Teilabrufe (Header "Range", Antwort 206), damit Videos springen können, statt ganz zu laden.

• Fehler von thumb.php und media.php kommen als kurzer Text, nicht als JSON: 400 bei ungültigem Pfad, 404, wenn es die Datei nicht gibt.

Upload in Stücken

Fotos und Videos schickt die App vor dem Eintrag, jede Datei einzeln und in Stücken. So kommen auch lange Videos an, wenn der Server oder ein Dienst davor die Größe oder die Dauer einer einzelnen Anfrage begrenzt.

• POST <Server-Adresse>/api/entries.php?upload=init
  Meldet eine Datei an. Formularfelder: name (Dateiname) und size (Größe in Bytes).
  Antwort: {"upload_id": "0123456789abcdef0123456789abcdef", "chunk_size": 8388608, "received": 0, "size": 52428800}
  "chunk_size" ist die Stückgröße in Bytes, die die App verwenden soll. Sie hält sich daran, bleibt aber zwischen 256 KB und 64 MB.
  Der Server der Entwickler erlaubt die Endungen jpg, jpeg, png, gif, webp, heic, mov, mp4, m4v und webm, sonst kommt 415. Leere Datei: 422. Datei über 4 GB: 413. Zu wenig Speicherplatz: 507.

• POST <Server-Adresse>/api/entries.php?upload=chunk&id=<upload_id>&offset=0
  Ein Stück der Datei als Inhalt der Anfrage (Content-Type application/octet-stream). "offset" ist die Stelle des ersten Bytes in der Datei.
  Antwort: {"received": 8388608, "size": 52428800, "complete": false, "bereit": false}
  Passt "offset" nicht zu dem, was der Server schon hat, antwortet er mit 409 und denselben Feldern. Die App macht dann bei "received" weiter.

• GET <Server-Adresse>/api/entries.php?upload=status&id=<upload_id>
  Stand eines Uploads, dieselben Felder. "complete" heißt: Alle Bytes sind da. "bereit" heißt: Die Datei kann in einen Eintrag übernommen werden.
  Bei Videos (mov, mp4, m4v, webm) fragt die App alle zwei Sekunden nach, bis "bereit" wahr ist. Der Server der Entwickler wandelt Videos in dieser Zeit in MP4 (H.264) um. Ein Server, der nichts umwandelt, meldet "bereit" zusammen mit "complete".

• Danach legt die App den Eintrag an (POST entries.php, siehe "Einträge") und nennt die Kennungen im Feld "uploads[]", einmal je Datei.
  Kommt dieselbe Anfrage ein zweites Mal, gibt der Server denselben Eintrag zurück und legt keinen zweiten an. Die App wiederholt die Anfrage nämlich, wenn die Verbindung abbricht.
  Der Server der Entwickler nimmt höchstens 50 Dateien je Eintrag an und räumt angemeldete Dateien weg, die 24 Stunden lang liegen bleiben.

• Alle Fehler dieser Aufrufe tragen zusätzlich "upload_fehler": true. Beispiel: {"error": "Upload unbekannt oder abgelaufen.", "upload_fehler": true}

• Weglassen: Antwortet der Server auf "upload=init" mit 400, 404 oder 405 und ohne "upload_fehler", schickt die App den Eintrag und alle Medien in einer einzigen Anfrage (POST entries.php als multipart/form-data, die Dateien im Feld "images[]"). Der Server muss dann so große Anfragen annehmen.

Papierkorb

Der Server der Entwickler hebt gelöschte Einträge samt Medien 30 Tage auf. Die App zeigt sie unter "Stöbern", für beide Tagebücher zusammen.

• GET <Server-Adresse>/api/entries.php?papierkorb=liste
  Antwort: {"tage": 30, "eintraege": [...]}, zuletzt Gelöschtes zuerst. Ein Element der Liste:
  {"kennung": "20260610_143000_edata_42", "diary": "entwicklung", "diary_vorschlag": "entwicklung", "geloescht": "2026-06-10 14:30:00", "verfaellt": "2026-07-10", "tage_uebrig": 30, "wiederherstellbar": true, "medien": 2, "dateien": ["a1.jpg", "b2.mp4"], "bytes": 7340032, "eintrag": {...}}
  "kennung" gibt die App bei den folgenden Aufrufen zurück. "eintrag" ist der gelöschte Eintrag (Aufbau siehe oben). "dateien" sind die Namen der Fotos und Videos, "medien" ihre Anzahl, "bytes" der belegte Speicher.
  Steht in "diary" der Wert null, sind es Medien ohne Eintrag. Die App fragt dann nach dem Tagebuch und schlägt "diary_vorschlag" vor.

• GET <Server-Adresse>/api/entries.php?papierkorb=vorschau&kennung=<kennung>&datei=a1.jpg&w=400
  Vorschaubild (JPEG) einer Datei im Papierkorb, bei Videos ein Standbild.

• POST <Server-Adresse>/api/entries.php?papierkorb=wiederherstellen
  Holt Eintrag und Medien zurück. Formularfeld: kennung. Bei Medien ohne Eintrag schickt die App zusätzlich diary und von_name.
  Antwort: {"success": true, "id": 42, "diary": "entwicklung"}

• POST <Server-Adresse>/api/entries.php?papierkorb=loeschen
  Entfernt Eintrag und Medien endgültig. Formularfeld: kennung.
  Antwort: {"success": true}

• Alle Fehler dieser Aufrufe tragen zusätzlich "papierkorb_fehler": true. 404 heißt: Der Eintrag liegt nicht mehr im Papierkorb. 409 heißt: Das Wiederherstellen ist gescheitert.

• Weglassen: Antwortet der Server auf "papierkorb=liste" mit einem Fehler ohne "papierkorb_fehler", meldet die App "Der Server kennt den Papierkorb noch nicht." Ein solcher Server löscht Einträge bei DELETE sofort.

Verlauf

• GET <Server-Adresse>/api/stats.php?verlauf=1j&diary=entwicklung
  Liefert die fertig gerechneten Diagramme für den Reiter "Verlauf". Zeiträume: 6m, 1j, alles. Bei einem anderen Wert kommt 400.
  Der Aufbau der Antwort steht im nächsten Abschnitt.

• Weglassen: Kennt der Server diesen Aufruf nicht, zeigt nur der Reiter "Verlauf" einen Hinweis statt der Diagramme. Die anderen Reiter brauchen ihn nicht.

Antwort des Verlauf-Abrufs

Der Server rechnet alles aus, die App zeichnet nur. Beispiel, gekürzt:

{"version": 1, "app": "hellobaby", "zeitraum": "1j", "zeitzone": "Europe/Berlin",
 "von": "2026-01-01", "bis": "2026-12-20", "buendel": "kein", "achse": [],
 "zusammenfassung": [{"name": "Gewicht zuletzt", "wert": 7.05, "einheit": "kg"}],
 "diagramme": [{"id": "gewicht", "art": "kurve", "achse": "zeit", "titel": "Gewicht", "einheit": "kg",
   "reihen": [{"id": "gewicht", "name": "Gewicht", "farbe": "data-1",
     "punkte": [{"t": "2026-06-24", "w": 6.71}, {"t": "2026-07-12", "w": 7.05}]}], "linie": null}]}

• "version" ist immer 1. Bei einem anderen Wert zeichnet die App nichts und zeigt einen Hinweis.
• "von" und "bis" sind der erste und der letzte Tag des Zeitraums. 6m sind 26 Kalenderwochen (Montag bis Sonntag) einschließlich der laufenden, 1j sind zwölf Kalendermonate einschließlich des laufenden. Beide enden heute. Bei alles reicht der Zeitraum vom ersten bis zum letzten Eintrag des Tagebuchs.
• HelloBaby nutzt nur zeitgetreue Kurven. Deshalb ist "buendel" immer "kein" und "achse" leer.
• "zusammenfassung" sind die Kennzahlen über den Diagrammen: je Messwert der letzte Wert im Zeitraum. Gibt es keinen, steht bei "wert" null.
• Jedes Diagramm hat "id", "art", "titel" und "einheit". Bei einer zeitgetreuen Kurve steht "art": "kurve" und "achse": "zeit".
• Jede Reihe hat "id", "name", "farbe" und "punkte". Ein Punkt ist ein Tag "t" (JJJJ-MM-TT) und ein Wert "w", die Punkte sind nach Tag aufsteigend sortiert. Die Abstände auf der Zeitachse entsprechen der echten Zeit zwischen "von" und "bis".
• "farbe" ist ein Name von "data-1" bis "data-6", kein Farbwert.
• Je Tag zählt der zuletzt eingetragene Wert. Leere Felder, 0 und Text, der keine Zahl ist, ergeben keinen Punkt.

Der Server der Entwickler liefert je Messwert des Tagebuchs eine Kurve. Entwicklung: Gewicht (kg), Größe (cm), Kopfumfang (cm). Schwangerschaft: Gewicht (kg), Bauchumfang (cm). Die App zeichnet jedes Diagramm, das der Server schickt, in dessen Reihenfolge.

Anmeldung

• Die App sendet den Header "X-API-Key: <Key>" bei jedem Aufruf mit, sobald ein Key eingetragen ist. Das gilt auch für Bilder, Videos und Vorschaubilder. Ein eigener Server kann den Key also überall prüfen.
• Anmeldung "API-Key": Der Key ist der einzige Schutz. Unbedingt HTTPS verwenden.
• Anmeldung "Client-Zertifikat (mTLS)": Die App weist sich mit einem Client-Zertifikat aus (client.crt und client.key). Das Zertifikat prüft der Webserver, nicht die API. Der Key ist hier freiwillig. Der Server der Entwickler verlangt bei gültigem Zertifikat keinen.
• Anmeldung "Cloudflare Access": zusätzlich die Header "CF-Access-Client-Id: <ID>" und "CF-Access-Client-Secret: <Secret>". Cloudflare prüft sie, bevor die Anfrage den Server erreicht. Die App sendet sie nur, wenn beide eingetragen sind. Ob dahinter noch ein Key nötig ist, bestimmt der eigene Server.
• Fehlt die gültige Anmeldung, antwortet der Server mit 401 und {"error": "Unauthorized"}.
"""

/** Beschreibung der Ablage auf dem Gerät und auf einem eigenen Server (Dialog "Aufbau der Datenbank"). */
private const val DB_INFO_TEXT = """
Es gibt zwei Ablagen, je nach Datenspeicher: eine auf diesem Gerät und eine auf dem eigenen Server.

Auf diesem Gerät (Datenspeicher "Lokal auf diesem Gerät")

Die App speichert die Einträge in der Datenbank hello_baby.sqlite, die Fotos und Videos daneben im Ordner media. Beides liegt im app-privaten Bereich, andere Apps haben keinen Zugriff, und es findet keine Synchronisation statt. Die App legt Datenbank und Ordner selbst an, man muss nichts einrichten.

Tabelle "entries":

• id
  INTEGER, Primärschlüssel (Auto-Increment)

• diary
  TEXT, welches Tagebuch: schwangerschaft oder entwicklung

• kalender_datum
  TEXT, Tag des Eintrags als JJJJ-MM-TT

• bilder
  TEXT, absoluter Pfad zum Medienordner des Eintrags (…/media/<tagebuch>_<id>). Leer, wenn der Eintrag keine Medien hat. Liegt der Ordner nach einer Wiederherstellung oder einem Update woanders, findet die App ihn anhand des Ordnernamens im aktuellen Ordner media.

• von_name
  TEXT, wer den Eintrag angelegt hat

• favorit
  INTEGER (0/1)

• created_at
  TEXT, Zeitpunkt der Erfassung als ISO 8601 in der Ortszeit des Geräts

• fields_json
  TEXT, die Felder des Tagebuchs als JSON-Objekt. So kommen neue Felder ohne Änderung der Tabelle dazu.

Tabelle "remote_imports" (seit Schema-Version 2): Sie merkt sich je Server, welcher lokale Eintrag schon mit "Lokale Daten importieren" übertragen wurde (local_id, diary, server_base, remote_id, imported_at). Deshalb legt ein zweiter Import keine doppelten Einträge an.

Beim lokalen Datenspeicher gibt es keinen Papierkorb: Ein gelöschter Eintrag ist sofort weg. Der Reiter "Verlauf" zeigt dort nur Beispieldaten.

Auf dem eigenen Server (Datenspeicher "Server")

Der Server legt die Einträge anders ab als das Gerät: eine Tabelle je Tagebuch, und jedes Feld des Tagebuchs ist eine eigene Spalte. Der Server der Entwickler nutzt MariaDB und nennt die Tabellen bdata (Schwangerschaft) und edata (Entwicklung). Die Namen sind frei wählbar, die App sieht nur die Antworten der API.

Spalten beider Tabellen:

• id
  ganze Zahl, Primärschlüssel, zählt automatisch hoch

• kalender_datum
  Tag des Eintrags (JJJJ-MM-TT)

• bilder
  Text, der Medienordner des Eintrags, zum Beispiel uploads/20260610_143000_ab12cd. Leer, wenn der Eintrag keine Medien hat.

• von_name
  Text, wer den Eintrag angelegt hat

• favorit
  0 oder 1, Vorgabe 0

• created_at
  Zeitpunkt des Anlegens. Die Datenbank setzt ihn selbst (Vorgabe: aktuelle Zeit).

Dazu kommen je Tagebuch die eigenen Felder, alle als Text:

• Schwangerschaft: gewicht, bauchumfang, empfinden, gelueste, sonstiges
• Entwicklung: gewicht, groesse, kopfumfang, notiz, sonstiges

Auch die Messwerte sind Text, so wie sie eingetippt wurden (6,71 oder 6.71).

Für MariaDB oder MySQL legen diese Befehle die beiden Tabellen an:

CREATE TABLE bdata (
  id INT AUTO_INCREMENT PRIMARY KEY,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  kalender_datum DATE NOT NULL,
  von_name TEXT NOT NULL,
  bilder TEXT NOT NULL,
  favorit TINYINT(1) NOT NULL DEFAULT 0,
  gewicht TEXT NOT NULL,
  bauchumfang TEXT NOT NULL,
  empfinden TEXT NOT NULL,
  gelueste TEXT NOT NULL,
  sonstiges TEXT NULL
) CHARACTER SET utf8mb4;

CREATE TABLE edata (
  id INT AUTO_INCREMENT PRIMARY KEY,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  kalender_datum DATE NOT NULL,
  von_name TEXT NOT NULL,
  bilder TEXT NOT NULL,
  favorit TINYINT(1) NOT NULL DEFAULT 0,
  gewicht TEXT NOT NULL,
  groesse TEXT NOT NULL,
  kopfumfang TEXT NOT NULL,
  notiz TEXT NOT NULL,
  sonstiges TEXT NULL
) CHARACTER SET utf8mb4;

Felder ohne Angabe speichert der Server als leeren Text, nicht als NULL.

Ordner auf dem Server:

• uploads/<ordner>/
  Ein Ordner je Eintrag mit Medien. Sein Pfad steht in der Spalte bilder. Darin liegen die Fotos und Videos.
  Der Server der Entwickler legt dort zusätzlich ab: .thumbs (fertige Vorschaubilder), .orig (Originale umgewandelter Videos) und meta.json (Tag des Eintrags). Die App bekommt davon nichts zu sehen.

• .chunks/<upload_id>/
  Dateien, die gerade in Stücken hochgeladen werden. Erst mit dem Eintrag wandern sie nach uploads.

• .papierkorb/<kennung>/
  Gelöschte Einträge: die Zeile aus der Tabelle als Datei und der Medienordner. Nach 30 Tagen entfernt der Server sie endgültig.

Welche Aufrufe der Server beantworten muss, steht unter "Aufbau der API".

Sicherung & Gerätewechsel

Android sichert die App automatisch. Was dabei mitgeht, legt die App bewusst unterschiedlich fest:

• Cloud-Backup (über das Google-Konto)
  Nur die Datenbank, also die Einträge samt Texten. Fotos und Videos bleiben außen vor – sie sind um ein Vielfaches größer als das, was ein automatisches Backup aufnehmen darf, und würden es nicht vergrößern, sondern ganz scheitern lassen. Ebenfalls nicht mit in die Cloud gehen die Einstellungen, weil dort der API-Key und das Cloudflare Service Token stehen.

• Direkter Gerätewechsel (altes Gerät → neues Gerät)
  Hier gibt es diese Grenze nicht: Medien und Einstellungen kommen mit. Die Übertragung läuft Ende-zu-Ende-verschlüsselt unmittelbar zwischen den beiden Geräten.

Nach einer Wiederherstellung aus der Cloud sind die Einträge also vollständig da, die zugehörigen Fotos und Videos aber nicht – für die ist das ZIP-Backup der richtige Weg (Einstellungen, Datenspeicher "Lokal auf diesem Gerät", Abschnitt "Sicherung"). Server-Adresse, API-Key und ein etwaiges Cloudflare Service Token müssen in dem Fall ebenfalls neu eingetragen werden, den Zertifikats-Ordner für mTLS muss man in beiden Fällen neu auswählen.
"""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    api: ApiService,
    onZurueck: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val certSource = remember { CertSource(context, settings) }
    val backup = remember { LocalBackupService(context) }
    val importService = remember { LocalApiImportService(context) }

    var mode by remember { mutableStateOf(settings.mode) }
    var serverUrl by remember { mutableStateOf(settings.serverBase) }
    var apiKey by remember { mutableStateOf(settings.apiKey) }
    var cfClientId by remember { mutableStateOf(settings.cfAccessClientId) }
    var cfClientSecret by remember { mutableStateOf(settings.cfAccessClientSecret) }
    var cfSichtbar by remember { mutableStateOf(false) }
    var apiKeySichtbar by remember { mutableStateOf(false) }
    var appName by remember { mutableStateOf(settings.appName) }
    var nutzer by remember { mutableStateOf(settings.users) }
    var standardNutzer by remember { mutableStateOf(settings.defaultUser) }
    var certsOk by remember { mutableStateOf(false) }
    var exportiert by remember { mutableStateOf(false) }
    var restauriert by remember { mutableStateOf(false) }
    var importiert by remember { mutableStateOf(false) }
    var importStand by remember { mutableStateOf(0 to 0) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var personDialog by remember { mutableStateOf(false) }
    var restoreNachfrage by remember { mutableStateOf(false) }
    var importNachfrage by remember { mutableStateOf(false) }
    var certPruefung by remember { mutableIntStateOf(0) }

    fun zeige(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }

    LaunchedEffect(certPruefung) {
        certsOk = runCatching { certSource.readCredentials() }.isSuccess
    }

    val ordnerWahl = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching { certSource.uebernehmeOrdner(uri) }
                .onFailure { zeige("Der Ordner ließ sich nicht übernehmen: ${it.message}") }
            certPruefung++
        }
    }

    val backupSpeichern = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            exportiert = true
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { ziel ->
                        backup.export(ziel)
                    } ?: error("Datei ließ sich nicht schreiben.")
                }.fold(
                    onSuccess = { zeige("Backup gespeichert") },
                    onFailure = { zeige("Backup fehlgeschlagen: ${it.message}") },
                )
                exportiert = false
            }
        }
    }

    val backupOeffnen = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            restauriert = true
            scope.launch {
                runCatching { backup.restore(context, uri) }.fold(
                    onSuccess = { zeige(if (it == 1) "1 Eintrag wiederhergestellt" else "$it Einträge wiederhergestellt") },
                    onFailure = { zeige("Wiederherstellung fehlgeschlagen: ${it.message}") },
                )
                restauriert = false
            }
        }
    }

    Scaffold(
        topBar = { MhKopf(titel = "Einstellungen", onZurueck = onZurueck) },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Mh.farben.bg,
    ) { innen ->
        val f = Mh.farben
        Column(
            modifier = Modifier
                .padding(innen)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Mh.rand)
                .padding(bottom = Mh.abstand8),
        ) {
            MhGruppenLabel("Personen", Modifier.padding(top = 0.dp))
            if (nutzer.isEmpty()) {
                Text(
                    "Noch keine Person angelegt. Lege mindestens eine an, " +
                        "dann kannst du sie beim Eintrag auswählen.",
                    style = MhTypo.small,
                    color = f.textSecondary,
                )
            } else {
                MhListe(nutzer) { name ->
                    MhListenZeile(
                        name,
                        symbol = R.drawable.ic_mh_user,
                        untertitel = if (name == standardNutzer) "Wird beim Eintrag vorgewählt" else null,
                        rechts = {
                            MhAuswahl(
                                "Standard",
                                gewaehlt = name == standardNutzer,
                                onClick = {
                                    standardNutzer = if (standardNutzer == name) "" else name
                                    settings.defaultUser = standardNutzer
                                },
                            )
                            MhSymbolButton(R.drawable.ic_mh_trash, "$name entfernen", {
                                nutzer = nutzer - name
                                settings.users = nutzer
                                if (settings.selectedUser == name) settings.selectedUser = ""
                                if (standardNutzer == name) {
                                    standardNutzer = ""
                                    settings.defaultUser = ""
                                }
                            })
                        },
                    )
                }
            }
            Spacer(Modifier.height(Mh.abstand2))
            MhZweitButton("Person hinzufügen", { personDialog = true }, symbol = R.drawable.ic_mh_user_plus)

            MhGruppenLabel("Name im Titel")
            MhFeld("Name", hinweis = "Die App heißt dann „Hello ${appName.trim().ifEmpty { AppSettings.DEFAULT_APP_NAME }}!“.") {
                OutlinedTextField(
                    value = appName,
                    onValueChange = {
                        appName = it
                        settings.appName = it
                    },
                    placeholder = { Text(AppSettings.DEFAULT_APP_NAME, style = MhTypo.body) },
                    singleLine = true,
                    textStyle = MhTypo.body,
                    colors = mhFeldFarben(),
                    shape = MhFeldForm,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            MhGruppenLabel("Datenspeicher")
            ModusZeile(
                gewaehlt = mode == DataSourceMode.LOCAL,
                titel = "Lokal auf diesem Gerät",
                untertitel = "SQLite-Datenbank und lokaler Medienordner",
            ) {
                mode = DataSourceMode.LOCAL
                settings.mode = mode
                api.reset()
            }
            MhTrennlinie()
            ModusZeile(
                gewaehlt = mode != DataSourceMode.LOCAL,
                titel = "Server",
                untertitel = "API mit API-Key, Client-Zertifikat oder Cloudflare Service Token",
            ) {
                if (mode == DataSourceMode.LOCAL) {
                    mode = DataSourceMode.API_KEY
                    settings.mode = mode
                    api.reset()
                }
            }

            if (mode == DataSourceMode.LOCAL) {
                MhGruppenLabel("Sicherung")
                Column(verticalArrangement = Arrangement.spacedBy(Mh.abstand2)) {
                    MhZweitButton(
                        if (exportiert) "Backup wird erstellt …" else "Backup speichern",
                        { backupSpeichern.launch(backup.dateiname()) },
                        symbol = R.drawable.ic_mh_save,
                        enabled = !exportiert && !restauriert,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MhZweitButton(
                        if (restauriert) "Backup wird wiederhergestellt …" else "Backup wiederherstellen",
                        { restoreNachfrage = true },
                        symbol = R.drawable.ic_mh_undo,
                        enabled = !exportiert && !restauriert,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Als Ziel im Dateidialog zum Beispiel Google Drive wählen.",
                        style = MhTypo.small,
                        color = f.textSecondary,
                    )
                }
            } else {
                MhGruppenLabel("Anmeldung")
                ModusZeile(
                    gewaehlt = mode == DataSourceMode.API_KEY,
                    titel = "API-Key",
                    untertitel = "Empfohlen, Key als X-API-Key-Header",
                ) {
                    mode = DataSourceMode.API_KEY
                    settings.mode = mode
                    api.reset()
                }
                MhTrennlinie()
                ModusZeile(
                    gewaehlt = mode == DataSourceMode.MTLS,
                    titel = "Client-Zertifikat (mTLS)",
                    untertitel = "Anmeldung per client.crt und client.key",
                ) {
                    mode = DataSourceMode.MTLS
                    settings.mode = mode
                    api.reset()
                }
                MhTrennlinie()
                ModusZeile(
                    gewaehlt = mode == DataSourceMode.CLOUDFLARE,
                    titel = "Cloudflare Access",
                    untertitel = "Service Token, API-Key optional zusätzlich",
                ) {
                    mode = DataSourceMode.CLOUDFLARE
                    settings.mode = mode
                    api.reset()
                }

                MhGruppenLabel("Server")
                Column(verticalArrangement = Arrangement.spacedBy(Mh.abstand4)) {
                    MhFeld("Server-Adresse", hinweis = "z. B. https://baby.example.org (ohne /api)") {
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = {
                                serverUrl = it
                                settings.serverBase = it
                                api.reset()
                            },
                            singleLine = true,
                            textStyle = MhTypo.body,
                            colors = mhFeldFarben(),
                            shape = MhFeldForm,
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (mode == DataSourceMode.MTLS) {
                        MhHinweis(
                            certSource.locationLabel ?: "Kein Ordner ausgewählt",
                            titel = if (certsOk) "Zertifikate gefunden" else "Keine Zertifikate gefunden",
                            art = if (certsOk) MhHinweisArt.Erfolg else MhHinweisArt.Fehler,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Mh.abstand2),
                            verticalArrangement = Arrangement.spacedBy(Mh.abstand2),
                        ) {
                            MhZweitButton("Ordner wählen", { ordnerWahl.launch(null) }, symbol = R.drawable.ic_mh_folder)
                            MhTextButton("Erneut prüfen", {
                                certPruefung++
                                scope.launch {
                                    val ok = runCatching { certSource.readCredentials() }.isSuccess
                                    zeige(if (ok) "Zertifikate gefunden" else "Keine Zertifikate gefunden")
                                }
                            }, symbol = R.drawable.ic_mh_refresh)
                        }
                    }

                    // Cloudflare Access prüft das Service Token am Rand und reicht
                    // die Anfrage erst danach an den Server weiter. Beide Hälften
                    // sind nötig: mit einer weist Cloudflare genauso ab wie ohne.
                    if (mode == DataSourceMode.CLOUDFLARE) {
                        CfFeld(
                            wert = cfClientId,
                            titel = "Client-ID",
                            hinweis = "Client-ID des Service Tokens, endet üblicherweise auf „.access“.",
                            sichtbar = cfSichtbar,
                            onSichtbarkeit = { cfSichtbar = !cfSichtbar },
                        ) {
                            cfClientId = it
                            settings.cfAccessClientId = it
                            api.reset()
                        }
                        CfFeld(
                            wert = cfClientSecret,
                            titel = "Client-Secret",
                            hinweis = "Service Tokens laufen ab, standardmäßig nach einem Jahr.",
                            sichtbar = cfSichtbar,
                            onSichtbarkeit = { cfSichtbar = !cfSichtbar },
                        ) {
                            cfClientSecret = it
                            settings.cfAccessClientSecret = it
                            api.reset()
                        }
                    }

                    MhFeld(
                        "API-Key",
                        zusatz = if (mode == DataSourceMode.API_KEY) null else "optional",
                        hinweis = when (mode) {
                            DataSourceMode.MTLS ->
                                "Zusätzlich zum Client-Zertifikat, falls der Server beides verlangt."
                            DataSourceMode.CLOUDFLARE ->
                                "Zusätzlich zum Service Token, falls der Server dahinter einen Key verlangt."
                            else -> "Pro Gerät ein eigener Key, vom Server ausgestellt."
                        },
                    ) {
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = {
                                apiKey = it
                                settings.apiKey = it
                                api.reset()
                            },
                            singleLine = true,
                            textStyle = MhTypo.body,
                            colors = mhFeldFarben(),
                            shape = MhFeldForm,
                            visualTransformation = if (apiKeySichtbar) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                            trailingIcon = {
                                MhSymbolButton(
                                    if (apiKeySichtbar) R.drawable.ic_mh_eye_off else R.drawable.ic_mh_eye,
                                    if (apiKeySichtbar) "Verbergen" else "Anzeigen",
                                    { apiKeySichtbar = !apiKeySichtbar },
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                MhGruppenLabel("Übernahme")
                MhZweitButton(
                    if (importiert) "Import ${importStand.first} / ${importStand.second} …" else "Lokale Daten importieren",
                    { importNachfrage = true },
                    symbol = R.drawable.ic_mh_upload,
                    enabled = !importiert,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Mh.abstand2))
                Text(
                    "Überträgt lokale Einträge einmalig zum eingestellten Server.",
                    style = MhTypo.small,
                    color = f.textSecondary,
                )

                MhGruppenLabel("Erklärung")
                MhListenZeile(
                    "Aufbau der API",
                    symbol = R.drawable.ic_mh_cloud,
                    pfeil = true,
                    onClick = { infoDialog = "Aufbau der API" to API_INFO_TEXT.trim() },
                )
                MhTrennlinie()
                MhListenZeile(
                    "Aufbau der Datenbank",
                    symbol = R.drawable.ic_mh_info,
                    pfeil = true,
                    onClick = { infoDialog = "Aufbau der Datenbank" to DB_INFO_TEXT.trim() },
                )
            }
        }
    }

    if (personDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { personDialog = false },
            title = { Text("Person hinzufügen", style = MhTypo.h2) },
            text = {
                MhFeld("Name") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = MhTypo.body,
                        colors = mhFeldFarben(),
                        shape = MhFeldForm,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                MhTextButton("Hinzufügen", {
                    val bereinigt = name.trim()
                    personDialog = false
                    if (bereinigt.isEmpty()) return@MhTextButton
                    if (nutzer.any { it.equals(bereinigt, ignoreCase = true) }) {
                        zeige("„$bereinigt“ ist schon angelegt")
                        return@MhTextButton
                    }
                    nutzer = nutzer + bereinigt
                    settings.users = nutzer
                })
            },
            dismissButton = { MhTextButton("Abbrechen", { personDialog = false }) },
        )
    }

    if (restoreNachfrage) {
        AlertDialog(
            onDismissRequest = { restoreNachfrage = false },
            title = { Text("Backup wiederherstellen", style = MhTypo.h2) },
            text = {
                Text(
                    "Alle derzeit lokal gespeicherten Einträge und Medien werden durch " +
                        "den Inhalt des Backups ersetzt. Das lässt sich nicht rückgängig machen.",
                    style = MhTypo.body,
                )
            },
            confirmButton = {
                MhTextButton("Backup auswählen", {
                    restoreNachfrage = false
                    backupOeffnen.launch(arrayOf("application/zip"))
                })
            },
            dismissButton = { MhTextButton("Abbrechen", { restoreNachfrage = false }) },
        )
    }

    if (importNachfrage) {
        AlertDialog(
            onDismissRequest = { importNachfrage = false },
            title = { Text("Lokale Daten importieren", style = MhTypo.h2) },
            text = {
                Text(
                    "Noch nicht übertragene lokale Einträge werden samt Medien und " +
                        "Favoriten an den eingestellten Server gesendet. Bereits für " +
                        "diesen Server importierte Einträge werden übersprungen.",
                    style = MhTypo.body,
                )
            },
            confirmButton = {
                MhTextButton("Import starten", {
                    importNachfrage = false
                    importiert = true
                    importStand = 0 to 0
                    scope.launch {
                        runCatching {
                            settings.serverBase = serverUrl
                            settings.apiKey = apiKey
                            api.reset()
                            importService.import(api, settings.serverBase) { aktuell, gesamt ->
                                importStand = aktuell to gesamt
                            }
                        }.fold(
                            onSuccess = {
                                zeige("${it.imported} Einträge importiert, ${it.skipped} schon vorhanden")
                            },
                            onFailure = { zeige("Import fehlgeschlagen: ${it.message}") },
                        )
                        importiert = false
                    }
                })
            },
            dismissButton = { MhTextButton("Abbrechen", { importNachfrage = false }) },
        )
    }

    infoDialog?.let { (titel, inhalt) ->
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            title = { Text(titel, style = MhTypo.h2) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(inhalt, style = MhTypo.small)
                }
            },
            confirmButton = { MhTextButton("Schließen", { infoDialog = null }) },
        )
    }
}

/**
 * Eingabefeld für eine Hälfte des Cloudflare Service Tokens: verdeckt, mit
 * Auge zum Aufdecken. Beide Hälften teilen sich den Schalter, weil sie
 * ohnehin zusammen eingetragen werden.
 */
@Composable
private fun CfFeld(
    wert: String,
    titel: String,
    hinweis: String,
    sichtbar: Boolean,
    onSichtbarkeit: () -> Unit,
    onAenderung: (String) -> Unit,
) {
    MhFeld(titel, hinweis = hinweis) {
        OutlinedTextField(
            value = wert,
            onValueChange = onAenderung,
            singleLine = true,
            textStyle = MhTypo.body,
            colors = mhFeldFarben(),
            shape = MhFeldForm,
            visualTransformation = if (sichtbar) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            trailingIcon = {
                MhSymbolButton(
                    if (sichtbar) R.drawable.ic_mh_eye_off else R.drawable.ic_mh_eye,
                    if (sichtbar) "Verbergen" else "Anzeigen",
                    onSichtbarkeit,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Auswahlzeile mit Optionsfeld: Titel, Nebentext, ganze Zeile tippbar. */
@Composable
private fun ModusZeile(
    gewaehlt: Boolean,
    titel: String,
    untertitel: String,
    onWahl: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = onWahl)
            .padding(vertical = Mh.abstand2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = gewaehlt,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = Mh.farben.primary,
                unselectedColor = Mh.farben.borderStrong,
            ),
        )
        Spacer(Modifier.padding(start = Mh.abstand3))
        Column {
            Text(titel, style = MhTypo.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = Mh.farben.textStrong)
            Text(untertitel, style = MhTypo.small, color = Mh.farben.textSecondary)
        }
    }
}
