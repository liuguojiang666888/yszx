package com.yunshu.zhixue.support.operationlog;

/**
 * 操作日志事件（04 §5.11：Spring 事件 + @Async 监听，事务提交后异步落库）。
 *
 * @param userId    执行人 admin_user.id
 * @param username  执行人用户名快照
 * @param action    操作类型（中文枚举）
 * @param targetType 操作对象类型（中文枚举）
 * @param targetName 操作对象描述
 * @param ip        客户端 IP
 */
public record OperationLogEvent(
        Long userId,
        String username,
        String action,
        String targetType,
        String targetName,
        String ip) {
}
