/**
 * course B 站课程库模块（A-C01 ~ A-C08，04 §5.4）。
 *
 * <p>职责：课程统计、筛选列表、增删改与 Excel 两段式批量导入（预览/确认/模板下载）。
 * 课程无上架/下架状态（03 course 表无 status 字段）；被学习路线引用的课程
 * 允许覆盖更新（只改 course 自身字段），删除仍拦截（30007，D3-1 相邻口径）。</p>
 *
 * <p>学科关系（D3-1）：主学科落 {@code course.subject_id}（NULL=其他学科），
 * 额外学科落 {@code course_subject}（差量对齐，不可先全删再全插）。
 * 02 §3.2 规则 3：本模块对 subject / learning_route 表仅只读查询。</p>
 */
package com.yunshu.zhixue.modules.course;
