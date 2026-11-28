package de.lightrixx.fakename.command;

import java.util.List;

/** Aus scripts/project.json erzeugt; mit sync-standard.py aktualisieren. */
public final class BefehlsKatalog {
    private BefehlsKatalog() { }
    public static final String WURZEL = "fakename";
    public static final List<FamilienBefehle.Eintrag> EINTRAEGE = List.of(
            new FamilienBefehle.Eintrag("help", "help [Seite]", List.of("fakename.help"), List.of(), false, 0, 1, List.of("help"), List.of("hilfe")),
            new FamilienBefehle.Eintrag("version", "version", List.of("fakename.version"), List.of(), false, 0, 0, List.of("version"), List.of()),
            new FamilienBefehle.Eintrag("set", "set <Spieler> <Name> [Dauer]", List.of("fakename.set"), List.of(), false, 2, 3, List.of("set"), List.of()),
            new FamilienBefehle.Eintrag("clear", "clear <Spieler>", List.of("fakename.clear"), List.of(), false, 1, 1, List.of("clear"), List.of()),
            new FamilienBefehle.Eintrag("me", "me <Name|off> [Dauer]", List.of("fakename.self"), List.of(), true, 1, 2, List.of("me"), List.of()),
            new FamilienBefehle.Eintrag("list", "list [Seite]", List.of("fakename.list"), List.of(), false, 0, 1, List.of("list"), List.of()),
            new FamilienBefehle.Eintrag("info", "info <Spieler>", List.of("fakename.list"), List.of(), false, 1, 1, List.of("info"), List.of()),
            new FamilienBefehle.Eintrag("history", "history <Spieler>", List.of("fakename.history"), List.of(), false, 1, 1, List.of("history"), List.of()),
            new FamilienBefehle.Eintrag("reload", "reload", List.of("fakename.reload"), List.of(), false, 0, 0, List.of("reload"), List.of()),
            new FamilienBefehle.Eintrag("diagnostics", "diagnostics", List.of("fakename.diagnostics"), List.of(), false, 0, 0, List.of("diagnostics"), List.of()),
            new FamilienBefehle.Eintrag("update", "update [status|check|apply confirm]", List.of("fakename.update"), List.of(), false, 0, 2, List.of("update"), List.of()));
}
