package com.yunshu.zhixue.modules.auth;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.yunshu.zhixue.modules.auth.entity.AdminUser;
import com.yunshu.zhixue.modules.auth.entity.Role;
import com.yunshu.zhixue.modules.auth.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.auth.mapper.RoleMapper;
import com.yunshu.zhixue.modules.auth.service.AdminPermissionQueryService;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.LoginUserLoader;
import com.yunshu.zhixue.security.SecurityConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 管理端库内装载实现（04 §2.8 X9）：按令牌 sub 装载「账号状态 + role.code + 叶子权限码」，
 * 使账号禁用、角色/权限变更立即生效。装载失败（账号被删/禁用）返回 null → 按 10001 处理。
 *
 * <p>替换骨架期 ClaimLoginUserLoader（该类已删除，两 Bean 并存会启动报错）。
 * 学员端装载待 portal auth 模块落地（暂返回 null）。</p>
 */
@Component
@RequiredArgsConstructor
public class AdminLoginUserLoader implements LoginUserLoader {

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final AdminPermissionQueryService permissionQueryService;

    @Override
    public LoginUser load(Long userId, String account, String audience) {
        if (!SecurityConstants.AUD_ADMIN.equals(audience)) {
            // TODO（portal auth 落地）：学员端按 student 表装载
            return null;
        }
        AdminUser user = adminUserMapper.selectById(userId);
        if (user == null || !user.isEnabled()) {
            return null;
        }
        Role role = roleMapper.selectById(user.getRoleId());
        if (role == null) {
            return null;
        }
        return LoginUser.builder()
                .id(user.getId())
                .account(user.getUsername())
                .audience(audience)
                .roleCode(role.getCode())
                .permissions(permissionQueryService.loadLeafPermissionCodes(role))
                .enabled(true)
                .build();
    }
}
