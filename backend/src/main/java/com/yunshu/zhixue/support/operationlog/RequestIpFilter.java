package com.yunshu.zhixue.support.operationlog;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 客户端 IP 提取过滤器（04 §5.11）：X-Forwarded-For 首跳（Nginx 反代）优先，
 * 写入 {@link IpHolder} 供日志切面读取，请求结束后清理。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIpFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            IpHolder.set(resolveClientIp(request));
            chain.doFilter(request, response);
        } finally {
            IpHolder.clear();
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            // 首个为直连客户端 IP
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        String ip = request.getRemoteAddr();
        return ip != null ? ip : "unknown";
    }
}
