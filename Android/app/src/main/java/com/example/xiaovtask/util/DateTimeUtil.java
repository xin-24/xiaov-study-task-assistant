package com.example.xiaovtask.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public final class DateTimeUtil {
    private static final String TIME_ZONE_SHANGHAI = "Asia/Shanghai";

    private DateTimeUtil() {
    }

    public static long createMillis(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone(TIME_ZONE_SHANGHAI), Locale.CHINA);
        calendar.set(Calendar.YEAR, year);
        calendar.set(Calendar.MONTH, month - 1);
        calendar.set(Calendar.DAY_OF_MONTH, day);
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    public static String formatDeadline(long deadlineMillis) {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA);
        formatter.setTimeZone(TimeZone.getTimeZone(TIME_ZONE_SHANGHAI));
        return formatter.format(deadlineMillis);
    }
}
