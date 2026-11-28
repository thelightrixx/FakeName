package de.lightrixx.fakename;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public final class FakeNameBefehl implements TabExecutor {

    private static final Logger LOG = LoggerFactory.getLogger(FakeNameBefehl.class);

    private final FakeNameService service;
    private final FakeNameKonfiguration konfiguration;
    private final Runnable speichereAsync;
    private final Consumer<Player> nametagAktualisierung;

    public FakeNameBefehl(FakeNameService service, FakeNameKonfiguration konfiguration, Runnable speichereAsync,
                          Consumer<Player> nametagAktualisierung) {
        this.service = Objects.requireNonNull(service, "service");
        this.konfiguration = Objects.requireNonNull(konfiguration, "konfiguration");
        this.speichereAsync = Objects.requireNonNull(speichereAsync, "speichereAsync");
        this.nametagAktualisierung = Objects.requireNonNull(nametagAktualisierung, "nametagAktualisierung");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        try {
            if (command.getName().equalsIgnoreCase("unfakename")) {
                return unfake(sender, args);
            }
            return fakename(sender, args);
        } catch (Exception e) {
            LOG.warn("FakeName-Befehl fehlgeschlagen.", e);
            sende(sender, "fehler", Map.of());
            return true;
        }
    }

    private boolean fakename(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sende(sender, "syntax", Map.of());
            return true;
        }
        String erster = args[0];
        if (erster.equalsIgnoreCase("list")) {
            if (!hatRecht(sender, "fakename.list")) {
                return true;
            }
            liste(sender);
            return true;
        }
        if (erster.equalsIgnoreCase("info")) {
            if (!hatRecht(sender, "fakename.list")) {
                return true;
            }
            if (args.length != 2) {
                sende(sender, "syntax-info", Map.of());
                return true;
            }
            info(sender, args[1]);
            return true;
        }
        if (erster.equalsIgnoreCase("reload")) {
            if (!hatRecht(sender, "fakename.reload")) {
                return true;
            }
            konfiguration.laden();
            for (Player online : Bukkit.getOnlinePlayers()) {
                service.eintrag(online.getUniqueId())
                        .ifPresent(e -> FakeNameAnwendung.anwenden(online, e.fakeName()));
            }
            sende(sender, "reload-ok", Map.of());
            return true;
        }
        if (erster.equalsIgnoreCase("help")) {
            sende(sender, "hilfe", Map.of());
            return true;
        }
        if (args.length != 2) {
            sende(sender, "syntax", Map.of());
            return true;
        }
        if (!hatRecht(sender, "fakename.set")) {
            return true;
        }
        setze(sender, args[0], args[1]);
        return true;
    }

    private boolean unfake(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sende(sender, "syntax-unfake", Map.of());
            return true;
        }
        if (!hatRecht(sender, "fakename.clear")) {
            return true;
        }
        var ziel = findeZiel(args[0]);
        if (ziel.isEmpty()) {
            sende(sender, "nie-gesehen", Map.of("spieler", args[0]));
            return true;
        }
        var kandidat = ziel.get();
        if (service.entfernen(kandidat.uuid())) {
            speichereAsync.run();
            if (kandidat.online() != null) {
                FakeNameAnwendung.zuruecksetzen(kandidat.online());
                aktualisiereNametag(kandidat.online());
                sende(kandidat.online(), "entfernt-ziel", Map.of());
            }
            sende(sender, "entfernt", Map.of("spieler", kandidat.echt()));
        } else {
            sende(sender, "nichts-zu-entfernen", Map.of("spieler", kandidat.echt()));
        }
        return true;
    }

    private void setze(CommandSender sender, String spielerName, String rohFake) {
        var ziel = findeZiel(spielerName);
        if (ziel.isEmpty()) {
            sende(sender, "nie-gesehen", Map.of("spieler", spielerName));
            return;
        }
        var kandidat = ziel.get();
        if (konfiguration.exemptSchutz() && kandidat.online() != null
                && kandidat.online().hasPermission("fakename.exempt")
                && !sender.hasPermission("fakename.override")) {
            sende(sender, "exempt", Map.of("spieler", kandidat.echt()));
            return;
        }
        String fake = FakeNameValidator.bereinigen(rohFake);
        var fehler = FakeNameValidator.pruefen(fake, konfiguration.minLaenge(), konfiguration.maxLaenge());
        if (fehler.isPresent()) {
            String schluessel = switch (fehler.get()) {
                case LEER -> "ungueltig-leer";
                case ZU_KURZ -> "ungueltig-kurz";
                case ZU_LANG -> "ungueltig-lang";
                case ZEICHEN -> "ungueltig-zeichen";
            };
            sende(sender, schluessel, Map.of(
                    "eingabe", rohFake,
                    "min", String.valueOf(konfiguration.minLaenge()),
                    "max", String.valueOf(konfiguration.maxLaenge())));
            return;
        }
        Set<String> onlineEcht = new HashSet<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            onlineEcht.add(online.getName().toLowerCase(Locale.ROOT));
        }
        var kollision = service.setzen(kandidat.uuid(), kandidat.echt(), fake,
                sender.getName(), onlineEcht, konfiguration.kollisionsschutz());
        if (kollision.isPresent()) {
            String schluessel = switch (kollision.get()) {
                case EIGENER_NAME -> "eigener-name";
                case KOLLISION_ECHT -> "kollision-echt";
                case KOLLISION_FAKE -> "kollision-fake";
            };
            sende(sender, schluessel, Map.of(
                    "fake", FakeNameAnwendung.anzeigeText(fake),
                    "spieler", kandidat.echt()));
            return;
        }
        speichereAsync.run();
        if (kandidat.online() != null) {
            FakeNameAnwendung.anwenden(kandidat.online(), fake);
            aktualisiereNametag(kandidat.online());
            sende(kandidat.online(), "gesetzt-ziel", Map.of("fake", fakeRoh(fake)), Set.of("fake"));
        }
        sende(sender, "gesetzt", Map.of("spieler", kandidat.echt(), "fake", fakeRoh(fake)), Set.of("fake"));
    }

    private void liste(CommandSender sender) {
        var alle = new ArrayList<>(service.alle().values());
        if (alle.isEmpty()) {
            sende(sender, "liste-leer", Map.of());
            return;
        }
        alle.sort((a, b) -> a.echtName().compareToIgnoreCase(b.echtName()));
        sende(sender, "liste-kopf", Map.of("anzahl", String.valueOf(alle.size())));
        for (var eintrag : alle) {
            sende(sender, "liste-eintrag",
                    Map.of("spieler", eintrag.echtName(), "fake", fakeRoh(eintrag.fakeName())), Set.of("fake"));
        }
    }

    private void info(CommandSender sender, String name) {
        var ziel = findeZiel(name);
        if (ziel.isEmpty()) {
            sende(sender, "nie-gesehen", Map.of("spieler", name));
            return;
        }
        var eintrag = service.eintrag(ziel.get().uuid());
        if (eintrag.isPresent()) {
            var e = eintrag.get();
            sende(sender, "info-mit", Map.of(
                    "spieler", e.echtName(),
                    "fake", fakeRoh(e.fakeName()),
                    "von", e.gesetztVon()), Set.of("fake"));
        } else {
            sende(sender, "info-ohne", Map.of("spieler", ziel.get().echt()));
        }
    }

    private boolean hatRecht(CommandSender sender, String recht) {
        if (sender.hasPermission(recht)) {
            return true;
        }
        sende(sender, "kein-recht", Map.of());
        return false;
    }

    private void sende(CommandSender empfaenger, String schluessel, Map<String, String> platzhalter) {
        sende(empfaenger, schluessel, platzhalter, Set.of());
    }

    private void sende(CommandSender empfaenger, String schluessel,
                       Map<String, String> platzhalter, Set<String> rohSchluessel) {
        try {
            empfaenger.sendMessage(MiniMessageTexte.mitPrefix(
                    konfiguration.prefix(), konfiguration.nachricht(schluessel), platzhalter, rohSchluessel));
        } catch (Exception e) {
            LOG.debug("Nachricht '{}' konnte nicht gesendet werden.", schluessel, e);
        }
    }

    private static String fakeRoh(String fake) {
        return "<gray>*<white>" + fake;
    }

    private void aktualisiereNametag(Player ziel) {
        try {
            nametagAktualisierung.accept(ziel);
        } catch (Exception e) {
            LOG.debug("Nametag-Aktualisierung fehlgeschlagen.", e);
        }
    }

    private record Ziel(UUID uuid, String echt, Player online) {
    }

    private Optional<Ziel> findeZiel(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String gesucht = name.trim();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().equalsIgnoreCase(gesucht)) {
                return Optional.of(new Ziel(online.getUniqueId(), online.getName(), online));
            }
        }
        if (gesucht.startsWith("*")) {
            String fakeGesucht = FakeNameValidator.bereinigen(gesucht);
            var perFake = service.eintragPerFake(fakeGesucht);
            if (perFake.isPresent()) {
                var e = perFake.get();
                return Optional.of(new Ziel(e.uuid(), e.echtName(), Bukkit.getPlayer(e.uuid())));
            }
        }
        for (var eintrag : service.alle().values()) {
            if (eintrag.echtName().equalsIgnoreCase(gesucht)) {
                return Optional.of(new Ziel(eintrag.uuid(), eintrag.echtName(), Bukkit.getPlayer(eintrag.uuid())));
            }
        }
        for (var offline : Bukkit.getOfflinePlayers()) {
            try {
                String echt = offline.getName();
                if (echt != null && echt.equalsIgnoreCase(gesucht)) {
                    return Optional.of(new Ziel(offline.getUniqueId(), echt, null));
                }
            } catch (Exception e) {
                LOG.debug("Offline-Spieler konnte nicht gelesen werden.", e);
            }
        }
        return Optional.empty();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        try {
            if (command.getName().equalsIgnoreCase("unfakename")) {
                if (!sender.hasPermission("fakename.clear") || args.length != 1) {
                    return List.of();
                }
                return namenVorschlag(args[0]);
            }
            if (args.length == 1) {
                List<String> vorschlaege = new ArrayList<>();
                if (sender.hasPermission("fakename.set")) {
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        vorschlaege.add(online.getName());
                    }
                }
                if (sender.hasPermission("fakename.list")) {
                    vorschlaege.add("list");
                    vorschlaege.add("info");
                    vorschlaege.add("help");
                }
                if (sender.hasPermission("fakename.reload")) {
                    vorschlaege.add("reload");
                }
                return filtern(vorschlaege, args[0]);
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("info")
                    && sender.hasPermission("fakename.list")) {
                return namenVorschlag(args[1]);
            }
            return List.of();
        } catch (Exception e) {
            LOG.debug("TAB-Vorschlaege fehlgeschlagen.", e);
            return List.of();
        }
    }

    private List<String> namenVorschlag(String beginn) {
        Set<String> namen = new HashSet<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            namen.add(online.getName());
        }
        for (var eintrag : service.alle().values()) {
            namen.add(eintrag.echtName());
        }
        return filtern(new ArrayList<>(namen), beginn);
    }

    private static List<String> filtern(List<String> kandidaten, String beginn) {
        String filter = beginn == null ? "" : beginn.toLowerCase(Locale.ROOT);
        return kandidaten.stream()
                .filter(k -> k != null && k.toLowerCase(Locale.ROOT).startsWith(filter))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}
