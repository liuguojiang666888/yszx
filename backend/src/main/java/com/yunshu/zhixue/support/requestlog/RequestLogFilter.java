package com.yunshu.zhixue.support.requestlog;

import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.SecurityUtils;
import com.yunshu.zhixue.support.operationlog.IpHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 请求访问日志过滤器（06.部署方案 · 方案 C）：
 * 每个请求输出一行 INFO 到 stdout → Docker json-file → Filebeat → ES，
 * Kibana 以 "REQ" 前缀检索（match_phrase "REQ"）。
 *
 * <p>仅记录方法/路径/状态/耗时/IP/账号——不记录查询参数与请求体，避免敏感信息入日志
 * （api-rules §2.5 禁止 token 入 URL，路径本身不含敏感值）。根路径 "/" 为
 * 容器健康检查探测，不记录以免刷屏。</p>
 *
 * <p>顺序：排在 {@code RequestIpFilter}（HIGHEST_PRECEDENCE）之后的内层，
 * 本过滤器 finally 执行时 {@link IpHolder} 尚未清理，可直接读取客户端 IP；
 * Spring Security 链（order -100）更靠内，正常请求 finally 时安全上下文已建立，
 * 可读到登录账号；未认证请求读不到则记 "-"。</p>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestLogFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            logAccess(request, response, (System.nanoTime() - start) / 1_000_000);
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 容器健康检查每 15s 探测根路径，不产生业务价值
        return "/".equals(request.getRequestURI());
    }

    private void logAccess(HttpServletRequest request, HttpServletResponse response, long costMs) {
        String account = "-";
        try {
            LoginUser user = SecurityUtils.currentUser();
            if (user != null && user.getAccount() != null) {
                account = user.getAccount();
            }
        } catch (Exception ignored) {
            // 安全上下文未建立（未认证/框架异常），账号记为 -
        }
        log.info("REQ {} {} {} {}ms ip={} user={}",
                request.getMethod(), request.getRequestURI(),
                response.getStatus(), costMs, IpHolder.get(), account);
    }
}
