package de.lightrixx.fakename.paket;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.PlayerInfoData;
import de.lightrixx.fakename.FakeNameService;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class NametagSpufer {

    private static final Logger LOG = LoggerFactory.getLogger(NametagSpufer.class);

    private final Plugin plugin;
    private final FakeNameService service;
    private final ProtocolManager protokolle;

    public NametagSpufer(Plugin plugin, FakeNameService service) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.service = Objects.requireNonNull(service, "service");
        this.protokolle = ProtocolLibrary.getProtocolManager();
    }

    public void starten() {
        protokolle.addPacketListener(new PacketAdapter(plugin, ListenerPriority.NORMAL,
                PacketType.Play.Server.PLAYER_INFO, PacketType.Play.Server.SCOREBOARD_TEAM) {
            @Override
            public void onPacketSending(PacketEvent event) {
                try {
                    if (event.getPacketType() == PacketType.Play.Server.PLAYER_INFO) {
                        schreibeSpielerinfoUm(event.getPacket());
                    } else if (event.getPacketType() == PacketType.Play.Server.SCOREBOARD_TEAM) {
                        schreibeTeamUm(event.getPacket());
                    }
                } catch (Exception e) {
                    LOG.debug("Nametag-Paket konnte nicht umgeschrieben werden (Original laeuft weiter).", e);
                }
            }
        });
        LOG.info("Nametag-Spoofing aktiv (Spielerinfo + Teams werden auf *FakeName umgeschrieben).");
    }

    public void stoppen() {
        try {
            protokolle.removePacketListeners(plugin);
        } catch (Exception e) {
            LOG.debug("Paket-Listener konnten nicht entfernt werden.", e);
        }
    }

    public void aktualisiere(Player ziel) {
        if (ziel == null || !ziel.isOnline()) {
            return;
        }
        try {
            Set<UUID> sichtbare = new HashSet<>();
            for (Player betrachter : plugin.getServer().getOnlinePlayers()) {
                if (betrachter.equals(ziel)) {
                    continue;
                }
                try {
                    if (betrachter.canSee(ziel)) {
                        sichtbare.add(betrachter.getUniqueId());
                        betrachter.hidePlayer(plugin, ziel);
                    }
                } catch (Exception e) {
                    LOG.debug("Spieler konnte fuer Nametag-Refresh nicht versteckt werden.", e);
                }
            }
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                try {
                    if (!ziel.isOnline()) {
                        return;
                    }
                    for (UUID id : sichtbare) {
                        var betrachter = plugin.getServer().getPlayer(id);
                        if (betrachter != null && betrachter.isOnline() && !betrachter.equals(ziel)) {
                            try {
                                betrachter.showPlayer(plugin, ziel);
                            } catch (Exception e) {
                                LOG.debug("Spieler konnte nach Nametag-Refresh nicht gezeigt werden.", e);
                            }
                        }
                    }
                } catch (Exception e) {
                    LOG.debug("Nametag-Refresh konnte nicht abgeschlossen werden.", e);
                }
            }, 2L);
        } catch (Exception e) {
            LOG.warn("Nametag konnte fuer {} nicht aktualisiert werden.", ziel.getName(), e);
        }
    }

    private void schreibeSpielerinfoUm(PacketContainer paket) {
        Set<EnumWrappers.PlayerInfoAction> aktionen;
        try {
            aktionen = paket.getPlayerInfoActions().read(0);
        } catch (Exception e) {
            LOG.debug("Spielerinfo-Aktionen konnten nicht gelesen werden.", e);
            return;
        }
        if (aktionen == null || !aktionen.contains(EnumWrappers.PlayerInfoAction.ADD_PLAYER)) {
            return;
        }
        List<PlayerInfoData> daten;
        try {
            daten = paket.getPlayerInfoDataLists().read(0);
        } catch (Exception e) {
            LOG.debug("Spielerinfo-Daten konnten nicht gelesen werden.", e);
            return;
        }
        if (daten == null || daten.isEmpty()) {
            return;
        }
        List<PlayerInfoData> neu = NametagPaketUmschreibung.schreibeProfileUm(
                daten, this::fakeAnzeigeFuer, ProtokollUmschreiber.INSTANZ);
        if (neu != daten) {
            try {
                paket.getPlayerInfoDataLists().write(0, neu);
            } catch (Exception e) {
                LOG.debug("Spielerinfo-Daten konnten nicht zurueckgeschrieben werden.", e);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void schreibeTeamUm(PacketContainer paket) {
        Map<String, String> echtZuFake = echtZuFakeKarte();
        if (echtZuFake.isEmpty()) {
            return;
        }
        Collection<?> roh;
        try {
            var modifier = paket.getSpecificModifier(Collection.class);
            if (modifier.size() == 0) {
                return;
            }
            roh = modifier.read(0);
        } catch (Exception e) {
            LOG.debug("Team-Mitglieder konnten nicht gelesen werden.", e);
            return;
        }
        if (roh == null || roh.isEmpty()
                || !NametagPaketUmschreibung.enthaeltEchteNamen(roh, echtZuFake)) {
            return;
        }
        var kopie = new ArrayList<String>(roh.size());
        for (Object mitglied : roh) {
            if (!(mitglied instanceof String name)) {
                return;
            }
            kopie.add(name);
        }
        if (!NametagPaketUmschreibung.schreibeMitgliederUm(kopie, echtZuFake)) {
            return;
        }
        try {
            paket.getSpecificModifier(Collection.class).write(0, (Collection) kopie);
        } catch (Exception e) {
            LOG.debug("Team-Mitglieder konnten nicht zurueckgeschrieben werden.", e);
        }
    }

    private String fakeAnzeigeFuer(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        try {
            return service.eintrag(uuid).map(FakeNameService.Eintrag::anzeige).orElse(null);
        } catch (Exception e) {
            LOG.debug("Fake-Name konnte nicht aufgeloest werden.", e);
            return null;
        }
    }

    private enum ProtokollUmschreiber
            implements NametagPaketUmschreibung.ProfilUmschreiber<PlayerInfoData> {
        INSTANZ;

        @Override
        public UUID uuid(PlayerInfoData eintrag) {
            if (eintrag == null) {
                return null;
            }
            UUID uuid = eintrag.getProfileId();
            if (uuid == null && eintrag.getProfile() != null) {
                uuid = eintrag.getProfile().getUUID();
            }
            return uuid;
        }

        @Override
        public PlayerInfoData mitFakeNamen(PlayerInfoData eintrag, String fakeAnzeige) {
            Objects.requireNonNull(eintrag, "eintrag");
            Objects.requireNonNull(fakeAnzeige, "fakeAnzeige");
            var profil = eintrag.getProfile();
            if (profil == null) {
                return eintrag;
            }
            UUID uuid = uuid(eintrag);
            return new PlayerInfoData(uuid, eintrag.getLatency(), eintrag.isListed(), eintrag.getGameMode(),
                    profil.withName(fakeAnzeige), eintrag.getDisplayName(), eintrag.isShowHat(),
                    eintrag.getListOrder(), eintrag.getRemoteChatSessionData());
        }
    }

    private Map<String, String> echtZuFakeKarte() {
        try {
            Map<String, String> karte = new HashMap<>();
            for (var eintrag : service.alle().values()) {
                karte.put(eintrag.echtName(), eintrag.anzeige());
            }
            return karte;
        } catch (Exception e) {
            LOG.debug("Echt-zu-Fake-Karte konnte nicht gebaut werden.", e);
            return Map.of();
        }
    }
}
