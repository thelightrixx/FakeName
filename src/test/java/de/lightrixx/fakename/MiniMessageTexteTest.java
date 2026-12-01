package de.lightrixx.fakename;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MiniMessageTexteTest {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    @Test
    void ersetztSichertSpielerEingabenGegenTagInjection() {
        String ersetzt = MiniMessageTexte.ersetzen(
                "<red>Der Spieler <white>%spieler% <red>wurde nicht gefunden.",
                Map.of("spieler", "<green>hacker"));
        assertTrue(ersetzt.contains("\\<green>hacker"),
                "Spieler-Eingabe mit gueltigem Tag-Namen muss escapet sein: " + ersetzt);
        assertDoesNotThrow(() -> MINI.deserialize(ersetzt));
    }

    @Test
    void ersetztRohLaesstFakeFarbeZu() {
        String ersetzt = MiniMessageTexte.ersetzen(
                "<green>%spieler% heisst jetzt %fake%",
                Map.of("spieler", "Steve", "fake", "<gray>*<white>Held"),
                Set.of("fake"));
        assertEquals("<green>Steve heisst jetzt <gray>*<white>Held", ersetzt);
        assertDoesNotThrow(() -> MINI.deserialize(ersetzt));
    }

    @Test
    void mitPrefixErzeugtParsbareComponent() {
        var component = MiniMessageTexte.mitPrefix(
                "<dark_gray>[<gold>FakeName<dark_gray>]",
                "<green>%spieler% heisst jetzt %fake%",
                Map.of("spieler", "Steve", "fake", "<gray>*<white>Held"),
                Set.of("fake"));
        String text = PlainTextComponentSerializer.plainText().serialize(component);
        assertTrue(text.contains("[FakeName]"), "Prefix muss enthalten sein: " + text);
        assertTrue(text.contains("Steve"), "Spieler muss enthalten sein: " + text);
        assertTrue(text.contains("*Held"), "Fake-Name mit Stern muss enthalten sein: " + text);
    }

    @Test
    void alsComponentFaelltBeiFehlernAufRohtextZurueck() {
        var component = MiniMessageTexte.alsComponent("<red>offener Tag <");
        assertDoesNotThrow(() -> PlainTextComponentSerializer.plainText().serialize(component));
    }
}
