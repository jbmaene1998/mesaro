package com.mesaro.email.layout;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Copy and date formatting for guest reservation emails.
 *
 * <p>The restaurant locale selects French, Dutch, Spanish, or English. Any other
 * value, including a blank locale, uses English. Regional tags such as {@code fr-BE}
 * or {@code en-GB} keep that language and use the region's date order. Clock times
 * are always 24-hour ({@code HH:mm}), including English.
 *
 * <p>Bundles are UTF-8 properties so accents are stored as characters, not escapes.
 */
public final class GuestEmailMessages {

    private static final DateTimeFormatter TIME_24H =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    private enum Language {
        EN, FR, NL, ES
    }

    private record Resolved(Language language, String region) {
    }

    private static final Map<Language, Properties> BUNDLES = loadBundles();

    private GuestEmailMessages() {
    }

    public static String languageTag(String restaurantLocale) {
        return resolve(restaurantLocale).language().name().toLowerCase(Locale.ROOT);
    }

    /**
     * Language tag for the HTML document. Keeps a supported region ({@code en-GB}, {@code fr-BE})
     * so the message language matches the date style. Unsupported locales are {@code en}.
     */
    public static String htmlLanguage(String restaurantLocale) {
        Resolved resolved = resolve(restaurantLocale);
        String language = resolved.language().name().toLowerCase(Locale.ROOT);
        if (resolved.region().isEmpty()) {
            return language;
        }
        return language + "-" + resolved.region();
    }

    public static String text(String restaurantLocale, String key) {
        String value = bundle(restaurantLocale).getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing guest email copy '" + key + "' for " + languageTag(restaurantLocale));
        }
        return value;
    }

    public static String format(String restaurantLocale, String key, Object... args) {
        return text(restaurantLocale, key).formatted(args);
    }

    public static String partySize(String restaurantLocale, int count) {
        if (count == 1) {
            return text(restaurantLocale, "party.one");
        }
        return format(restaurantLocale, "party.many", count);
    }

    /**
     * Natural phrase for a known cancellation actor. Unknown codes are shown unchanged.
     */
    public static String cancelledBy(String restaurantLocale, String cancelledBy) {
        if (cancelledBy == null || cancelledBy.isBlank()) {
            return "";
        }
        String key = switch (cancelledBy.trim().toUpperCase(Locale.ROOT)) {
            case "GUEST" -> "cancelled.by.guest";
            case "ADMIN" -> "cancelled.by.restaurant";
            case "RESTAURANT_CLOSURE" -> "cancelled.by.closure";
            default -> null;
        };
        if (key == null) {
            return cancelledBy.trim();
        }
        return text(restaurantLocale, key);
    }

    public static String formatDate(Instant instant, ZoneId zone, String restaurantLocale) {
        Resolved resolved = resolve(restaurantLocale);
        String tag = resolved.region().isEmpty()
                ? resolved.language().name().toLowerCase(Locale.ROOT)
                : resolved.language().name().toLowerCase(Locale.ROOT) + "-" + resolved.region();
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
                .withLocale(Locale.forLanguageTag(tag))
                .format(instant.atZone(zone));
    }

    public static String formatTime(Instant instant, ZoneId zone) {
        return instant.atZone(zone).format(TIME_24H);
    }

    public static String formatDateAtTime(String restaurantLocale, String date, String time) {
        return format(restaurantLocale, "reminder.dateTime", date, time);
    }

    static Set<String> bundleKeys(String restaurantLocale) {
        return Set.copyOf(bundle(restaurantLocale).stringPropertyNames());
    }

    private static Properties bundle(String restaurantLocale) {
        return BUNDLES.get(resolve(restaurantLocale).language());
    }

    private static Resolved resolve(String restaurantLocale) {
        if (restaurantLocale == null || restaurantLocale.isBlank()) {
            return new Resolved(Language.EN, "");
        }
        Locale locale = Locale.forLanguageTag(restaurantLocale.trim().replace('_', '-'));
        Language language = switch (locale.getLanguage().toLowerCase(Locale.ROOT)) {
            case "fr" -> Language.FR;
            case "nl" -> Language.NL;
            case "es" -> Language.ES;
            case "en" -> Language.EN;
            default -> null;
        };
        if (language == null) {
            return new Resolved(Language.EN, "");
        }
        return new Resolved(language, locale.getCountry().toUpperCase(Locale.ROOT));
    }

    private static Map<Language, Properties> loadBundles() {
        Map<Language, Properties> bundles = new EnumMap<>(Language.class);
        bundles.put(Language.EN, load("en"));
        bundles.put(Language.FR, load("fr"));
        bundles.put(Language.NL, load("nl"));
        bundles.put(Language.ES, load("es"));
        return Map.copyOf(bundles);
    }

    private static Properties load(String language) {
        String path = "/email/guest_" + language + ".properties";
        try (InputStream in = GuestEmailMessages.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing guest email bundle " + path);
            }
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return properties;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load guest email bundle " + path, ex);
        }
    }
}
