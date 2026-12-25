package com.yunshu.zhixue.modules.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * B 站课程（03 §4.2；课程库无上架/下架状态）。
 * uk_course_bvid 不引入 delete_flag：逻辑删除后其 BV 号仍视为已占用。
 */
@Data
@TableName("course")
public class Course {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 课程名称 */
    private String name;

    /** 封面 URL（外链，可空） */
    private String coverUrl;

    /** 时长（分钟） */
    private Integer durationMinutes;

    /** 来源：1 B站 / 2 其他（附录 C） */
    private Integer source;

    /** 课程链接（可空） */
    private String link;

    /** B 站 BV 号（可空，全表唯一） */
    private String bvid;

    /** 主学科 → subject.id；NULL=「其他学科」（D3-1） */
    private Long subjectId;

    /** 展示排序：导入批次按 Excel 行序写入；NULL=非导入批次（A-C02） */
    private Integer sortOrder;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 逻辑删除：0 未删 / 1 已删 */
    private Integer deleteFlag;
}
