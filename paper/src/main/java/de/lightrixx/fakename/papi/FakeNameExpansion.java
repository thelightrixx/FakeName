package de.lightrixx.fakename.papi;

import de.lightrixx.fakename.FakeNameService;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.Locale;
import java.util.Objects;

public final class FakeNameExpansion extends PlaceholderExpansion {

    private final String version;
    private final FakeNameService service;

    public FakeNameExpansion(String version, FakeNameService service) {
        this.version = version == null || version.isBlank() ? "unbekannt" : version.trim();
        this.service = Objects.requireNonNull(service, "service");
    }

    @Override
    public String getIdentifier() {
        return "fakename";
    }

    @Override
    public String getAuthor() {
        return "lightrixx";
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer spieler, String params) {
        if (spieler == null || params == null) {
            return "";
        }
        var eintrag = service.eintrag(spieler.getUniqueId());
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "display", "anzeige" -> eintrag.map(FakeNameService.Eintrag::anzeige)
                    .orElseGet(() -> spieler.getName() == null ? "" : spieler.getName());
            case "fake" -> eintrag.map(FakeNameService.Eintrag::fakeName).orElse("");
            case "real", "echt" -> eintrag.map(FakeNameService.Eintrag::echtName)
                    .orElseGet(() -> spieler.getName() == null ? "" : spieler.getName());
            case "has", "hat" -> eintrag.isPresent() ? "true" : "false";
            default -> "";
        };
    }
}
