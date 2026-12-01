package de.lightrixx.fakename;

import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FakeNameBefehlTest {
    @TempDir Path directory;
    private FakeNamePlugin plugin;
    private FakeNameKonfiguration config;
    private FakeNameService service;
    private FakeNameBefehl command;
    private Player player;
    private Command root;
    @BeforeEach void setup() throws Exception {
        plugin = mock(FakeNamePlugin.class); var server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server); when(plugin.getDataFolder()).thenReturn(directory.toFile());
        when(plugin.getResource("config.yml")).thenAnswer(call -> getClass().getClassLoader().getResourceAsStream("config.yml"));
        Files.writeString(directory.resolve("config.yml"), "prefix: ''\nselbstbedienung:\n  aktiv: true\n  standard-dauer: 30m\n  maximale-dauer: 1h\n  abstand-sekunden: 60\n");
        config = new FakeNameKonfiguration(plugin); config.laden();
        service = new FakeNameService(directory.resolve("fakenames.yml").toFile());
        var queue = mock(FakeNameAuftraege.class);
        doAnswer(call -> {
            Callable<?> work = call.getArgument(0); Consumer<Object> success = call.getArgument(1); Consumer<Throwable> failure = call.getArgument(2);
            try { success.accept(work.call()); } catch (Exception error) { failure.accept(error); }
            return null;
        }).when(queue).ausfuehren(any(), any(), any());
        command = new FakeNameBefehl(plugin, service, config, queue);
        player = mock(Player.class); when(player.getUniqueId()).thenReturn(UUID.randomUUID()); when(player.getName()).thenReturn("Alex");
        when(player.hasPermission("fakename.self")).thenReturn(true);
        doReturn(List.of(player)).when(server).getOnlinePlayers(); when(server.getPlayer(player.getUniqueId())).thenReturn(player);
        root = mock(Command.class); when(root.getName()).thenReturn("fakename");
    }
    private void execute(String... args) { command.onCommand(player, root, "fakename", args); }
    @Test void gemeinsameHilfeRendertBefehleUndSeitenMitDenKonfiguriertenPlatzhaltern() {
        when(player.hasPermission("fakename.help")).thenReturn(true);
        var familie = de.lightrixx.fakename.command.FamilienBefehle.verbinden(command, command,
                (sender, key, werte) -> command.sende(sender, key, werte));
        familie.onCommand(player, root, "fname", new String[0]);
        var messages = org.mockito.ArgumentCaptor.forClass(net.kyori.adventure.text.Component.class);
        verify(player, atLeastOnce()).sendMessage(messages.capture());
        String text = String.join("\n", messages.getAllValues().stream()
                .map(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()::serialize).toList());
        assertTrue(text.contains("/fakename help [Seite]"), text);
        assertTrue(text.contains("Seite 1/1"), text);
        for (String key : List.of("befehl", "seite", "seiten", "eingabe")) {
            assertFalse(text.contains("<" + key + ">"), text);
            assertFalse(text.contains("%" + key + "%"), text);
        }
    }
    @Test void expliziteSetUndClearUnterbefehleErhaltenIdentitaetUndSpeicherung() {
        when(player.hasPermission("fakename.set")).thenReturn(true);
        when(player.hasPermission("fakename.clear")).thenReturn(true);
        execute("set", "Alex", "Maskiert", "30m");
        assertEquals("Maskiert", service.eintrag(player.getUniqueId()).orElseThrow().fakeName());
        execute("clear", "Alex", "zu-viel");
        assertTrue(service.eintrag(player.getUniqueId()).isPresent());
        execute("clear", "Alex");
        assertTrue(service.eintrag(player.getUniqueId()).isEmpty());
        assertEquals(2, service.verlauf(player.getUniqueId()).size());
    }
    @Test void selbstbedienungBrauchtFreischaltungRechtErlaubtenNamenUndDauer() throws Exception {
        when(player.hasPermission("fakename.self")).thenReturn(false); execute("me", "Maskiert"); assertTrue(service.alle().isEmpty());
        when(player.hasPermission("fakename.self")).thenReturn(true);
        execute("me", "Admin"); execute("me", "Maskiert", "2h"); execute("me", "Maskiert", "perm"); assertTrue(service.alle().isEmpty());
        execute("me", "Maskiert", "30m");
        assertEquals("Maskiert", service.eintrag(player.getUniqueId()).orElseThrow().fakeName());
        assertTrue(service.eintrag(player.getUniqueId()).orElseThrow().ablauf() > System.currentTimeMillis());
        execute("me", "Anderer", "30m"); execute("me", "off");
        assertEquals("Maskiert", service.eintrag(player.getUniqueId()).orElseThrow().fakeName()); assertEquals(1, service.verlauf(player.getUniqueId()).size());
        var reopened = new FakeNameService(directory.resolve("fakenames.yml").toFile()); reopened.laden();
        assertEquals(service.alle(), reopened.alle());
    }
    @Test void administrativerZugriffAchtetAufExemptUndBestaetigtKeinenSchreibfehler() throws Exception {
        when(player.hasPermission("fakename.set")).thenReturn(true); when(player.hasPermission("fakename.exempt")).thenReturn(true);
        execute("set", "Alex", "Maskiert", "1h"); assertTrue(service.alle().isEmpty());
        when(player.hasPermission("fakename.override")).thenReturn(true);
        execute("set", "Alex", "Maskiert", "1h"); assertEquals(1, service.alle().size());
        var backup = directory.resolve("fakenames.yml.bak"); Files.deleteIfExists(backup); Files.createDirectory(backup); Files.writeString(backup.resolve("block"), "Schreibfehler");
        execute("set", "Alex", "Anderer", "1h"); assertEquals("Maskiert", service.eintrag(player.getUniqueId()).orElseThrow().fakeName());
        assertEquals(1, service.verlauf(player.getUniqueId()).size());
    }
}
