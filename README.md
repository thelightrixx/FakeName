# FakeName v1.1.0

Anzeigenamen mit festem Stern-Praefix; echte Spielernamen bleiben fuer Befehle erhalten.

## Handbuch

Lies das [FakeName Handbuch](https://thelightrixx.github.io/FakeName/) oder öffne [docs/index.html](docs/index.html) direkt im Browser. Navigation, Suche, Farbschema, Schriften und Druckansicht funktionieren offline.

| Aufgabe | Einstieg |
|---|---|
| Plugin einrichten | [Installation](docs/index.html#/installation) |
| Erste Schritte | [Schnellstart](docs/index.html#/schnellstart) |
| Syntax und Beispiele | [Befehle](docs/index.html#/befehle) |
| Betrieb und Sicherungen | [Betrieb](docs/index.html#/betrieb) |
| Änderungen nachlesen | [Changelog](docs/index.html#/changelog) |
| Bauen oder veröffentlichen | [Projektstandard](docs/index.html#/projektstandard) |

Mit Strg+K oder / durchsuchst du das Handbuch. Abschnittslinks führen direkt zur passenden Stelle. Die Druckansicht enthält das gesamte Handbuch mit geöffneten Details.

## Voraussetzungen und JARs

Das [Release v1.1.0](https://github.com/thelightrixx/FakeName/releases/tag/v1.1.0) enthält alle passenden JARs und SHA256SUMS.txt.

| Einsatzort | Voraussetzung | Variante |
|---|---|---|
| Backend | Paper/Purpur 1.21.8, Java 21 | paper-1.21 |
| Backend | Paper/Purpur 26.1, Java 25 | paper |

Genau eine passende Paper-JAR installieren. Beide Varianten enthalten dieselben Funktionen; sie werden getrennt gegen ihre jeweilige API gebaut. Vor Updates Datenordner und Welten sichern, alte JAR ersetzen und regulär neu starten. Folia wird nicht unterstützt.

PlaceholderAPI und ProtocolLib sind optional. Der Stern-Prefix bleibt verpflichtend; echte Spielernamen bleiben für Befehle nutzbar.

## Entwicklung und Veröffentlichungen

Aufbau und Abläufe folgen PunishSystem: gemeinsamer Kern in common/, Plattformadapter in eigenen Modulen, deutsches Offline-Handbuch unter docs/ und Werkzeuge unter scripts/. Fachlich notwendige Zusatzmodule bleiben erhalten.

```powershell
build_all_jars.bat nobump ci
# Alternativ mit vorhandenem Maven:
mvn -B -ntp clean verify
python scripts/check-version.py
python scripts/check-docs.py
python scripts/prepare-release.py
```

Build: JDK 25 oder neuer, Maven 3.9.11 und Python 3.10 oder neuer. Java-Bytecode: Release 21. Geprüfte JARs, Release-Text und Prüfsummen liegen unter dist/. Gewöhnliche Builds ändern keine Version.

Versionen heißen vMajor.Minor.Patch. Patch ist die Vorgabe für Korrekturen und kleine Erweiterungen, Minor für umfassende Änderungen. Mit scripts/bump-build.ps1 ausdrücklich erhöhen, danach README, Handbuch und Changelog aktualisieren. GitHub Actions prüft main unter Windows und Linux; nach erfolgreichem Build und Pages-Deployment erstellt ein passender Versions-Tag den stabilen Release.

Kompilierung und automatisierte Tests ersetzen keine Spielertests auf beiden Servervarianten. Bestehende Daten, Rechte, Plugin-Abhängigkeiten und Updatepfade vor dem Produktiveinsatz auf einer getrennten Testinstanz prüfen.

## Lizenz

Plugin und Quellcode stehen unter der [MIT-Lizenz](LICENSE). Die Handbuchgestaltung stammt aus PunishSystem; ihre MIT-Lizenz und die eingebetteten Schriftlizenzen bleiben erhalten.
