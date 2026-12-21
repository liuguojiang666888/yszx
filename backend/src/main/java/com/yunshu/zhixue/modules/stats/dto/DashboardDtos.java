package com.yunshu.zhixue.modules.stats.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 数据看板出参（A-D01 ~ A-D04，04 §5.2） */
public final class DashboardDtos {

    private DashboardDtos() {
    }

    /** A-D01 统计卡：4 项固定指标 + 趋势（原型口径：新增/较昨日/今日） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatItem {
        /** subject / question / student / interview */
        private String key;
        private String label;
        private Long value;
        /** 趋势文案：如 '1 新增'、'12.5% 较昨日'、'89 今日' */
        private String trendText;
        /** up / down / flat（前端据此着色与箭头） */
        private String trendDirection;
    }

    /** A-D01 概览响应（Redis 热点缓存 5min） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OverviewResponse {
        private List<StatItem> stats;
    }

    /** A-D02 增长曲线点：北京日期 + 截至当日累计注册总数 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GrowthPoint {
        /** yyyy-MM-dd（北京日期） */
        private String date;
        private Long count;
    }

    /** A-D03 学科题目分布项（含 0 值学科，前端过滤） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DistributionItem {
        private Long subjectId;
        private String subjectName;
        private Long count;
    }
}
