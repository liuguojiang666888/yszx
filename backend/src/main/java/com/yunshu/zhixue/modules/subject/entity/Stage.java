package com.yunshu.zhixue.modules.subject.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 阶段（03 §4.2，题目挂载层级，学科一对多）。
 * uk_stage_subject_name 不引入 delete_flag：同学科内逻辑删除后其名称仍视为已占用。
 */
@Data
@TableName("stage")
public class Stage {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 逻辑外键 → subject.id */
    private Long subjectId;

    /** 阶段名称（同学科内唯一，删除后占位） */
    private String name;

    /** 图标（可空，留空由前端兜底显示） */
    private String icon;

    /** 排序（越小越靠前，支持上移/下移） */
    private Integer sortOrder;

    /** 状态：1 启用 / 0 禁用 */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 逻辑删除：0 未删 / 1 已删 */
    private Integer deleteFlag;
}
