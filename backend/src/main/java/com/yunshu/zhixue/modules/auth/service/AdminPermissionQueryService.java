package com.yunshu.zhixue.modules.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.yunshu.zhixue.modules.auth.entity.Permission;
import com.yunshu.zhixue.modules.auth.entity.Role;
import com.yunshu.zhixue.modules.auth.entity.RolePermission;
import com.yunshu.zhixue.modules.auth.mapper.PermissionMapper;
import com.yunshu.zhixue.modules.auth.mapper.RolePermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端角色/权限查询（04 §2.8 X9、A-A04）：
 * 过滤器装载、profile 回填共用同一口径，保证菜单/按钮与后端校验一致。
 */
@Service
@RequiredArgsConstructor
public class AdminPermissionQueryService {

    private final RolePermissionMapper rolePermissionMapper;
    private final PermissionMapper permissionMapper;

    /** 角色的叶子权限码集合（type=2）；超管直通返回全部叶子权限码（不查 role_permission，A-A04/X1） */
    public Set<String> loadLeafPermissionCodes(Role role) {
        if (role == null) {
            return Set.of();
        }
        if (com.yunshu.zhixue.security.SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
            return allLeafCodes();
        }
        List<RolePermission> bindings = rolePermissionMapper.selectList(
                new QueryWrapper<RolePermission>().eq("role_id", role.getId()));
        if (bindings.isEmpty()) {
            return Set.of();
        }
        List<Long> permissionIds = bindings.stream().map(RolePermission::getPermissionId).toList();
        return permissionMapper.selectBatchIds(permissionIds).stream()
                .filter(p -> Integer.valueOf(Permission.TYPE_LEAF).equals(p.getType()))
                .map(Permission::getCode)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** 全部叶子权限码（超管直通） */
    public Set<String> allLeafCodes() {
        return permissionMapper.selectList(new QueryWrapper<Permission>().eq("type", Permission.TYPE_LEAF))
                .stream()
                .map(Permission::getCode)
                .collect(Collectors.toUnmodifiableSet());
    }
}
