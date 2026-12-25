package com.yunshu.zhixue.modules.course.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 课程库入参（A-C03 / A-C04 / A-C07，04 §5.4） */
public final class CourseRequests {

    private CourseRequests() {
    }

    /** A-C03 新增课程（主学科可空=其他学科；source 缺省 1 B站） */
    @Data
    public static class CourseCreateRequest {
        @NotBlank(message = "课程名称不能为空")
        @Size(max = 100, message = "课程名称长度不能超过 100 位")
        private String name;

        /** 主学科；null=「其他学科」 */
        private Long subjectId;

        /** 额外关联学科（主学科之外，D3-1） */
        private List<Long> subjectIds;

        /** 来源：1 B站 / 2 其他，缺省 1 */
        private Integer source;

        @NotNull(message = "时长不能为空")
        @Min(value = 0, message = "时长不能为负数")
        @Max(value = Integer.MAX_VALUE, message = "时长超出范围")
        private Integer durationMinutes;

        /** 可空；同库唯一（含已删除行）→ 30001 */
        @Size(max = 20, message = "BV号长度不能超过 20 位")
        private String bvid;

        @Size(max = 500, message = "封面链接长度不能超过 500 位")
        private String coverUrl;

        @Size(max = 500, message = "播放链接长度不能超过 500 位")
        private String link;
    }

    /** A-C04 编辑课程（PUT 全量覆盖；subjectIds 特例：缺省/null=不修改、[]=清空） */
    @Data
    public static class CourseUpdateRequest {
        @NotBlank(message = "课程名称不能为空")
        @Size(max = 100, message = "课程名称长度不能超过 100 位")
        private String name;

        /** 主学科；null=「其他学科」（按 PUT 全量覆盖语义清空） */
        private Long subjectId;

        /** 额外关联学科：缺省/null=不修改关联，[]=清空关联（04 §5.4 A-C04） */
        private List<Long> subjectIds;

        /** 来源：1 B站 / 2 其他 */
        private Integer source;

        @NotNull(message = "时长不能为空")
        @Min(value = 0, message = "时长不能为负数")
        private Integer durationMinutes;

        @Size(max = 20, message = "BV号长度不能超过 20 位")
        private String bvid;

        @Size(max = 500, message = "封面链接长度不能超过 500 位")
        private String coverUrl;

        @Size(max = 500, message = "播放链接长度不能超过 500 位")
        private String link;
    }

    /** A-C07 导入确认（两段式②，仅携带预览 token） */
    @Data
    public static class ImportConfirmRequest {
        @NotBlank(message = "预览 token 不能为空")
        private String previewToken;
    }

    /** 来源校验辅助：仅 1/2 合法（附录 C），非法值按参数校验失败 */
    public static void requireValidSource(Integer source) {
        if (source != null && source != 1 && source != 2) {
            throw new com.yunshu.zhixue.common.exception.BizException(
                    com.yunshu.zhixue.common.exception.ErrorCode.VALIDATION_FAILED,
                    "来源仅支持 1（B站）/ 2（其他）");
        }
    }

    /** BV 号格式（B 站 11 位：BV + 10 位字母数字，04 §5.4 导入校验同口径） */
    public static boolean isValidBvid(String bvid) {
        return bvid != null && bvid.matches("^BV[0-9A-Za-z]{10}$");
    }
}
