package com.yunshu.zhixue.support.operationlog;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志埋点注解（04 §5.11）：标注在 Controller 写操作方法上，AOP 采集后异步落库。
 * GET 类查询不埋点；登录/登出与日志清空由服务端显式记录（不经本注解）。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {

    /** 操作类型（中文枚举）：新增/修改/删除/禁用启用/导出/其他 等 */
    String value();

    /** 操作对象类型（中文枚举，直传前端）：后台用户/角色/权限/系统设置/操作日志/登录会话/学科… */
    String targetType();

    /** 操作对象描述：静态字符串（如 `'全部日志'`）或 SpEL（如 `#username`、`#request.ids.size() + ' 个用户'`） */
    String targetName();
}
