# TurboDoodle

TurboDoodle ist ein Offline-Zeichenspiel für Android-Smartphones und -Tablets. Zeichne den gesuchten Begriff, bevor die Zeit abläuft. Die App wertet deine Skizze direkt auf dem Gerät aus und beendet die Runde, sobald sie den Begriff richtig errät. Die Punkte sinken mit der aktiven Zeichenzeit; falsche Tipps ziehen keine zusätzlichen Punkte ab.

Vor jedem Spiel bestätigst du die Namen von einem bis vier Spielern. Anzahl und Namen bleiben lokal gespeichert und lassen sich gemeinsam ändern. Im Mehrspielermodus zeichnet ihr abwechselnd auf demselben Gerät; jeder bekommt drei Runden und einen eigenen Punktestand. Bei der Übergabe bleibt die Uhr bis zum nächsten Start stehen. Ein Zeitablauf oder Überspringen zählt null Punkte und beendet nur die aktuelle Runde, auch im Einzelspiel. Qualifizierende Highscores werden automatisch unter den bestätigten Namen gespeichert.

Die Standardbudgets sind 1000 Punkte / 30 Sekunden (Einfach), 1500 / 45 (Mittel) und 2000 / 60 (Schwierig). Die Startpunkte sind `Basispunkte × min(1, Standardzeit / gewählte Zeit)`. Bei Erkennung wird dieser Wert mit dem verbleibenden Zeitanteil multipliziert und auf ganze Punkte gerundet. Pausen zählen nicht mit. Die Highscore-Tabelle übernimmt die Summe der drei Runden unverändert; frühere Ergebnisse bleiben unter „Previous scores“ separat erhalten. Erstverzögerung und Abstand der Modelltipps sind je Schwierigkeit fest.

| Schwierigkeit | Begriffe | Erkennung |
| --- | ---: | --- |
| Einfach | 100 | Rastermodell |
| Mittel | 200 | SE-ResNet-Rastermodell mit ausgewähltem Begriffskatalog |
| Schwierig | 345 | Sketchformer-Modell für Zeichenstriche |

## Lokal bauen und starten

Öffne das Repository in Android Studio oder verwende den mitgelieferten Gradle Wrapper. Für den Build brauchst du ein mit dem Wrapper kompatibles JDK und das Android SDK mit Plattform 37. Die App läuft ab Android 12 (API 31).

```bash
bash gradlew :TurboDoodle:assembleDebug
```

Unter Windows verwende `gradlew.bat` anstelle von `bash gradlew`. Die Debug-APK liegt unter `TurboDoodle/build/outputs/apk/debug/TurboDoodle-debug.apk` und kann auf einem Gerät oder Emulator installiert werden:

```bash
adb install -r TurboDoodle/build/outputs/apk/debug/TurboDoodle-debug.apk
```

## Prüfungen

```bash
bash gradlew spotlessCheck
bash gradlew checkSourceFileSize check
bash gradlew :TurboDoodle:connectedDebugAndroidTest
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
Autor: Jens Köhler <jens+turbodoodle@koehler-speyer.de>.
Bibliotheken, Modelle, Datensätze und Schriftarten behalten ihre jeweiligen
Lizenzen und Urheberangaben; die Hinweise sind in der App unter „About“ enthalten.
Details zu Herkunft und Pflege stehen in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Projektstruktur

- `TurboDoodle/src/main/kotlin/com/turbodoodle/game/` enthält Spiellogik, Zeichenfläche, Modellauswertung und Compose-Oberfläche.
- `TurboDoodle/src/test/` enthält lokale Unit-Tests, `TurboDoodle/src/androidTest/` die Gerätetests.
- Die [Modelldokumentation](TurboDoodle/src/main/assets/ml/README.md) beschreibt Herkunft, Prüfsummen, Lizenzen und Eingabeformate der mitgelieferten Modelle.
