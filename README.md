# Murmel

Murmel ist eine Android-Version von [Handy](https://github.com/cjpais/Handy) (Sprache zu Text, MIT-Lizenz) mit einem schwebenden Knopf: Knopf antippen, sprechen, der erkannte Text erscheint im gerade offenen Eingabefeld einer beliebigen App. Dazu kommen Sprachbefehle, mit denen sich das Handy bedienen lässt.

Alles läuft auf dem Handy. Es gibt keine Cloud und keinen externen KI-Dienst. Das Netzwerk wird nur zum Herunterladen der Sprachmodelle benutzt (und, wenn du es einrichtest, für Shelly-Lichter im eigenen WLAN).

*English, short: Murmel is an Android fork of Handy. A floating button records speech, transcribes it fully on-device (GGUF models via transcribe-cpp) and inserts the text into the focused field of any app via an accessibility service. Optional German voice commands control the phone. The UI is German.*

Dies ist ein privates Hobbyprojekt, ohne Garantie. Es wird nicht über den Play Store verteilt, sondern selbst gebaut und installiert.

## Funktionen

**Diktieren**
- Schwebender Knopf über allen Apps (Vordergrunddienst mit Mikrofon). Er lässt sich verschieben.
- Aufnahme per Antippen beenden oder automatisch nach einer einstellbaren Pause.
- Erkennung vollständig lokal. Die Modelle stammen aus dem Katalog von Handy und lassen sich in der App herunterladen, wählen, löschen und mit einem Geschwindigkeitstest vergleichen.
- Einfügen in andere Apps über eine Bedienungshilfe, mit Rückfällen (Text setzen, Eingabemethode, Zwischenablage). Passwortfelder werden übersprungen.

**Sprachbefehle** (Hauptschalter in den Einstellungen, standardmäßig aus)
- Auslösen per langem Druck auf den Knopf (er wird blau) oder durch ein Schlüsselwort am Satzanfang (Standard „Computer“, änderbar).
- Bis zu drei Befehle in einem Satz, verbunden mit „und“ oder „dann“.
- Apps öffnen und schließen, Startseite, Zurück, Bildschirm sperren, Screenshot, Taschenlampe, Musik und Lautstärke, Timer und Wecker, Webseiten öffnen, Einstellungsseiten öffnen und Shelly-Lichter schalten.
- Die vollständige Liste steht in [BEFEHLE.md](BEFEHLE.md) und in der App unter „Info“ (mit Filter).
- Rückmeldung als Blase am Knopf, wahlweise mit Quittungstönen (selbst erzeugt), Sprachausgabe der Android-Systemstimme und Vibration.

**Sicherung**
- Alle Einstellungen von Murmel (auch Lichter mit Passwörtern) und das gewählte Modell lassen sich in einer mit Passwort verschlüsselten Datei speichern und wieder laden (AES-256-GCM, Schlüssel per PBKDF2). Es gibt keine Wiederherstellung bei vergessenem Passwort. Die Modelldateien sind nicht enthalten.

## Voraussetzungen

- Android 15 oder neuer, 64-Bit-ARM (arm64-v8a).
- Sprachmodelle brauchen je nach Größe 100 MB bis über 1 GB Speicher und etwas Arbeitsspeicher.
- Berechtigungen: Mikrofon, Anzeige über anderen Apps, Bedienungshilfe, Benachrichtigungen. Für Sprachbefehle zusätzlich Vibration und Timer/Wecker stellen.

## Installation und Hinweise

Die APK wird nicht über den Play Store verteilt:

1. APK selbst bauen (siehe unten) und signieren.
2. Auf dem Handy installieren. Play Protect kann warnen, weil die App Bedienungshilfe, Überlagerung und Mikrofon kombiniert.
3. Bei selbst installierten Apps die „Eingeschränkten Einstellungen“ zulassen (App-Info → Menü ⋮), sonst lässt sich die Bedienungshilfe nicht einschalten.
4. In der App unter „Start“ die Schritte der Einrichtung durchgehen.

Die Bedienungshilfe kann den Inhalt anderer Apps lesen und Eingaben ausführen. Wer sie einschaltet, vertraut der App. Prüfe den Quelltext selbst, bevor du sie benutzt. Android kann die Bedienungshilfe nach einem App-Update wieder ausschalten.

## Bauen

Grundlage ist der Tauri-2-Quelltext von Handy (siehe [README.handy.md](README.handy.md) und [BUILD.md](BUILD.md)). Für Android braucht man:

- Rust mit dem Ziel `aarch64-linux-android`, Bun, JDK 17 oder neuer
- Android SDK 35 und NDK 27, CMake und Ninja
- Umgebungsvariablen `ANDROID_HOME`, `ANDROID_NDK_HOME`, `JAVA_HOME`

Ablauf, wie ich ihn benutze:

```bash
bun install
# Embedded Voice-Activity-Modell, siehe AGENTS.md
mkdir -p src-tauri/resources/models
curl -L -o src-tauri/resources/models/silero-vad-v6.2-F32.gguf \
  https://huggingface.co/handy-computer/silero-vad-v6.2-gguf/resolve/main/silero-vad-v6.2-F32.gguf

# Erkennungs-Worker als Bibliothek
export TRANSCRIBE_CMAKE_ARGS="-DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DGGML_NATIVE=OFF -DGGML_CPU_ARM_ARCH=armv8.2-a+dotprod"
(cd src-tauri && cargo build --release --target aarch64-linux-android --bin murmel_worker)
# Ergebnis nach src-tauri/gen/android/app/src/main/jniLibs/arm64-v8a/libmurmel_worker.so kopieren

bun run tauri android build --apk --target aarch64
```

- Der Build mit `armv8.2-a+dotprod` ist schneller auf neueren Prozessoren. Für ältere lässt man den Zusatz `+dotprod` weg.
- Danach die APK mit `zipalign` und `apksigner` und einem eigenen Schlüssel signieren. Schlüssel und Passwörter gehören nicht ins Repository.
- Der Build ist anspruchsvoll (große C++-Bibliotheken, viel Arbeitsspeicher, rund 10 Minuten oder mehr). Nicht jeder Schritt ist hier vollständig beschrieben, weil ich ihn mit eigenen Hilfsskripten ausführe.

## Tests

Die Logik der Sprachbefehle (Schlüsselwort, Satzzerlegung, App- und Gerätenamen, Zeiten) liegt in `src-tauri/murmel-logic` und läuft ohne Android:

```bash
cd src-tauri/murmel-logic
cargo test
```

## Aufbau

- `src/mobile/`: Oberfläche für Android (Start, Modelle, Einstellungen, Info)
- `src-tauri/src/voice_commands.rs`, `murmel_settings.rs`, `android_bridge.rs`: Ablauf der Befehle, Einstellungen, Verbindung zu Android
- `src-tauri/murmel-logic/`: reine, getestete Logik
- `src-tauri/gen/android/app/src/main/java/app/murmel/`: Kotlin-Teil (Knopf, Bedienungshilfe, Befehlsbausteine, Rückmeldung, Shelly)

## Shelly-Lichter

Unter Einstellungen → Sprachbefehle → „Lichter (Shelly)“ trägst du für jedes Licht eine Bezeichnung und die Kennung des Shelly ein (z. B. `shelly1minig3-aabbccddeeff`). Murmel findet die IP im WLAN selbst (mDNS) und schaltet über die lokale Schnittstelle. Das gilt für Shellys der neuen Generation (Gen2 und neuer). Ein Passwort ist optional und wird im Klartext im privaten Datenordner der App gespeichert. Das funktioniert nur im selben WLAN.

## Lizenz und Dank

MIT-Lizenz, siehe [LICENSE](LICENSE). Murmel baut auf [Handy](https://github.com/cjpais/Handy) von CJ Pais auf und nutzt dessen Erkennungs-Bibliotheken und Modellkatalog. Danke dafür.
