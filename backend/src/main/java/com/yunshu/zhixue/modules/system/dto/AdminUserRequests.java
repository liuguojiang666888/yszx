package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 用户管理入参（A-M02/A-M03/A-M04/A-M06，04 §5.9） */
public final class AdminUserRequests {

    private AdminUserRequests() {
    }

    /** A-M02 新增后台用户 */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "用户名不能为空")
        @Size(max = 50, message = "用户名长度不能超过 50 位")
        private String username;

        /** 必填（需求 4.5.1 新增用户表单） */
        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        private String mobile;

        @Size(max = 100, message = "邮箱长度不能超过 100 位")
        private String email;

        @NotNull(message = "角色不能为空")
        private Long roleId;

        /** 6~20 位（04 §2.6） */
        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 20, message = "密码长度须为 6~20 位")
        private String password;

        /** 1 已启用 / 0 已禁用 */
        @NotNull(message = "状态不能为空")
        private Integer status;
    }

    /** A-M03 编辑后台用户（newPassword 留空=不修改密码） */
    @Data
    public static class UpdateRequest {
        @NotBlank(message = "用户名不能为空")
        @Size(max = 50, message = "用户名长度不能超过 50 位")
        private String username;

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        private String mobile;

        @Size(max = 100, message = "邮箱长度不能超过 100 位")
        private String email;

        @NotNull(message = "角色不能为空")
        private Long roleId;

        /** 空/缺省=不修改密码；非空时 6~20 位（长度在服务层校验，允许空串语义） */
        private String newPassword;

        @NotNull(message = "状态不能为空")
        private Integer status;
    }

    /** A-M04 批量启用/禁用 */
    @Data
    public static class BatchStatusRequest {
        @NotNull(message = "请选择目标用户")
        @Size(min = 1, message = "请选择目标用户")
        private List<Long> ids;

        @NotNull(message = "状态不能为空")
        private Integer status;
    }

    /** A-M06 批量删除 */
    @Data
    public static class BatchDeleteRequest {
        @NotNull(message = "请选择目标用户")
        @Size(min = 1, message = "请选择目标用户")
        private List<Long> ids;
    }
}
