package de.lightrixx.fakename.paket;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NametagPaketUmschreibungTest {

    private record TestEintrag(UUID uuid, String name) {
    }

    private static final NametagPaketUmschreibung.ProfilUmschreiber<TestEintrag> UMSCHREIBER =
            new NametagPaketUmschreibung.ProfilUmschreiber<>() {
                @Override
                public UUID uuid(TestEintrag eintrag) {
                    return eintrag == null ? null : eintrag.uuid();
                }

                @Override
                public TestEintrag mitFakeNamen(TestEintrag eintrag, String fakeAnzeige) {
                    return new TestEintrag(eintrag.uuid(), fakeAnzeige);
                }
            };

    @Test
    void profileUmSchreibtNurGefakteSpieler() {
        var gefakt = UUID.randomUUID();
        var normal = UUID.randomUUID();
        var normalEintrag = new TestEintrag(normal, "Steve");
        var original = List.of(new TestEintrag(gefakt, "Alex"), normalEintrag);
        var neu = NametagPaketUmschreibung.schreibeProfileUm(original,
                uuid -> uuid.equals(gefakt) ? "*Held" : null, UMSCHREIBER);
        assertNotSame(original, neu);
        assertSame(normalEintrag, neu.get(1));
        assertEquals(new TestEintrag(gefakt, "*Held"), neu.get(0));
        assertEquals(new TestEintrag(gefakt, "Alex"), original.get(0));
    }

    @Test
    void profileUmLaesstListeUnveraendertWennNiemandGefaktIst() {
        var original = List.of(new TestEintrag(UUID.randomUUID(), "Alex"));
        assertSame(original, NametagPaketUmschreibung.schreibeProfileUm(original, uuid -> null, UMSCHREIBER));
        assertSame(original, NametagPaketUmschreibung.schreibeProfileUm(original, uuid -> "  ", UMSCHREIBER));
    }

    @Test
    void profileUmToleriertFehlerhafteEintraege() {
        var heile = new TestEintrag(UUID.randomUUID(), "Steve");
        NametagPaketUmschreibung.ProfilUmschreiber<TestEintrag> fehlerhaft =
                new NametagPaketUmschreibung.ProfilUmschreiber<>() {
                    @Override
                    public UUID uuid(TestEintrag eintrag) {
                        throw new IllegalStateException("kaputt");
                    }

                    @Override
                    public TestEintrag mitFakeNamen(TestEintrag eintrag, String fakeAnzeige) {
                        throw new IllegalStateException("kaputt");
                    }
                };
        var original = new ArrayList<TestEintrag>();
        original.add(null);
        original.add(heile);
        var neu = NametagPaketUmschreibung.schreibeProfileUm(original, uuid -> "*Held", fehlerhaft);
        assertSame(original, neu);
    }

    @Test
    void mitgliederUmErsetztEchteNamen() {
        var ziel = new ArrayList<>(List.of("Alex", "Steve", "Team"));
        boolean geaendert = NametagPaketUmschreibung.schreibeMitgliederUm(ziel, Map.of("Alex", "*Held"));
        assertTrue(geaendert);
        assertEquals(List.of("*Held", "Steve", "Team"), ziel);
    }

    @Test
    void mitgliederUmMeldetUnveraendert() {
        var ziel = new ArrayList<>(List.of("Steve", "Team"));
        assertFalse(NametagPaketUmschreibung.schreibeMitgliederUm(ziel, Map.of("Alex", "*Held")));
        assertFalse(NametagPaketUmschreibung.schreibeMitgliederUm(ziel, Map.of()));
        assertEquals(List.of("Steve", "Team"), ziel);
    }

    @Test
    void enthaeltEchteNamenErkenntTreffer() {
        assertTrue(NametagPaketUmschreibung.enthaeltEchteNamen(
                List.of("Steve", "Alex"), Map.of("Alex", "*Held")));
        assertFalse(NametagPaketUmschreibung.enthaeltEchteNamen(
                List.of("Steve"), Map.of("Alex", "*Held")));
        assertFalse(NametagPaketUmschreibung.enthaeltEchteNamen(List.of(), Map.of("Alex", "*Held")));
        assertFalse(NametagPaketUmschreibung.enthaeltEchteNamen(null, Map.of("Alex", "*Held")));
    }
}
