package com.yunshu.zhixue.modules.auth;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.yunshu.zhixue.modules.auth.entity.AdminUser;
import com.yunshu.zhixue.modules.auth.entity.Role;
import com.yunshu.zhixue.modules.auth.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.auth.mapper.RoleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 内置超级管理员初始化（03 §9-5 / 04 Q9）：
 * <ul>
 *   <li>取应用配置 {@code app.default-password}（环境变量 APP_DEFAULT_PASSWORD）编码为 BCrypt；</li>
 *   <li>内置账号不存在 → 创建（username=admin，角色 super_admin）；</li>
 *   <li>已存在但密码哈希非合法 BCrypt（种子占位值）→ 重置为默认密码；</li>
 *   <li>哈希合法（管理员已改密）→ 不改写；配置未填 → 告警跳过，该账号补齐配置前无法登录。</li>
 * </ul>
 * 明文不入库；管理员自行改密后重启不会被重置。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BuiltinAdminInitializer implements ApplicationRunner {

    private static final String BUILTIN_USERNAME = "admin";

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;

    @Value("${app.default-password:}")
    private String defaultPassword;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public void run(ApplicationArguments args) {
        AdminUser builtin = adminUserMapper.selectOne(new QueryWrapper<AdminUser>()
                .eq("is_builtin", 1).last("LIMIT 1"));

        if (builtin == null) {
            if (defaultPassword.isBlank()) {
                log.warn("内置管理员不存在且未配置 app.default-password，跳过初始化（该账号补齐配置前无法登录）");
                return;
            }
            Role superAdmin = roleMapper.selectOne(new QueryWrapper<Role>()
                    .eq("code", SecurityRoleConstants.SUPER_ADMIN).last("LIMIT 1"));
            if (superAdmin == null) {
                log.warn("未找到 super_admin 角色（schema.sql 种子未执行？），跳过内置管理员初始化");
                return;
            }
            AdminUser user = new AdminUser();
            user.setUsername(BUILTIN_USERNAME);
            user.setPasswordHash(passwordEncoder.encode(defaultPassword));
            user.setRoleId(superAdmin.getId());
            user.setStatus(1);
            user.setIsBuiltin(1);
            adminUserMapper.insert(user);
            log.info("已创建内置超级管理员账号：{}（密码来自应用配置 app.default-password）", BUILTIN_USERNAME);
            return;
        }

        if (isBcrypt(builtin.getPasswordHash())) {
            return; // 管理员已初始化/已改密，不改写
        }
        if (defaultPassword.isBlank()) {
            log.warn("内置管理员密码哈希未初始化，且未配置 app.default-password，跳过（该账号补齐配置前无法登录）");
            return;
        }
        builtin.setPasswordHash(passwordEncoder.encode(defaultPassword));
        adminUserMapper.updateById(builtin);
        log.info("已为内置超级管理员账号 {} 生成有效密码哈希（占位值重置）", BUILTIN_USERNAME);
    }

    /** 种子占位哈希非法 BCrypt，以格式判定是否已初始化（03 §9-5） */
    private boolean isBcrypt(String hash) {
        if (hash == null || hash.length() != 60) {
            return false;
        }
        return hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$");
    }

    /** 角色编码常量（与 schema.sql 6.2 种子一致，小写 super_admin，X1） */
    private static final class SecurityRoleConstants {
        private static final String SUPER_ADMIN = "super_admin";
    }
}
