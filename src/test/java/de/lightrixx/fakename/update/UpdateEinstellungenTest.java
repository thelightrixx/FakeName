package de.lightrixx.fakename.update;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class UpdateEinstellungenTest {
    private String vorgabe() throws Exception {
        try (var resource = getClass().getResourceAsStream("/config/updates.yml")) { return new String(resource.readAllBytes(), StandardCharsets.UTF_8); }
    }
    @Test void behaeltEigeneWerteUndErgaenztFehlendeVorgabenImSpeicher() throws Exception {
        var config = UpdateEinstellungen.lesen("aktiviert: false\nintervall-minuten: 15\nnachrichten:\n  hilfe: '<gray>Eigene Hilfe</gray>'\n", vorgabe());
        assertFalse(config.aktiviert()); assertEquals(15, config.intervallMinuten());
        assertEquals("<gray>Eigene Hilfe</gray>", config.nachrichten().get("hilfe"));
        assertNotNull(config.nachrichten().get("status"));
    }
    @Test void lehntFalscheTypenDoppelteSchluesselUndUngueltigeNachrichtenAb() throws Exception {
        String standard = vorgabe();
        for (String inhalt : new String[]{"", "[]", "aktiviert: vielleicht", "aktiviert: true\naktiviert: false", "intervall-minuten: 0", "intervall-minuten: 10081", "intervall-minuten: 1.5", "nachrichten: []", "nachrichten:\n  hilfe: 4", "nachrichten:\n  hilfe: '<red>offen'"}) {
            assertThrows(RuntimeException.class, () -> UpdateEinstellungen.lesen(inhalt, standard), inhalt);
        }
    }
}
