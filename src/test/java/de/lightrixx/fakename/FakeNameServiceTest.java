package de.lightrixx.fakename;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FakeNameServiceTest {

    private static Set<String> online(String... namen) {
        java.util.Set<String> menge = new java.util.HashSet<>();
        for (String name : namen) {
            menge.add(name.toLowerCase(Locale.ROOT));
        }
        return menge;
    }

    @Test
    void setzenUndLesenLiefertSternAnzeige(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        var uuid = UUID.randomUUID();
        assertTrue(service.setzen(uuid, "EchtSpieler", "Fake", "Admin", online("EchtSpieler"), true).isEmpty());
        var eintrag = service.eintrag(uuid).orElseThrow();
        assertEquals("Fake", eintrag.fakeName());
        assertEquals("*Fake", eintrag.anzeige());
    }

    @Test
    void eigenerNameWirdAbgelehnt(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        var fehler = service.setzen(UUID.randomUUID(), "Steve", "steve", "Admin", online("Steve"), true);
        assertEquals(FakeNameService.SetzFehler.EIGENER_NAME, fehler.orElseThrow());
    }

    @Test
    void kollisionMitEchtemNamenWirdAbgelehnt(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        var fehler = service.setzen(UUID.randomUUID(), "Alex", "Steve", "Admin", online("Alex", "Steve"), true);
        assertEquals(FakeNameService.SetzFehler.KOLLISION_ECHT, fehler.orElseThrow());
    }

    @Test
    void doppelterFakeNameWirdAbgelehnt(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        assertTrue(service.setzen(UUID.randomUUID(), "Alex", "Held", "Admin", online("Alex"), true).isEmpty());
        var fehler = service.setzen(UUID.randomUUID(), "Steve", "held", "Admin", online("Steve"), true);
        assertEquals(FakeNameService.SetzFehler.KOLLISION_FAKE, fehler.orElseThrow());
    }

    @Test
    void ohneKollisionsschutzSindDoppelteErlaubt(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        assertTrue(service.setzen(UUID.randomUUID(), "Alex", "Held", "Admin", online("Alex", "Steve"), false).isEmpty());
        assertTrue(service.setzen(UUID.randomUUID(), "Steve", "Held", "Admin", online("Alex", "Steve"), false).isEmpty());
    }

    @Test
    void entfernenGibtErgebnisZurueck(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        var uuid = UUID.randomUUID();
        assertTrue(service.setzen(uuid, "Alex", "Held", "Admin", online("Alex"), true).isEmpty());
        assertTrue(service.entfernen(uuid));
        assertTrue(service.eintrag(uuid).isEmpty());
        assertFalse(service.entfernen(uuid));
    }

    @Test
    void echtNameWirdAktualisiert(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        var uuid = UUID.randomUUID();
        assertTrue(service.setzen(uuid, "Alex", "Held", "Admin", online("Alex"), true).isEmpty());
        assertTrue(service.aktualisiereEchtNamen(uuid, "AlexNeu"));
        assertEquals("AlexNeu", service.eintrag(uuid).orElseThrow().echtName());
        assertEquals("Held", service.eintrag(uuid).orElseThrow().fakeName());
        assertFalse(service.aktualisiereEchtNamen(uuid, "AlexNeu"));
    }

    @Test
    void speichernUndLadenBleibtBestehen(@TempDir File ordner) {
        var datei = new File(ordner, "fakenames.yml");
        var erster = new FakeNameService(datei);
        var uuid = UUID.randomUUID();
        assertTrue(erster.setzen(uuid, "Alex", "Held", "Admin", online("Alex"), true).isEmpty());
        assertTrue(erster.speichern());
        var zweiter = new FakeNameService(datei);
        zweiter.laden();
        assertEquals(Map.of(uuid, erster.eintrag(uuid).orElseThrow()).keySet(), zweiter.alle().keySet());
        assertEquals("Held", zweiter.eintrag(uuid).orElseThrow().fakeName());
        assertEquals("*Held", zweiter.eintrag(uuid).orElseThrow().anzeige());
    }

    @Test
    void ungueltigeEintraegeErhaltenDateiUndBisherigeNamen(@TempDir File ordner) throws Exception {
        var datei = new File(ordner, "fakenames.yml");
        var gueltig = UUID.randomUUID();
        String inhalt = "fakes:\n"
                + "  " + gueltig + ":\n"
                + "    echt: Alex\n"
                + "    fake: Held\n"
                + "    von: Admin\n"
                + "    zeit: 1\n"
                + "  keine-uuid:\n"
                + "    echt: Ghost\n"
                + "    fake: Spuk\n"
                + "    von: Admin\n"
                + "    zeit: 1\n"
                + "  " + UUID.randomUUID() + ":\n"
                + "    echt: Bob\n"
                + "    fake: '!!'\n"
                + "    von: Admin\n"
                + "    zeit: 1\n";
        var service = new FakeNameService(datei);
        var vorhanden = UUID.randomUUID();
        service.setzen(vorhanden, "Steve", "TestName", "Admin", Set.of(), true);
        Files.writeString(datei.toPath(), inhalt, StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, service::laden);
        assertEquals(1, service.alle().size());
        assertTrue(service.eintrag(vorhanden).isPresent());
        assertFalse(service.eintrag(gueltig).isPresent());
        assertEquals(inhalt, Files.readString(datei.toPath()));
    }

    @Test
    void beschaedigteDateiFuehrtNichtZuEinerLeerenListe(@TempDir File ordner) throws Exception {
        var datei = new File(ordner, "fakenames.yml");
        var service = new FakeNameService(datei);
        var uuid = UUID.randomUUID();
        service.setzen(uuid, "Alex", "Held", "Admin", Set.of(), true);
        String defekt = "fakes: [unterbrochen";
        Files.writeString(datei.toPath(), defekt);
        assertThrows(IllegalStateException.class, service::laden);
        assertTrue(service.eintrag(uuid).isPresent());
        assertEquals(defekt, Files.readString(datei.toPath()));
    }

    @Test
    void sichertVorgaengerUndErhaeltDateiBeiSchreibfehler(@TempDir File ordner) throws Exception {
        var datei = new File(ordner, "fakenames.yml");
        var service = new FakeNameService(datei);
        var uuid = UUID.randomUUID();
        service.setzen(uuid, "Alex", "Held", "Admin", Set.of(), true);
        assertTrue(service.speichern());
        String vorher = Files.readString(datei.toPath());
        service.entfernen(uuid);
        assertTrue(service.speichern());
        var backup = new File(ordner, "fakenames.yml.bak").toPath();
        assertTrue(Files.readString(backup).contains("fakes:"));
        Files.delete(backup);
        Files.createDirectory(backup);
        Files.writeString(backup.resolve("block"), "Schreibfehler");
        String gespeichert = Files.readString(datei.toPath());
        assertThrows(IllegalStateException.class, () -> service.setzen(uuid, "Alex", "Neu", "Admin", Set.of(), true));
        assertTrue(service.eintrag(uuid).isEmpty());
        assertFalse(service.speichern());
        assertEquals(gespeichert, Files.readString(datei.toPath()));
        try (var entries = Files.list(ordner.toPath())) {
            assertTrue(entries.noneMatch(path -> path.toString().endsWith(".tmp")));
        }
    }

    @Test
    void eintragPerFakeFindetUnabhaengigVonGrossschreibung(@TempDir File ordner) {
        var service = new FakeNameService(new File(ordner, "fakenames.yml"));
        var uuid = UUID.randomUUID();
        assertTrue(service.setzen(uuid, "Alex", "Held", "Admin", online("Alex"), true).isEmpty());
        assertEquals(uuid, service.eintragPerFake("held").orElseThrow().uuid());
        assertEquals(uuid, service.eintragPerFake("HELD").orElseThrow().uuid());
        assertTrue(service.eintragPerFake("Unbekannt").isEmpty());
    }
}
