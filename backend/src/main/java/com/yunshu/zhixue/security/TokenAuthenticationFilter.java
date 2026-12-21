package com.yunshu.zhixue.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 令牌认证过滤器（04 §2.2）：解析 {@code Authorization: Bearer}，
 * 校验端标识与登出黑名单（{@code token:blacklist:{jti}}），
 * 经 {@link LoginUserLoader} 装载上下文后写入 SecurityContext。
 *
 * <p>无令牌或校验失败时不直接中断——保持未认证，由认证入口统一返回 401+10001，
 * 保证错误响应结构一致（04 §2.7）。</p>
 */
@Slf4j
@RequiredArgsConstructor
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private final String audience;
    private final JwtUtil jwtUtil;
    private final LoginUserLoader loginUserLoader;
    private final StringRedisTemplate redisTemplate;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader(SecurityConstants.HEADER_AUTHORIZATION);
        if (header != null && header.startsWith(SecurityConstants.BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(SecurityConstants.BEARER_PREFIX.length()).trim();
            try {
                Claims claims = jwtUtil.parse(token, audience);
                String jti = claims.getId();
                // 登出/改密即时失效：黑名单命中视为凭证失效（02 §2.5、04 §2.2）
                if (jti == null || Boolean.TRUE.equals(
                        redisTemplate.hasKey(SecurityConstants.REDIS_TOKEN_BLACKLIST + jti))) {
                    log.debug("令牌已加入黑名单或缺少 jti，按未认证处理");
                } else {
                    Long userId = Long.valueOf(claims.getSubject());
                    String account = claims.get("account", String.class);
                    LoginUser user = loginUserLoader.load(userId, account, audience);
                    if (user != null && user.isEnabled()) {
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(user, null, List.of());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                    // 装载失败（账号被删/禁用）→ 保持未认证，按 10001 处理（X9）
                }
            } catch (Exception e) {
                log.debug("令牌校验失败：{}", e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
