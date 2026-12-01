package de.lightrixx.fakename;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FakeNameBefehl implements TabExecutor {
    private final FakeNamePlugin plugin;
    private final FakeNameService service;
    private final FakeNameKonfiguration konfiguration;
    private final FakeNameAuftraege auftraege;
    private record Ziel(UUID uuid, String echt, Player online) {}

    FakeNameBefehl(FakeNamePlugin plugin, FakeNameService service, FakeNameKonfiguration konfiguration, FakeNameAuftraege auftraege) {
        this.plugin = plugin; this.service = service; this.konfiguration = konfiguration; this.auftraege = auftraege;
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        try {
            if (command.getName().equalsIgnoreCase("unfakename")) {
                if (!recht(sender, "fakename.clear")) return true;
                if (args.length != 1) { sende(sender, "syntax-unfake"); return true; }
                var ziel = ziel(sender, args[0]);
                if (ziel != null) entfernen(sender, ziel, false);
                return true;
            }
            String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
            switch (sub) {
                case "help" -> { sende(sender, "hilfe"); sende(sender, "hilfe-erweitert"); }
                case "version" -> {
                    if (args.length != 1) { sende(sender, "syntax"); break; }
                    sende(sender, "version", Map.of("version", plugin.getPluginMeta().getVersion(), "paper", plugin.getServer().getMinecraftVersion(), "java", Integer.toString(Runtime.version().feature())));
                }
                case "set" -> {
                    if (!recht(sender, "fakename.set")) return true;
                    if (args.length < 3 || args.length > 4) { sende(sender, "syntax"); break; }
                    var ziel = ziel(sender, args[1]);
                    if (ziel != null) setzen(sender, ziel, args[2], args.length == 4 ? args[3] : "perm", false);
                }
                case "clear" -> {
                    if (!recht(sender, "fakename.clear")) return true;
                    if (args.length != 2) { sende(sender, "syntax-unfake"); break; }
                    var ziel = ziel(sender, args[1]);
                    if (ziel != null) entfernen(sender, ziel, false);
                }
                case "diagnostics" -> {
                    if (args.length != 1) { sende(sender, "syntax"); break; }
                    if (recht(sender, "fakename.diagnostics")) sende(sender, "diagnose", Map.of("anzahl", Integer.toString(service.alle().size()), "wartend", Integer.toString(auftraege.wartend()), "pakete", Boolean.toString(plugin.paketeAktiv()), "papi", Boolean.toString(plugin.platzhalterAktiv())));
                }
                case "reload" -> {
                    if (!recht(sender, "fakename.reload")) return true;
                    if (args.length != 1) { sende(sender, "syntax"); break; }
                    plugin.konfigurationNeuLaden(); sende(sender, "reload-ok");
                }
                case "list" -> { if (recht(sender, "fakename.list")) liste(sender, args); }
                case "info", "history" -> {
                    if (!recht(sender, sub.equals("history") ? "fakename.history" : "fakename.list")) return true;
                    if (args.length != 2) { sende(sender, "syntax-info"); break; }
                    var ziel = ziel(sender, args[1]);
                    if (ziel != null) { if (sub.equals("history")) historie(sender, ziel); else info(sender, ziel); }
                }
                case "me" -> {
                    if (!(sender instanceof Player player)) { sende(sender, "syntax"); break; }
                    if (!recht(sender, "fakename.self")) return true;
                    if (!konfiguration.selbstbedienung()) { sende(sender, "selbst-aus"); break; }
                    if (args.length < 2 || args.length > 3) { sende(sender, "syntax"); break; }
                    var ziel = new Ziel(player.getUniqueId(), player.getName(), player);
                    if (args[1].equalsIgnoreCase("off")) { if (args.length != 2) sende(sender, "syntax"); else entfernen(sender, ziel, true); }
                    else setzen(sender, ziel, args[1], args.length == 3 ? args[2] : konfiguration.selbstDauer(), true);
                }
                default -> sende(sender, "syntax");
            }
        } catch (NumberFormatException failure) { sende(sender, "syntax"); }
        catch (IllegalArgumentException failure) { sende(sender, "dauer-fehler"); }
        catch (Exception failure) {
            plugin.getSLF4JLogger().warn("FakeName-Befehl für {} fehlgeschlagen.", sender.getName(), failure);
            sende(sender, "fehler");
        }
        return true;
    }

    private void setzen(CommandSender sender, Ziel ziel, String eingabe, String dauer, boolean selbst) {
        if (!selbst && konfiguration.exemptSchutz() && ziel.online() != null && ziel.online().hasPermission("fakename.exempt") && !sender.hasPermission("fakename.override")) {
            sende(sender, "exempt", Map.of("spieler", ziel.echt())); return;
        }
        String fake = FakeNameValidator.bereinigen(eingabe);
        var invalid = FakeNameValidator.pruefen(fake, konfiguration.minLaenge(), konfiguration.maxLaenge());
        if (invalid.isPresent()) {
            String key = switch (invalid.get()) { case LEER -> "ungueltig-leer"; case ZU_KURZ -> "ungueltig-kurz"; case ZU_LANG -> "ungueltig-lang"; case ZEICHEN -> "ungueltig-zeichen"; };
            sende(sender, key, Map.of("eingabe", eingabe, "min", Integer.toString(konfiguration.minLaenge()), "max", Integer.toString(konfiguration.maxLaenge()))); return;
        }
        if (konfiguration.reserviert(fake) && !sender.hasPermission("fakename.reserved.override")) { sende(sender, "reserviert", Map.of("eingabe", fake)); return; }
        long jetzt = System.currentTimeMillis();
        long ablauf = FakeDauer.ende(dauer, jetzt);
        if (selbst) {
            long maximum = FakeDauer.ende(konfiguration.selbstMaximum(), jetzt);
            if (maximum > 0 && (ablauf == 0 || ablauf > maximum)) { sende(sender, "dauer-limit"); return; }
        }
        var online = plugin.getServer().getOnlinePlayers().stream().map(p -> p.getName().toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.toUnmodifiableSet());
        String actor = sender.getName();
        boolean schutz = konfiguration.kollisionsschutz();
        long cooldown = selbst ? konfiguration.aenderungsAbstand() * 1000L : 0;
        auftraege.ausfuehren(() -> service.dauerhaft(() -> {
            long rest = service.letzteAenderung(ziel.uuid()) + cooldown - System.currentTimeMillis();
            if (cooldown > 0 && rest > 0) throw new Wartezeit((rest + 999) / 1000);
            return service.setzen(ziel.uuid(), ziel.echt(), fake, actor, online, schutz, ablauf);
        }), result -> {
            if (result.isPresent()) {
                String key = switch (result.get()) { case EIGENER_NAME -> "eigener-name"; case KOLLISION_ECHT -> "kollision-echt"; case KOLLISION_FAKE -> "kollision-fake"; };
                sende(sender, key, Map.of("spieler", ziel.echt(), "fake", "*" + fake)); return;
            }
            plugin.anzeigeAktualisieren(ziel.uuid());
            sende(sender, "gesetzt", Map.of("spieler", ziel.echt(), "fake", "*" + fake));
            Player player = plugin.getServer().getPlayer(ziel.uuid());
            if (player != null && !player.equals(sender)) sende(player, "gesetzt-ziel", Map.of("fake", "*" + fake));
        }, failure -> fehler(sender, failure));
    }

    private void entfernen(CommandSender sender, Ziel ziel, boolean selbst) {
        String actor = sender.getName();
        long cooldown = selbst ? konfiguration.aenderungsAbstand() * 1000L : 0;
        auftraege.ausfuehren(() -> service.dauerhaft(() -> {
            long rest = service.letzteAenderung(ziel.uuid()) + cooldown - System.currentTimeMillis();
            if (cooldown > 0 && rest > 0) throw new Wartezeit((rest + 999) / 1000);
            return service.entfernen(ziel.uuid(), actor);
        }), changed -> {
            plugin.anzeigeAktualisieren(ziel.uuid());
            sende(sender, changed ? "entfernt" : "nichts-zu-entfernen", Map.of("spieler", ziel.echt()));
            Player player = plugin.getServer().getPlayer(ziel.uuid());
            if (changed && player != null && !player.equals(sender)) sende(player, "entfernt-ziel");
        }, failure -> fehler(sender, failure));
    }
    private static final class Wartezeit extends IllegalArgumentException {
        final long sekunden;
        Wartezeit(long sekunden) { super("Namenswechsel noch nicht freigegeben."); this.sekunden = sekunden; }
    }
    private void fehler(CommandSender sender, Throwable failure) {
        if (failure instanceof Wartezeit wait) sende(sender, "selbst-abstand", Map.of("sekunden", Long.toString(wait.sekunden)));
        else sende(sender, "gespeichert-fehler");
    }

    private void liste(CommandSender sender, String[] args) {
        if (args.length > 2) { sende(sender, "syntax"); return; }
        var all = service.alle().values().stream().sorted(Comparator.comparing(FakeNameService.Eintrag::echtName, String.CASE_INSENSITIVE_ORDER)).toList();
        if (all.isEmpty()) { sende(sender, "liste-leer"); return; }
        int pages = (all.size() + 9) / 10, page = args.length == 2 ? Integer.parseInt(args[1]) : 1;
        if (page < 1 || page > pages) { sende(sender, "liste-seite", Map.of("seite", "1", "seiten", Integer.toString(pages), "anzahl", Integer.toString(all.size()))); return; }
        sende(sender, "liste-kopf", Map.of("anzahl", Integer.toString(all.size())));
        for (var e : all.subList((page - 1) * 10, Math.min(page * 10, all.size()))) sende(sender, "liste-eintrag", Map.of("spieler", e.echtName(), "fake", e.anzeige()));
        sende(sender, "liste-seite", Map.of("seite", Integer.toString(page), "seiten", Integer.toString(pages), "anzahl", Integer.toString(all.size())));
    }
    private void info(CommandSender sender, Ziel ziel) {
        var entry = service.eintrag(ziel.uuid());
        if (entry.isEmpty()) { sende(sender, "info-ohne", Map.of("spieler", ziel.echt())); return; }
        var e = entry.get();
        sende(sender, "info-mit", Map.of("spieler", ziel.echt(), "fake", e.anzeige(), "von", e.gesetztVon()));
        sende(sender, "info-dauer", Map.of("ablauf", e.ablauf() == 0 ? "dauerhaft" : java.time.Instant.ofEpochMilli(e.ablauf()).toString()));
    }
    private void historie(CommandSender sender, Ziel ziel) {
        var history = service.verlauf(ziel.uuid());
        if (history.isEmpty()) { sende(sender, "historie-leer"); return; }
        sende(sender, "historie-kopf", Map.of("spieler", ziel.echt()));
        for (int index = history.size() - 1; index >= Math.max(0, history.size() - 10); index--) {
            var e = history.get(index);
            sende(sender, "historie-eintrag", Map.of("zeit", java.time.Instant.ofEpochMilli(e.zeit()).toString(), "vorher", e.vorher().isEmpty() ? e.echt() : "*" + e.vorher(), "nachher", e.nachher().isEmpty() ? e.echt() : "*" + e.nachher(), "von", e.von()));
        }
    }

    private boolean recht(CommandSender sender, String right) { if (sender.hasPermission(right)) return true; sende(sender, "kein-recht"); return false; }
    private void sende(CommandSender sender, String key) { sende(sender, key, Map.of()); }
    void sende(CommandSender sender, String key, Map<String, String> values) { sender.sendMessage(MiniMessageTexte.mitPrefix(konfiguration.prefix(), konfiguration.nachricht(key), values, Set.of())); }
    private Ziel ziel(CommandSender sender, String name) {
        var result = findeZiel(name);
        if (result == null) sende(sender, "nie-gesehen", Map.of("spieler", name));
        return result;
    }
    private Ziel findeZiel(String name) {
        for (Player online : plugin.getServer().getOnlinePlayers()) if (online.getName().equalsIgnoreCase(name)) return new Ziel(online.getUniqueId(), online.getName(), online);
        var stored = name.startsWith("*") ? service.eintragPerFake(FakeNameValidator.bereinigen(name)) : service.alle().values().stream().filter(e -> e.echtName().equalsIgnoreCase(name)).findFirst();
        if (stored.isPresent()) { var e = stored.get(); return new Ziel(e.uuid(), e.echtName(), plugin.getServer().getPlayer(e.uuid())); }
        var cached = plugin.getServer().getOfflinePlayerIfCached(name);
        if (cached != null && cached.getName() != null && cached.hasPlayedBefore()) return new Ziel(cached.getUniqueId(), cached.getName(), null);
        // Auch nach einer Aufhebung bleibt der Spieler über den begrenzten Verlauf auffindbar.
        return service.verlauf(null).reversed().stream().filter(e -> e.echt().equalsIgnoreCase(name)).findFirst()
                .map(e -> new Ziel(e.spieler(), e.echt(), plugin.getServer().getPlayer(e.spieler()))).orElse(null);
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        var names = new HashSet<String>();
        if (command.getName().equalsIgnoreCase("unfakename")) {
            if (args.length == 1 && sender.hasPermission("fakename.clear")) service.alle().values().forEach(e -> names.add(e.echtName()));
        } else if (args.length == 1) {
            names.addAll(List.of("help", "version"));
            if (sender.hasPermission("fakename.set")) names.add("set");
            if (sender.hasPermission("fakename.clear")) names.add("clear");
            if (sender.hasPermission("fakename.list")) names.addAll(List.of("list", "info"));
            if (sender.hasPermission("fakename.history")) names.add("history");
            if (sender.hasPermission("fakename.self") && konfiguration.selbstbedienung()) names.add("me");
            for (String value : List.of("reload", "diagnostics")) if (sender.hasPermission("fakename." + value)) names.add(value);
        } else if (args.length == 2 && List.of("set", "clear", "info", "history").contains(args[0].toLowerCase(Locale.ROOT)) && sender.hasPermission(switch (args[0].toLowerCase(Locale.ROOT)) { case "set" -> "fakename.set"; case "clear" -> "fakename.clear"; case "history" -> "fakename.history"; default -> "fakename.list"; })) {
            service.alle().values().forEach(e -> names.add(e.echtName()));
            plugin.getServer().getOnlinePlayers().forEach(p -> names.add(p.getName()));
        } else if ((args.length == 4 && args[0].equalsIgnoreCase("set") && sender.hasPermission("fakename.set"))
                || (args.length == 3 && args[0].equalsIgnoreCase("me") && sender.hasPermission("fakename.self") && konfiguration.selbstbedienung())) names.addAll(List.of("30m", "2h", "1d", "perm"));
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return names.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }
}
