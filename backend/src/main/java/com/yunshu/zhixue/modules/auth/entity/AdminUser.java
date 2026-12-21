package com.yunshu.zhixue.modules.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台用户（03 §4.5；与学员账号体系独立）。
 * 业务唯一键 uk_admin_user_username / uk_admin_user_mobile 不引入 delete_flag，
 * 逻辑删除后其值仍视为已占用（03 阶段 5 评审 A1）。
 */
@Data
@TableName("admin_user")
public class AdminUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户名（登录账号，活跃行唯一） */
    private String username;

    /** BCrypt 哈希 */
    private String passwordHash;

    /** 手机号（活跃行唯一，可空） */
    private String mobile;

    /** 邮箱（选填） */
    private String email;

    /** 逻辑外键 → role.id（单角色） */
    private Long roleId;

    /** 状态：1 已启用 / 0 已禁用 */
    private Integer status;

    /** 内置账号：1 是（超管，不可删除/不可改角色） */
    private Integer isBuiltin;

    /** 最后登录（UTC） */
    private LocalDateTime lastLoginAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 逻辑删除：0 未删 / 1 已删 */
    private Integer deleteFlag;

    public boolean isEnabled() {
        return Integer.valueOf(1).equals(status);
    }
}
