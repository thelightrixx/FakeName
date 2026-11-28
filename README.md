# FakeName v1.1.1

FakeName gibt Spielern einen anderen Anzeigenamen in Chat und TAB-Liste. Der feste Stern vor dem Namen macht Fake-Namen erkennbar. Echte Minecraft-Namen und UUIDs bleiben erhalten, sodass Befehle wie `/msg Alex` weiter funktionieren.

## Einrichten

| Server | Java | JAR-Endung |
|---|---|---|
| Paper/Purpur 1.21.8 | 21 | `paper-1.21.jar` |
| Paper/Purpur 26.1 | 25 | `paper.jar` |

Lege genau eine JAR in `plugins/` und starte den Server. Weitere Plugins sind nicht erforderlich; Folia wird nicht unterstützt. PlaceholderAPI liefert Namen an andere Plugins. ProtocolLib ermöglicht zusätzlich die Umschreibung der Namensschilder über Spielern.

## Benutzen

```text
/fakename Alex Baumeister
/fakename info Alex
/unfakename Alex
```

Das Beispiel zeigt Alex als `*Baumeister` und setzt die Anzeige danach zurück. Die Befehle brauchen `fakename.set`, `fakename.list` beziehungsweise `fakename.clear`. Standardmäßig haben OPs diese Rechte.

Einstellungen und Texte stehen in `plugins/FakeName/config.yml`; die Namensliste liegt in `fakenames.yml`. Sichere beide Dateien. `/fakename reload` lädt die Konfiguration neu. Änderungen an der ProtocolLib-Anbindung brauchen einen Neustart.

## Nachlesen

Das [Handbuch](https://thelightrixx.github.io/FakeName/) erklärt [Befehle](docs/index.html#/befehle), [Namensregeln und Schutzrechte](docs/index.html#/funktionsweise) sowie [Speicherung](docs/index.html#/speicher). Du kannst `docs/index.html` auch offline öffnen.

## Download und eigener Build

Im [Release v1.1.1](https://github.com/thelightrixx/FakeName/releases/tag/v1.1.1) findest du die JARs und `SHA256SUMS.txt`. Prüfe den Hash der gewählten Datei vor der Installation.

Zum Bauen brauchst du JDK 25 oder neuer und Python ab 3.10. Unter Windows führt `build_all_jars.bat nobump ci` alle Prüfungen aus und stellt die Ergebnisse in `dist/` bereit. Maven wird gefunden oder als Version 3.9.11 heruntergeladen. Die [Entwicklungsanleitung](docs/index.html#/projektstandard) beschreibt auch den Build unter Linux und macOS. Ein Build erhöht keine Versionsnummer.

## Lizenz

Plugin und Quellcode: [MIT](LICENSE). Die Lizenzhinweise der Handbuchschriften liegen unter [docs/licenses/](docs/licenses/).
