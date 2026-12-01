package de.lightrixx.fakename;

import java.util.Locale;
import java.util.regex.Pattern;

public final class FakeDauer {
    private static final Pattern TEIL = Pattern.compile("(\\d+)([smhdw])");
    private FakeDauer() {}
    public static long ende(String input, long now) {
        if (input == null) throw new IllegalArgumentException("Eine Dauer wie 30m oder 2h angeben.");
        String value = input.toLowerCase(Locale.ROOT);
        if (value.equals("perm")) return 0;
        var matcher = TEIL.matcher(value);
        long seconds = 0;
        int position = 0;
        try {
            while (matcher.find()) {
                if (matcher.start() != position) throw new IllegalArgumentException("Ungültige Dauer.");
                long factor = switch (matcher.group(2)) { case "s" -> 1; case "m" -> 60; case "h" -> 3600; case "d" -> 86400; case "w" -> 604800; default -> throw new IllegalArgumentException("Ungültige Einheit."); };
                seconds = Math.addExact(seconds, Math.multiplyExact(Long.parseLong(matcher.group(1)), factor));
                position = matcher.end();
            }
            if (position != value.length() || seconds <= 0) throw new IllegalArgumentException("Die Dauer muss größer als null sein.");
            return Math.addExact(now, Math.multiplyExact(seconds, 1000));
        } catch (ArithmeticException failure) { throw new IllegalArgumentException("Diese Dauer ist zu groß.", failure); }
    }
}
