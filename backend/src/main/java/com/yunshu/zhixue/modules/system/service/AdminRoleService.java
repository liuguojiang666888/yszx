package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.auth.entity.AdminUser;
import com.yunshu.zhixue.modules.auth.entity.Permission;
import com.yunshu.zhixue.modules.auth.entity.Role;
import com.yunshu.zhixue.modules.auth.entity.RolePermission;
import com.yunshu.zhixue.modules.auth.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.auth.mapper.PermissionMapper;
import com.yunshu.zhixue.modules.auth.mapper.RoleMapper;
import com.yunshu.zhixue.modules.auth.mapper.RolePermissionMapper;
import com.yunshu.zhixue.modules.auth.service.AdminPermissionQueryService;
import com.yunshu.zhixue.modules.system.dto.AdminRoleDtos;
import com.yunshu.zhixue.modules.system.dto.AdminRoleDtos.PermissionGroup;
import com.yunshu.zhixue.modules.system.dto.AdminRoleDtos.PermissionItem;
import com.yunshu.zhixue.modules.system.dto.AdminRoleDtos.RoleCard;
import com.yunshu.zhixue.security.SecurityConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色权限管理（A-L01 ~ A-L05，04 §5.10）：仅超级管理员可访问（D4-5，不设权限码）。
 * 组节点授权行由保存事务按「组内 ≥1 叶子被授权即授组」自动补齐/移除（X5）。
 */
@Service
@RequiredArgsConstructor
public class AdminRoleService {

    private static final int CODE_ROLE_EXISTS = 30001;
    private static final int CODE_ROLE_HAS_USERS = 30003;
    private static final int CODE_PROTECTED = 30004;
    private static final int CODE_SAVE_FAILED = 30008;

    private final RoleMapper roleMapper;
    private final AdminUserMapper adminUserMapper;
    private final PermissionMapper permissionMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final AdminPermissionQueryService permissionQueryService;

    /** A-L01 角色卡片列表（名称/编码/用户数/描述/权限标签） */
    public List<RoleCard> list() {
        List<Role> roles = roleMapper.selectList(new QueryWrapper<Role>().orderByAsc("id"));
        if (roles.isEmpty()) {
            return List.of();
        }
        // 用户数一次 GROUP BY 查询，规避 N+1
        Map<Long, Long> userCounts = adminUserMapper.countGroupByRole().stream()
                .collect(Collectors.toMap(
                        AdminUserMapper.RoleUserCount::getRoleId,
                        AdminUserMapper.RoleUserCount::getCnt,
                        (a, b) -> a));

        return roles.stream().map(role -> {
            Set<String> permissions = permissionQueryService.loadLeafPermissionCodes(role);
            return new RoleCard(role.getId(), role.getName(), role.getCode(), role.getDescription(),
                    userCounts.getOrDefault(role.getId(), 0L),
                    SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode()),
                    permissions.stream().sorted().toList());
        }).toList();
    }

    /** A-L02 新增角色（编码唯一 30001） */
    @Transactional
    public RoleCard create(AdminRoleDtos.CreateRequest request) {
        if (roleMapper.countByCodeIncludingDeleted(request.getCode().trim(), null) > 0) {
            throw new BizException(CODE_ROLE_EXISTS, HttpStatus.CONFLICT, "角色编码已存在");
        }
        Role role = new Role();
        role.setName(request.getName().trim());
        role.setCode(request.getCode().trim());
        role.setDescription(request.getDescription());
        roleMapper.insert(role);
        return new RoleCard(role.getId(), role.getName(), role.getCode(), role.getDescription(),
                0L, false, List.of());
    }

    /** A-L03 删除角色（下有用户 30003；超管角色 30004） */
    @Transactional
    public void delete(Long id) {
        Role role = requireRole(id);
        if (SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "超级管理员角色不可删除");
        }
        Long userCount = adminUserMapper.selectCount(new QueryWrapper<AdminUser>().eq("role_id", id));
        if (userCount != null && userCount > 0) {
            throw new BizException(CODE_ROLE_HAS_USERS, HttpStatus.CONFLICT, "角色下存在用户，不可删除");
        }
        rolePermissionMapper.delete(new QueryWrapper<RolePermission>().eq("role_id", id));
        roleMapper.deleteById(id);
    }

    /** A-L04 权限树（9 组 33 叶子，含角色勾选态；组节点不下发 checked，X5） */
    public List<PermissionGroup> permissionTree(Long roleId) {
        final Set<Long> checkedLeafIds = loadCheckedLeafIds(roleId);
        List<Permission> all = permissionMapper.selectList(new QueryWrapper<Permission>()
                .orderByAsc("sort_order").orderByAsc("id"));
        Map<Long, List<Permission>> leavesByGroup = all.stream()
                .filter(p -> p.getParentId() != null && Integer.valueOf(Permission.TYPE_LEAF).equals(p.getType()))
                .collect(Collectors.groupingBy(Permission::getParentId));

        return all.stream()
                .filter(p -> p.getParentId() == null)
                .sorted((a, b) -> Integer.compare(
                        a.getSortOrder() != null ? a.getSortOrder() : 0,
                        b.getSortOrder() != null ? b.getSortOrder() : 0))
                .map(group -> {
                    List<PermissionItem> leaves = leavesByGroup.getOrDefault(group.getId(), List.of()).stream()
                            .map(leaf -> new PermissionItem(leaf.getId(), leaf.getName(), leaf.getCode(),
                                    checkedLeafIds.contains(leaf.getId())))
                            .toList();
                    return new PermissionGroup(group.getId(), group.getName(), group.getCode(), leaves);
                })
                .toList();
    }

    /** A-L05 保存角色权限：只收叶子 id，全量覆盖 + 组节点行自动补齐（X5）；超管角色 30004 */
    @Transactional
    public void savePermissions(Long roleId, AdminRoleDtos.SavePermissionsRequest request) {
        Role role = requireRole(roleId);
        if (SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "超级管理员角色权限不可编辑");
        }
        List<Permission> all = permissionMapper.selectList(new QueryWrapper<Permission>());
        Map<Long, Permission> permissionById = all.stream()
                .collect(Collectors.toMap(Permission::getId, p -> p, (a, b) -> a));

        Set<Long> leafIds = new HashSet<>(request.getPermissionIds());
        // 入参必须全部是存在的叶子权限，否则按保存失败处理（30008）
        boolean valid = leafIds.stream().allMatch(id -> {
            Permission p = permissionById.get(id);
            return p != null && Integer.valueOf(Permission.TYPE_LEAF).equals(p.getType());
        });
        if (!valid) {
            throw new BizException(CODE_SAVE_FAILED, HttpStatus.BAD_REQUEST, "权限保存失败：含无效权限项");
        }

        // 组节点行：组内 ≥1 叶子被授权即保留（X5，与 schema.sql 6.4 种子语义一致）
        Set<Long> groupIds = all.stream()
                .filter(p -> p.getParentId() == null)
                .map(Permission::getId)
                .collect(Collectors.toSet());
        Set<Long> authorizedGroupIds = all.stream()
                .filter(p -> p.getParentId() != null
                        && Integer.valueOf(Permission.TYPE_LEAF).equals(p.getType())
                        && leafIds.contains(p.getId()))
                .map(Permission::getParentId)
                .filter(groupIds::contains)
                .collect(Collectors.toSet());

        rolePermissionMapper.delete(new QueryWrapper<RolePermission>().eq("role_id", roleId));
        List<RolePermission> rows = new ArrayList<>();
        leafIds.forEach(leafId -> rows.add(binding(roleId, leafId)));
        authorizedGroupIds.forEach(groupId -> rows.add(binding(roleId, groupId)));
        // 批量插入（单事务内两次批量操作，失败即回滚 → 30008 由异常冒泡）
        try {
            rows.forEach(rolePermissionMapper::insert);
        } catch (RuntimeException e) {
            throw new BizException(CODE_SAVE_FAILED, HttpStatus.BAD_REQUEST, "权限保存失败");
        }
    }

    // —— 私有方法 ——

    /** 角色已授权的叶子权限 id 集合（roleId 为空返回空集） */
    private Set<Long> loadCheckedLeafIds(Long roleId) {
        if (roleId == null) {
            return Set.of();
        }
        requireRole(roleId);
        return rolePermissionMapper.selectList(new QueryWrapper<RolePermission>().eq("role_id", roleId))
                .stream().map(RolePermission::getPermissionId).collect(Collectors.toSet());
    }

    private Role requireRole(Long id) {
        Role role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在");
        }
        return role;
    }

    private RolePermission binding(Long roleId, Long permissionId) {
        RolePermission row = new RolePermission();
        row.setRoleId(roleId);
        row.setPermissionId(permissionId);
        return row;
    }
}
