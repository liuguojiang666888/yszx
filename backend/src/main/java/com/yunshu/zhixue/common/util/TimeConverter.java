package com.yunshu.zhixue.common.util;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * 时间约定（04 §2.11）：存储统一 UTC，接口进出按 Asia/Shanghai 展示。
 *
 * <p>实测（MySQL serverTimezone=UTC + MyBatis LocalDateTime 读写均按字面量原样）：
 * 写入须显式 {@link #nowUtc()}，读出须 {@link #toDisplay(LocalDateTime)} 转 +8。</p>
 */
public final class TimeConverter {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");

    private TimeConverter() {
    }

    /** 当前 UTC墙钟时间（写库用） */
    public static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    /** UTC 存储值 → 北京展示值；null 安全 */
    public static LocalDateTime toDisplay(LocalDateTime utc) {
        if (utc == null) {
            return null;
        }
        return utc.atZone(ZoneOffset.UTC).withZoneSameInstant(DISPLAY_ZONE).toLocalDateTime();
    }

    /** 北京日界（yyyy-MM-dd 的 00:00）→ UTC 存储值，用于查询下界 */
    public static LocalDateTime displayDayStartToUtc(LocalDateTime displayDayStart) {
        if (displayDayStart == null) {
            return null;
        }
        return displayDayStart.atZone(DISPLAY_ZONE).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }
}
