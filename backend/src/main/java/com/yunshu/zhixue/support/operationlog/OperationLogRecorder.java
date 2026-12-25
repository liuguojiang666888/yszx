package com.yunshu.zhixue.support.operationlog;

import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 操作日志记录入口（04 §5.11）：注解切面与服务端显式埋点（登录/登出、日志清空与导出）共用。
 * 仅发布事件，落库在监听器异步完成；失败仅记日志，不影响主流程。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationLogRecorder {

    private final ApplicationEventPublisher eventPublisher;

    /** 以当前登录用户记录（无登录上下文时跳过并告警） */
    public void record(String action, String targetType, String targetName) {
        LoginUser user = SecurityUtils.currentUser();
        if (user == null) {
            log.warn("操作日志缺少登录上下文，跳过：action={} targetType={}", action, targetType);
            return;
        }
        publish(user.getId(), user.getAccount(), action, targetType, targetName);
    }

    /** 显式指定执行人（登录成功时 adminInfo 尚未建立上下文，由认证服务直接调用） */
    public void record(Long userId, String username, String action, String targetType, String targetName) {
        publish(userId, username, action, targetType, targetName);
    }

    private void publish(Long userId, String username, String action, String targetType, String targetName) {
        String ip = IpHolder.get();
        // 同步打一行到 stdout（方案 C）：经 Docker 日志进 ES，Kibana 以 "OP" 前缀检索业务操作流水；
        // 数据库落库仍由事件监听器异步完成，两者互不影响
        log.info("OP {} {} {} user={} ip={}", action, targetType, targetName, username, ip);
        eventPublisher.publishEvent(new OperationLogEvent(
                userId, username, action, targetType, targetName, ip));
    }
}
