package com.yunshu.zhixue.modules.system.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** 操作日志与系统设置入参与出参（A-G01~G04、A-T01~T03，04 §5.11/§5.12） */
public final class SystemDtos {

    private SystemDtos() {
    }

    /** 操作日志行（A-G01/A-G02） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogRow {
        private Long id;
        private String username;
        private String action;
        private String targetType;
        private String targetName;
        private String ip;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
    }

    /** A-T01/A-T02/A-T03 系统设置（siteName 后端兜底「云枢智学」） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettingsResponse {
        private String siteName;
        private String siteDescription;
        private String logoUrl;
        private String defaultAvatar;
    }

    /** A-T02 保存系统设置（空白字符串=清空该项存 NULL） */
    @Data
    public static class SettingsUpdateRequest {
        @NotBlank(message = "平台名称不能为空")
        @Size(max = 100, message = "平台名称长度不能超过 100 位")
        private String siteName;

        @Size(max = 500, message = "平台描述长度不能超过 500 位")
        private String siteDescription;

        @Size(max = 500, message = "Logo 地址长度不能超过 500 位")
        private String logoUrl;

        @Size(max = 500, message = "默认头像地址长度不能超过 500 位")
        private String defaultAvatar;
    }
}
