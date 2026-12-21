package com.yunshu.zhixue.modules.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 后台角色（03 §4.5，预置 super_admin / content_reviewer / operator） */
@Data
@TableName("role")
public class Role {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 角色名称 */
    private String name;

    /** 角色编码（唯一，小写 super_admin） */
    private String code;

    private String description;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleteFlag;
}
