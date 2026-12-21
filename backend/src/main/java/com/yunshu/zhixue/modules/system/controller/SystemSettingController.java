package com.yunshu.zhixue.modules.system.controller;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.SettingsResponse;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.SettingsUpdateRequest;
import com.yunshu.zhixue.modules.system.service.SystemSettingService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.operationlog.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统设置（A-T01 ~ A-T03，04 §5.12）：GET 登录即可（后台框架渲染需读）；
 * PUT/reset 需 system:setting。
 */
@RestController
@RequestMapping("/api/admin/v1/settings")
@RequiredArgsConstructor
public class SystemSettingController {

    private final SystemSettingService systemSettingService;

    /** A-T01 读取 4 项配置（登录即可） */
    @GetMapping
    public ApiResponse<SettingsResponse> get() {
        return ApiResponse.ok(systemSettingService.get());
    }

    /** A-T02 保存（返回保存后的最新配置，前端据此刷新） */
    @PutMapping
    @RequirePermission("system:setting")
    @OperationLog(value = "修改", targetType = "系统设置", targetName = "'站点配置'")
    public ApiResponse<SettingsResponse> update(@Valid @RequestBody SettingsUpdateRequest request) {
        return ApiResponse.ok(systemSettingService.update(request));
    }

    /** A-T03 恢复默认（返回重置后的最新配置） */
    @PostMapping("/reset")
    @RequirePermission("system:setting")
    @OperationLog(value = "修改", targetType = "系统设置", targetName = "'站点配置（恢复默认）'")
    public ApiResponse<SettingsResponse> reset() {
        return ApiResponse.ok(systemSettingService.reset());
    }
}
