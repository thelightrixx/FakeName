package de.lightrixx.fakename;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

public final class FakeNameListener implements Listener {

    private static final Logger LOG = LoggerFactory.getLogger(FakeNameListener.class);

    private final FakeNameService service;
    private final java.util.function.BiConsumer<java.util.UUID, String> namenAktualisieren;

    public FakeNameListener(FakeNameService service, java.util.function.BiConsumer<java.util.UUID, String> namenAktualisieren) {
        this.service = Objects.requireNonNull(service, "service");
        this.namenAktualisieren = Objects.requireNonNull(namenAktualisieren, "namenAktualisieren");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void beiJoin(PlayerJoinEvent event) {
        var spieler = event.getPlayer();
        try {
            var eintrag = service.eintrag(spieler.getUniqueId());
            if (eintrag.isEmpty()) {
                return;
            }
            var fake = eintrag.get();
            if (!fake.echtName().equals(spieler.getName())) {
                namenAktualisieren.accept(spieler.getUniqueId(), spieler.getName());
            }
            FakeNameAnwendung.anwenden(spieler, fake.fakeName());
            event.joinMessage(FakeNameAnwendung.mitFakeNamen(event.joinMessage(), spieler.getName(), fake.fakeName()));
        } catch (Exception e) {
            LOG.debug("Join-Verarbeitung für {} fehlgeschlagen.", spieler.getName(), e);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void beiQuit(PlayerQuitEvent event) {
        var spieler = event.getPlayer();
        try {
            var eintrag = service.eintrag(spieler.getUniqueId());
            if (eintrag.isPresent()) {
                event.quitMessage(FakeNameAnwendung.mitFakeNamen(event.quitMessage(),
                        spieler.getName(), eintrag.get().fakeName()));
            }
        } catch (Exception e) {
            LOG.debug("Quit-Verarbeitung für {} fehlgeschlagen.", spieler.getName(), e);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void beiKick(PlayerKickEvent event) {
        var spieler = event.getPlayer();
        try {
            var eintrag = service.eintrag(spieler.getUniqueId());
            if (eintrag.isPresent()) {
                event.leaveMessage(FakeNameAnwendung.mitFakeNamen(event.leaveMessage(),
                        spieler.getName(), eintrag.get().fakeName()));
            }
        } catch (Exception e) {
            LOG.debug("Kick-Verarbeitung für {} fehlgeschlagen.", spieler.getName(), e);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void beiTod(PlayerDeathEvent event) {
        var spieler = event.getEntity();
        try {
            var eintrag = service.eintrag(spieler.getUniqueId());
            if (eintrag.isPresent()) {
                event.deathMessage(FakeNameAnwendung.mitFakeNamen(event.deathMessage(),
                        spieler.getName(), eintrag.get().fakeName()));
            }
        } catch (Exception e) {
            LOG.debug("Tod-Verarbeitung für {} fehlgeschlagen.", spieler.getName(), e);
        }
    }
}
