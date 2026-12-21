package com.yunshu.zhixue.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.response.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.nio.charset.StandardCharsets;

/**
 * 双端独立安全链（02 D7、04 §2.1/§2.2）：
 * <ul>
 *   <li>portal 链：{@code /api/portal/**}，学员 JWT（aud=portal）</li>
 *   <li>admin 链：{@code /api/admin/**}，管理端 JWT（aud=admin）+ RBAC</li>
 *   <li>默认链：其余路径（Swagger 文档、/error 等）</li>
 * </ul>
 * 无状态、禁 CSRF（D20 同域分区、不开 CORS）；认证失败统一返回 401+10001、
 * 无权限 403+10002 的 04 §2.3 结构。
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtUtil jwtUtil;
    private final LoginUserLoader loginUserLoader;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    /** 学员端链（04 §4：前缀 /api/portal/v1） */
    @Bean
    @Order(1)
    public SecurityFilterChain portalFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/portal/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(this::applyJsonErrors)
                .authorizeHttpRequests(auth -> auth
                        // TODO（auth 模块落地时窄化）：仅 sms-code / register / login / reset / refresh / logout 公开
                        .requestMatchers("/api/portal/v1/auth/**").permitAll()
                        // P-S01 站点配置公开（D4-23 ④）：登录页未登录读平台名称/Logo
                        .requestMatchers("/api/portal/v1/settings").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(
                        new TokenAuthenticationFilter(SecurityConstants.AUD_PORTAL, jwtUtil, loginUserLoader, redisTemplate),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** 管理端链（04 §5：前缀 /api/admin/v1，接口级 RBAC 由 @RequirePermission 切面执行） */
    @Bean
    @Order(2)
    public SecurityFilterChain adminFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/admin/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(this::applyJsonErrors)
                .authorizeHttpRequests(auth -> auth
                        // 04 §5.1：仅 login / refresh / logout 公开，profile 等需登录
                        .requestMatchers(
                                "/api/admin/v1/auth/login",
                                "/api/admin/v1/auth/refresh",
                                "/api/admin/v1/auth/logout")
                        .permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(
                        new TokenAuthenticationFilter(SecurityConstants.AUD_ADMIN, jwtUtil, loginUserLoader, redisTemplate),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** 默认链：Swagger / v3/api-docs / 错误转发等（业务接口全部落在上面两条链内） */
    @Bean
    @Order(3)
    public SecurityFilterChain defaultFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error")
                        .permitAll()
                        .anyRequest().permitAll());
        return http.build();
    }

    private void applyJsonErrors(org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer<HttpSecurity> handling) {
        handling.authenticationEntryPoint((request, response, authException) ->
                writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, 10001, "未认证或凭证失效"));
        handling.accessDeniedHandler((request, response, accessDeniedException) ->
                writeJson(response, HttpServletResponse.SC_FORBIDDEN, 10002, "无权限"));
    }

    private void writeJson(HttpServletResponse response, int httpStatus, int code, String message) throws java.io.IOException {
        response.setStatus(httpStatus);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.fail(code, message)));
    }
}
