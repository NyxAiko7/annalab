package ru.annalab.server.util;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Human formatting for a Russian interface. No hand-written units in the screens. */
public final class Format {
    private static final Locale RU = new Locale("ru", "RU");
    private static final String NBSP = "\u00A0";
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("EEEE, d MMMM", RU);

    private Format() {
    }

    public static String bytes(long value) {
        if (value <= 0) return "0" + NBSP + "Б";
        double v = value;
        String[] units = {"Б", "КБ", "МБ", "ГБ", "ТБ"};
        int i = 0;
        while (v >= 1024 && i < units.length - 1) {
            v /= 1024;
            i++;
        }
        if (i <= 1) return Math.round(v) + NBSP + units[i];
        return trimOne(v) + NBSP + units[i];
    }

    public static String rate(long bytesPerSecond) {
        return bytes(bytesPerSecond) + "/с";
    }

    public static String percent(double value) {
        return Math.round(value) + NBSP + "%";
    }

    public static String load(double value) {
        return String.format(RU, "%.2f", value);
    }

    public static String oneDecimal(double value) {
        return String.format(RU, "%.1f", value);
    }

    public static String million(long value) {
        return NumberFormat.getIntegerInstance(RU).format(value);
    }

    private static String trimOne(double v) {
        String s = String.format(RU, "%.1f", v);
        if (s.endsWith(",0")) s = s.substring(0, s.length() - 2);
        return s;
    }

    public static String uptime(long seconds) {
        if (seconds <= 0) return "—";
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        if (days > 0) {
            return days + NBSP + "д" + (hours > 0 ? " " + hours + NBSP + "ч" : "");
        }
        if (hours > 0) return hours + NBSP + "ч " + minutes + NBSP + "мин";
        if (minutes > 0) return minutes + NBSP + "мин";
        return "меньше минуты";
    }

    public static String ago(long millis) {
        if (millis <= 0) return "только что";
        long diff = Math.max(0, System.currentTimeMillis() - millis);
        long min = diff / 60000;
        if (min < 1) return "только что";
        if (min < 60) return min + NBSP + "мин назад";
        long hours = min / 60;
        if (hours < 24) return hours + NBSP + "ч назад";
        long days = hours / 24;
        if (days == 1) return "вчера";
        if (days < 7) return days + NBSP + "дн назад";
        return date(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate());
    }

    public static String date(LocalDate date) {
        String s = DATE.format(date);
        if (s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static String today() {
        return date(LocalDate.now());
    }

    public static String greeting() {
        int hour = java.time.LocalTime.now().getHour();
        if (hour >= 5 && hour < 12) return "Доброе утро";
        if (hour >= 12 && hour < 18) return "Добрый день";
        if (hour >= 18 && hour < 23) return "Добрый вечер";
        return "Доброй ночи";
    }

    public static String plural(long n, String one, String few, String many) {
        long mod10 = n % 10;
        long mod100 = n % 100;
        if (mod10 == 1 && mod100 != 11) return one;
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return few;
        return many;
    }

    public static String percentOf(long used, long total) {
        if (total <= 0) return "—";
        return percent(used * 100.0 / total);
    }

    public static String usedOfTotal(long used, long total) {
        if (total <= 0) return bytes(used);
        return bytes(used) + " из " + bytes(total);
    }

    public static String shortDate(long millis) {
        if (millis <= 0) return "";
        LocalDate d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
        return d.format(DateTimeFormatter.ofPattern("d MMM", RU));
    }
}
