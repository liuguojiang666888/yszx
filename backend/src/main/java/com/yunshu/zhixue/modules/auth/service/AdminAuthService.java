package com.yunshu.zhixue.modules.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.TimeConverter;
import com.yunshu.zhixue.modules.auth.dto.LoginRequest;
import com.yunshu.zhixue.modules.auth.dto.ProfileResponse;
import com.yunshu.zhixue.modules.auth.dto.TokenPairResponse;
import com.yunshu.zhixue.modules.auth.entity.AdminUser;
import com.yunshu.zhixue.modules.auth.entity.Role;
import com.yunshu.zhixue.modules.auth.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.auth.mapper.RoleMapper;
import com.yunshu.zhixue.security.JwtUtil;
import com.yunshu.zhixue.security.SecurityConstants;
import com.yunshu.zhixue.support.operationlog.OperationLogRecorder;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 管理端认证服务（A-A01 登录 / A-A02 刷新 / A-A03 登出 / A-A04 profile）。
 *
 * <p>登录失败锁定按 04 §2.12：Redis 键 {@code login:fail:{account}}，
 * 连续 5 次密码错误锁 5 分钟；登录成功清零。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuthService {

    /** 登录失败计数 Redis 键前缀（04 §2.12） */
    private static final String KEY_LOGIN_FAIL = "login:fail:";
    /** 失败计数窗口 / 锁定时长 */
    private static final Duration FAIL_TTL = Duration.ofMinutes(5);
    /** 连续失败次数上限 */
    private static final int MAX_FAIL_COUNT = 5;

    /** 管理端错误码（04 附录 B） */
    private static final int CODE_ACCOUNT_OR_PASSWORD = 30009;
    private static final int CODE_ACCOUNT_LOCKED = 30010;
    private static final int CODE_ACCOUNT_DISABLED = 30011;

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final AdminPermissionQueryService permissionQueryService;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final OperationLogRecorder operationLogRecorder;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** A-A01 后台登录：校验账号密码，签发管理端双令牌 */
    public TokenPairResponse login(LoginRequest request) {
        String account = request.getAccount().trim();
        String failKey = KEY_LOGIN_FAIL + account.toLowerCase();

        // 锁定判定在密码校验之前（连续 5 次错误锁 5 分钟）
        String failCount = redisTemplate.opsForValue().get(failKey);
        if (failCount != null && Integer.parseInt(failCount) >= MAX_FAIL_COUNT) {
            throw new BizException(CODE_ACCOUNT_LOCKED, HttpStatus.LOCKED, "账号临时锁定，请 5 分钟后再试");
        }

        // Q4：先按用户名命中，未命中再按手机号，皆无 → 30009
        AdminUser user = adminUserMapper.selectOne(new QueryWrapper<AdminUser>()
                .eq("username", account).last("LIMIT 1"));
        if (user == null && account.length() == 11) {
            user = adminUserMapper.selectOne(new QueryWrapper<AdminUser>()
                    .eq("mobile", account).last("LIMIT 1"));
        }
        if (user == null) {
            throw new BizException(CODE_ACCOUNT_OR_PASSWORD, HttpStatus.BAD_REQUEST, "账号或密码错误");
        }
        if (!user.isEnabled()) {
            throw new BizException(CODE_ACCOUNT_DISABLED, HttpStatus.FORBIDDEN, "账号已禁用");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw loginFailed(failKey);
        }

        // 成功：清失败计数、更新最后登录（UTC 存储，04 §2.11）、签发双令牌
        redisTemplate.delete(failKey);
        user.setLastLoginAt(TimeConverter.nowUtc());
        adminUserMapper.updateById(user);
        // 登录埋点（04 §5.11：登录不经注解，由认证服务显式发布）
        operationLogRecorder.record(user.getId(), user.getUsername(), "登录", "登录会话", user.getUsername());
        return issueTokenPair(user);
    }

    /** A-A02 刷新：旧 refreshToken 校验通过后轮换新双令牌，旧 refreshToken 立即失效 */
    public TokenPairResponse refresh(String refreshToken) {
        Claims claims = parseRefreshToken(refreshToken);
        AdminUser user = loadEnabledUser(claims);
        // 滚动续期：旧 refreshToken 的 jti 写黑名单，TTL 至其自然过期
        blacklist(claims.getId(), jwtUtil.getRefreshTtl());
        return issueTokenPair(user);
    }

    /**
     * A-A03 登出：accessToken 的 jti 写黑名单（TTL 至过期）、refreshToken 失效；
     * 幂等，重复登出或令牌已失效均返回成功。
     */
    public void logout(String authorizationHeader, String refreshTokenHeader) {
        // 访问令牌：能解析出 jti 即拉黑；解析失败（已过期/伪造）视为已失效，无需处理
        if (authorizationHeader != null && authorizationHeader.startsWith(SecurityConstants.BEARER_PREFIX)) {
            String accessToken = authorizationHeader.substring(SecurityConstants.BEARER_PREFIX.length()).trim();
            try {
                Claims claims = jwtUtil.parse(accessToken, SecurityConstants.AUD_ADMIN);
                blacklist(claims.getId(), jwtUtil.getAccessTtl());
                // 登出埋点（04 §5.11：target_name = 账号）
                String account = claims.get("account", String.class);
                Long userId = Long.valueOf(claims.getSubject());
                operationLogRecorder.record(userId, account != null ? account : "",
                        "登出", "登录会话", account != null ? account : "");
            } catch (JwtException | IllegalArgumentException e) {
                log.debug("登出时访问令牌不可解析，跳过拉黑：{}", e.getMessage());
            }
        }
        // 刷新令牌：同样拉黑其 jti
        if (refreshTokenHeader != null && !refreshTokenHeader.isBlank()) {
            try {
                Claims claims = jwtUtil.parse(refreshTokenHeader.trim(), SecurityConstants.AUD_ADMIN);
                blacklist(claims.getId(), jwtUtil.getRefreshTtl());
            } catch (JwtException | IllegalArgumentException e) {
                log.debug("登出时刷新令牌不可解析，跳过拉黑：{}", e.getMessage());
            }
        }
    }

    /** A-A04 当前管理员信息：与过滤器装载同口径（04 §2.8 X9） */
    public ProfileResponse profile(Long userId) {
        AdminUser user = adminUserMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return new ProfileResponse(user.getId(), user.getUsername(),
                user.getRoleId(),
                role != null ? role.getName() : null,
                role != null ? role.getCode() : null,
                permissionQueryService.loadLeafPermissionCodes(role).stream().sorted().toList());
    }

    // —— 私有方法 ——

    /** 密码错误：累加失败计数（首错起 5min 窗口；第 5 次起锁定 5min）并抛对应错误 */
    private BizException loginFailed(String failKey) {
        Long count = redisTemplate.opsForValue().increment(failKey);
        if (count != null && count == 1) {
            redisTemplate.expire(failKey, FAIL_TTL);
        } else if (count != null && count >= MAX_FAIL_COUNT) {
            // 达到锁定阈值：锁定时长从当前时刻重新计 5 分钟
            redisTemplate.expire(failKey, FAIL_TTL);
            log.warn("后台登录连续失败 {} 次，账号临时锁定：{}", count, failKey);
            return new BizException(CODE_ACCOUNT_LOCKED, HttpStatus.LOCKED, "账号临时锁定，请 5 分钟后再试");
        }
        return new BizException(CODE_ACCOUNT_OR_PASSWORD, HttpStatus.BAD_REQUEST, "账号或密码错误");
    }

    private TokenPairResponse issueTokenPair(AdminUser user) {
        String account = user.getUsername();
        String accessToken = jwtUtil.createAccessToken(user.getId(), account, SecurityConstants.AUD_ADMIN);
        String refreshToken = jwtUtil.createRefreshToken(user.getId(), account, SecurityConstants.AUD_ADMIN);
        return new TokenPairResponse(accessToken, refreshToken);
    }

    /** 解析刷新令牌：签名/端标识/黑名单任一失败 → 401 + 10001 */
    private Claims parseRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        Claims claims;
        try {
            claims = jwtUtil.parse(refreshToken.trim(), SecurityConstants.AUD_ADMIN);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (claims.getId() == null || Boolean.TRUE.equals(
                redisTemplate.hasKey(SecurityConstants.REDIS_TOKEN_BLACKLIST + claims.getId()))) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return claims;
    }

    /** 按令牌 sub 装载账号；不存在/已禁用 → 401 + 10001（X9） */
    private AdminUser loadEnabledUser(Claims claims) {
        AdminUser user;
        try {
            user = adminUserMapper.selectById(Long.valueOf(claims.getSubject()));
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (user == null || !user.isEnabled()) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    /** jti 拉黑，TTL 至令牌自然过期（04 §2.2） */
    private void blacklist(String jti, Duration ttl) {
        if (jti == null) {
            return;
        }
        redisTemplate.opsForValue().set(
                SecurityConstants.REDIS_TOKEN_BLACKLIST + jti, "1", ttl);
    }
}
