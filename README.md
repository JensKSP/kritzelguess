# KritzelGuess

KritzelGuess ist ein Offline-Zeichenspiel für Android-Smartphones und -Tablets. Zeichne den gesuchten Begriff, bevor die Zeit abläuft. Die App wertet deine Skizze direkt auf dem Gerät aus und beendet die Runde, sobald sie den Begriff richtig errät. Die Punkte sinken mit der aktiven Zeichenzeit; falsche Tipps ziehen keine zusätzlichen Punkte ab.

Vor jedem Spiel bestätigst du die Namen von einem bis vier Spielern. Anzahl und Namen bleiben lokal gespeichert und lassen sich gemeinsam ändern. Im Mehrspielermodus zeichnet ihr abwechselnd auf demselben Gerät; jeder bekommt drei Runden und einen eigenen Punktestand. Bei der Übergabe bleibt die Uhr bis zum nächsten Start stehen. Ein Zeitablauf oder Überspringen zählt null Punkte und beendet nur die aktuelle Runde, auch im Einzelspiel. Qualifizierende Highscores werden automatisch unter den bestätigten Namen gespeichert.

Die Standardbudgets sind 1000 Punkte / 60 Sekunden (Einfach), 1500 / 45 (Mittel) und 2000 / 30 (Schwierig). Die Startpunkte sind `Basispunkte × min(1, Standardzeit / gewählte Zeit)`. Bei Erkennung wird dieser Wert mit dem verbleibenden Zeitanteil multipliziert und auf ganze Punkte gerundet. Pausen zählen nicht mit. Die Highscore-Tabelle übernimmt die Summe der drei Runden unverändert; frühere Ergebnisse bleiben unter „Previous scores“ separat erhalten. Erstverzögerung und Abstand der Modelltipps sind je Schwierigkeit fest.

| Schwierigkeit | Begriffe | Erkennung |
| --- | ---: | --- |
| Einfach | 100 | Rastermodell |
| Mittel | 200 | SE-ResNet-Rastermodell mit ausgewähltem Begriffskatalog |
| Schwierig | 345 | Sketchformer-Modell für Zeichenstriche |

## Lokal bauen und starten

Öffne das Repository in Android Studio oder verwende den mitgelieferten Gradle Wrapper. Für den Build brauchst du ein mit dem Wrapper kompatibles JDK und das Android SDK mit Plattform 37. Die App läuft ab Android 12 (API 31).

Die App-ID lautet `de.koehlerspeyer.games.kritzelguess`. Durch die Umbenennung hat sich auch die
App-ID geändert: Android installiert die App separat von früheren Entwicklungsversionen.
Deren lokale Spielstände und Einstellungen werden nicht automatisch übernommen.

```bash
bash gradlew :KritzelGuess:assembleDebug
```

Unter Windows verwende `gradlew.bat` anstelle von `bash gradlew`. Die Debug-APK liegt unter `KritzelGuess/build/outputs/apk/debug/KritzelGuess-debug.apk` und kann auf einem Gerät oder Emulator installiert werden:

```bash
adb install -r KritzelGuess/build/outputs/apk/debug/KritzelGuess-debug.apk
```

## Sprachen und Schwierigkeit

Menüs, Hilfe, Datenschutzerklärung, Zeichenbegriffe und Modelltipps sind auf Deutsch,
Englisch, Spanisch, Französisch, Japanisch und vereinfachtem Chinesisch verfügbar.
Die Sprache folgt zunächst dem System und lässt sich in den Optionen ändern.
Ab Android 13 kann sie auch in den Android-App-Einstellungen gewählt werden.
Modell-IDs und die Reihenfolge der Ausgabeklassen bleiben sprachunabhängig.

Im Modus „Steigernd“ wachsen die Begriffskataloge von 100 über 200 auf 345, während
die Standardzeiten von 60 über 45 auf 30 Sekunden sinken.

## Prüfungen

```bash
bash gradlew spotlessCheck
bash gradlew checkSourceFileSize check
bash gradlew :KritzelGuess:connectedDebugAndroidTest
```

Für `connectedDebugAndroidTest` muss ein Android-Gerät oder Emulator verbunden sein.

Detekt aktiviert alle eingebauten Regeln und bricht bereits bei Hinweisen ab. Die
Konfiguration wird validiert; auch Konfigurationswarnungen sind Fehler. Es gibt
keine Baseline und keine pauschalen Ausnahmen für Tests oder UI-Code. `check`
analysiert zusätzlich mit Typauflösung alle Haupt- und Testvarianten;
`assembleDebug` und `assembleRelease` prüfen auch ihre jeweilige Hauptvariante.
Compose-Funktionen dürfen die übliche PascalCase-Schreibweise verwenden. Wenige
lokal dokumentierte Ausnahmen betreffen Lebenszyklus-Ressourcen, die Fehlergrenze
des Inferenz-Workers und die expliziten UI-Ereignisse des ViewModels.

## Google Play vorbereiten

Die Vorbereitung für Google Play (Upload-Signatur, Store-Texte, Grafiken,
Datenschutzerklärung und Testplan) steht im [Release-Kit](play-store/README.md).
`bash tools/prepare_play_release.sh` erstellt das geprüfte, signierte Upload-Paket.
Private Signaturdateien bleiben lokal und müssen separat sicher gesichert werden.

## Kotlin formatieren

Spotless verwendet ktfmt mit Kotlin-Stil, vier Leerzeichen Einrückung und 120 Zeichen
Zeilenbreite. Quellcode, Tests und Gradle-Kotlin-Skripte erhalten einheitliche
Formatierung und MIT-Lizenzköpfe:

```bash
bash gradlew spotlessApply
```

`bash gradlew spotlessCheck` prüft ohne Änderungen. Die Prüfung läuft auch bei
`check`, `assembleDebug` und `assembleRelease`. Generierte Dateien sind ausgenommen.

## Lizenz

Der eigene Quellcode steht unter der [MIT-Lizenz](LICENSE).
Autor: Jens Köhler <jens+kritzelguess@koehler-speyer.de>.
Bibliotheken, Modelle, Datensätze und Schriftarten behalten ihre jeweiligen
Lizenzen und Urheberangaben; die Hinweise sind in der App unter „About“ enthalten.
Details zu Herkunft und Pflege stehen in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Projektstruktur

- `KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/` enthält Spiellogik, Zeichenfläche, Modellauswertung und Compose-Oberfläche.
- `KritzelGuess/src/test/` enthält lokale Unit-Tests, `KritzelGuess/src/androidTest/` die Gerätetests.
- Die [Modelldokumentation](KritzelGuess/src/main/assets/ml/README.md) beschreibt Herkunft, Prüfsummen, Lizenzen und Eingabeformate der mitgelieferten Modelle.
