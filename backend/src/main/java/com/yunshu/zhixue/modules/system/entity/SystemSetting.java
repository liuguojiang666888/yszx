package com.yunshu.zhixue.modules.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 系统设置（03 §4.5；key-value，仅 4 键，无 delete_flag） */
@Data
@TableName("system_setting")
public class SystemSetting {

    /** 配置键（04 A-T01~T03 / schema.sql 6.5 种子） */
    public static final String KEY_SITE_NAME = "site_name";
    public static final String KEY_SITE_DESCRIPTION = "site_description";
    public static final String KEY_LOGO_URL = "logo_url";
    public static final String KEY_DEFAULT_AVATAR = "default_avatar";

    /** 恢复默认的初始值（04 A-T03：默认值以代码常量承载，X8） */
    public static final String DEFAULT_SITE_NAME = "云枢智学";

    @TableId(type = IdType.AUTO)
    private Long id;

    private String configKey;

    /** 配置值；NULL=未设置（清空该项即存 NULL） */
    private String configValue;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
