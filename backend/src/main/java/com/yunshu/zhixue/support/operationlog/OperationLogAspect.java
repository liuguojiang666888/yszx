package com.yunshu.zhixue.support.operationlog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * 操作日志切面（04 §5.11）：方法成功返回后解析 targetName（SpEL）并发布异步落库事件；
 * 方法抛异常（业务失败）不记录。
 */
@Slf4j
@Aspect
@RequiredArgsConstructor
@Component
public class OperationLogAspect {

    private final OperationLogRecorder recorder;
    private final ExpressionParser parser = new SpelExpressionParser();
    private final ParameterNameDiscoverer nameDiscoverer = new DefaultParameterNameDiscoverer();

    @Around("@annotation(operationLog)")
    public Object recordOperation(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        Object result = joinPoint.proceed();
        try {
            String targetName = resolveTargetName(joinPoint, operationLog.targetName());
            recorder.record(operationLog.value(), operationLog.targetType(), targetName);
        } catch (Exception e) {
            // 日志采集失败不影响主流程（04 §5.11）
            log.warn("操作日志采集失败：{} {}", operationLog.value(), e.getMessage());
        }
        return result;
    }

    /** 解析 targetName：整串为单个 SpEL（含 #参数 变量）或字面量 */
    private String resolveTargetName(ProceedingJoinPoint joinPoint, String expression) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        Object[] args = joinPoint.getArgs();
        String[] paramNames = nameDiscoverer.getParameterNames(method);
        if (paramNames == null) {
            paramNames = signature.getParameterNames();
        }

        StandardEvaluationContext context = new StandardEvaluationContext();
        if (paramNames != null) {
            // #参数名 直接可用（如 #request.ids.size() 中 #request 为请求体 DTO）
            for (int i = 0; i < paramNames.length && i < args.length; i++) {
                context.setVariable(paramNames[i], args[i]);
            }
        }
        Object value = parser.parseExpression(expression).getValue(context);
        return value != null ? value.toString() : "";
    }
}
