package com.yunshu.zhixue.modules.subject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 学科与阶段管理入参（A-S03 ~ A-S10，04 §5.3） */
public final class SubjectRequests {

    private SubjectRequests() {
    }

    /** A-S03 新增学科（sortOrder 服务端自动取全局最大 +1，排末尾） */
    @Data
    public static class SubjectCreateRequest {
        @NotBlank(message = "学科名称不能为空")
        @Size(max = 50, message = "学科名称长度不能超过 50 位")
        private String name;

        @NotBlank(message = "学科图标不能为空")
        @Size(max = 50, message = "学科图标长度不能超过 50 位")
        private String icon;

        @NotBlank(message = "学科描述不能为空")
        @Size(max = 255, message = "学科描述长度不能超过 255 位")
        private String description;

        /** 预置色板取值，格式 #RRGGBB */
        @NotBlank(message = "主题色不能为空")
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "主题色格式不正确")
        private String themeColor;
    }

    /** A-S04 编辑学科（不含 sortOrder，排序仅经 A-S05 调整） */
    @Data
    public static class SubjectUpdateRequest {
        @NotBlank(message = "学科名称不能为空")
        @Size(max = 50, message = "学科名称长度不能超过 50 位")
        private String name;

        @NotBlank(message = "学科图标不能为空")
        @Size(max = 50, message = "学科图标长度不能超过 50 位")
        private String icon;

        @NotBlank(message = "学科描述不能为空")
        @Size(max = 255, message = "学科描述长度不能超过 255 位")
        private String description;

        @NotBlank(message = "主题色不能为空")
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "主题色格式不正确")
        private String themeColor;
    }

    /** A-S05 学科上移/下移（逐次移动一格，首/末位为空操作） */
    @Data
    public static class SubjectSortRequest {
        @NotNull(message = "学科不能为空")
        private Long id;

        @NotBlank(message = "移动方向不能为空")
        @Pattern(regexp = "up|down", message = "移动方向仅支持 up/down")
        private String move;
    }

    /** A-S07 新增阶段（sortOrder 服务端自动取该学科内最大 +1） */
    @Data
    public static class StageCreateRequest {
        @NotBlank(message = "阶段名称不能为空")
        @Size(max = 50, message = "阶段名称长度不能超过 50 位")
        private String name;

        /** 可空，留空由前端兜底显示 */
        @Size(max = 50, message = "阶段图标长度不能超过 50 位")
        private String icon;
    }

    /** A-S08 编辑阶段（PUT 全量替换语义；icon 空即清空） */
    @Data
    public static class StageUpdateRequest {
        @NotBlank(message = "阶段名称不能为空")
        @Size(max = 50, message = "阶段名称长度不能超过 50 位")
        private String name;

        @Size(max = 50, message = "阶段图标长度不能超过 50 位")
        private String icon;
    }

    /** A-S09 阶段上移/下移（语义同 A-S05，序列限同学科） */
    @Data
    public static class StageSortRequest {
        @NotNull(message = "阶段不能为空")
        private Long id;

        @NotBlank(message = "移动方向不能为空")
        @Pattern(regexp = "up|down", message = "移动方向仅支持 up/down")
        private String move;
    }

    /** A-S10 阶段启用/停用（1 启用 / 0 禁用） */
    @Data
    public static class StageStatusRequest {
        @NotNull(message = "状态不能为空")
        private Integer status;
    }
}
