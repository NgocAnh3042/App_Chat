package com.example.social_network_application.Client.UI;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.List;

/**
 * Định dạng mốc thời gian hiển thị trên bài viết và bình luận.
 */
public final class TimeFormatter {

    private static final DateTimeFormatter DISPLAY_FMT = DateTimeFormatter.ofPattern("HH:mm • dd/MM/yyyy");
    private static final List<DateTimeFormatter> PARSE_FORMATS = List.of(
            new DateTimeFormatterBuilder()
                    .appendPattern("yyyy-MM-dd HH:mm:ss")
                    .optionalStart()
                    .appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true)
                    .optionalEnd()
                    .toFormatter(),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")
    );

    private TimeFormatter() {
    }

    public static String formatTimestamp(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String trimmed = raw.trim();
        for (DateTimeFormatter fmt : PARSE_FORMATS) {
            try {
                LocalDateTime dt = LocalDateTime.parse(trimmed, fmt);
                return dt.format(DISPLAY_FMT);
            } catch (Exception ignored) {
            }
        }
        return trimmed;
    }
}
