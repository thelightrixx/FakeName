package de.lightrixx.fakename;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class FakeNameTransaktionTest {
    @TempDir Path directory;
    @Test void liestWaehrendDerVorbereitungWeiterDenAltenStand() throws Exception {
        var service = new FakeNameService(directory.resolve("fakenames.yml").toFile());
        UUID id = UUID.randomUUID(); service.setzen(id, "Alex", "Alt", "Team", Set.of(), true);
        var vorbereitet = new CountDownLatch(1); var frei = new CountDownLatch(1);
        try (var worker = Executors.newSingleThreadExecutor()) {
            var job = worker.submit(() -> service.dauerhaft(() -> {
                service.setzen(id, "Alex", "Neu", "Team", Set.of(), true);
                vorbereitet.countDown(); assertTrue(frei.await(5, TimeUnit.SECONDS)); return true;
            }));
            try {
                assertTrue(vorbereitet.await(5, TimeUnit.SECONDS));
                assertEquals("Alt", service.eintrag(id).orElseThrow().fakeName());
                assertEquals(1, service.verlauf(id).size());
            } finally { frei.countDown(); }
            assertTrue(job.get(5, TimeUnit.SECONDS));
        }
        assertEquals("Neu", service.eintrag(id).orElseThrow().fakeName());
        var neu = new FakeNameService(directory.resolve("fakenames.yml").toFile()); neu.laden();
        assertEquals("Neu", neu.eintrag(id).orElseThrow().fakeName());
        assertEquals(2, neu.verlauf(id).size());
    }

    @Test void fehlgeschlageneTransaktionVeroeffentlichtWederNameNochVerlauf() throws Exception {
        var file = directory.resolve("fakenames.yml"); var service = new FakeNameService(file.toFile());
        UUID id = UUID.randomUUID(); service.setzen(id, "Alex", "Alt", "Team", Set.of(), true);
        Path backup = directory.resolve("fakenames.yml.bak"); Files.deleteIfExists(backup); Files.createDirectory(backup); Files.writeString(backup.resolve("block"), "Fehler");
        assertThrows(Exception.class, () -> service.dauerhaft(() -> service.setzen(id, "Alex", "Neu", "Team", Set.of(), true)));
        assertEquals("Alt", service.eintrag(id).orElseThrow().fakeName());
        assertEquals(1, service.verlauf(id).size());
        assertThrows(Exception.class, () -> service.dauerhaft(() -> service.entfernen(id)));
        assertTrue(service.eintrag(id).isPresent());
    }

    @Test void alteDateienBleibenLesbarUndTemporareNamenLaufenNachNeustartAb() throws Exception {
        UUID id = UUID.randomUUID(); Path file = directory.resolve("fakenames.yml");
        Files.writeString(file, "fakes:\n  " + id + ":\n    echt: Alex\n    fake: Held\n    von: Team\n    zeit: 1\n");
        var service = new FakeNameService(file.toFile(), Clock.fixed(Instant.ofEpochMilli(1000), ZoneOffset.UTC));
        service.laden(); assertEquals(0, service.eintrag(id).orElseThrow().ablauf());
        service.dauerhaft(() -> service.setzen(id, "Alex", "Kurz", "Team", Set.of(), true, 2000));
        var restart = new FakeNameService(file.toFile(), Clock.fixed(Instant.ofEpochMilli(2000), ZoneOffset.UTC));
        restart.laden(); assertTrue(restart.eintrag(id).isEmpty()); assertTrue(restart.alle().isEmpty());
        assertEquals(java.util.List.of(id), restart.dauerhaft(restart::abgelaufeneEntfernen));
        assertEquals("Ablauf", restart.verlauf(id).getLast().von());
    }
}
