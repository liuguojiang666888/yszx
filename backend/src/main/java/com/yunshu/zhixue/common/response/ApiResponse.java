package com.yunshu.zhixue.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.ToString;

import java.util.List;

/**
 * 统一响应体（04 §2.3，D4-1 方案 A）。
 *
 * <p>成功：HTTP 2xx + {@code {code:0, message:"ok", data}}；
 * 失败：真实 HTTP 状态码 + {@code {code:业务码, message, data:null, fieldErrors?}}。
 * 全局 jackson default-property-inclusion=non_null，故：
 * {@code data} 显式 ALWAYS（失败时保留 {@code "data": null}），
 * {@code fieldErrors} 仅参数校验失败时出现。</p>
 */
@Getter
@ToString
public class ApiResponse<T> {

    /** 业务码：0 成功，非 0 见附录 B 错误码表 */
    private final int code;

    /** 提示信息（面向用户可读，不含内部实现细节） */
    private final String message;

    /** 业务数据；失败时为 null */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    private final T data;

    /** 参数校验失败（10000）时的字段错误；其余为 null（不序列化） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<FieldErrorItem> fieldErrors;

    private ApiResponse(int code, String message, T data, List<FieldErrorItem> fieldErrors) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.fieldErrors = fieldErrors;
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data, null);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(0, "ok", null, null);
    }

    public static <T> ApiResponse<T> fail(int code, String message) {
        return new ApiResponse<>(code, message, null, null);
    }

    public static <T> ApiResponse<T> fail(int code, String message, List<FieldErrorItem> fieldErrors) {
        return new ApiResponse<>(code, message, null, fieldErrors);
    }

    /** 参数校验错误项（04 §2.3：[{field, reason}]） */
    @Getter
    @ToString
    public static class FieldErrorItem {
        private final String field;
        private final String reason;

        public FieldErrorItem(String field, String reason) {
            this.field = field;
            this.reason = reason;
        }
    }
}
