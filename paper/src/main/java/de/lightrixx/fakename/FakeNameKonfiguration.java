package de.lightrixx.fakename;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

public final class FakeNameKonfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(FakeNameKonfiguration.class);
    private static final String STANDARD_PREFIX = "<dark_gray>[<gold>FakeName<dark_gray>]";
    private static final String STANDARD_NACHRICHT = "<red>Eine Nachricht konnte nicht geladen werden.";

    private final JavaPlugin plugin;
    private volatile FileConfiguration konfiguration = new YamlConfiguration();

    public FakeNameKonfiguration(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public void laden() {
        try {
            plugin.saveDefaultConfig();
        } catch (Exception e) {
            LOG.warn("Standard-config.yml konnte nicht angelegt werden.", e);
        }
        try {
            plugin.reloadConfig();
            konfiguration = plugin.getConfig();
        } catch (Exception e) {
            LOG.warn("config.yml konnte nicht geladen werden, nutze eingebaute Standards.", e);
            konfiguration = new YamlConfiguration();
        }
        if (maxLaenge() < minLaenge()) {
            LOG.warn("regeln.max-laenge ist kleiner als regeln.min-laenge, nutze min-laenge als Maximum.");
        }
        LOG.info("Die Konfiguration wurde geladen (config.yml).");
    }

    public String prefix() {
        return konfiguration.getString("prefix", STANDARD_PREFIX);
    }

    public String nachricht(String schluessel) {
        if (!konfiguration.contains("messages." + schluessel)) {
            String eingebaut = eingebauteNachricht(schluessel);
            if (eingebaut != null) {
                LOG.debug("messages-Key '{}' fehlt in config.yml, nutze eingebauten Standard.", schluessel);
                return eingebaut;
            }
            LOG.warn("Fehlender messages-Key '{}' in config.yml, nutze Fallback-Text.", schluessel);
            return STANDARD_NACHRICHT;
        }
        String wert = konfiguration.getString("messages." + schluessel, STANDARD_NACHRICHT);
        if (wert == null || wert.isBlank()) {
            String eingebaut = eingebauteNachricht(schluessel);
            return eingebaut != null ? eingebaut : STANDARD_NACHRICHT;
        }
        return wert;
    }

    static String eingebauteNachricht(String schluessel) {
        if (schluessel == null) {
            return null;
        }
        return switch (schluessel) {
            case "kein-recht" -> "<red>Dazu hast du keine Berechtigung.";
            case "fehler" -> "<red>Der Befehl ist fehlgeschlagen (Details in der Konsole).";
            case "syntax" ->
                    "<red>Verwendung: /fakename <Spieler> <FakeName> | /fakename list | /fakename info <Spieler> | /fakename reload";
            case "syntax-unfake" -> "<red>Verwendung: /unfakename <Spieler>";
            case "syntax-info" -> "<red>Verwendung: /fakename info <Spieler>";
            case "nie-gesehen" -> "<red>Spieler '%spieler%' wurde nicht gefunden (nur bekannte Spieler moeglich).";
            case "ungueltig-leer" -> "<red>Bitte einen Fake-Namen angeben (Buchstaben, Zahlen, _).";
            case "ungueltig-kurz" -> "<red>'%eingabe%' ist zu kurz (mindestens %min% Zeichen).";
            case "ungueltig-lang" -> "<red>'%eingabe%' ist zu lang (maximal %max% Zeichen).";
            case "ungueltig-zeichen" -> "<red>'%eingabe%' enthaelt unerlaubte Zeichen (erlaubt: A-Z, a-z, 0-9, _).";
            case "eigener-name" -> "<red>Der Fake-Name darf nicht dem echten Namen entsprechen.";
            case "kollision-echt" -> "<red>%fake% ist der echte Name eines anderen Spielers.";
            case "kollision-fake" -> "<red>%fake% wird bereits als Fake-Name verwendet.";
            case "exempt" -> "<red>%spieler% ist vor Umbenennung geschuetzt.";
            case "gesetzt" ->
                    "<green>%spieler% heisst jetzt %fake% <gray>(echter Name bleibt fuer Befehle nutzbar).";
            case "gesetzt-ziel" -> "<yellow>Dein angezeigter Name ist jetzt %fake%.";
            case "entfernt" -> "<green>Fake-Name von %spieler% entfernt.";
            case "entfernt-ziel" -> "<yellow>Dein angezeigter Name wurde zurueckgesetzt.";
            case "nichts-zu-entfernen" -> "<yellow>%spieler% hat keinen Fake-Namen.";
            case "liste-kopf" -> "<gold>Fake-Namen <gray>(%anzahl%):";
            case "liste-eintrag" -> "<gray>\u2022 <white>%spieler% <gray>\u2192 %fake%";
            case "liste-leer" -> "<gray>Keine Fake-Namen gesetzt.";
            case "info-mit" -> "<gold>%spieler% <gray>\u2192 %fake% <gray>(von %von%)";
            case "info-ohne" -> "<gray>%spieler% hat keinen Fake-Namen.";
            case "reload-ok" -> "<green>FakeName-Konfiguration neu geladen.";
            case "hilfe" ->
                    "<gold>FakeName Befehle:<newline><gray>\u2022 <white>/fakename <Spieler> <Name><gray> - Anzeigenamen setzen (wird als <white>*<Name><gray> gezeigt)<newline><gray>\u2022 <white>/unfakename <Spieler><gray> - zuruecksetzen<newline><gray>\u2022 <white>/fakename info <Spieler><gray> - Status zeigen<newline><gray>\u2022 <white>/fakename list<gray> - alle zeigen<newline><gray>\u2022 <white>/fakename reload<gray> - Konfiguration neu laden";
            default -> null;
        };
    }

    public int minLaenge() {
        return Math.max(1, Math.min(konfiguration.getInt("regeln.min-laenge", FakeNameValidator.STANDARD_MIN), 16));
    }

    public int maxLaenge() {
        int min = minLaenge();
        int max = konfiguration.getInt("regeln.max-laenge", FakeNameValidator.STANDARD_MAX);
        return Math.max(min, Math.min(max, 16));
    }

    public boolean kollisionsschutz() {
        Object roh = konfiguration.get("regeln.kollisionsschutz");
        if (roh instanceof Boolean bool) {
            return bool;
        }
        if (roh == null) {
            return true;
        }
        LOG.warn("regeln.kollisionsschutz ist kein Boolean (Wert: '{}'), nutze true.", roh);
        return true;
    }

    public boolean exemptSchutz() {
        Object roh = konfiguration.get("regeln.exempt-schutz");
        if (roh instanceof Boolean bool) {
            return bool;
        }
        if (roh == null) {
            return true;
        }
        LOG.warn("regeln.exempt-schutz ist kein Boolean (Wert: '{}'), nutze true.", roh);
        return true;
    }

    public boolean nametagSpoof() {
        Object roh = konfiguration.get("nametag-spoof");
        if (roh instanceof Boolean bool) {
            return bool;
        }
        if (roh == null) {
            return true;
        }
        LOG.warn("nametag-spoof ist kein Boolean (Wert: '{}'), nutze true.", roh);
        return true;
    }
}
