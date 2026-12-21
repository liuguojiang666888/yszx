package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** A-A01 后台登录入参（Q4：account = 用户名或手机号） */
@Data
public class LoginRequest {

    /** 用户名或手机号 */
    @NotBlank(message = "账号不能为空")
    @Size(max = 50, message = "账号长度不能超过 50 位")
    private String account;

    /** 密码（04 §2.6：6~20 位，服务端仅校长度） */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度须为 6~20 位")
    private String password;
}
