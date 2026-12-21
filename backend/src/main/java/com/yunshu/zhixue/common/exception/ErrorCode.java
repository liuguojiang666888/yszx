package com.yunshu.zhixue.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 通用业务错误码（04 附录 B「通用 1xxxx」段）。
 * 业务模块码（2xxxx 学员端 / 3xxxx 管理端）在各模块内自行定义，经 {@link BizException} 抛出。
 */
public enum ErrorCode {

    VALIDATION_FAILED(10000, HttpStatus.BAD_REQUEST, "参数校验失败"),
    UNAUTHORIZED(10001, HttpStatus.UNAUTHORIZED, "未认证或凭证失效"),
    FORBIDDEN(10002, HttpStatus.FORBIDDEN, "无权限"),
    NOT_FOUND(10003, HttpStatus.NOT_FOUND, "资源不存在"),
    CONFLICT(10004, HttpStatus.CONFLICT, "资源冲突"),
    RATE_LIMITED(10005, HttpStatus.TOO_MANY_REQUESTS, "操作过于频繁"),
    INTERNAL_ERROR(10006, HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误"),
    BAD_REQUEST_BODY(10007, HttpStatus.BAD_REQUEST, "请求体格式错误"),
    INVALID_FILE(10008, HttpStatus.BAD_REQUEST, "文件类型或大小不符");

    private final int code;
    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(int code, HttpStatus status, String defaultMessage) {
        this.code = code;
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public int getCode() {
        return code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
