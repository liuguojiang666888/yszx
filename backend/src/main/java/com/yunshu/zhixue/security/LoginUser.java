package com.yunshu.zhixue.security;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.util.Set;

/**
 * 当前登录用户上下文（写入 SecurityContext，供过滤器、切面与 {@code SecurityUtils} 读取）。
 *
 * <p>X9（04 §2.8）：令牌保持精简（sub/aud/account/jti），角色与叶子权限码由服务端
 * 按请求装载进本对象——账号禁用、角色/权限变更立即生效。</p>
 */
@Getter
@Builder
@ToString
public class LoginUser {

    /** 用户主键（学员 id 或后台用户 id，两端各自空间） */
    private Long id;

    /** 登录账号（学员为手机号，管理员为用户名） */
    private String account;

    /** 端标识：portal / admin */
    private String audience;

    /** 管理端角色编码（如 super_admin；学员端为 null） */
    private String roleCode;

    /** 管理端角色叶子权限码集合（学员端为空集） */
    private Set<String> permissions;

    /** 账号状态：false = 已禁用（装载时判定，禁用按 10001/20005 处理） */
    private boolean enabled;

    public boolean isAdmin() {
        return SecurityConstants.AUD_ADMIN.equals(audience);
    }

    public boolean isSuperAdmin() {
        return SecurityConstants.ROLE_SUPER_ADMIN.equals(roleCode);
    }

    /** 是否拥有指定权限码（超管直通） */
    public boolean hasPermission(String code) {
        return isSuperAdmin() || (permissions != null && permissions.contains(code));
    }
}
