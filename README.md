# FakeName v1.3.1

Kleines Experiment für **Paper/Purpur 26.1 mit Java 25**. Folia wird nicht unterstützt; neue Builds für 1.21 sind nicht vorgesehen. Frühere Releases bleiben verfügbar.

Ändert Anzeigenamen in Chat und TAB-Liste. Der feste Stern vor dem Fake-Namen bleibt sichtbar; echte Namen und UUIDs bleiben für Befehle erhalten.

`/fakename set Alex Baumeister 2h` setzt einen Namen, `clear Alex` entfernt ihn. `info Alex`, `list` und `history Alex` zeigen die gespeicherten Angaben. `me <Name|off> [Dauer]` ist bei aktivierter Selbstbedienung verfügbar. Rechte: `fakename.set`, `fakename.clear`, `fakename.list`, `fakename.history` und `fakename.self`.

Einstellungen und Texte stehen in `config.yml`. Optional: PlaceholderAPI für Platzhalter, ProtocolLib für Namensschilder über Spielern. Ohne diese Plugins funktionieren Chat und TAB-Liste weiterhin.

## Installation und Befehle

Die JAR aus den [GitHub-Releases](https://github.com/thelightrixx/FakeName/releases/latest) in `plugins/` legen und den Server starten. Je Plugin nur eine JAR installieren. Bestehende Konfigurationen und Daten weiterverwenden.

`/fakename help` zeigt die erlaubten Befehle, `version` die installierte Version, `reload` lädt Einstellungen und Texte und `diagnostics` hilft bei der Fehlersuche. Verwaltungsrechte: `fakename.reload`, `fakename.diagnostics` und `fakename.update` (Standard: OP).

## Updates und Build

`/fakename update check` prüft stabile GitHub-Releases, `update status` zeigt den Stand. `update apply confirm` lädt die geprüfte JAR in Papers Update-Ordner; übernommen wird sie beim nächsten normalen Serverstart. `config/updates.yml` steuert automatische Prüfungen und Texte. Die SHA-256-Prüfsummen bleiben Teil jedes Releases.

Mit JDK 25 oder neuer `build_all_jars.bat` starten. Maven wird gefunden oder bei Bedarf geprüft heruntergeladen; Python ist nicht erforderlich. Der Build führt alle Tests aus und legt JAR und `SHA256SUMS.txt` in `dist/` ab. `build_all_jars.bat nobump ci` bleibt gültig. Unter Linux/macOS: `mvn clean verify` (JAR in `target/`). Builds ändern keine Versionsnummer.

GitHub baut und testet Änderungen automatisch. Ein Tag im Format `vMajor.Minor.Patch`, passend zu `pom.xml`, veröffentlicht die JAR mit Prüfsumme. Die Projekte haben keine gemeinsame Quellcode-Vorlage.

Lizenz: [MIT](LICENSE).
