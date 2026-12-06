package com.nexora.app.core.time;

import android.content.Context;
import android.text.format.DateFormat;

import androidx.annotation.NonNull;

import com.nexora.app.R;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Locale-aware date and time labels for the UI. */
public final class DateFormats {

    private DateFormats() {
    }

    /** "Today", "Tomorrow", "Yesterday", otherwise e.g. "Mon, 16 Mar" (with the year when it differs). */
    @NonNull
    public static String dayLabel(@NonNull Context context, @NonNull LocalDate date, @NonNull LocalDate today) {
        if (date.equals(today)) return context.getString(R.string.date_today);
        if (date.equals(today.plusDays(1))) return context.getString(R.string.date_tomorrow);
        if (date.equals(today.minusDays(1))) return context.getString(R.string.date_yesterday);
        return fullDate(context, date, today);
    }

    /** Always a concrete date, e.g. "Mon, 16 Mar". */
    @NonNull
    public static String fullDate(@NonNull Context context, @NonNull LocalDate date, @NonNull LocalDate today) {
        Locale locale = Locale.getDefault();
        String pattern = date.getYear() == today.getYear() ? "EEE, d MMM" : "EEE, d MMM yyyy";
        return DateTimeFormatter.ofPattern(pattern, locale).format(date);
    }

    /** The long form of a date, e.g. "Sunday, 6 December 2026" (locale order and wording). */
    @NonNull
    public static String longDate(@NonNull LocalDate date) {
        return DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL)
                .withLocale(Locale.getDefault())
                .format(date);
    }

    /** Minutes since midnight as a clock time in the user's 12/24-hour preference. */
    @NonNull
    public static String time(@NonNull Context context, int minutesOfDay) {
        int hour = minutesOfDay / 60;
        int minute = minutesOfDay % 60;
        if (DateFormat.is24HourFormat(context)) {
            return String.format(Locale.getDefault(), "%02d:%02d", hour, minute);
        }
        int hour12 = hour % 12 == 0 ? 12 : hour % 12;
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, hour < 12 ? "AM" : "PM");
    }
}
