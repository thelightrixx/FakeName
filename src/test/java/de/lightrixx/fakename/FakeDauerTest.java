package de.lightrixx.fakename;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FakeDauerTest {
    @Test void dauerUndPermanenteNamen() {
        assertEquals(5_401_000, FakeDauer.ende("1h30m", 1000));
        assertEquals(0, FakeDauer.ende("PERM", 1000));
    }
    @Test void ungueltigeEingabenUndUeberlaeufe() {
        for (String value : new String[]{"", "0s", "-1h", "1x", "2hText", "999999999999999999999999d"}) assertThrows(IllegalArgumentException.class, () -> FakeDauer.ende(value, 1000), value);
        assertThrows(IllegalArgumentException.class, () -> FakeDauer.ende("1s", Long.MAX_VALUE));
    }
}
