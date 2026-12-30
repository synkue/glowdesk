package com.glowdesk.common.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class TimeUtils {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter COMPACT_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private TimeUtils() {
    }

    public static OffsetDateTime now() {
        return OffsetDateTime.now(ZONE);
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    public static OffsetDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay(ZONE).toOffsetDateTime();
    }

    public static OffsetDateTime endOfDay(LocalDate date) {
        return date.plusDays(1).atStartOfDay(ZONE).toOffsetDateTime();
    }

    public static OffsetDateTime startOfMonth(YearMonth month) {
        return month.atDay(1).atStartOfDay(ZONE).toOffsetDateTime();
    }

    public static OffsetDateTime endOfMonth(YearMonth month) {
        return month.plusMonths(1).atDay(1).atStartOfDay(ZONE).toOffsetDateTime();
    }

    public static OffsetDateTime toOffset(LocalDateTime localDateTime) {
        return localDateTime.atZone(ZONE).toOffsetDateTime();
    }

    public static OffsetDateTime fromDate(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ZONE).toOffsetDateTime();
    }

    public static String compact(OffsetDateTime time) {
        return time.atZoneSameInstant(ZONE).format(COMPACT_FMT);
    }

    public static String format(OffsetDateTime time) {
        return time == null ? null : time.atZoneSameInstant(ZONE).format(DATETIME_FMT);
    }
}
