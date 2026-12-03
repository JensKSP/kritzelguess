# TurboDoodle

TurboDoodle ist ein Offline-Zeichenspiel für Android-Smartphones und -Tablets. Zeichne den gesuchten Begriff, bevor die Zeit abläuft. Die App wertet deine Skizze direkt auf dem Gerät aus und beendet die Runde, sobald sie den Begriff richtig errät. Falsche Tipps kosten Punkte.

Vor jedem Spiel bestätigst du die Namen von einem bis vier Spielern. Anzahl und Namen bleiben lokal gespeichert und lassen sich gemeinsam ändern. Im Mehrspielermodus zeichnet ihr abwechselnd auf demselben Gerät; jeder bekommt drei Runden und einen eigenen Punktestand. Bei der Übergabe bleibt die Uhr bis zum nächsten Start stehen. Ein Zeitablauf beendet nur den aktuellen Zug. Qualifizierende Highscores werden automatisch unter den bestätigten Namen gespeichert.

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
bash gradlew checkSourceFileSize :TurboDoodle:testDebugUnitTest :TurboDoodle:lintDebug :TurboDoodle:detekt
bash gradlew :TurboDoodle:connectedDebugAndroidTest
```

Für `connectedDebugAndroidTest` muss ein Android-Gerät oder Emulator verbunden sein.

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
