package com.example.hesabak;

import android.app.AlertDialog;
import android.content.Context;
import android.icu.util.Calendar;
import android.icu.util.GregorianCalendar;
import android.icu.util.TimeZone;
import android.icu.util.ULocale;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.NumberPicker;

import java.util.Locale;
import java.util.function.Consumer;

/** Formats ISO dates from SQLite for display in the Dari interface. */
final class SolarDate {
    private static final String[] MONTHS = {
            "حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله",
            "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت"
    };
    private static final ULocale PERSIAN = new ULocale("fa_AF@calendar=persian");
    private static final String DIGITS = "۰۱۲۳۴۵۶۷۸۹";

    private SolarDate() {}

    static String format(String isoDate) {
        if (isoDate == null || !isoDate.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            return isoDate;
        }
        Calendar solar;
        try {
            solar = fromIso(isoDate);
        } catch (IllegalArgumentException invalidDate) {
            return isoDate;
        }
        return dariDigits(solar.get(Calendar.DAY_OF_MONTH)) + " "
                + MONTHS[solar.get(Calendar.MONTH)] + " " + dariDigits(solar.get(Calendar.YEAR));
    }

    static Calendar today() {
        Calendar today = Calendar.getInstance(TimeZone.getDefault(), PERSIAN);
        return fromIso(toIso(today));
    }

    static Calendar fromIso(String isoDate) {
        TimeZone zone = TimeZone.getTimeZone("UTC");
        Calendar gregorian = new GregorianCalendar(zone, ULocale.ROOT);
        gregorian.clear();
        gregorian.setLenient(false);
        gregorian.set(Integer.parseInt(isoDate.substring(0, 4)),
                Integer.parseInt(isoDate.substring(5, 7)) - 1,
                Integer.parseInt(isoDate.substring(8, 10)));

        Calendar solar = Calendar.getInstance(zone, PERSIAN);
        solar.setTimeInMillis(gregorian.getTimeInMillis());
        return solar;
    }

    static String toIso(Calendar date) {
        Calendar gregorian = new GregorianCalendar(date.getTimeZone(), ULocale.ROOT);
        gregorian.setTimeInMillis(date.getTimeInMillis());
        return String.format(Locale.US, "%04d-%02d-%02d", gregorian.get(Calendar.YEAR),
                gregorian.get(Calendar.MONTH) + 1, gregorian.get(Calendar.DAY_OF_MONTH));
    }

    static void pick(Context context, String currentDate, Consumer<String> onSelect) {
        Calendar selected = fromIso(currentDate);
        int selectedYear = selected.get(Calendar.YEAR);

        LinearLayout fields = new LinearLayout(context);
        fields.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        fields.setOrientation(LinearLayout.HORIZONTAL);
        fields.setBaselineAligned(false);

        NumberPicker day = addPicker(context, fields, "روز", 1,
                selected.getActualMaximum(Calendar.DAY_OF_MONTH));
        day.setValue(selected.get(Calendar.DAY_OF_MONTH));
        NumberPicker month = addPicker(context, fields, "ماه", 0, MONTHS.length - 1);
        month.setDisplayedValues(MONTHS);
        month.setValue(selected.get(Calendar.MONTH));
        NumberPicker year = addPicker(context, fields, "سال",
                Math.min(1200, selectedYear), Math.max(1600, selectedYear));
        year.setValue(selectedYear);

        NumberPicker.OnValueChangeListener updateDays = (picker, oldValue, newValue) -> {
            selected.set(Calendar.DAY_OF_MONTH, 1);
            selected.set(Calendar.YEAR, year.getValue());
            selected.set(Calendar.MONTH, month.getValue());
            day.setMaxValue(selected.getActualMaximum(Calendar.DAY_OF_MONTH));
        };
        year.setOnValueChangedListener(updateDays);
        month.setOnValueChangedListener(updateDays);

        new AlertDialog.Builder(context)
                .setTitle("انتخاب تاریخ هجری شمسی")
                .setView(fields)
                .setNegativeButton("لغو", null)
                .setPositiveButton("انتخاب", (dialog, which) -> {
                    selected.set(Calendar.DAY_OF_MONTH, 1);
                    selected.set(Calendar.YEAR, year.getValue());
                    selected.set(Calendar.MONTH, month.getValue());
                    selected.set(Calendar.DAY_OF_MONTH, day.getValue());
                    onSelect.accept(toIso(selected));
                })
                .show();
    }

    private static NumberPicker addPicker(Context context, LinearLayout fields,
                                          String label, int min, int max) {
        NumberPicker picker = new NumberPicker(context);
        picker.setMinValue(min);
        picker.setMaxValue(max);
        picker.setFormatter(SolarDate::dariDigits);
        picker.setWrapSelectorWheel(false);
        picker.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        picker.setContentDescription(label);
        fields.addView(picker, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return picker;
    }

    private static String dariDigits(int number) {
        StringBuilder result = new StringBuilder();
        for (char digit : Integer.toString(number).toCharArray()) {
            result.append(digit == '-' ? digit : DIGITS.charAt(digit - '0'));
        }
        return result.toString();
    }
}
