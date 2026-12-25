# AGENTS.md: Fabric-Server-Mod

## Projekt
Reine **serverseitige** Fabric-Mod, die sich ausschließlich um Spielerköpfe kümmert. Spieler müssen nichts installieren (Vanilla-Clients müssen joinen können).

## Erste Schritte (vor jedem Code)
1. Frage mich nach der Minecraft-Version des Servers, falls sie nicht in `gradle.properties` steht. Nie raten.
2. Projekt aus der offiziellen Fabric-Vorlage aufsetzen. Versionen von Loader, Loom, Fabric API und Java auf https://fabricmc.net/develop prüfen, nicht aus dem Gedächtnis.
3. Ab Minecraft 26.1 ist der Code unobfuskiert (Mojang-Namen, kein Remapping, Java 25). Keine alten Yarn-Beispiele übernehmen.
4. Klassen- und Methodennamen vor der Nutzung im Minecraft-Jar der Zielversion prüfen (`javap` oder `./gradlew genSources`). Das gilt besonders für Mixin-Ziele.

## Arbeitsweise
- Erst im Plan-Modus einen Plan vorlegen, dann auf mein OK warten.
- Immer nur **ein** Feature pro Schritt, danach bauen, testen, committen.
- Fabric-API-Events vor Mixins. Mixins klein halten und kommentieren, warum sie nötig sind.
- Keine neuen Abhängigkeiten ohne Rückfrage.
- Ich schreibe teilweise selbst: Vor Änderungen den aktuellen Stand lesen und meinen Code nicht ungefragt umschreiben.
- Wenn du etwas lernen lässt oder ich frage, erkläre kurz auf Deutsch.

## Features (in dieser Reihenfolge)
Alle Kopf-Optionen stehen in `config/<modid>.json` (mit Standardwerten erzeugt, ungültige Werte werden geloggt).

1. **Kopf-Drop** bei Kill durch einen Spieler, Modus wählbar: `every_kill`, `once_per_victim`, `once_per_killer_victim`. Bereits gedroppte Köpfe persistent speichern. Mod-Köpfe per Data Component markieren.
2. **Item-Liste:** Drop nur bei Kill mit diesen Items (leer = jedes). Gilt auch für Geschosse (Bogen, Dreizack).
3. **Zeitfenster:** Stirbt das Opfer innerhalb von X Sekunden nach einem solchen Treffer (auch durch Feuer, Sturz usw.), zählt der letzte Angreifer.
4. **Enderchest-Sperre** (an/aus): Mod-Köpfe auch verschachtelt in Shulkern und Bundles erkennen. Alle Wege prüfen: Klick, Shift-Klick, Ziehen, Zahlentasten.
5. **Leuchtende Container** (an/aus), wenn ein Mod-Kopf darin liegt, auch verschachtelt. Umsetzung über ein leuchtendes Block-Display. Displays beim Entfernen des Kopfes, Abbauen und Neuladen korrekt aufräumen, keine Duplikate.

## Prüfen nach jedem Feature
1. `./gradlew build` ohne Fehler.
2. `./gradlew runServer` startet bis `Done`, ohne Mixin-Fehler im Log.
3. Gib mir eine kurze Testliste zum Durchspielen im Spiel (inkl. Grenzfälle und Serverneustart). Behaupte nie, etwas funktioniere, wenn es nur kompiliert.

## Grenzen
- Nur auf dem lokalen Testserver arbeiten, nie auf der echten Welt oder dem Live-Server.
- Die Minecraft-EULA akzeptiere ich selbst.
- Nach zwei gescheiterten Versuchen am selben Fehler: anhalten und mir das Problem erklären.