package com.yunshu.zhixue.modules.system.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** 用户管理出参（A-M01/M07/M08/M09，04 §5.9） */
public final class AdminUserResponses {

    private AdminUserResponses() {
    }

    /** 列表行 / 详情基本信息 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserRow {
        private Long id;
        private String username;
        private String mobile;
        private String email;
        private Long roleId;
        private String roleName;
        /** 1 已启用 / 0 已禁用 */
        private Integer status;
        /** 1 内置账号（超管） */
        private Integer isBuiltin;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime lastLoginAt;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
    }

    /** A-M08 详情：基本信息 + 头像 + 最近操作 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserDetail {
        private UserRow user;
        /** 取 system_setting.default_avatar；NULL=前端用首字占位 */
        private String avatarUrl;
        private List<RecentOperation> recentOperations;
    }

    /** A-M08 最近操作（该管理员执行过的操作，倒序前 10） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentOperation {
        private Long id;
        private String action;
        private String targetType;
        private String targetName;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
    }

    /** A-M07 重置密码结果（明文仅此一次回传，X4） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResetPasswordResponse {
        private String defaultPassword;
    }

    /** A-M09 角色下拉选项（排除超管角色，X2） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoleOption {
        private Long id;
        private String name;
        private String code;
    }
}
