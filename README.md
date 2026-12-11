# POISN – Utility Mod (Fabric, Minecraft 26.2)

Menü öffnen: Taste `.` (änderbar unter Optionen > Steuerung > Tastenbelegung)

Seiten: Home · Sell Makro · Marktpreise · Taschen Rechner · Statistiken · Einstellungen

## Bauen
Voraussetzung: JDK 25.

1. Einmalig Gradle-Wrapper erzeugen (oder aus dem offiziellen Fabric-Template kopieren):
   `gradle wrapper --gradle-version 9.3.0`
2. `./gradlew build`
3. Die Mod liegt in `build/libs/poisn-1.0.0.jar` (nicht die `-sources.jar`).
4. Zum Testen: `./gradlew runClient`

Config: `config/poisn.json`

## Ohne eigene Entwicklungsumgebung (GitHub)
1. Neues GitHub-Repository anlegen und den Inhalt dieses Ordners hochladen.
2. Reiter "Actions" > "Build POISN" abwarten.
3. Beim fertigen Lauf unter "Artifacts" `poisn-mod` herunterladen, darin liegt `poisn-1.0.0.jar`.
4. Die `.jar` zusammen mit der Fabric API (Fabric API 0.154.0+26.2) in den `mods`-Ordner legen.
