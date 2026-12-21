package com.yunshu.zhixue.modules.subject.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 学科与阶段管理出参（A-S01 / A-S02，04 §5.3） */
public final class SubjectResponses {

    private SubjectResponses() {
    }

    /** A-S01 统计卡 4 项（宽口径：只排除逻辑删除，不按 status 过滤） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatsResponse {
        /** 总学科数 */
        private int totalSubjectCount;
        /** 有阶段学科数（存在 ≥1 未删除阶段） */
        private int hasStageSubjectCount;
        /** 阶段总数（含禁用） */
        private int stageCount;
        /** 题目总数（含禁用/下架/草稿） */
        private int questionCount;
    }

    /** A-S02 学科卡片（按 sortOrder asc、id asc） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubjectCard {
        private Long id;
        private String name;
        private String icon;
        private String description;
        private String themeColor;
        private Integer sortOrder;
        /** 关联课程数（主学科 + course_subject 去重，其他学科不计入） */
        private long courseCount;
        /** 学习路线数 */
        private long routeCount;
        /** 题目数（经该学科未删除阶段挂载） */
        private long questionCount;
        /** 全部未删除阶段（含禁用，按 sortOrder asc、id asc） */
        private List<StageItem> stages;
    }

    /** 阶段项（管理端返回全部未删除阶段，含禁用，以便重新启用） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StageItem {
        private Long id;
        private String name;
        /** 可空，前端兜底显示 */
        private String icon;
        private Integer sortOrder;
        /** 1 启用 / 0 禁用 */
        private Integer status;
        /** 该阶段下未删除题目数（宽口径） */
        private long questionCount;
    }
}
