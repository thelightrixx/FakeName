package de.lightrixx.fakename;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class FakeNameValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"Steve", "Steve123", "_AbC_", "123", "Abcdefghijklmnop"})
    void gueltigeNamenBestehen(String name) {
        assertTrue(FakeNameValidator.pruefen(name, 3, 16).isEmpty(),
                "Name sollte gueltig sein: " + name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "mit leer", "mit-bindestrich", "mit.punkt", "Stern*mitte",
            "<red>", "NameMitUmlaut\u00e4", "Emoji\uD83D\uDE00", "Farben\u00a7c"})
    void ungueltigeNamenScheitern(String name) {
        assertTrue(FakeNameValidator.pruefen(name, 3, 16).isPresent(),
                "Name sollte ungueltig sein: " + name);
    }

    @Test
    void zuKurzerNameMeldetZuKurz() {
        assertEquals(FakeNameValidator.Fehler.ZU_KURZ,
                FakeNameValidator.pruefen("ab", 3, 16).orElseThrow());
    }

    @Test
    void zuLangerNameMeldetZuLang() {
        assertEquals(FakeNameValidator.Fehler.ZU_LANG,
                FakeNameValidator.pruefen("Abcdefghijklmnopq", 3, 16).orElseThrow());
    }

    @Test
    void leereEingabeMeldetLeer() {
        assertEquals(FakeNameValidator.Fehler.LEER,
                FakeNameValidator.pruefen("", 3, 16).orElseThrow());
        assertEquals(FakeNameValidator.Fehler.LEER,
                FakeNameValidator.pruefen(null, 3, 16).orElseThrow());
    }

    @Test
    void bereinigenEntferntSternPrefix() {
        assertEquals("Steve", FakeNameValidator.bereinigen("*Steve"));
        assertEquals("Steve", FakeNameValidator.bereinigen("**Steve"));
        assertEquals("Steve", FakeNameValidator.bereinigen("  *Steve  "));
        assertEquals("", FakeNameValidator.bereinigen("*"));
        assertEquals("", FakeNameValidator.bereinigen(null));
    }

    @Test
    void bereinigterSternNameBestehtPruefung() {
        String bereinigt = FakeNameValidator.bereinigen("*Steve");
        assertTrue(FakeNameValidator.pruefen(bereinigt, 3, 16).isEmpty());
    }
}
