# Hinweise für Coding-Agenten

## Projekt

- KritzelGuess ist eine Android-App mit Kotlin, Jetpack Compose und ONNX Runtime. Das Gradle-Modul heißt `:KritzelGuess`, die App-ID und der Namespace lauten `de.koehlerspeyer.games.kritzelguess`.
- Halte Spiellogik, Darstellung, Zeichenverarbeitung und Modellauswertung in ihren bestehenden Paketen. Lege sichtbare Texte in den Android-String-Ressourcen ab.
- Prüfe bei Modelländerungen Eingabeformat, Vorverarbeitung und Ausgabe des Bildencoders gemeinsam mit der Textmatrix. Jede Zeile der Matrix gehört zur ID an derselben Position in `ids.txt`. Beide Spielmodi verwenden den mitgelieferten ViTamin-S-Bildencoder lokal. Herkunft und Modellvertrag stehen in der [Modelldokumentation](KritzelGuess/src/main/assets/ml/README.md).

## Dateigröße

Halte handgepflegte Quell-, Konfigurations- und Dokumentationsdateien innerhalb von 500 Zeilen und 64 KiB. Prüfe die Größe vor größeren Änderungen. Teile wachsende Dateien nach Zuständigkeit auf und halte neue Deklarationen nahe an ihren Aufrufern. Der Gradle-Task `checkSourceFileSize` prüft die Grenzen. Generierte Ausgaben, Binär- und Modelldateien sowie Datensätze sind ausgenommen.

## Prüfen

- Führe nach Änderungen an Quellcode, Konfiguration oder Dokumentation `bash gradlew checkSourceFileSize` aus. Unter Windows verwende `gradlew.bat checkSourceFileSize`.
- Führe bei Verhaltensänderungen die betroffenen Tests und `bash gradlew check` aus. Für Änderungen an Geräteverhalten, Touch-Eingabe oder realer Modellinferenz nutze die passenden Instrumentierungstests mit `:KritzelGuess:connectedDebugAndroidTest` auf einem Gerät oder Emulator.
- Halte lokale Signaturdaten wie `keystore.properties` und private Keystores aus Git heraus. Als Vorlage dient `keystore.properties.example`.
