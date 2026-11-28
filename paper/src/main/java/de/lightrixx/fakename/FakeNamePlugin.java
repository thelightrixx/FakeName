package de.lightrixx.fakename;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.lightrixx.fakename.paket.NametagSpufer;

import java.io.File;

public final class FakeNamePlugin extends JavaPlugin {

    private static final Logger LOG = LoggerFactory.getLogger(FakeNamePlugin.class);

    private FakeNameKonfiguration konfiguration;
    private FakeNameService service;
    private NametagSpufer nametagSpufer;
    private Object papiExpansion;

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
        getServer().getPluginManager().registerEvents(new FakeNameListener(dienst, this::speichereAsync), this);
        var befehl = new FakeNameBefehl(dienst, konfig, this::speichereAsync, this::aktualisiereNametag);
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
    }

    @Override
    public void onDisable() {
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
        if (service != null) {
            try {
                service.speichern();
            } catch (Exception e) {
                LOG.warn("Fake-Namen konnten beim Stop nicht gespeichert werden.", e);
            }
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

    void speichereAsync() {
        var dienst = service;
        if (dienst == null) {
            return;
        }
        try {
            getServer().getScheduler().runTaskAsynchronously(this, () -> {
                try {
                    dienst.speichern();
                } catch (Exception e) {
                    LOG.warn("Fake-Namen konnten nicht gespeichert werden.", e);
                }
            });
        } catch (Exception e) {
            LOG.debug("Async-Speichern konnte nicht geplant werden.", e);
        }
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
