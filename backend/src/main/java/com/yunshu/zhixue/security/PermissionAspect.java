package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

/**
 * 权限校验切面（04 §2.8）：按 {@link RequirePermission} 校验当前管理员权限码；
 * 超管（super_admin）直通；未认证 → 401 + 10001，无权限 → 403 + 10002。
 */
@Slf4j
@Aspect
@Component
public class PermissionAspect {

    @Before("@annotation(requirePermission)")
    public void checkPermission(RequirePermission requirePermission) {
        LoginUser user = SecurityUtils.currentUser();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!user.isAdmin()) {
            // 权限码仅管理端接口使用（04 §2.8）
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!user.hasPermission(requirePermission.value())) {
            log.warn("权限校验失败：account={} required={}", user.getAccount(), requirePermission.value());
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
