package com.yunshu.zhixue.modules.course.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 课程库出参（A-C01 ~ A-C07，04 §5.4） */
public final class CourseResponses {

    private CourseResponses() {
    }

    /** A-C01 统计卡 3 项 + 学科字典（页面只依赖自身 course:view，见 5.4 字典口径） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatsResponse {
        /** 课程总数（未删除） */
        private long totalCourseCount;
        /** 总时长（小时，分钟总数四舍五入） */
        private long totalDurationHours;
        /** 关联学科数（「其他学科」不计入） */
        private long relatedSubjectCount;
        /** 学科字典：按 sort_order 升序、仅未删除学科 */
        private List<DictItem> subjects;
    }

    /** 字典项（学科 id + 名称） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DictItem {
        private Long id;
        private String name;
    }

    /** A-C02 列表行 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CourseItem {
        private Long id;
        private String name;
        /** 主学科；null=其他学科（全局 non_null 序列化会省略，前端 ?? null 兜底） */
        private Long subjectId;
        /** 主学科名称（无主学科为 null） */
        private String subjectName;
        /** 额外关联学科（不含主学科） */
        private List<DictItem> extraSubjects;
        /** 来源：1 B站 / 2 其他（附录 C，前端映射文案） */
        private Integer source;
        private Integer durationMinutes;
        /** 可空 */
        private String bvid;
        private String coverUrl;
        private String link;
        /** 导入批次排序号；null=非导入批次 */
        private Integer sortOrder;
        /** 创建时间（北京展示时间） */
        private java.time.LocalDateTime createdAt;
    }

    /** A-C06 预览响应 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImportPreviewResponse {
        /** 有效数据行数（文件内 BV 重复已合并） */
        private int totalCount;
        /** 行状态=新增 的行数 */
        private int createCount;
        /** 行状态=覆盖更新 的行数 */
        private int updateCount;
        /** 含警告的行数（警告优先展示，行仍会入库） */
        private int warningCount;
        /** 行明细（最多 200 行，超出 rowsTruncated=true） */
        private List<PreviewRow> rows;
        private boolean rowsTruncated;
        /** 路线引用提示：被引用课程数（0=无引用，前端不提示） */
        private long routeReferencedCourseCount;
        /** 涉及路线数 */
        private long routeReferencedRouteCount;
        /** 预览 token（Redis，TTL 30min，键含管理员 id） */
        private String previewToken;
    }

    /** 预览行明细 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PreviewRow {
        /** Excel 物理行号（含表头，与 Excel 行号一致） */
        private int row;
        /** 行状态：create 新增 / update 覆盖更新 / warning 警告（警告优先） */
        private String status;
        private String name;
        private String bvid;
        private Integer durationMinutes;
        /** 警告原因（无警告为空数组） */
        private List<String> warnings;
    }

    /** A-C07 导入确认结果 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImportConfirmResponse {
        private int createCount;
        private int updateCount;
        private int totalCount;
    }
}
