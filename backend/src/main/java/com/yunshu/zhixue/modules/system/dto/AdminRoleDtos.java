package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 角色权限入参与出参（A-L01~A-L05，04 §5.10） */
public final class AdminRoleDtos {

    private AdminRoleDtos() {
    }

    /** A-L02 新增角色 */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "角色名称不能为空")
        @Size(max = 50, message = "角色名称长度不能超过 50 位")
        private String name;

        /** 编码唯一（小写，如 content_reviewer） */
        @NotBlank(message = "角色编码不能为空")
        @Size(max = 50, message = "角色编码长度不能超过 50 位")
        private String code;

        @Size(max = 255, message = "描述长度不能超过 255 位")
        private String description;
    }

    /** A-L01 角色卡片 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoleCard {
        private Long id;
        private String name;
        private String code;
        private String description;
        private Long userCount;
        private Boolean isSuperAdmin;
        /** 叶子权限码；isSuperAdmin=true 时前端显示「全部权限」 */
        private List<String> permissions;
    }

    /** A-L05 保存角色权限（只传叶子权限 id，全量覆盖） */
    @Data
    public static class SavePermissionsRequest {
        @NotNull(message = "权限不能为空")
        private List<Long> permissionIds;
    }

    /** A-L04 权限树组节点（组节点不下发 checked，X5） */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PermissionGroup {
        private Long id;
        private String name;
        private String code;
        private List<PermissionItem> permissions;
    }

    /** A-L04 叶子权限项 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PermissionItem {
        private Long id;
        private String name;
        private String code;
        private Boolean checked;
    }
}
