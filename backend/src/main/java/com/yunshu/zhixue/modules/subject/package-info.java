/**
 * subject 学科与阶段模块（02 §4.3）——【已实现】。
 *
 * <p>职责：学科与阶段管理（A-S01~A-S11，04 §5.3），内容体系根节点（02 §3.2 规则 3：
 * 共享底座只读不改——question / interviewbank / route / course 依赖本模块但不得修改其数据）。</p>
 *
 * <p>实现说明：统计经 {@code SubjectStatsMapper} 只读聚合（过渡方案，course/question/route
 * 模块 Service 就绪后迁移为跨模块调用）；权限码 subject:view/add/edit/delete，阶段随学科权限点。</p>
 */
package com.yunshu.zhixue.modules.subject;
