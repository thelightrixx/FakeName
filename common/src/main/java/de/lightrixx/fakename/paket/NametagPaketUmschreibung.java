package de.lightrixx.fakename.paket;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

public final class NametagPaketUmschreibung {

    public interface ProfilUmschreiber<T> {
        UUID uuid(T eintrag);

        T mitFakeNamen(T eintrag, String fakeAnzeige);
    }

    private NametagPaketUmschreibung() {
    }

    public static <T> List<T> schreibeProfileUm(List<T> original, Function<UUID, String> fakeAnzeigeFuerUuid,
                                                ProfilUmschreiber<T> umschreiber) {
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(fakeAnzeigeFuerUuid, "fakeAnzeigeFuerUuid");
        Objects.requireNonNull(umschreiber, "umschreiber");
        boolean geaendert = false;
        var neu = new ArrayList<T>(original.size());
        for (T eintrag : original) {
            T ersatz = schreibeEintragUm(eintrag, fakeAnzeigeFuerUuid, umschreiber);
            neu.add(ersatz);
            if (ersatz != eintrag) {
                geaendert = true;
            }
        }
        return geaendert ? neu : original;
    }

    private static <T> T schreibeEintragUm(T eintrag, Function<UUID, String> fakeAnzeigeFuerUuid,
                                           ProfilUmschreiber<T> umschreiber) {
        if (eintrag == null) {
            return null;
        }
        try {
            UUID uuid = umschreiber.uuid(eintrag);
            String fake = uuid == null ? null : fakeAnzeigeFuerUuid.apply(uuid);
            if (fake == null || fake.isBlank()) {
                return eintrag;
            }
            return umschreiber.mitFakeNamen(eintrag, fake);
        } catch (Exception e) {
            return eintrag;
        }
    }

    public static boolean schreibeMitgliederUm(List<String> ziel, Map<String, String> echtZuFakeAnzeige) {
        Objects.requireNonNull(ziel, "ziel");
        Objects.requireNonNull(echtZuFakeAnzeige, "echtZuFakeAnzeige");
        if (echtZuFakeAnzeige.isEmpty()) {
            return false;
        }
        boolean geaendert = false;
        for (int i = 0; i < ziel.size(); i++) {
            String mitglied = ziel.get(i);
            if (mitglied == null) {
                continue;
            }
            String fake = echtZuFakeAnzeige.get(mitglied);
            if (fake != null && !fake.isBlank() && !fake.equals(mitglied)) {
                ziel.set(i, fake);
                geaendert = true;
            }
        }
        return geaendert;
    }

    public static boolean enthaeltEchteNamen(Collection<?> mitglieder, Map<String, String> echtZuFakeAnzeige) {
        if (mitglieder == null || mitglieder.isEmpty() || echtZuFakeAnzeige == null || echtZuFakeAnzeige.isEmpty()) {
            return false;
        }
        for (Object mitglied : mitglieder) {
            if (mitglied instanceof String name && echtZuFakeAnzeige.containsKey(name)) {
                return true;
            }
        }
        return false;
    }
}
