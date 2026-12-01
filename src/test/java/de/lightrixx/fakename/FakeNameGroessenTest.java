package de.lightrixx.fakename;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FakeNameGroessenTest {
    @Test void zuGrosserBestandWirdNichtVeroeffentlichtUndBleibtNachNeuladenLesbar(@TempDir Path directory) throws Exception {
        var file = directory.resolve("fakenames.yml"); var service = new FakeNameService(file.toFile());
        UUID id = UUID.randomUUID(); service.setzen(id, "Alex", "Maskiert", "Team", Set.of(), true);
        String old = Files.readString(file);
        UUID another = UUID.randomUUID(); String legacyName = "ä".repeat(8 * 1024 * 1024);
        assertThrows(IllegalStateException.class, () -> service.setzen(another, legacyName, "Anderer", "Team", Set.of(), false));
        assertEquals(old, Files.readString(file)); assertTrue(service.eintrag(another).isEmpty());
        var restarted = new FakeNameService(file.toFile()); restarted.laden(); assertEquals(service.alle(), restarted.alle());
    }
}
