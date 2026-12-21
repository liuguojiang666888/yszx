package com.yunshu.zhixue.modules.system.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.AdminUserRequests;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.ResetPasswordResponse;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.RoleOption;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.UserDetail;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.UserRow;
import com.yunshu.zhixue.modules.system.service.AdminUserService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.operationlog.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台用户管理（A-M01 ~ A-M09，04 §5.9）。
 * 路径前缀 /api/admin/v1；权限码 user:view/add/edit/disable（D4-5）。
 */
@RestController
@RequestMapping("/api/admin/v1/users")
@RequiredArgsConstructor
public class SystemUserController {

    private final AdminUserService adminUserService;

    /** A-M01 列表 */
    @GetMapping
    @RequirePermission("user:view")
    public ApiResponse<PageResult<UserRow>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long pageSize) {
        IPage<UserRow> result = adminUserService.list(keyword, roleId, status, page, pageSize);
        return ApiResponse.ok(PageResult.of(result));
    }

    /** A-M02 新增后台用户 */
    @PostMapping
    @RequirePermission("user:add")
    @OperationLog(value = "新增", targetType = "后台用户", targetName = "#request.username")
    public ApiResponse<UserRow> create(@Valid @RequestBody AdminUserRequests.CreateRequest request) {
        return ApiResponse.ok(adminUserService.create(request));
    }

    /** A-M03 编辑用户 */
    @PutMapping("/{id}")
    @RequirePermission("user:edit")
    @OperationLog(value = "修改", targetType = "后台用户", targetName = "#request.username")
    public ApiResponse<UserRow> update(@PathVariable Long id,
                                       @Valid @RequestBody AdminUserRequests.UpdateRequest request) {
        return ApiResponse.ok(adminUserService.update(id, request));
    }

    /** A-M04 批量启用/禁用 */
    @PutMapping("/batch-status")
    @RequirePermission("user:edit")
    @OperationLog(value = "禁用启用", targetType = "后台用户", targetName = "#request.ids.size() + ' 个用户'")
    public ApiResponse<Void> batchStatus(@Valid @RequestBody AdminUserRequests.BatchStatusRequest request) {
        adminUserService.batchStatus(request);
        return ApiResponse.ok();
    }

    /** A-M05 删除用户（逻辑删除） */
    @DeleteMapping("/{id}")
    @RequirePermission("user:disable")
    @OperationLog(value = "删除", targetType = "后台用户", targetName = "#id")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        adminUserService.delete(id);
        return ApiResponse.ok();
    }

    /** A-M06 批量删除 */
    @DeleteMapping("/batch")
    @RequirePermission("user:disable")
    @OperationLog(value = "删除", targetType = "后台用户", targetName = "#request.ids.size() + ' 个用户'")
    public ApiResponse<Void> batchDelete(@Valid @RequestBody AdminUserRequests.BatchDeleteRequest request) {
        adminUserService.batchDelete(request);
        return ApiResponse.ok();
    }

    /** A-M07 重置为默认密码（明文仅回传一次，X4） */
    @PostMapping("/{id}/reset-password")
    @RequirePermission("user:edit")
    @OperationLog(value = "修改", targetType = "后台用户", targetName = "#id")
    public ApiResponse<ResetPasswordResponse> resetPassword(@PathVariable Long id) {
        return ApiResponse.ok(adminUserService.resetPassword(id));
    }

    /** A-M08 详情（含最近操作） */
    @GetMapping("/{id}/detail")
    @RequirePermission("user:view")
    public ApiResponse<UserDetail> detail(@PathVariable Long id) {
        return ApiResponse.ok(adminUserService.detail(id));
    }

    /** A-M09 角色下拉选项（排除超管角色，X2） */
    @GetMapping("/role-options")
    @RequirePermission("user:view")
    public ApiResponse<java.util.List<RoleOption>> roleOptions() {
        return ApiResponse.ok(adminUserService.roleOptions());
    }
}
