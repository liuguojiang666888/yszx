package com.yunshu.zhixue.modules.system.controller;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.dto.AdminRoleDtos;
import com.yunshu.zhixue.modules.system.dto.AdminRoleDtos.PermissionGroup;
import com.yunshu.zhixue.modules.system.dto.AdminRoleDtos.RoleCard;
import com.yunshu.zhixue.modules.system.service.AdminRoleService;
import com.yunshu.zhixue.security.SecurityUtils;
import com.yunshu.zhixue.support.operationlog.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色权限管理（A-L01 ~ A-L05，04 §5.10）：不设权限码，仅校验 role.code = super_admin（D4-5）。
 */
@RestController
@RequestMapping("/api/admin/v1/roles")
@RequiredArgsConstructor
public class SystemRoleController {

    private final AdminRoleService adminRoleService;

    /** A-L01 角色卡片列表 */
    @GetMapping
    public ApiResponse<List<RoleCard>> list() {
        requireSuperAdmin();
        return ApiResponse.ok(adminRoleService.list());
    }

    /** A-L02 新增角色 */
    @PostMapping
    @OperationLog(value = "新增", targetType = "角色", targetName = "#request.name")
    public ApiResponse<RoleCard> create(@Valid @RequestBody AdminRoleDtos.CreateRequest request) {
        requireSuperAdmin();
        return ApiResponse.ok(adminRoleService.create(request));
    }

    /** A-L03 删除角色 */
    @DeleteMapping("/{id}")
    @OperationLog(value = "删除", targetType = "角色", targetName = "#id")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        requireSuperAdmin();
        adminRoleService.delete(id);
        return ApiResponse.ok();
    }

    /** A-L04 权限树（roleId 缺省时勾选态全 false） */
    @GetMapping("/permissions/tree")
    public ApiResponse<List<PermissionGroup>> permissionTree(@RequestParam(required = false) Long roleId) {
        requireSuperAdmin();
        return ApiResponse.ok(adminRoleService.permissionTree(roleId));
    }

    /** A-L05 保存角色权限（只传叶子 id，全量覆盖） */
    @PutMapping("/{id}/permissions")
    @OperationLog(value = "修改", targetType = "权限", targetName = "#id")
    public ApiResponse<Void> savePermissions(@PathVariable Long id,
                                             @Valid @RequestBody AdminRoleDtos.SavePermissionsRequest request) {
        requireSuperAdmin();
        adminRoleService.savePermissions(id, request);
        return ApiResponse.ok();
    }

    /** 角色管理仅超管（04 §2.8：不设权限码，仅校验 role.code = super_admin） */
    private void requireSuperAdmin() {
        if (!SecurityUtils.requireUser().isSuperAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
