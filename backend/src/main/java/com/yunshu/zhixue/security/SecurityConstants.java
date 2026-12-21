package com.yunshu.zhixue.security;

/**
 * 认证与权限常量（04 §2.2/§2.8）。
 */
public final class SecurityConstants {

    private SecurityConstants() {
    }

    /** 令牌端标识（aud）：学员端 */
    public static final String AUD_PORTAL = "portal";
    /** 令牌端标识（aud）：管理端 */
    public static final String AUD_ADMIN = "admin";

    /** 请求头：Authorization: Bearer <accessToken>（04 §2.2，敏感信息不得放 URL） */
    public static final String HEADER_AUTHORIZATION = "Authorization";
    /** 请求头：刷新/登出同时携带 X-Refresh-Token */
    public static final String HEADER_REFRESH_TOKEN = "X-Refresh-Token";
    /** Bearer 前缀 */
    public static final String BEARER_PREFIX = "Bearer ";

    /** 超级管理员角色编码（04 §2.8 X1：小写 super_admin，schema.sql 6.2 种子） */
    public static final String ROLE_SUPER_ADMIN = "super_admin";

    /** 令牌登出黑名单 Redis 键前缀（04 §2.2：token:blacklist:{jti}，TTL 至令牌过期） */
    public static final String REDIS_TOKEN_BLACKLIST = "token:blacklist:";
}
