package de.lightrixx.fakename;

import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.LoggerFactory;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;

public final class FakeNameService {
    public enum SetzFehler { EIGENER_NAME, KOLLISION_ECHT, KOLLISION_FAKE }
    public record Eintrag(UUID uuid, String echtName, String fakeName, String gesetztVon, long gesetztAm, long ablauf) {
        public Eintrag(UUID uuid, String echt, String fake, String von, long zeit) { this(uuid, echt, fake, von, zeit, 0); }
        public Eintrag {
            Objects.requireNonNull(uuid); Objects.requireNonNull(echtName); Objects.requireNonNull(fakeName); Objects.requireNonNull(gesetztVon);
            if (echtName.isBlank() || gesetztAm < 0 || ablauf < 0 || (ablauf > 0 && ablauf <= gesetztAm)
                    || FakeNameValidator.pruefen(fakeName, 1, 16).isPresent()) throw new IllegalArgumentException("Ungültiger FakeName-Eintrag.");
        }
        public String anzeige() { return "*" + fakeName; }
        public boolean aktiv(long jetzt) { return ablauf == 0 || ablauf > jetzt; }
    }
    public record Verlauf(UUID spieler, String echt, String vorher, String nachher, String von, long zeit) {}
    private record Stand(Map<UUID, Eintrag> fakes, List<Verlauf> verlauf) {
        Stand { fakes = Map.copyOf(fakes); verlauf = List.copyOf(verlauf); }
    }
    private final File datei;
    private final Clock clock;
    private volatile Stand stand = new Stand(Map.of(), List.of());
    private final ThreadLocal<Stand> vorbereitet = new ThreadLocal<>();

    public FakeNameService(File datei) { this(datei, Clock.systemUTC()); }
    FakeNameService(File datei, Clock clock) { this.datei = Objects.requireNonNull(datei); this.clock = Objects.requireNonNull(clock); }

    /** Der Worker schreibt den gesamten neuen Stand, bevor Leser ihn sehen. */
    public synchronized <T> T dauerhaft(Callable<T> aktion) throws Exception {
        if (vorbereitet.get() != null) throw new IllegalStateException("Verschachtelte Namensänderung.");
        vorbereitet.set(stand);
        try {
            T result = aktion.call();
            Stand neu = vorbereitet.get();
            if (!neu.equals(stand)) { schreibe(neu); stand = neu; }
            return result;
        } finally { vorbereitet.remove(); }
    }

    private Stand basis() { return vorbereitet.get() == null ? stand : vorbereitet.get(); }
    private void vormerken(Stand neu) {
        if (vorbereitet.get() != null) { vorbereitet.set(neu); return; }
        try { schreibe(neu); stand = neu; }
        catch (IOException failure) { throw new IllegalStateException("Namensänderung konnte nicht gespeichert werden. Der bisherige Stand bleibt erhalten.", failure); }
    }
    private Map<UUID, Eintrag> aktiv(Stand value) {
        long now = clock.millis();
        var result = new LinkedHashMap<UUID, Eintrag>();
        value.fakes().forEach((id, entry) -> { if (entry.aktiv(now)) result.put(id, entry); });
        return result;
    }
    public Optional<Eintrag> eintrag(UUID id) { return Optional.ofNullable(stand.fakes().get(id)).filter(e -> e.aktiv(clock.millis())); }
    public Optional<Eintrag> eintragPerFake(String fake) {
        return fake == null ? Optional.empty() : stand.fakes().values().stream().filter(e -> e.aktiv(clock.millis()) && e.fakeName().equalsIgnoreCase(fake)).findFirst();
    }
    public Map<UUID, Eintrag> alle() { return Map.copyOf(aktiv(stand)); }
    public List<Verlauf> verlauf(UUID id) { return stand.verlauf().stream().filter(e -> id == null || e.spieler().equals(id)).toList(); }
    public long letzteAenderung(UUID id) { return stand.verlauf().stream().filter(e -> e.spieler().equals(id)).mapToLong(Verlauf::zeit).max().orElse(0); }
    public List<UUID> abgelaufene() { return stand.fakes().values().stream().filter(e -> !e.aktiv(clock.millis())).map(Eintrag::uuid).toList(); }

    public synchronized Optional<SetzFehler> setzen(UUID id, String echt, String fake, String von, Set<String> online, boolean schutz) {
        return setzen(id, echt, fake, von, online, schutz, 0);
    }
    public synchronized Optional<SetzFehler> setzen(UUID id, String echt, String fake, String von, Set<String> online, boolean schutz, long ablauf) {
        var base = basis();
        var next = new LinkedHashMap<>(base.fakes());
        var entry = new Eintrag(id, echt, fake, von, clock.millis(), ablauf);
        if (fake.equalsIgnoreCase(echt)) return Optional.of(SetzFehler.EIGENER_NAME);
        if (schutz) {
            if (online != null && online.contains(fake.toLowerCase(java.util.Locale.ROOT))) return Optional.of(SetzFehler.KOLLISION_ECHT);
            if (next.values().stream().anyMatch(e -> e.aktiv(clock.millis()) && !e.uuid().equals(id) && e.fakeName().equalsIgnoreCase(fake))) return Optional.of(SetzFehler.KOLLISION_FAKE);
        }
        Eintrag old = next.put(id, entry);
        vormerken(new Stand(next, historie(base, id, echt, old == null ? "" : old.fakeName(), fake, von)));
        return Optional.empty();
    }
    public synchronized boolean entfernen(UUID id) { return entfernen(id, "Verwaltung"); }
    public synchronized boolean entfernen(UUID id, String von) {
        var base = basis(); var next = new LinkedHashMap<>(base.fakes()); var old = next.remove(id);
        if (old == null) return false;
        vormerken(new Stand(next, historie(base, id, old.echtName(), old.fakeName(), "", von))); return true;
    }
    public synchronized List<UUID> abgelaufeneEntfernen() {
        var ids = basis().fakes().values().stream().filter(e -> !e.aktiv(clock.millis())).map(Eintrag::uuid).toList();
        ids.forEach(id -> entfernen(id, "Ablauf")); return ids;
    }
    public synchronized boolean aktualisiereEchtNamen(UUID id, String name) {
        var base = basis(); var old = base.fakes().get(id);
        if (old == null || name == null || name.isBlank() || old.echtName().equals(name)) return false;
        var next = new LinkedHashMap<>(base.fakes());
        next.put(id, new Eintrag(id, name, old.fakeName(), old.gesetztVon(), old.gesetztAm(), old.ablauf()));
        vormerken(new Stand(next, base.verlauf())); return true;
    }
    private List<Verlauf> historie(Stand base, UUID id, String echt, String vorher, String nachher, String von) {
        var entries = new ArrayList<>(base.verlauf()); entries.add(new Verlauf(id, echt, vorher, nachher, von, clock.millis()));
        if (entries.size() > 1000) entries.subList(0, entries.size() - 1000).clear();
        return List.copyOf(entries);
    }

    public synchronized void laden() {
        if (!datei.exists()) { stand = new Stand(Map.of(), List.of()); return; }
        try {
            if (Files.size(datei.toPath()) > 16 * 1024 * 1024) throw new IOException("Namensdatei ist größer als 16 MiB.");
            var yaml = new YamlConfiguration(); yaml.options().codePointLimit(16 * 1024 * 1024);
            String content = Files.readString(datei.toPath(), StandardCharsets.UTF_8);
            var options = new org.yaml.snakeyaml.LoaderOptions(); options.setAllowDuplicateKeys(false); options.setCodePointLimit(16 * 1024 * 1024);
            new org.yaml.snakeyaml.Yaml(new org.yaml.snakeyaml.constructor.SafeConstructor(options)).load(content);
            yaml.loadFromString(content);
            var fakes = yaml.getConfigurationSection("fakes");
            if (fakes == null && !yaml.getKeys(false).isEmpty()) throw new IOException("Abschnitt fakes fehlt.");
            var loaded = new LinkedHashMap<UUID, Eintrag>();
            if (fakes != null) for (String key : fakes.getKeys(false)) {
                UUID id = UUID.fromString(key); String p = "fakes." + key;
                if (!id.toString().equalsIgnoreCase(key) || !yaml.isConfigurationSection(p)) throw new IOException("Ungültiger Eintrag: " + key);
                loaded.put(id, new Eintrag(id, text(yaml, p + ".echt", null), text(yaml, p + ".fake", null),
                        text(yaml, p + ".von", "Konsole"), zahl(yaml, p + ".zeit", 0), zahl(yaml, p + ".ablauf", 0)));
            }
            if (loaded.size() > 10000) throw new IOException("Mehr als 10000 Namenseinträge.");
            var history = new ArrayList<Verlauf>();
            if (yaml.contains("verlauf")) {
                Object raw = yaml.get("verlauf");
                if (!(raw instanceof List<?> rows) || rows.size() > 1000) throw new IOException("Ungültiger Verlauf.");
                for (Object row : rows) {
                    if (!(row instanceof Map<?, ?> map) || !(map.get("zeit") instanceof Integer || map.get("zeit") instanceof Long)) throw new IOException("Ungültiger Verlaufseintrag.");
                    Number time = (Number) map.get("zeit");
                    if (time.longValue() < 0) throw new IOException("Negativer Zeitpunkt im Verlauf.");
                    history.add(new Verlauf(UUID.fromString(wert(map, "spieler")), wert(map, "echt"), wert(map, "vorher"), wert(map, "nachher"), wert(map, "von"), time.longValue()));
                }
            }
            stand = new Stand(loaded, history);
        } catch (Exception failure) { throw new IllegalStateException("fakenames.yml konnte nicht vollständig gelesen werden. Datei und bisherige Namen bleiben erhalten.", failure); }
    }
    private static String wert(Map<?, ?> map, String key) throws IOException {
        if (!(map.get(key) instanceof String text) || text.length() > 2048) throw new IOException("Text erwartet: " + key); return text;
    }
    private static String text(YamlConfiguration yaml, String key, String fallback) throws IOException {
        if (!yaml.contains(key) && fallback != null) return fallback;
        if (!(yaml.get(key) instanceof String value)) throw new IOException("Text erwartet: " + key); return value;
    }
    private static long zahl(YamlConfiguration yaml, String key, long fallback) throws IOException {
        if (!yaml.contains(key)) return fallback;
        if (!yaml.isInt(key) && !yaml.isLong(key)) throw new IOException("Ganzzahl erwartet: " + key);
        long value = yaml.getLong(key); if (value < 0) throw new IOException("Negativer Zeitpunkt: " + key); return value;
    }
    public synchronized boolean speichern() {
        try { schreibe(stand); return true; }
        catch (IOException failure) { LoggerFactory.getLogger(getClass()).warn("fakenames.yml konnte nicht gespeichert werden.", failure); return false; }
    }
    private void schreibe(Stand state) throws IOException {
        var yaml = new YamlConfiguration(); yaml.createSection("fakes");
        for (Eintrag e : state.fakes().values()) {
            String p = "fakes." + e.uuid();
            yaml.set(p + ".echt", e.echtName()); yaml.set(p + ".fake", e.fakeName()); yaml.set(p + ".von", e.gesetztVon());
            yaml.set(p + ".zeit", e.gesetztAm()); if (e.ablauf() > 0) yaml.set(p + ".ablauf", e.ablauf());
        }
        yaml.set("verlauf", state.verlauf().stream().map(e -> Map.of("spieler", e.spieler().toString(), "echt", e.echt(), "vorher", e.vorher(), "nachher", e.nachher(), "von", e.von(), "zeit", e.zeit())).toList());
        byte[] content = yaml.saveToString().getBytes(StandardCharsets.UTF_8);
        if (content.length > 16 * 1024 * 1024) throw new IOException("Namensdatei würde größer als 16 MiB; bisheriger Stand und Sicherung bleiben erhalten.");
        var target = datei.toPath().toAbsolutePath().normalize(); Files.createDirectories(target.getParent());
        var temporary = Files.createTempFile(target.getParent(), "fakenames-", ".tmp");
        try {
            Files.write(temporary, content, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.SYNC);
            if (Files.exists(target)) Files.copy(target, target.resolveSibling(target.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException failure) {
                LoggerFactory.getLogger(getClass()).warn("Atomarer Dateiersatz für {} nicht verfügbar.", target);
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }
}
