package com.jobscheduler.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;

public final class DateUtil {
    public static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private DateUtil() {
    }

    public static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid date: " + value);
        }
    }

    public static LocalTime parseTime(String value) {
        String trimmed = value.trim();
        try {
            if (trimmed.length() <= 5) {
                return LocalTime.parse(trimmed, TIME);
            }
            return LocalTime.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid time: " + value);
        }
    }

    public static String formatDate(LocalDate date) {
        return date.format(DATE);
    }

    public static String formatTime(LocalTime time) {
        return time.format(TIME);
    }

    public static LocalDate mondayOfWeek(LocalDate anyDayInWeek) {
        return anyDayInWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public static double hoursBetween(LocalTime start, LocalTime end) {
        double startMinutes = start.getHour() * 60.0 + start.getMinute();
        double endMinutes = end.getHour() * 60.0 + end.getMinute();
        if (endMinutes <= startMinutes) {
            endMinutes += 24 * 60;
        }
        return (endMinutes - startMinutes) / 60.0;
    }

    public static boolean timesOverlap(LocalTime aStart, LocalTime aEnd, LocalTime bStart, LocalTime bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }
}
