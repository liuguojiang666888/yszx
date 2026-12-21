package com.yunshu.zhixue.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 配置（02 D21）：springdoc 导出的 openapi.json 是
 * 两端类型与枚举的唯一契约源，前端经 openapi-typescript 生成类型。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI yunshuOpenApi() {
        return new OpenAPI().info(new Info()
                .title("云枢智学 API")
                .description("学员端 /api/portal/v1 · 管理端 /api/admin/v1；统一响应与错误码见 04.API接口设计.md")
                .version("v1"));
    }
}
