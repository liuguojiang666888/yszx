package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.TimeConverter;
import com.yunshu.zhixue.modules.auth.entity.AdminUser;
import com.yunshu.zhixue.modules.auth.entity.Role;
import com.yunshu.zhixue.modules.auth.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.auth.mapper.RoleMapper;
import com.yunshu.zhixue.modules.system.dto.AdminUserRequests;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.RecentOperation;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.ResetPasswordResponse;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.RoleOption;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.UserDetail;
import com.yunshu.zhixue.modules.system.dto.AdminUserResponses.UserRow;
import com.yunshu.zhixue.modules.system.entity.SystemSetting;
import com.yunshu.zhixue.modules.system.mapper.SystemSettingMapper;
import com.yunshu.zhixue.support.operationlog.OperationLogRecord;
import com.yunshu.zhixue.support.operationlog.OperationLogRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 后台用户管理（A-M01 ~ A-M09，04 §5.9）。
 * 内置超管保护与「不得对自己禁用/删除」（X6）在此统一把关。
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    /** 管理端错误码（04 附录 B） */
    private static final int CODE_USERNAME_EXISTS = 30001;
    private static final int CODE_MOBILE_EXISTS = 30002;
    private static final int CODE_PROTECTED = 30004;

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final SystemSettingMapper systemSettingMapper;
    private final OperationLogRecordMapper operationLogRecordMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 04 Q9：部署期默认密码（A-M07 重置用） */
    @Value("${app.default-password:}")
    private String defaultPassword;

    /** A-M01 列表（用户名/手机号 keyword、角色、状态筛选；page 从 1 起） */
    public IPage<UserRow> list(String keyword, Long roleId, Integer status, long page, long pageSize) {
        QueryWrapper<AdminUser> wrapper = new QueryWrapper<AdminUser>()
                .orderByDesc("created_at")
                .orderByDesc("id");
        if (keyword != null && !keyword.isBlank()) {
            String like = keyword.trim();
            wrapper.and(w -> w.like("username", like).or().like("mobile", like));
        }
        if (roleId != null) {
            wrapper.eq("role_id", roleId);
        }
        if (status != null) {
            wrapper.eq("status", status);
        }
        IPage<AdminUser> result = adminUserMapper.selectPage(new Page<>(page, pageSize), wrapper);
        // 角色名一次 IN 查询后映射，规避 N+1（Java 规范 §9）
        Map<Long, String> roleNames = roleNameMap(
                result.getRecords().stream().map(AdminUser::getRoleId).toList(), roleMapper);
        return result.convert(user -> toRow(user, roleNames.get(user.getRoleId())));
    }

    /** A-M02 新增后台用户（角色不可为超管；用户名/手机号唯一 30001/30002） */
    @Transactional
    public UserRow create(AdminUserRequests.CreateRequest request) {
        Role role = requireAssignableRole(request.getRoleId());
        requireUsernameAvailable(request.getUsername(), null);
        requireMobileAvailable(request.getMobile(), null);

        AdminUser user = new AdminUser();
        user.setUsername(request.getUsername().trim());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setMobile(request.getMobile());
        user.setEmail(blankToNull(request.getEmail()));
        user.setRoleId(role.getId());
        user.setStatus(request.getStatus());
        user.setIsBuiltin(0);
        adminUserMapper.insert(user);
        return toRow(user, roleNameOf(role));
    }

    /** A-M03 编辑用户（内置账号角色只读；不能把自己置为禁用，X6） */
    @Transactional
    public UserRow update(Long id, AdminUserRequests.UpdateRequest request) {
        AdminUser user = requireUser(id);
        requireUsernameAvailable(request.getUsername(), id);
        requireMobileAvailable(request.getMobile(), id);

        Role role = requireAssignableRole(request.getRoleId());
        if (user.getIsBuiltin() == 1 && !Objects.equals(user.getRoleId(), role.getId())) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "内置账号角色不可修改");
        }
        if (isSelf(id) && Integer.valueOf(0).equals(request.getStatus())) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "不能禁用当前登录账号");
        }

        user.setUsername(request.getUsername().trim());
        user.setMobile(request.getMobile());
        // email：null=不修改；空串=清空（updateById 忽略 null，清空须显式 set）
        boolean emailCleared = request.getEmail() != null && request.getEmail().isBlank();
        if (!emailCleared) {
            user.setEmail(blankToNull(request.getEmail()));
        }
        user.setRoleId(role.getId());
        user.setStatus(request.getStatus());
        if (request.getNewPassword() != null && !request.getNewPassword().isBlank()) {
            if (request.getNewPassword().length() < 6 || request.getNewPassword().length() > 20) {
                throw new BizException(ErrorCode.VALIDATION_FAILED, "密码长度须为 6~20 位");
            }
            user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        }
        adminUserMapper.updateById(user);
        if (emailCleared) {
            // 显式 set 写 NULL（updateById 忽略 null 字段）
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<AdminUser> wrapper =
                    new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<>();
            wrapper.eq("id", id).set("email", null);
            adminUserMapper.update(null, wrapper);
            user.setEmail(null);
        }
        return toRow(user, roleNameOf(role));
    }

    /** A-M04 批量启用/禁用（目标含当前登录账号且禁用 → 30004，X6） */
    @Transactional
    public void batchStatus(AdminUserRequests.BatchStatusRequest request) {
        if (!Integer.valueOf(0).equals(request.getStatus()) && !Integer.valueOf(1).equals(request.getStatus())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED);
        }
        if (Integer.valueOf(0).equals(request.getStatus())
                && request.getIds().stream().anyMatch(this::isSelf)) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "不能禁用当前登录账号");
        }
        AdminUser patch = new AdminUser();
        patch.setStatus(request.getStatus());
        adminUserMapper.update(patch, new QueryWrapper<AdminUser>().in("id", request.getIds()));
    }

    /** A-M05 删除用户（逻辑删除；内置账号/自己不可删，X6） */
    @Transactional
    public void delete(Long id) {
        AdminUser user = requireUser(id);
        requireDeletable(user);
        adminUserMapper.deleteById(id);
    }

    /** A-M06 批量删除（任一目标受保护则整体拒绝） */
    @Transactional
    public void batchDelete(AdminUserRequests.BatchDeleteRequest request) {
        List<AdminUser> users = adminUserMapper.selectBatchIds(request.getIds());
        if (users.size() != request.getIds().stream().distinct().count()) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        users.forEach(this::requireDeletable);
        adminUserMapper.deleteBatchIds(request.getIds());
    }

    /** A-M07 重置为部署期默认密码，明文仅回传一次（X4） */
    public ResetPasswordResponse resetPassword(Long id) {
        requireUser(id);
        if (defaultPassword == null || defaultPassword.isBlank()) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "服务器未配置默认密码，请联系运维");
        }
        AdminUser patch = new AdminUser();
        patch.setId(id);
        patch.setPasswordHash(passwordEncoder.encode(defaultPassword));
        adminUserMapper.updateById(patch);
        return new ResetPasswordResponse(defaultPassword);
    }

    /** A-M08 详情 + 头像（default_avatar）+ 最近 10 条操作 */
    public UserDetail detail(Long id) {
        AdminUser user = requireUser(id);
        UserRow row = toRow(user);
        SystemSetting avatar = systemSettingMapper.selectOne(new QueryWrapper<SystemSetting>()
                .eq("config_key", SystemSetting.KEY_DEFAULT_AVATAR).last("LIMIT 1"));
        List<RecentOperation> recentOps = operationLogRecordMapper.selectList(
                        new QueryWrapper<OperationLogRecord>()
                                .eq("user_id", id)
                                .orderByDesc("created_at")
                                .orderByDesc("id")
                                .last("LIMIT 10"))
                .stream()
                .map(op -> new RecentOperation(op.getId(), op.getAction(), op.getTargetType(),
                        op.getTargetName(), TimeConverter.toDisplay(op.getCreatedAt())))
                .collect(Collectors.toList());
        String avatarUrl = avatar != null ? avatar.getConfigValue() : null;
        return new UserDetail(row, avatarUrl, recentOps);
    }

    /** A-M09 角色下拉选项（排除超管角色，X2） */
    public List<RoleOption> roleOptions() {
        return roleMapper.selectList(new QueryWrapper<Role>()
                        .orderByAsc("id"))
                .stream()
                .filter(r -> !com.yunshu.zhixue.security.SecurityConstants.ROLE_SUPER_ADMIN.equals(r.getCode()))
                .map(r -> new RoleOption(r.getId(), r.getName(), r.getCode()))
                .collect(Collectors.toList());
    }

    // —— 私有方法 ——

    private AdminUser requireUser(Long id) {
        AdminUser user = adminUserMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    /** 角色必须存在且不可为超管（A-M02 角色不可为超管） */
    private Role requireAssignableRole(Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "角色不存在");
        }
        if (com.yunshu.zhixue.security.SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "不能为用户分配超级管理员角色");
        }
        return role;
    }

    private void requireUsernameAvailable(String username, Long excludeId) {
        if (adminUserMapper.countByUsernameIncludingDeleted(username.trim(), excludeId) > 0) {
            throw new BizException(CODE_USERNAME_EXISTS, HttpStatus.CONFLICT, "用户名已存在");
        }
    }

    private void requireMobileAvailable(String mobile, Long excludeId) {
        if (adminUserMapper.countByMobileIncludingDeleted(mobile, excludeId) > 0) {
            throw new BizException(CODE_MOBILE_EXISTS, HttpStatus.CONFLICT, "手机号已存在");
        }
    }

    /** 内置账号与当前登录账号受保护（X6） */
    private void requireDeletable(AdminUser user) {
        if (user.getIsBuiltin() == 1) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "内置账号不可删除");
        }
        if (isSelf(user.getId())) {
            throw new BizException(CODE_PROTECTED, HttpStatus.CONFLICT, "不能删除当前登录账号");
        }
    }

    private boolean isSelf(Long id) {
        return Objects.equals(com.yunshu.zhixue.security.SecurityUtils.requireUser().getId(), id);
    }

    private String roleNameOf(Role role) {
        return role != null ? role.getName() : null;
    }

    private UserRow toRow(AdminUser user) {
        Role role = roleMapper.selectById(user.getRoleId());
        return toRow(user, roleNameOf(role));
    }

    /** 组装列表行（角色名由批量映射填充，避免 N+1） */
    private UserRow toRow(AdminUser user, String roleName) {
        return new UserRow(user.getId(), user.getUsername(), user.getMobile(), user.getEmail(),
                user.getRoleId(), roleName, user.getStatus(), user.getIsBuiltin(),
                TimeConverter.toDisplay(user.getLastLoginAt()),
                TimeConverter.toDisplay(user.getCreatedAt()));
    }

    /** 批量取角色名：一次 IN 查询（N+1 规避，Java 规范 §9） */
    public static Map<Long, String> roleNameMap(List<Long> roleIds, RoleMapper mapper) {
        if (roleIds.isEmpty()) {
            return Map.of();
        }
        return mapper.selectBatchIds(roleIds.stream().filter(Objects::nonNull).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Role::getId, Role::getName, (a, b) -> a));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
