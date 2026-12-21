package com.yunshu.zhixue.modules.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 权限点（03 §4.5；两层级：组节点 type=1 + 叶子 type=2） */
@Data
@TableName("permission")
public class Permission {

    /** 叶子权限点类型值（04 A-A04：permissions[] 只取 type=2） */
    public static final int TYPE_LEAF = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父节点 → permission.id（NULL=组节点） */
    private Long parentId;

    private String name;

    /** 权限编码（唯一，如 question:view；组节点为模块名如 question） */
    private String code;

    /** 类型：1 组（菜单级）/ 2 操作点 */
    private Integer type;

    private Integer sortOrder;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleteFlag;
}
