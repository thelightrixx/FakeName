package de.lightrixx.fakename;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.lightrixx.fakename.paket.NametagSpufer;

import java.io.File;

public final class FakeNamePlugin extends JavaPlugin {
    private de.lightrixx.fakename.update.PluginUpdater updater;

    private static final Logger LOG = LoggerFactory.getLogger(FakeNamePlugin.class);

    private FakeNameKonfiguration konfiguration;
    private FakeNameService service;
    private NametagSpufer nametagSpufer;
    private Object papiExpansion;
    private FakeNameAuftraege auftraege;
    private boolean ablaufAuftrag;
    private long ablaufWiederholenAb;

    @Override
    public void onEnable() {
        try {
            enableIntern();
        } catch (Throwable t) {
            LOG.error("FakeName-Enable abgebrochen.", t);
            try {
                getServer().getPluginManager().disablePlugin(this);
            } catch (Exception e) {
                LOG.warn("FakeName konnte nach Enable-Fehler nicht disabled werden.", e);
            }
        }
    }

    private void enableIntern() {
        for (String zeile : de.lightrixx.fakename.util.StartBanner.zeilen(liesPluginVersion(), liesPlattform())) {
            LOG.info(zeile);
        }
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            LOG.error("Folia wird von FakeName NICHT unterstuetzt. Plugin wird deaktiviert - nutze Paper/Purpur.");
            try {
                getServer().getPluginManager().disablePlugin(this);
            } catch (Exception e) {
                LOG.debug("FakeName konnte nach Folia-Erkennung nicht disabled werden.", e);
            }
            return;
        } catch (ClassNotFoundException e) {
            // Kein Folia, normal weiter.
        } catch (Exception e) {
            LOG.debug("Folia-Check uebersprungen.", e);
        }
        var konfig = new FakeNameKonfiguration(this);
        konfig.laden();
        this.konfiguration = konfig;
        var dienst = new FakeNameService(new File(getDataFolder(), "fakenames.yml"));
        dienst.laden();
        this.service = dienst;
        this.auftraege = new FakeNameAuftraege(this);
        getServer().getPluginManager().registerEvents(new FakeNameListener(dienst, this::echtNamenAktualisieren), this);
        var befehl = new FakeNameBefehl(this, dienst, konfig, auftraege);
        var fakename = getCommand("fakename");
        if (fakename == null) {
            LOG.warn("Der Befehl 'fakename' ist nicht in der plugin.yml definiert.");
        } else {
            fakename.setExecutor(befehl);
            fakename.setTabCompleter(befehl);
        }
        var unfakename = getCommand("unfakename");
        if (unfakename == null) {
            LOG.warn("Der Befehl 'unfakename' ist nicht in der plugin.yml definiert.");
        } else {
            unfakename.setExecutor(befehl);
            unfakename.setTabCompleter(befehl);
        }
        updater = de.lightrixx.fakename.update.PluginUpdater.starten(this, getFile().toPath(), "fakename", "fakename.update");
        de.lightrixx.fakename.command.FamilienBefehle.registrieren(this,
                (sender, key, werte) -> befehl.sende(sender, key, werte),
                (sender, recht) -> sender.hasPermission(recht)
                        && (!recht.equals("fakename.self") || konfiguration.selbstbedienung()));
        registrierePlatzhalter(dienst);
        this.nametagSpufer = starteNametagSpoofing(konfig, dienst);
        for (Player online : getServer().getOnlinePlayers()) {
            dienst.eintrag(online.getUniqueId()).ifPresent(e -> {
                try {
                    FakeNameAnwendung.anwenden(online, e.fakeName());
                } catch (Exception ex) {
                    LOG.debug("Fake-Name konnte für {} nicht erneut angewendet werden.", online.getName(), ex);
                }
            });
        }
        LOG.info("FakeName by lightrixx aktiviert ({} aktive Fake-Namen).", dienst.alle().size());
        getServer().getScheduler().runTaskTimer(this, this::ablaufPruefen, 20L, 20L);
    }

    @Override
    public void onDisable() {
        if (updater != null) updater.beenden();
        if (auftraege != null) auftraege.close();
        try {
            if (service != null) {
                for (Player online : getServer().getOnlinePlayers()) {
                    try {
                        if (service.eintrag(online.getUniqueId()).isPresent()) {
                            FakeNameAnwendung.zuruecksetzen(online);
                        }
                    } catch (Exception e) {
                        LOG.debug("Fake-Name konnte für {} nicht zurückgesetzt werden.", online.getName(), e);
                    }
                }
            }
        } catch (Exception e) {
            LOG.debug("Ruecksetzen beim Stop uebersprungen.", e);
        }
        if (papiExpansion != null && papiExpansion instanceof me.clip.placeholderapi.expansion.PlaceholderExpansion expansion) {
            try {
                expansion.unregister();
            } catch (Exception e) {
                LOG.debug("PAPI-Expansion konnte nicht entladen werden.", e);
            }
            papiExpansion = null;
        }
        if (nametagSpufer != null) {
            try {
                nametagSpufer.stoppen();
            } catch (Exception e) {
                LOG.debug("Nametag-Spoofing konnte nicht beendet werden.", e);
            }
            nametagSpufer = null;
        }
        try {
            getServer().getScheduler().cancelTasks(this);
        } catch (Exception e) {
            LOG.warn("Bukkit-Tasks konnten nicht abgebrochen werden.", e);
        }
        LOG.info("FakeName deaktiviert.");
    }

    void echtNamenAktualisieren(java.util.UUID id, String name) {
        auftraege.ausfuehren(() -> service.dauerhaft(() -> service.aktualisiereEchtNamen(id, name)),
                changed -> anzeigeAktualisieren(id), failure -> LOG.warn("Echter Name für {} konnte nicht aktualisiert werden.", id, failure));
    }

    private void ablaufPruefen() {
        if (ablaufAuftrag || System.currentTimeMillis() < ablaufWiederholenAb || service.abgelaufene().isEmpty()) return;
        var ids = service.abgelaufene();
        // Eine abgelaufene Anzeige darf auch bei einem Dateifehler nicht weiter aktiv bleiben.
        ids.forEach(this::anzeigeAktualisieren);
        ablaufAuftrag = true;
        auftraege.ausfuehren(() -> service.dauerhaft(service::abgelaufeneEntfernen), removed -> {
            ablaufAuftrag = false;
            for (var id : removed) {
                anzeigeAktualisieren(id);
                var player = getServer().getPlayer(id);
                if (player != null) player.sendMessage(MiniMessageTexte.mitPrefix(konfiguration.prefix(), konfiguration.nachricht("abgelaufen"), java.util.Map.of(), java.util.Set.of()));
            }
        }, failure -> { ablaufAuftrag = false; ablaufWiederholenAb = System.currentTimeMillis() + 30_000; });
    }

    void anzeigeAktualisieren(java.util.UUID id) {
        var player = getServer().getPlayer(id);
        if (player == null || !player.isOnline()) return;
        var active = service.eintrag(id);
        if (active.isPresent()) FakeNameAnwendung.anwenden(player, active.get().fakeName());
        else FakeNameAnwendung.zuruecksetzen(player);
        aktualisiereNametag(player);
    }

    boolean paketeAktiv() { return nametagSpufer != null; }
    boolean platzhalterAktiv() { return papiExpansion != null; }

    void konfigurationNeuLaden() {
        var nextUpdates = updater == null ? null : updater.vorbereiten();
        konfiguration.laden();
        if (nextUpdates != null) updater.uebernehmen(nextUpdates);
        if (nametagSpufer != null) { nametagSpufer.stoppen(); nametagSpufer = null; }
        nametagSpufer = starteNametagSpoofing(konfiguration, service);
        for (Player player : getServer().getOnlinePlayers()) anzeigeAktualisieren(player.getUniqueId());
    }

    private NametagSpufer starteNametagSpoofing(FakeNameKonfiguration konfig, FakeNameService dienst) {
        if (!konfig.nametagSpoof()) {
            LOG.info("Nametag-Spoofing per Config deaktiviert (nametag-spoof=false).");
            return null;
        }
        try {
            if (getServer().getPluginManager().getPlugin("ProtocolLib") == null) {
                LOG.info("ProtocolLib nicht gefunden - Nametag-Spoofing bleibt deaktiviert "
                        + "(Chat, TAB und Nachrichten funktionieren weiter).");
                return null;
            }
            var spufer = new NametagSpufer(this, dienst);
            spufer.starten();
            for (Player online : getServer().getOnlinePlayers()) {
                if (dienst.eintrag(online.getUniqueId()).isPresent()) {
                    spufer.aktualisiere(online);
                }
            }
            return spufer;
        } catch (NoClassDefFoundError | Exception e) {
            LOG.warn("Nametag-Spoofing konnte nicht gestartet werden (Chat, TAB und Nachrichten laufen weiter).", e);
            return null;
        }
    }

    void aktualisiereNametag(Player ziel) {
        var spufer = nametagSpufer;
        if (spufer == null || ziel == null) {
            return;
        }
        try {
            spufer.aktualisiere(ziel);
        } catch (Exception e) {
            LOG.debug("Nametag-Aktualisierung fehlgeschlagen.", e);
        }
    }

    private void registrierePlatzhalter(FakeNameService dienst) {
        try {
            if (getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
                LOG.info("PlaceholderAPI nicht gefunden - PAPI-Platzhalter bleiben deaktiviert.");
                return;
            }
            var expansion = new de.lightrixx.fakename.papi.FakeNameExpansion(liesPluginVersion(), dienst);
            if (expansion.register()) {
                LOG.info("PlaceholderAPI-Expansion 'fakename' registriert.");
                papiExpansion = expansion;
            } else {
                LOG.warn("PlaceholderAPI-Expansion 'fakename' konnte nicht registriert werden.");
            }
        } catch (NoClassDefFoundError | Exception e) {
            LOG.debug("PlaceholderAPI-Hook uebersprungen.", e);
        }
    }

    private String liesPluginVersion() {
        try {
            String version = getPluginMeta().getVersion();
            return version == null || version.isBlank() ? "unbekannt" : version.trim();
        } catch (Exception e) {
            return "unbekannt";
        }
    }

    private String liesPlattform() {
        try {
            String name = getServer().getName();
            return name == null || name.isBlank() ? "unbekannt" : name.trim();
        } catch (Exception e) {
            return "unbekannt";
        }
    }
}
