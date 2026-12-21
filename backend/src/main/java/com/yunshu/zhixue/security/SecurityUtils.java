package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户读取工具（供 Controller/Service/切面使用）。
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** @return 当前 LoginUser；未认证返回 null */
    public static LoginUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser user)) {
            return null;
        }
        return user;
    }

    /** @return 当前 LoginUser；未认证抛 401 + 10001 */
    public static LoginUser requireUser() {
        LoginUser user = currentUser();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }
}
