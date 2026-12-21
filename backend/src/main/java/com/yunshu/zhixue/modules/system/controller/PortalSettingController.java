package com.yunshu.zhixue.modules.system.controller;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.SettingsResponse;
import com.yunshu.zhixue.modules.system.service.SystemSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站点配置公开读取（P-S01，04 §4.9、D4-23）。
 *
 * <p>学员端与管理端登录页未登录时读取平台名称/Logo 等展示配置；
 * 与 A-T01 共用同一份 system_setting 数据与兜底口径（siteName 空则回填常量）。
 * 放行由 {@code SecurityConfig} 学员端链单独登记（D4-23 ④），管理端 A-T01 契约不变。</p>
 */
@RestController
@RequestMapping("/api/portal/v1/settings")
@RequiredArgsConstructor
public class PortalSettingController {

    private final SystemSettingService systemSettingService;

    /** P-S01 读取站点配置（公开，无需登录） */
    @GetMapping
    public ApiResponse<SettingsResponse> get() {
        return ApiResponse.ok(systemSettingService.get());
    }
}
