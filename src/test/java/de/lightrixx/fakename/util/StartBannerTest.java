package de.lightrixx.fakename.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StartBannerTest {

    @Test
    void enthaeltVersionPlattformUndAutor() {
        List<String> zeilen = StartBanner.zeilen("1.0.0", "Paper");
        assertEquals(6, zeilen.size());
        String gesamt = String.join("\n", zeilen);
        assertTrue(gesamt.contains("FakeName v1.0.0"));
        assertTrue(gesamt.contains("by lightrixx"));
        assertTrue(gesamt.contains("Running on Paper"));
        assertTrue(zeilen.get(zeilen.size() - 1).isEmpty());
        for (String zeile : zeilen) {
            if (zeile.isEmpty()) {
                continue;
            }
            assertTrue(zeile.endsWith("[0m"));
            assertFalse(zeile.contains("null"));
        }
    }

    @Test
    void nullEingabenFallenAufUnbekanntZurueck() {
        List<String> zeilen = StartBanner.zeilen(null, "  ");
        assertEquals(6, zeilen.size());
        String gesamt = String.join("\n", zeilen);
        assertTrue(gesamt.contains("unbekannt"));
        assertFalse(gesamt.contains("null"));
    }
}
