package com.yunshu.zhixue.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/** A-A04 当前管理员信息（04 §5.1；供前端回填菜单与按钮权限上下文） */
@Data
@AllArgsConstructor
public class ProfileResponse {

    private Long id;

    /** admin_user.username */
    private String account;

    private Long roleId;

    private String roleName;

    /** 角色编码，小写 super_admin 判定超管（X1） */
    private String roleCode;

    /** 该角色叶子权限码（type=2）；超管为全部叶子权限码 */
    private List<String> permissions;
}
