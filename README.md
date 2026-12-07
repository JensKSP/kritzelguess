<p align="center"><img src="play-store/graphics/icon-512.png" width="128" height="128" alt="Spiel-Icon von KritzelGuess"></p>

# KritzelGuess

KritzelGuess ist ein Offline-Zeichenspiel für Android-Smartphones und -Tablets. Zeichne den gesuchten Begriff, bevor die Zeit abläuft. Die App wertet deine Skizze direkt auf dem Gerät aus und beendet die Runde, sobald sie den Begriff richtig errät. Falsche Zwischentipps lassen dir Zeit zum Weiterzeichnen.

<img src="docs/images/zeichenrunde.png" width="300" alt="Eine gezeichnete Kühlbox in Runde drei. Es bleiben 16 Sekunden und der letzte Tipp war „Schublade“.">

In der **Punktechallenge** bestätigst du die Namen von einem bis vier Spielern. Anzahl und Namen bleiben lokal gespeichert und lassen sich gemeinsam ändern. Im Mehrspielermodus zeichnet ihr abwechselnd auf demselben Gerät; jeder bekommt drei Runden und einen eigenen Punktestand. Bei der Übergabe bleibt die Uhr bis zum nächsten Start stehen. Ein Zeitablauf oder Überspringen zählt null Punkte und beendet nur die aktuelle Runde, auch im Einzelspiel. Qualifizierende Highscores werden automatisch unter den bestätigten Namen gespeichert.

<img src="docs/images/punkte.png" width="300" alt="Das Spiel erkennt die Kühlbox nach 14,5 Sekunden und vergibt 1.031 Punkte.">

In **All you can draw** spielst du solo. Wähle auf der Startseite eine feste Schwierigkeit. Jeder erkannte Begriff zählt einen Punkt und bringt dich zum nächsten Bild. Sobald die Zeit für ein Bild abläuft oder du einen Begriff überspringst, endet die Serie. Jede der drei Stufen hat eine eigene lokale Top 10.

<img src="docs/images/spielmodus.png" width="300" alt="Startseite mit ausgewähltem Modus „All you can draw“ und den drei Schwierigkeitsstufen.">

Die Standardbudgets der Punktechallenge sind 1000 Punkte / 60 Sekunden (Einfach), 1500 / 45 (Mittel) und 2000 / 30 (Schwierig). Die Startpunkte sind `Basispunkte × min(1, Standardzeit / gewählte Zeit)`. Bei Erkennung wird dieser Wert mit dem verbleibenden Zeitanteil multipliziert und auf ganze Punkte gerundet. Pausen zählen nicht mit. Die Punktechallenge hat eine gemeinsame lokale Top 10 für alle Schwierigkeitsstufen. Es zählt die Summe der drei Runden pro Person. Gespeicherte Einträge aus der früheren Wertung findest du unter „Frühere Ergebnisse“.

Auf der Startseite öffnet „So geht’s“ die Anleitung für den ausgewählten Spielmodus. In beiden Modi wird mit dem Finger und ohne Schrift gezeichnet. ViTamin-S bewertet jede Skizze gegen alle 950 Begriffe. Die Zeichenaufträge verteilen sich auf drei getrennte Mengen mit 150 leichten, 300 mittleren und 500 schweren Begriffen. Der erste Tipp ist je nach Stufe frühestens nach drei, vier oder fünf Sekunden möglich. Nach jedem sichtbaren Tipp vergehen mindestens drei Sekunden bis zum nächsten. Bei unveränderter Zeichnung folgt der nächste ungenannte Vorschlag. Nach einem neuen Strich entscheidet die aktualisierte Rangfolge. Ist ein Tipp fällig und liegt noch kein Vorschlag vor, darf die App sofort raten, sobald einer vorliegt.

## Downloads und Mitarbeit

Die [GitHub-Releases](https://github.com/JensKSP/kritzelguess/releases) enthalten signierte Nightly-APKs für Android 12 und neuer. Der nächtliche Lauf startet um 02:17 UTC. Anleitung zur Signaturprüfung und zur späteren Play-Veröffentlichung stehen im [Release-Leitfaden](play-store/github-releases.md). Fehler und Vorschläge sind unter [Issues](https://github.com/JensKSP/kritzelguess/issues) willkommen. [Beitragen](CONTRIBUTING.md) · [Verhaltenskodex](CODE_OF_CONDUCT.md) · [Sicherheit](SECURITY.md)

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

## Zeichnungserkennung

Das Hauptspiel enthält den unveränderten ViTamin-S-Bildencoder und die 950 Beispielzeichnungen aus dem [Worttest](datasets/catalog-950/top5/README.md). Auf den ausgewählten Referenzen lag der gesuchte Begriff immer unter den ersten fünf. Die unabhängige Gegenprobe mit Handyzeichnungen erreichte 98 von 234 innerhalb der ersten fünf. Läuft die Zeit ab, zeigt das Spiel die Referenzzeichnung zur Auflösung. Die früheren Messungen und Katalogprüfungen liegen unter `datasets/`.

## Sprachen und Schwierigkeit

Menüs, Hilfe, Datenschutzerklärung, Zeichenbegriffe und Modelltipps sind auf Deutsch,
Englisch, Spanisch, Französisch, Japanisch und vereinfachtem Chinesisch verfügbar.
Die Sprache folgt zunächst dem System und lässt sich in den Optionen ändern.
Ab Android 13 kann sie auch in den Android-App-Einstellungen gewählt werden.
Die Begriffs-IDs und ihre Zuordnung zu den 950 Textvektoren sind in allen Sprachen gleich.

Im Modus „Steigernd“ wachsen die Begriffskataloge von 150 über 300 auf 500, während
die Standardzeiten von 60 über 45 auf 30 Sekunden sinken.

## Prüfungen

```bash
bash gradlew spotlessCheck
bash gradlew checkSourceFileSize check
bash gradlew -PisolatedGameTest=true :KritzelGuess:connectedDebugAndroidTest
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
- Die [Modelldokumentation](KritzelGuess/src/main/assets/ml/README.md) beschreibt Herkunft, Prüfsummen, Lizenzen und Eingabeformat des mitgelieferten Modells.

Die Kühlbox in den Bildschirmaufnahmen wurde im Spiel nach der Vorlage „Cooler“ von Delapouite gezeichnet. [Original auf Game-icons.net](https://game-icons.net/1x1/delapouite/cooler.html) · [Lizenz CC BY 3.0](https://creativecommons.org/licenses/by/3.0/)
