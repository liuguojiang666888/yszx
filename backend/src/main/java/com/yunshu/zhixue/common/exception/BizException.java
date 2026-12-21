package com.yunshu.zhixue.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务异常：由全局异常处理器映射为「真实 HTTP 状态码 + 业务码」（04 §2.7）。
 * 信息面向用户可读，不携带堆栈与内部细节。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;
    private final HttpStatus status;

    public BizException(ErrorCode errorCode) {
        this(errorCode, errorCode.getDefaultMessage());
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
        this.status = errorCode.getStatus();
    }

    /** 业务模块自定义码（2xxxx/3xxxx）+ 自定义 HTTP 状态码 */
    public BizException(int code, HttpStatus status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }
}
