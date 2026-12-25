package com.yunshu.zhixue.modules.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程-学科额外关联（03 §4.2，D3-1：主学科在 course.subject_id，本表存额外学科）。
 * uk_course_subject 不含 delete_flag：编辑须按 (course_id, subject_id) 差量对齐，
 * 已逻辑删除的组合命中目标时复活（delete_flag 置 0），不可先全删再全插。
 */
@Data
@TableName("course_subject")
public class CourseSubject {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long courseId;

    private Long subjectId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 逻辑删除：0 未删 / 1 已删 */
    private Integer deleteFlag;
}
