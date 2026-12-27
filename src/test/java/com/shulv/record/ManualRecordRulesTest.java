package com.shulv.record;

import com.shulv.common.ApiException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ManualRecordRulesTest {

    @Test
    void parsesMinutePrecision() {
        LocalDateTime parsed = ManualRecordRules.parse("2026-12-27T08:15", "请填写开始时间");
        assertEquals(LocalDateTime.of(2026, 12, 27, 8, 15), parsed);
    }

    @Test
    void rejectsEndBeforeStart() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 27, 8, 20);
        LocalDateTime end = LocalDateTime.of(2026, 12, 27, 8, 10);
        ApiException error = assertThrows(ApiException.class,
                () -> ManualRecordRules.validate(start, end, start.plusHours(1)));
        assertEquals("结束时间需要晚于开始时间", error.getMessage());
    }

    @Test
    void rejectsFutureAndOverlongSessions() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 27, 8, 0);
        LocalDateTime now = LocalDateTime.of(2026, 12, 27, 8, 30);
        ApiException future = assertThrows(ApiException.class,
                () -> ManualRecordRules.validate(start, now.plusMinutes(1), now));
        assertEquals("不能记录未来的时间", future.getMessage());
        ApiException overlong = assertThrows(ApiException.class,
                () -> ManualRecordRules.validate(start, start.plusMinutes(61), start.plusHours(2)));
        assertEquals("一次排便最长 60 分钟", overlong.getMessage());
    }
}
