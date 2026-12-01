package de.lightrixx.fakename;

import java.util.Optional;
import java.util.regex.Pattern;

public final class FakeNameValidator {

    public static final int STANDARD_MIN = 3;
    public static final int STANDARD_MAX = 16;

    private static final Pattern ZEICHEN = Pattern.compile("[A-Za-z0-9_]+");

    public enum Fehler {
        LEER,
        ZU_KURZ,
        ZU_LANG,
        ZEICHEN
    }

    private FakeNameValidator() {
    }

    public static String bereinigen(String eingabe) {
        if (eingabe == null) {
            return "";
        }
        String rest = eingabe.trim();
        while (rest.startsWith("*") && rest.length() > 1) {
            rest = rest.substring(1).trim();
        }
        if (rest.equals("*")) {
            return "";
        }
        return rest;
    }

    public static Optional<Fehler> pruefen(String bereinigt, int minLaenge, int maxLaenge) {
        if (bereinigt == null || bereinigt.isBlank()) {
            return Optional.of(Fehler.LEER);
        }
        if (bereinigt.length() < Math.max(1, minLaenge)) {
            return Optional.of(Fehler.ZU_KURZ);
        }
        if (bereinigt.length() > Math.max(1, maxLaenge)) {
            return Optional.of(Fehler.ZU_LANG);
        }
        if (!ZEICHEN.matcher(bereinigt).matches()) {
            return Optional.of(Fehler.ZEICHEN);
        }
        return Optional.empty();
    }
}
