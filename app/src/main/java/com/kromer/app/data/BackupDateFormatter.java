package com.kromer.app.data;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class BackupDateFormatter {
    private static final ZoneId SALVADOR = ZoneId.of("America/El_Salvador");
    private static final String[] MONTHS = {
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    };

    private BackupDateFormatter() {}

    public static String format(String createdAt) {
        ZonedDateTime local = OffsetDateTime.parse(createdAt, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            .atZoneSameInstant(SALVADOR);
        int hour = local.getHour() % 12;
        return String.format(Locale.US, "%d %s %d - %d:%02d %s",
            local.getDayOfMonth(), MONTHS[local.getMonthValue() - 1], local.getYear(),
            hour == 0 ? 12 : hour, local.getMinute(), local.getHour() < 12 ? "AM" : "PM");
    }
}
