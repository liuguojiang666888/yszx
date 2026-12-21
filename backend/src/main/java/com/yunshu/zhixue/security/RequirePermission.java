package com.yunshu.zhixue.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 管理端接口权限校验（04 §2.8）：标注于 Controller 方法，
 * 切面按当前管理员角色的叶子权限码集合校验；无权限 → 403 + 10002。
 *
 * <pre>{@code
 * @RequirePermission("subject:edit")
 * @PutMapping("/{id}")
 * }</pre>
 *
 * <p>角色管理 5 个接口（A-L01~A-L05）不设权限码，仅校验
 * {@code role.code = super_admin}，在方法体内自行校验。</p>
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {

    /** 权限码，与 permission 表一一对应（04 附录 A，9 组 33 项） */
    String value();
}
