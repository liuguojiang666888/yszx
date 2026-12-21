package com.yunshu.zhixue.modules.subject.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学科（03 §4.2，内容体系根节点）。
 * uk_subject_name 不引入 delete_flag：逻辑删除后其名称仍视为已占用（03 §6）。
 */
@Data
@TableName("subject")
public class Subject {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 学科名称（全局唯一，删除后占位） */
    private String name;

    /** 图标（Emoji，必填） */
    private String icon;

    /** 学科描述 */
    private String description;

    /** 主题色（预置色板，默认 #000000） */
    private String themeColor;

    /** 排序（越小越靠前，支持上移/下移） */
    private Integer sortOrder;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 逻辑删除：0 未删 / 1 已删 */
    private Integer deleteFlag;
}
