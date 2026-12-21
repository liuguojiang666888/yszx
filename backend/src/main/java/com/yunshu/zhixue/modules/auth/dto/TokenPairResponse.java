package com.yunshu.zhixue.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/** A-A01/A-A02 双令牌响应（04 §2.2：accessToken 2h + refreshToken 14d 滚动续期） */
@Data
@AllArgsConstructor
public class TokenPairResponse {

    private String accessToken;

    private String refreshToken;
}
