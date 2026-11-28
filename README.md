# FakeName v1.3.0

FakeName gibt Spielern einen anderen Anzeigenamen in Chat und TAB-Liste. Der feste Stern vor dem Namen macht Fake-Namen erkennbar. Echte Minecraft-Namen und UUIDs bleiben erhalten, sodass Befehle wie `/msg Alex` weiter funktionieren.

## Einrichten

| Server | Java | JAR-Endung |
|---|---|---|
| Paper/Purpur 1.21.8 | 21 | `paper-1.21.jar` |
| Paper/Purpur 26.1 | 25 | `paper.jar` |

Lege genau eine JAR in `plugins/` und starte den Server. Weitere Plugins sind nicht erforderlich; Folia wird nicht unterstützt. PlaceholderAPI liefert Namen an andere Plugins. ProtocolLib ermöglicht zusätzlich die Umschreibung der Namensschilder über Spielern.

## Benutzen

<!-- COMMAND-QUICKSTART -->
Mit `/fakename` oder `/fakename help [Seite]` siehst du die für deine Rechte verfügbaren Befehle. Die Verwaltung folgt `/fakename version`, `reload`, `diagnostics` und `update`. Ein Aufruf ohne Unterbefehl zeigt die Hilfe.
<!-- /COMMAND-QUICKSTART -->

```text
/fakename set Alex Baumeister 2h
/fakename info Alex
/fakename clear Alex
```

Das Beispiel zeigt Alex als `*Baumeister` und setzt die Anzeige danach zurück. Die Befehle brauchen `fakename.set`, `fakename.list` beziehungsweise `fakename.clear`. Standardmäßig haben OPs diese Rechte.

Einstellungen und Texte stehen in `plugins/FakeName/config.yml`; die Namensliste liegt in `fakenames.yml`. Sichere beide Dateien. `/fakename reload` lädt die Konfiguration neu. Auch der Nametag-Schalter wird dabei übernommen. Neu installierte Zusatzplugins brauchen einen regulären Neustart.

Mit `/fakename history Alex` liest das Team die letzten Änderungen nach. `fakenames.yml` enthält dafür höchstens 1000 Einträge insgesamt. Ein Name ohne Dauer oder mit `perm` bleibt dauerhaft; zeitlich begrenzte Namen enden auch über einen Neustart hinweg.

Für eigene Namenswahl aktiviere `selbstbedienung.aktiv` und vergib `fakename.self`. Dann sind `/fakename me Baumeister 30m` und `/fakename me off` verfügbar. Änderungsabstand, Vorgabedauer, Höchstdauer und reservierte Namen stehen in der Konfiguration.

Schreibänderungen werden vor dem Ersetzen gegen die Lesegrenze von 16 MiB für `fakenames.yml` geprüft. Eine zu große Änderung lässt den bisherigen Stand und seine Sicherung erhalten.

## Betrieb und Updates

<!-- COMMAND-MIGRATION -->
Namen mit `/fakename set <Spieler> <Name> [Dauer]` setzen und mit `/fakename clear <Spieler>` entfernen. Die bisherige Syntax `/fakename <Spieler> <Name>` entfällt. /unfakename und /unfname bleiben erhalten. Reservierte Namen brauchen zum Überschreiben ausdrücklich fakename.reserved.override; OP allein gewährt dieses Recht nicht mehr.
<!-- /COMMAND-MIGRATION -->

`/fakename update check` prüft auf eine neue stabile Version; `status` zeigt den Stand. Mit `/fakename update apply confirm` wird die geprüfte JAR für den nächsten normalen Serverstart in Papers Update-Ordner gelegt. Die laufende JAR und die installierte Plattformvariante bleiben erhalten. Nötiges Recht: `fakename.update` (Standard: OP).

Automatische Prüfungen und Update-Texte stehen in `config/updates.yml`. `/fakename reload` prüft diese Datei gemeinsam mit der übrigen Konfiguration. Der [Updateablauf im Handbuch](docs/index.html#/betrieb/plugin-updates) beschreibt Prüfung, Ordner und Fehlerfälle.

<!-- SHARED:readme-update-note -->
Lies vor einem Update den [Changelog](docs/index.html#/changelog). [Speicherung und Sicherungen](docs/index.html#/speicher) nennt die zusammengehörigen Daten; [Betrieb und Updates](docs/index.html#/betrieb) beschreibt Vorbereitung, Neustart und Wiederherstellung.
<!-- /SHARED:readme-update-note -->

## Nachlesen

Das [Online-Handbuch](https://thelightrixx.github.io/FakeName/) enthält dieselben Inhalte wie die lokale Datei.

<!-- SHARED:readme-help -->
Die lokale Datei [docs/index.html](docs/index.html) enthält Inhalte, Suche, Schriften und Beispiele. Sie funktioniert offline und lässt sich über den Browser drucken. Downloads und externe Referenzen brauchen eine Internetverbindung.

Direkt zu [Installation](docs/index.html#/installation), [Schnellstart](docs/index.html#/schnellstart), [Befehlen](docs/index.html#/befehle), [Berechtigungen](docs/index.html#/rechte), [Konfiguration](docs/index.html#/config-uebersicht), [Fehlerbehebung](docs/index.html#/fehlerbehebung) und [Entwicklung](docs/index.html#/projektstandard).
<!-- /SHARED:readme-help -->

## Download und eigener Build

Im [Release v1.3.0](https://github.com/thelightrixx/FakeName/releases/tag/v1.3.0) findest du die JARs und `SHA256SUMS.txt`. Prüfe den Hash der gewählten Datei vor der Installation.

<!-- SHARED:readme-build -->
Zum Bauen brauchst du JDK 25 oder neuer und Python ab 3.10. Unter Windows führt `build_all_jars.bat nobump ci` alle Prüfungen aus und stellt die Ergebnisse in `dist/` bereit. Maven wird gefunden oder als Version 3.9.11 heruntergeladen. Die [Entwicklungsanleitung](docs/index.html#/projektstandard) beschreibt auch den Build unter Linux und macOS. Ein Build erhöht keine Versionsnummer.
<!-- /SHARED:readme-build -->

## Lizenz

Plugin und Quellcode: [MIT](LICENSE). Die Lizenzhinweise der Handbuchschriften liegen unter [docs/licenses/](docs/licenses/). Die vollständigen Texte sind im [Handbuch](docs/index.html#/lizenz) auch offline enthalten.
