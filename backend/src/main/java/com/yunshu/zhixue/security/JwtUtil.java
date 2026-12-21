package com.yunshu.zhixue.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * 双端独立 JWT 签发与校验（02 D7、04 §2.2）。
 *
 * <p>令牌仅携带 {@code sub}/{@code aud}/{@code account}/{@code jti}（X9 精简令牌）；
 * 两端各自签名密钥，互不通用；access TTL 2h、refresh TTL 14d。</p>
 */
@Slf4j
@Component
public class JwtUtil {

    private final SecretKey portalKey;
    private final SecretKey adminKey;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtUtil(@Value("${jwt.portal-secret}") String portalSecret,
                   @Value("${jwt.admin-secret}") String adminSecret,
                   @Value("${jwt.access-ttl-minutes}") long accessTtlMinutes,
                   @Value("${jwt.refresh-ttl-days}") long refreshTtlDays) {
        this.portalKey = Keys.hmacShaKeyFor(portalSecret.getBytes(StandardCharsets.UTF_8));
        this.adminKey = Keys.hmacShaKeyFor(adminSecret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = Duration.ofMinutes(accessTtlMinutes);
        this.refreshTtl = Duration.ofDays(refreshTtlDays);
    }

    /** 签发访问令牌（TTL 2h） */
    public String createAccessToken(Long userId, String account, String audience) {
        return create(userId, account, audience, accessTtl);
    }

    /** 签发刷新令牌（TTL 14d，滚动续期：刷新时旧 refreshToken 立即失效，04 §2.2） */
    public String createRefreshToken(Long userId, String account, String audience) {
        return create(userId, account, audience, refreshTtl);
    }

    private String create(Long userId, String account, String audience, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())                 // jti：登出黑名单键
                .subject(String.valueOf(userId))                  // sub
                .claim("account", account)
                .audience().add(audience).and()
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(keyFor(audience))
                .compact();
    }

    /**
     * 解析并校验令牌：签名、过期、端标识（aud）必须与请求端一致。
     *
     * @throws JwtException 签名/过期/端不匹配等任一失败
     */
    public Claims parse(String token, String expectedAudience) {
        Claims claims = Jwts.parser()
                .verifyWith(keyFor(expectedAudience))
                .requireAudience(expectedAudience)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claims;
    }

    /** 令牌是否已过期（解析异常场景的辅助判断） */
    public boolean isExpired(Claims claims) {
        Date exp = claims.getExpiration();
        return exp != null && exp.before(new Date());
    }

    public Duration getAccessTtl() {
        return accessTtl;
    }

    public Duration getRefreshTtl() {
        return refreshTtl;
    }

    private SecretKey keyFor(String audience) {
        return SecurityConstants.AUD_ADMIN.equals(audience) ? adminKey : portalKey;
    }
}
