package com.yunshu.zhixue.modules.auth.controller;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.auth.dto.LoginRequest;
import com.yunshu.zhixue.modules.auth.dto.ProfileResponse;
import com.yunshu.zhixue.modules.auth.dto.TokenPairResponse;
import com.yunshu.zhixue.modules.auth.service.AdminAuthService;
import com.yunshu.zhixue.security.SecurityConstants;
import com.yunshu.zhixue.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端认证（A-A01~A-A04，04 §5.1）。
 * 路径前缀 /api/admin/v1（D20 同域分区）；login/refresh/logout 公开，profile 需登录。
 */
@RestController
@RequestMapping("/api/admin/v1/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService authService;

    /** A-A01 后台登录（公开） */
    @PostMapping("/login")
    public ApiResponse<TokenPairResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    /** A-A02 刷新令牌：携带 X-Refresh-Token，滚动续期（公开） */
    @PostMapping("/refresh")
    public ApiResponse<TokenPairResponse> refresh(
            @RequestHeader(SecurityConstants.HEADER_REFRESH_TOKEN) String refreshToken) {
        return ApiResponse.ok(authService.refresh(refreshToken));
    }

    /** A-A03 登出：携带 X-Refresh-Token，幂等（公开） */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = SecurityConstants.HEADER_REFRESH_TOKEN, required = false) String refreshToken) {
        authService.logout(authorization, refreshToken);
        return ApiResponse.ok();
    }

    /** A-A04 当前管理员信息：回填前端菜单/按钮权限上下文（登录即可） */
    @GetMapping("/profile")
    public ApiResponse<ProfileResponse> profile() {
        return ApiResponse.ok(authService.profile(SecurityUtils.requireUser().getId()));
    }
}
