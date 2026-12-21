package com.yunshu.zhixue.support.operationlog;

/**
 * 请求 IP 的 ThreadLocal 载体（04 §5.11：由请求过滤器写入、切面读取）。
 */
public final class IpHolder {

    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    private IpHolder() {
    }

    public static void set(String ip) {
        HOLDER.set(ip);
    }

    /** @return 当前请求 IP；无上下文时返回 unknown */
    public static String get() {
        String ip = HOLDER.get();
        return ip != null ? ip : "unknown";
    }

    public static void clear() {
        HOLDER.remove();
    }
}
