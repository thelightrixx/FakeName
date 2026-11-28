package de.lightrixx.fakename;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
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
                throw new IllegalArgumentException("fakeName ist ungültig: " + fakeName);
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
        if (!datei.exists()) {
            fakes.clear();
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(datei);
        } catch (Exception e) {
            throw new IllegalStateException("fakenames.yml konnte nicht geladen werden. Die Datei bleibt erhalten.", e);
        }
        ConfigurationSection sektion = yaml.getConfigurationSection("fakes");
        if (sektion == null) {
            if (!yaml.getKeys(false).isEmpty()) {
                throw new IllegalStateException("In fakenames.yml fehlt der Abschnitt fakes. Die Datei bleibt erhalten.");
            }
            fakes.clear();
            return;
        }
        Map<UUID, Eintrag> geladen = new LinkedHashMap<>();
        for (String schluessel : sektion.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(schluessel);
                String basis = "fakes." + schluessel;
                if (!uuid.toString().equalsIgnoreCase(schluessel) || !yaml.isConfigurationSection(basis)
                        || !yaml.isString(basis + ".echt") || !yaml.isString(basis + ".fake")
                        || (yaml.contains(basis + ".zeit") && !yaml.isLong(basis + ".zeit") && !yaml.isInt(basis + ".zeit"))) {
                    throw new IllegalArgumentException("Ungültige Felder: " + schluessel);
                }
                String echt = yaml.getString("fakes." + schluessel + ".echt", "");
                String fake = yaml.getString("fakes." + schluessel + ".fake", "");
                String von = yaml.getString("fakes." + schluessel + ".von", "Konsole");
                long zeit = yaml.getLong("fakes." + schluessel + ".zeit", System.currentTimeMillis());
                if (echt == null || echt.isBlank() || fake == null
                        || FakeNameValidator.pruefen(fake, FakeNameValidator.STANDARD_MIN,
                                FakeNameValidator.STANDARD_MAX).isPresent()) {
                    throw new IllegalArgumentException("Ungültiger Name: " + schluessel);
                }
                geladen.put(uuid, new Eintrag(uuid, echt, fake, von == null ? "Konsole" : von, zeit));
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("Ungültiger Eintrag in fakenames.yml: " + schluessel + ". Datei und bisherige Namen bleiben erhalten.", e);
            }
        }
        fakes.clear();
        fakes.putAll(geladen);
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
            var ziel = datei.toPath().toAbsolutePath().normalize();
            Files.createDirectories(ziel.getParent());
            var temporaer = Files.createTempFile(ziel.getParent(), "fakenames-", ".tmp");
            try {
                Files.writeString(temporaer, yaml.saveToString(), StandardCharsets.UTF_8);
                if (Files.exists(ziel)) {
                    Files.copy(ziel, ziel.resolveSibling(ziel.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
                }
                try {
                    Files.move(temporaer, ziel, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException failure) {
                    LOG.warn("Atomarer Dateiersatz ist für {} nicht verfügbar; verwende die gesicherte Vorgängerdatei.", ziel);
                    Files.move(temporaer, ziel, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporaer);
            }
            return true;
        } catch (Exception e) {
            LOG.warn("fakenames.yml konnte nicht gespeichert werden.", e);
            return false;
        }
    }
}
