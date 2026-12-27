package com.shulv.record;

import com.shulv.common.ApiException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class ManualRecordRules {

    private static final DateTimeFormatter WITH_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter WITHOUT_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private ManualRecordRules() {
    }

    public static LocalDateTime parse(String value, String emptyMessage) {
        if (value == null || value.trim().isEmpty()) {
            throw new ApiException(400, emptyMessage);
        }
        LocalDateTime parsed = parseValue(value.trim());
        if (parsed == null) {
            throw new ApiException(400, "时间格式不正确");
        }
        return parsed;
    }

    public static void validate(LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        requireOrder(start, end);
        requireNotFuture(start, end, now);
        requireDuration(start, end);
    }

    private static LocalDateTime parseValue(String value) {
        LocalDateTime parsed = tryParse(value, WITH_SECONDS);
        if (parsed != null) {
            return parsed;
        }
        return tryParse(value, WITHOUT_SECONDS);
    }

    private static LocalDateTime tryParse(String value, DateTimeFormatter formatter) {
        try {
            return LocalDateTime.parse(value, formatter);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static void requireOrder(LocalDateTime start, LocalDateTime end) {
        if (!end.isAfter(start)) {
            throw new ApiException(400, "结束时间需要晚于开始时间");
        }
    }

    private static void requireNotFuture(LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        if (start.isAfter(now) || end.isAfter(now)) {
            throw new ApiException(400, "不能记录未来的时间");
        }
    }

    private static void requireDuration(LocalDateTime start, LocalDateTime end) {
        if (Duration.between(start, end).getSeconds() > SessionRules.AUTO_END_MINUTES * 60L) {
            throw new ApiException(400, "一次排便最长 60 分钟");
        }
    }
}
