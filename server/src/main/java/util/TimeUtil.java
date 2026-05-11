package util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Helper xá»­ lÃ½ thá»i gian.
 * Há»— trá»£ cáº£:
 * - yyyy-MM-dd HH:mm
 * - yyyy-MM-dd HH:mm:ss
 * - ISO_LOCAL_DATE_TIME
 */
public class TimeUtil {
    private static final DateTimeFormatter FORMAT_MINUTE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter FORMAT_SECOND =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private TimeUtil() {
    }

    public static LocalDateTime parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Thá»i gian khÃ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng.");
        }

        String value = raw.trim();

        try {
            return LocalDateTime.parse(value, FORMAT_MINUTE);
        } catch (DateTimeParseException ignored) {
        }

        try {
            return LocalDateTime.parse(value, FORMAT_SECOND);
        } catch (DateTimeParseException ignored) {
        }

        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Sai Ä‘á»‹nh dáº¡ng thá»i gian. DÃ¹ng yyyy-MM-dd HH:mm hoáº·c yyyy-MM-dd HH:mm:ss."
            );
        }
    }

    public static String format(LocalDateTime time) {
        if (time == null) {
            return "";
        }

        return time.format(FORMAT_MINUTE);
    }
}
