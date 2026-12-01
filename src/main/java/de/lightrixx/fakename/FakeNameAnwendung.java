package de.lightrixx.fakename;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.Objects;

public final class FakeNameAnwendung {

    private FakeNameAnwendung() {
    }

    public static Component anzeige(String fake) {
        Objects.requireNonNull(fake, "fake");
        return Component.text("*", NamedTextColor.GRAY).append(Component.text(fake, NamedTextColor.WHITE));
    }

    public static String anzeigeText(String fake) {
        return "*" + Objects.requireNonNull(fake, "fake");
    }

    public static void anwenden(Player spieler, String fake) {
        Objects.requireNonNull(spieler, "spieler");
        Objects.requireNonNull(fake, "fake");
        Component anzeige = anzeige(fake);
        spieler.displayName(anzeige);
        spieler.playerListName(anzeige);
    }

    public static void zuruecksetzen(Player spieler) {
        Objects.requireNonNull(spieler, "spieler");
        Component name = Component.text(spieler.getName());
        spieler.displayName(name);
        spieler.playerListName(name);
    }

    public static Component mitFakeNamen(Component original, String echtName, String fake) {
        if (original == null) {
            return null;
        }
        if (echtName == null || echtName.isBlank() || fake == null || fake.isBlank()) {
            return original;
        }
        return original.replaceText(TextReplacementConfig.builder()
                .matchLiteral(echtName)
                .replacement(anzeige(fake))
                .build());
    }
}
