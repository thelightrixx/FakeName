package de.lightrixx.fakename;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FakeNameService {

    private static final Logger LOG = LoggerFactory.getLogger(FakeNameService.class);

    public enum SetzFehler {
        EIGENER_NAME,
        KOLLISION_ECHT,
        KOLLISION_FAKE
    }

    public record Eintrag(UUID uuid, String echtName, String fakeName, String gesetztVon, long gesetztAm) {

        public Eintrag {
            Objects.requireNonNull(uuid, "uuid");
            Objects.requireNonNull(echtName, "echtName");
            Objects.requireNonNull(fakeName, "fakeName");
            Objects.requireNonNull(gesetztVon, "gesetztVon");
            if (echtName.isBlank()) {
                throw new IllegalArgumentException("echtName darf nicht leer sein.");
            }
            if (FakeNameValidator.pruefen(fakeName, FakeNameValidator.STANDARD_MIN,
                    FakeNameValidator.STANDARD_MAX).isPresent()) {
                throw new IllegalArgumentException("fakeName ist ungueltig: " + fakeName);
            }
        }

        public String anzeige() {
            return "*" + fakeName;
        }
    }

    private final File datei;
    private final Map<UUID, Eintrag> fakes = new LinkedHashMap<>();

    public FakeNameService(File datei) {
        this.datei = Objects.requireNonNull(datei, "datei");
    }

    public synchronized Optional<Eintrag> eintrag(UUID uuid) {
        if (uuid == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(fakes.get(uuid));
    }

    public synchronized Optional<Eintrag> eintragPerFake(String fakeBereinigt) {
        if (fakeBereinigt == null || fakeBereinigt.isBlank()) {
            return Optional.empty();
        }
        for (Eintrag eintrag : fakes.values()) {
            if (eintrag.fakeName().equalsIgnoreCase(fakeBereinigt)) {
                return Optional.of(eintrag);
            }
        }
        return Optional.empty();
    }

    public synchronized Map<UUID, Eintrag> alle() {
        return Map.copyOf(fakes);
    }

    public synchronized Optional<SetzFehler> setzen(UUID uuid, String echtName, String fake,
                                                    String gesetztVon, Set<String> onlineEchtNamenLower,
                                                    boolean kollisionsschutz) {
        Objects.requireNonNull(uuid, "uuid");
        Objects.requireNonNull(echtName, "echtName");
        Objects.requireNonNull(fake, "fake");
        Objects.requireNonNull(gesetztVon, "gesetztVon");
        if (echtName.isBlank() || fake.isBlank()) {
            throw new IllegalArgumentException("echtName und fake duerfen nicht leer sein.");
        }
        if (fake.equalsIgnoreCase(echtName)) {
            return Optional.of(SetzFehler.EIGENER_NAME);
        }
        if (kollisionsschutz) {
            if (onlineEchtNamenLower != null
                    && onlineEchtNamenLower.contains(fake.toLowerCase(java.util.Locale.ROOT))) {
                return Optional.of(SetzFehler.KOLLISION_ECHT);
            }
            for (Eintrag vorhanden : fakes.values()) {
                if (!vorhanden.uuid().equals(uuid) && vorhanden.fakeName().equalsIgnoreCase(fake)) {
                    return Optional.of(SetzFehler.KOLLISION_FAKE);
                }
            }
        }
        fakes.put(uuid, new Eintrag(uuid, echtName, fake, gesetztVon, System.currentTimeMillis()));
        return Optional.empty();
    }

    public synchronized boolean entfernen(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        return fakes.remove(uuid) != null;
    }

    public synchronized boolean aktualisiereEchtNamen(UUID uuid, String aktuellerName) {
        if (uuid == null || aktuellerName == null || aktuellerName.isBlank()) {
            return false;
        }
        Eintrag bisher = fakes.get(uuid);
        if (bisher == null || bisher.echtName().equals(aktuellerName)) {
            return false;
        }
        fakes.put(uuid, new Eintrag(uuid, aktuellerName, bisher.fakeName(),
                bisher.gesetztVon(), bisher.gesetztAm()));
        return true;
    }

    public synchronized void laden() {
        fakes.clear();
        if (!datei.isFile()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(datei);
        } catch (Exception e) {
            LOG.warn("fakenames.yml konnte nicht geladen werden (starte mit leerer Liste).", e);
            return;
        }
        ConfigurationSection sektion = yaml.getConfigurationSection("fakes");
        if (sektion == null) {
            return;
        }
        for (String schluessel : sektion.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(schluessel);
                String echt = yaml.getString("fakes." + schluessel + ".echt", "");
                String fake = yaml.getString("fakes." + schluessel + ".fake", "");
                String von = yaml.getString("fakes." + schluessel + ".von", "Konsole");
                long zeit = yaml.getLong("fakes." + schluessel + ".zeit", System.currentTimeMillis());
                if (echt == null || echt.isBlank() || fake == null
                        || FakeNameValidator.pruefen(fake, FakeNameValidator.STANDARD_MIN,
                                FakeNameValidator.STANDARD_MAX).isPresent()) {
                    LOG.warn("Ungueltiger FakeName-Eintrag '{}' wird uebersprungen.", schluessel);
                    continue;
                }
                fakes.put(uuid, new Eintrag(uuid, echt, fake, von == null ? "Konsole" : von, zeit));
            } catch (IllegalArgumentException e) {
                LOG.warn("Ungueltiger FakeName-Eintrag '{}' wird uebersprungen.", schluessel);
            } catch (Exception e) {
                LOG.warn("FakeName-Eintrag '{}' konnte nicht gelesen werden.", schluessel, e);
            }
        }
        LOG.info("{} Fake-Namen geladen.", fakes.size());
    }

    public synchronized boolean speichern() {
        try {
            File eltern = datei.getParentFile();
            if (eltern != null && !eltern.exists() && !eltern.mkdirs() && !eltern.exists()) {
                LOG.warn("Der Datenordner {} konnte nicht angelegt werden.", eltern.getAbsolutePath());
            }
            YamlConfiguration yaml = new YamlConfiguration();
            for (Eintrag eintrag : fakes.values()) {
                String basis = "fakes." + eintrag.uuid();
                yaml.set(basis + ".echt", eintrag.echtName());
                yaml.set(basis + ".fake", eintrag.fakeName());
                yaml.set(basis + ".von", eintrag.gesetztVon());
                yaml.set(basis + ".zeit", eintrag.gesetztAm());
            }
            yaml.save(datei);
            return true;
        } catch (Exception e) {
            LOG.warn("fakenames.yml konnte nicht gespeichert werden.", e);
            return false;
        }
    }
}
