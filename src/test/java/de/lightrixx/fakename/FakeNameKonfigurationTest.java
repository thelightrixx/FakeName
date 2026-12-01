package de.lightrixx.fakename;

import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FakeNameKonfigurationTest {
    @Test
    void defekterReloadBehaeltDieBisherigenEinstellungen(@TempDir Path directory) throws Exception {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(directory.toFile());
        Path file = directory.resolve("config.yml");
        Files.writeString(file, "prefix: '[Eigener Server]'\nregeln:\n  min-laenge: 5\n");
        var config = new FakeNameKonfiguration(plugin);
        config.laden();
        Files.writeString(file, "regeln: [unterbrochen");
        assertThrows(IllegalStateException.class, config::laden);
        assertEquals("[Eigener Server]", config.prefix());
        assertEquals(5, config.minLaenge());
        assertEquals("regeln: [unterbrochen", Files.readString(file));
    }
}
