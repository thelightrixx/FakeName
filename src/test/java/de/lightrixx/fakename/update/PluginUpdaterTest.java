package de.lightrixx.fakename.update;

import io.papermc.paper.plugin.configuration.PluginMeta;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Optional;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PluginUpdaterTest {
    @TempDir Path ordner;
    private final LinkedBlockingQueue<Runnable> serverthread = new LinkedBlockingQueue<>();
    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private final Server server = mock(Server.class);
    private final CommandSender sender = mock(CommandSender.class);
    private final GithubUpdates github = mock(GithubUpdates.class);
    private PluginUpdater updater;
    private Path original;
    private String standard;
    private final GithubUpdates.Release release = new GithubUpdates.Release("v9.0.0", "FakeName-v9.0.0-paper.jar",
            URI.create("https://github.com/test.jar"), URI.create("https://github.com/SHA256SUMS.txt"), 3, "null");

    @BeforeEach void vorbereiten() throws Exception {
        original = ordner.resolve("IndividuellerName.jar"); Files.writeString(original, "laufendes Plugin");
        try (var resource = getClass().getResourceAsStream("/config/updates.yml")) { standard = new String(resource.readAllBytes(), StandardCharsets.UTF_8); }
        when(plugin.getName()).thenReturn("FakeName"); when(plugin.getServer()).thenReturn(server);
        when(plugin.getDataFolder()).thenReturn(ordner.resolve("daten").toFile());
        when(plugin.getResource("config/updates.yml")).thenAnswer(call -> new java.io.ByteArrayInputStream(standard.getBytes(StandardCharsets.UTF_8)));
        when(plugin.isEnabled()).thenReturn(true); when(plugin.getSLF4JLogger()).thenReturn(mock(Logger.class));
        var meta = mock(PluginMeta.class); when(meta.getVersion()).thenReturn("v0.4.0"); when(plugin.getPluginMeta()).thenReturn(meta);
        var scheduler = mock(BukkitScheduler.class); when(server.getScheduler()).thenReturn(scheduler);
        when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(call -> { serverthread.add(call.getArgument(1)); return null; });
        when(server.getUpdateFolder()).thenReturn("update"); when(server.getUpdateFolderFile()).thenReturn(ordner.resolve("update").toFile());
        when(sender.hasPermission("fakename.update")).thenReturn(true);
        when(github.pruefen("v0.4.0", "stable")).thenReturn(Optional.of(release));
        when(github.herunterladen(release)).thenReturn(new byte[]{1, 2, 3});
        updater = new PluginUpdater(plugin, original, "fakename", "fakename.update", UpdateEinstellungen.lesen(standard, standard), github);
    }
    @AfterEach void beenden() { if (updater != null) updater.beenden(); }
    private void tick() throws InterruptedException { var task = serverthread.poll(5, TimeUnit.SECONDS); assertNotNull(task); task.run(); }
    private void check() throws InterruptedException { updater.befehl(sender, new String[]{"check"}); tick(); }

    @Test void brauchtCheckUndBestaetigungUndBehaeltDenInstalliertenDateinamen() throws Exception {
        updater.befehl(sender, new String[]{"apply", "confirm"}); verifyNoInteractions(github);
        check(); updater.befehl(sender, new String[]{"apply"}); verify(github, never()).herunterladen(any());
        updater.befehl(sender, new String[]{"apply", "confirm"}); tick();
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(ordner.resolve("update/IndividuellerName.jar")));
        assertEquals("laufendes Plugin", Files.readString(original)); verify(server, never()).shutdown();
    }

    @Test void fehlenderDownloadErhaeltBereitsVorbereitetesUpdateUndLaufendeJar() throws Exception {
        Files.createDirectories(ordner.resolve("update")); Files.writeString(ordner.resolve("update/IndividuellerName.jar"), "vorbereitet");
        when(github.herunterladen(release)).thenThrow(new IOException("Prüfsumme falsch"));
        check(); updater.befehl(sender, new String[]{"apply", "confirm"}); tick();
        assertEquals("vorbereitet", Files.readString(ordner.resolve("update/IndividuellerName.jar")));
        assertEquals("laufendes Plugin", Files.readString(original));
    }

    @Test void beachtetPermissionUndDeaktiviertenServerUpdateOrdner() throws Exception {
        when(sender.hasPermission("fakename.update")).thenReturn(false); updater.befehl(sender, new String[]{"check"}); verifyNoInteractions(github);
        assertTrue(updater.vorschlaege(sender, new String[]{""}).isEmpty());
        when(sender.hasPermission("fakename.update")).thenReturn(true); check(); when(server.getUpdateFolder()).thenReturn("");
        updater.befehl(sender, new String[]{"apply", "confirm"}); verify(github, never()).herunterladen(any());
        assertFalse(Files.exists(ordner.resolve("update")));
    }

    @Test void deaktivierenWaerendDesDownloadsVerhindertDieDateiuebernahme() throws Exception {
        var begonnen = new CountDownLatch(1); var weiter = new CountDownLatch(1);
        when(github.herunterladen(release)).thenAnswer(call -> { begonnen.countDown(); assertTrue(weiter.await(5, TimeUnit.SECONDS)); return new byte[]{1, 2, 3}; });
        check(); updater.befehl(sender, new String[]{"apply", "confirm"}); assertTrue(begonnen.await(5, TimeUnit.SECONDS));
        try {
            var pfad = ordner.resolve("daten/config/updates.yml"); Files.createDirectories(pfad.getParent());
            Files.writeString(pfad, "aktiviert: false\n"); updater.befehl(sender, new String[]{"reload"});
        } finally { weiter.countDown(); }
        tick(); assertFalse(Files.exists(ordner.resolve("update/IndividuellerName.jar")));
        assertEquals("laufendes Plugin", Files.readString(original));
    }

    @Test void paralleleAbrufeWerdenNichtGestartet() throws Exception {
        var begonnen = new CountDownLatch(1); var weiter = new CountDownLatch(1);
        when(github.pruefen("v0.4.0", "stable")).thenAnswer(call -> { begonnen.countDown(); assertTrue(weiter.await(5, TimeUnit.SECONDS)); return Optional.of(release); });
        updater.befehl(sender, new String[]{"check"}); assertTrue(begonnen.await(5, TimeUnit.SECONDS));
        try { updater.befehl(sender, new String[]{"check"}); verify(github, times(1)).pruefen(anyString(), anyString()); }
        finally { weiter.countDown(); }
        tick();
    }

    @Test void ungueltigerReloadLaesstDieBisherigeFunktionAktiv() throws Exception {
        var pfad = ordner.resolve("daten/config/updates.yml"); Files.createDirectories(pfad.getParent()); Files.writeString(pfad, "aktiviert: vielleicht\n");
        updater.befehl(sender, new String[]{"reload"}); check();
        verify(github).pruefen("v0.4.0", "stable");
    }

    @Test void lehntDenLaufendenPluginordnerAlsUpdateZielAb() throws Exception {
        assertThrows(IOException.class, () -> UpdateDatei.speichern(original, ordner, new byte[]{1, 2, 3}));
        assertEquals("laufendes Plugin", Files.readString(original));
    }

    @Test void hauptbefehlBehaeltBestehendeAktionenUndLeitetUpdatesGezieltWeiter() throws Exception {
        updater.beenden();
        var kommando = mock(org.bukkit.command.PluginCommand.class);
        var bisher = mock(org.bukkit.command.CommandExecutor.class);
        when(plugin.getCommand("fakename")).thenReturn(kommando);
        when(kommando.getExecutor()).thenReturn(bisher);
        when(server.getMinecraftVersion()).thenReturn("26.1.2");
        when(plugin.getPluginMeta().getAPIVersion()).thenReturn("1.21");
        updater = PluginUpdater.starten(plugin, original, "fakename", "fakename.update");
        var executor = org.mockito.ArgumentCaptor.forClass(org.bukkit.command.CommandExecutor.class);
        verify(kommando).setExecutor(executor.capture());
        var help = new String[]{"help"};
        executor.getValue().onCommand(sender, kommando, "fakename", help);
        verify(bisher).onCommand(sender, kommando, "fakename", help);
        executor.getValue().onCommand(sender, kommando, "fakename", new String[]{"update", "status"});
        verifyNoMoreInteractions(bisher);
    }
}
