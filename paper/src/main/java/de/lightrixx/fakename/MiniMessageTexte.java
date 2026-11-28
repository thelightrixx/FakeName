package de.lightrixx.fakename;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MiniMessageTexte {

    private static final Logger LOG = LoggerFactory.getLogger(MiniMessageTexte.class);
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final Pattern PLATZHALTER = Pattern.compile("%([A-Za-z0-9_-]+)%");

    private MiniMessageTexte() {
    }

    public static MiniMessage miniMessage() {
        return MINI_MESSAGE;
    }

    public static String ersetzen(String vorlage, Map<String, String> platzhalter) {
        return ersetzen(vorlage, platzhalter, Set.of());
    }

    public static String ersetzen(String vorlage, Map<String, String> platzhalter,
                                  Set<String> rohSchluessel) {
        if (vorlage == null || vorlage.isEmpty()) {
            return "";
        }
        if (platzhalter == null || platzhalter.isEmpty()) {
            return vorlage;
        }
        Set<String> roh = rohSchluessel == null ? Set.of() : rohSchluessel;
        Matcher matcher = PLATZHALTER.matcher(vorlage);
        StringBuilder ergebnis = new StringBuilder();
        while (matcher.find()) {
            String schluessel = matcher.group(1);
            String wert = platzhalter.get(schluessel);
            if (wert == null) {
                matcher.appendReplacement(ergebnis, Matcher.quoteReplacement(matcher.group()));
            } else if (roh.contains(schluessel)) {
                matcher.appendReplacement(ergebnis, Matcher.quoteReplacement(wert));
            } else {
                String sichererWert = MINI_MESSAGE.escapeTags(wert);
                matcher.appendReplacement(ergebnis, Matcher.quoteReplacement(sichererWert));
            }
        }
        matcher.appendTail(ergebnis);
        return ergebnis.toString();
    }

    public static Component alsComponent(String miniMessageText) {
        if (miniMessageText == null || miniMessageText.isBlank()) {
            return Component.empty();
        }
        try {
            return MINI_MESSAGE.deserialize(miniMessageText);
        } catch (Exception e) {
            LOG.debug("MiniMessage-Text konnte nicht geparst werden, nutze Rohtext.", e);
            return Component.text(miniMessageText);
        }
    }

    public static Component mitPrefix(String prefix, String nachricht,
                                      Map<String, String> platzhalter, Set<String> rohSchluessel) {
        return alsComponent(prefix).appendSpace().append(alsComponent(ersetzen(nachricht, platzhalter, rohSchluessel)));
    }
}
