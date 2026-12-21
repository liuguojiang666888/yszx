-- ============================================================================
-- 云枢智学 数据库建表脚本（设计阶段唯一产物）
-- 依据：docs/design/03.数据库设计.md（重写版，23 张表，字段/索引/枚举/删除策略以其为准）
--       docs/design/04.API接口设计.md 附录 A（权限 id 官方编号）/ 附录 C（枚举=API 取值）
-- 环境：MySQL 8.0 · InnoDB · 库名 yszx · utf8mb4 / utf8mb4_0900_ai_ci
-- 约定：
--   1) 禁止物理外键：表间以 <实体>_id 逻辑关联，关联校验与删除保护在应用层 service 事务内完成
--   2) 主键统一 id BIGINT UNSIGNED AUTO_INCREMENT；时间 DATETIME 统一 UTC 存储（脚本固定会话时区）
--   3) 逻辑删除：业务表统一 delete_flag TINYINT NOT NULL DEFAULT 0（MyBatis-Plus 逻辑删除插件）
--      例外三表无 delete_flag：operation_log / role_permission / system_setting（03 §6，D3-3/D3-5）
--   4) 逻辑删除 × 业务唯一 = 「删除后占位」（阶段 5 评审 A1 方案②）：唯一键不引入 delete_flag，
--      已删除记录的业务值继续占用，新增命中时由应用层返回冲突错误码
--      （10004 资源冲突 / 20001 联系方式被占用 / 30001 名称已存在 / 30002 手机号已存在）
--   5) 权限 id 采用 04 附录 A 官方编号（叶子 11-79 分段，22 号 interviewbank:upload 已删除、
--      编号不复用不重排）；9 个组节点 id 取 1-9（04 未规定组节点 id，避开叶子编号与 22 空缺）
--   6) 种子数据分节编号 6.1-6.5，与 04 文档对 schema.sql 6.2（角色）/6.4（角色授权）/6.5（系统设置）的引用一致
-- ============================================================================

SET NAMES utf8mb4;
SET time_zone = '+00:00';   -- UTC：DATETIME 默认值与 ON UPDATE 均按 UTC 生成

CREATE DATABASE IF NOT EXISTS `yszx`
  DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `yszx`;

-- ============================================================================
-- 1. student 学员表（03 §4.1）
-- ============================================================================
CREATE TABLE `student` (
  `id`                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `mobile`               VARCHAR(11)  NOT NULL COMMENT '手机号（11 位），登录账号',
  `password_hash`        VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希',
  `nickname`             VARCHAR(50)  NOT NULL COMMENT '用户名（个人中心可编辑，注册时应用层赋默认值）',
  `avatar`               VARCHAR(500)          DEFAULT NULL COMMENT '头像 URL（MinIO）',
  `email`                VARCHAR(100)          DEFAULT NULL COMMENT '邮箱（uk_student_email 唯一，允许多行 NULL）',
  `gender`               TINYINT      NOT NULL DEFAULT 0 COMMENT '性别：0 保密 / 1 男 / 2 女',
  `preferred_subject_id` BIGINT UNSIGNED       DEFAULT NULL COMMENT '偏好学科 → subject.id（新手引导选择，D3-4）',
  `guide_finished`       TINYINT      NOT NULL DEFAULT 0 COMMENT '新手引导是否已看完（D3-4）：0 否 / 1 是',
  `status`               TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1 已启用 / 0 已禁用',
  `last_login_at`        DATETIME              DEFAULT NULL COMMENT '最后登录（UTC）',
  `created_at`           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC，注册时间）',
  `updated_at`           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag`          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_mobile` (`mobile`),
  UNIQUE KEY `uk_student_email` (`email`),
  KEY `idx_student_created_at` (`created_at`),
  KEY `idx_student_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员（前台注册，双通道登录标识）';

-- ============================================================================
-- 2. subject 学科表（03 §4.2）
-- ============================================================================
CREATE TABLE `subject` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        VARCHAR(50)  NOT NULL COMMENT '学科名称（活跃行唯一，删除后占位）',
  `icon`        VARCHAR(50)  NOT NULL COMMENT '图标（Emoji，必填）',
  `description` VARCHAR(255) NOT NULL COMMENT '学科描述',
  `theme_color` VARCHAR(20)  NOT NULL DEFAULT '#000000' COMMENT '主题色（预置色板，默认黑）',
  `sort_order`  INT          NOT NULL DEFAULT 0 COMMENT '排序（越小越靠前，支持上移/下移）',
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_subject_name` (`name`),
  KEY `idx_subject_sort` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学科（8 个 AI 学科种子，面试方向复用本表）';

-- ============================================================================
-- 3. stage 阶段表（03 §4.2）
-- ============================================================================
CREATE TABLE `stage` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `subject_id`  BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → subject.id',
  `name`        VARCHAR(50) NOT NULL COMMENT '阶段名称（同学科内唯一）',
  `icon`        VARCHAR(50)          DEFAULT NULL COMMENT '图标（留空由应用层默认）',
  `sort_order`  INT         NOT NULL DEFAULT 0 COMMENT '排序（越小越靠前）',
  `status`      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1 启用 / 0 禁用',
  `created_at`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stage_subject_name` (`subject_id`, `name`),
  KEY `idx_stage_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='阶段（题目挂载层级，学科一对多）';

-- ============================================================================
-- 4. course B 站课程库（03 §4.2；课程库无上架/下架状态）
-- ============================================================================
CREATE TABLE `course` (
  `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`             VARCHAR(100) NOT NULL COMMENT '课程名称',
  `cover_url`        VARCHAR(500)          DEFAULT NULL COMMENT '封面 URL（外链）',
  `duration_minutes` INT          NOT NULL DEFAULT 0 COMMENT '时长（分钟），展示转 小时:分钟',
  `source`           TINYINT      NOT NULL DEFAULT 1 COMMENT '来源：1 B站 / 2 其他',
  `link`             VARCHAR(500)          DEFAULT NULL COMMENT '课程链接',
  `bvid`             VARCHAR(20)           DEFAULT NULL COMMENT 'B 站 BV 号（非 B 站来源为空；活跃行唯一，删除后占位）',
  `subject_id`       BIGINT UNSIGNED       DEFAULT NULL COMMENT '主学科 → subject.id；NULL=「其他学科」兜底（D3-1）',
  `sort_order`       INT                    DEFAULT NULL COMMENT '展示排序：批量导入按 Excel 行序写入（新增与覆盖更新均重排）；NULL=非导入批次，列表置于导入批次之后（保持最新在前）',
  `created_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_bvid` (`bvid`),
  KEY `idx_course_subject` (`subject_id`),
  KEY `idx_course_source` (`source`),
  KEY `idx_course_sort` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='B 站课程库（可被多条路线引用，无上下架状态）';

-- ============================================================================
-- 5. course_subject 课程-学科多学科关联表（03 §4.2，D3-1：主学科在 course.subject_id，本表存额外学科）
-- ============================================================================
CREATE TABLE `course_subject` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `course_id`   BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → course.id',
  `subject_id`  BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → subject.id（额外关联学科）',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删（编辑时按 course_id+subject_id 差量对齐，不可先全删再全插）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_subject` (`course_id`, `subject_id`),
  KEY `idx_course_subject_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程-学科多学科关联（额外学科；「其他学科」不入本表）';

-- ============================================================================
-- 6. question 题库题目表（03 §4.2）
-- ============================================================================
CREATE TABLE `question` (
  `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stage_id`      BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → stage.id',
  `type`          TINYINT  NOT NULL COMMENT '题型：1 单选 / 2 多选 / 3 判断 / 4 简答',
  `difficulty`    TINYINT  NOT NULL DEFAULT 2 COMMENT '难度：1 简单 / 2 中等 / 3 困难',
  `content`       TEXT     NOT NULL COMMENT '题干',
  `answer`        TEXT              DEFAULT NULL COMMENT '判断题「正确/错误」文本；简答参考答案（保留换行、可留空）；单选/多选 NULL（正确项在选项表）；管理端表单可录入修改（D4-15）',
  `analysis`      TEXT              DEFAULT NULL COMMENT '解析',
  `tags`          VARCHAR(255)      DEFAULT NULL COMMENT '标签，逗号分隔多标签（仅展示，无筛选/统计需求不建标签表；需求明文的多值拼接例外，D4-13）',
  `status`        TINYINT  NOT NULL DEFAULT 3 COMMENT '状态：1 已上架 / 2 已下架 / 3 待审核 / 4 草稿（预留不启用）/ 5 已驳回；新增默认待审核',
  `reject_reason` VARCHAR(255)      DEFAULT NULL COMMENT '驳回原因（审核不通过写入；审核通过或重新提交时清空，D4-9）',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`   TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删（被作答/错题引用时仍可删，明细不清理，A7）',
  PRIMARY KEY (`id`),
  KEY `idx_question_stage` (`stage_id`),
  KEY `idx_question_status` (`status`),
  KEY `idx_question_type_difficulty` (`type`, `difficulty`),
  KEY `idx_question_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='刷题题目（四题型，挂载阶段，状态机五态）；答题统计由 practice_record 聚合';

-- ============================================================================
-- 7. question_option 题目选项表（03 §4.2；判断/简答无选项行）
-- ============================================================================
CREATE TABLE `question_option` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `question_id` BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → question.id',
  `option_key`  VARCHAR(4)  NOT NULL COMMENT '选项键 A/B/C/D/E/F（最多 6 项、从 A 起连续无空洞，D4-13）',
  `option_text` VARCHAR(500) NOT NULL COMMENT '选项内容',
  `is_correct`  TINYINT NOT NULL DEFAULT 0 COMMENT '是否正确：1 是 / 0 否（至少 1 个正确项，应用层校验）',
  `sort_order`  INT     NOT NULL DEFAULT 0 COMMENT '选项排序',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除（编辑时按 option_key 差量对齐，uk 不含 delete_flag，不可先全删再全插）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_question_option` (`question_id`, `option_key`),
  KEY `idx_question_option_qid` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目选项（2~6 项 A~F；单选恰 1 正确、多选 ≥1 正确）';

-- ============================================================================
-- 8. interview_question 面试题库表（03 §4.2，D3-2）
-- ============================================================================
CREATE TABLE `interview_question` (
  `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `subject_id`       BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → subject.id（唯一归属维度，A2/A3）',
  `content`          TEXT NOT NULL COMMENT '题干',
  `reference_answer` TEXT     DEFAULT NULL COMMENT '参考答案（可留空）',
  `topic`            VARCHAR(50) DEFAULT NULL COMMENT '主题（NULL=未分类；自由输入、不比对词表，LIKE 模糊匹配筛选，D4-20/D4-21）',
  `difficulty`       TINYINT NOT NULL DEFAULT 2 COMMENT '难度：1 简单 / 2 中等 / 3 困难（默认中等）',
  `tags`             VARCHAR(255) DEFAULT NULL COMMENT '标签，逗号分隔',
  `source_type`      TINYINT NOT NULL DEFAULT 2 COMMENT '来源：1 知识库文档解析（历史值，不再产生）/ 2 手工录入 / 3 手动导入 Excel（枚举不重排，默认 2，D4-17）',
  `source_doc_name`  VARCHAR(255) DEFAULT NULL COMMENT '来源文档名（Excel 场景为上传文件名；文件不入库仅留名）',
  `source_seq`       INT          DEFAULT NULL COMMENT '文档内第 N 题（Excel 数据行序号，表头不计、从 1 起，D4-16）',
  `status`           TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 已上架 / 2 已下架（默认已上架，D3-2）',
  `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`      TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  KEY `idx_interview_question_subject_status` (`subject_id`, `status`),
  KEY `idx_interview_question_topic` (`topic`),
  KEY `idx_interview_question_difficulty` (`difficulty`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 面试题（按学科归属，来源=手工/Excel 文件名+行序号）';

-- ============================================================================
-- 9. interview_topic 面试题主题词表（03 §4.2；本轮词表维护搁置 D4-21，表结构保留）
-- ============================================================================
CREATE TABLE `interview_topic` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `subject_id`  BIGINT UNSIGNED DEFAULT NULL COMMENT '逻辑外键 → subject.id；NULL=全局主题（名称唯一性由应用层校验，A9）',
  `name`        VARCHAR(50) NOT NULL COMMENT '主题名称（同学科内唯一）',
  `sort_order`  INT NOT NULL DEFAULT 0 COMMENT '排序',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_topic_subject_name` (`subject_id`, `name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试题主题词表（初始为空；A-I10~A-I13 本轮暂缓，结构与唯一键保留，D4-21）';

-- ============================================================================
-- 10. learning_route 学习路线表（03 §4.2；单学科，无 sort_order，D4-24）
-- ============================================================================
CREATE TABLE `learning_route` (
  `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`             VARCHAR(100) NOT NULL COMMENT '路线名称',
  `subject_id`       BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → subject.id（单学科归属）',
  `status`           TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 启用 / 0 禁用',
  `icon`             VARCHAR(50) DEFAULT NULL COMMENT '路线图标',
  `target_education` VARCHAR(100) DEFAULT NULL COMMENT '适合学历',
  `description`      TEXT     DEFAULT NULL COMMENT '路线描述',
  `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`      TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  KEY `idx_learning_route_subject` (`subject_id`),
  KEY `idx_learning_route_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学习路线（单学科；跨学科课程经 route_course 引入）';

-- ============================================================================
-- 11. route_course 路线-课程关联表（03 §4.2；顺序即学习顺序）
-- ============================================================================
CREATE TABLE `route_course` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `route_id`    BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → learning_route.id',
  `course_id`   BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → course.id（含跨学科补充课程）',
  `sort_order`  INT NOT NULL DEFAULT 0 COMMENT '课程顺序（顺序即学习顺序）',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除（编辑时差量对齐，不可先全删再全插，口径同 course_subject）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_route_course` (`route_id`, `course_id`),
  KEY `idx_route_course_course` (`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='路线-课程关联（含学习顺序）';

-- ============================================================================
-- 12. route_course_completion 学员课程完成表（03 §4.2；按路线课程行记录，幂等标记）
-- ============================================================================
CREATE TABLE `route_course_completion` (
  `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id`       BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → student.id',
  `route_course_id`  BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → route_course.id',
  `completed_at`     DATETIME NOT NULL COMMENT '完成时间（UTC，勾选「已学完」）',
  `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`      TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除（业务上不可取消勾选，仅结构统一保留）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_route_course_completion` (`student_id`, `route_course_id`),
  KEY `idx_route_course_completion_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员课程完成（支撑「已学课程」学习统计，uk 兼作幂等标记）';

-- ============================================================================
-- 13. practice_record 刷题作答明细表（03 §4.3；明细流水=统计事实来源）
-- ============================================================================
CREATE TABLE `practice_record` (
  `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id`       BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → student.id',
  `question_id`      BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → question.id',
  `mode`             TINYINT NOT NULL DEFAULT 1 COMMENT '练习模式：1 顺序 / 2 随机',
  `is_correct`       TINYINT NOT NULL DEFAULT 0 COMMENT '是否答对：1 对 / 0 错（简答按 ≥6/10 通过记 1）',
  `duration_seconds` INT     DEFAULT NULL COMMENT '该题已用时长（秒）',
  `practiced_at`     DATETIME NOT NULL COMMENT '作答时间（UTC，统计日界按上海换算）',
  `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`      TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删（本表无删除入口，仅结构统一保留）',
  PRIMARY KEY (`id`),
  KEY `idx_practice_record_student_time` (`student_id`, `practiced_at`),
  KEY `idx_practice_record_student_question` (`student_id`, `question_id`),
  KEY `idx_practice_record_question` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='刷题作答明细（学习天数/正确率/题目统计的事实来源；未完成练习进度仅前端本地）';

-- ============================================================================
-- 14. wrong_question 错题本表（03 §4.3）
-- ============================================================================
CREATE TABLE `wrong_question` (
  `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id`       BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → student.id',
  `question_id`      BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → question.id',
  `error_count`      INT NOT NULL DEFAULT 1 COMMENT '错误次数（错题等级查询推导：≥3 高频 / =2 多次 / <2 偶尔，不落等级字段）',
  `corrected_count`  INT NOT NULL DEFAULT 0 COMMENT '已纠正次数（连续答对 +1，达 3 自动置已掌握；再次答错归零）',
  `status`           TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 待复习 / 2 已掌握',
  `last_wrong_at`    DATETIME DEFAULT NULL COMMENT '最近答错时间（UTC，列表倒序）',
  `last_answer`      TEXT     DEFAULT NULL COMMENT '最近一次错误作答快照（支撑错题浏览「你的答案」，D4-8）',
  `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`      TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除（「移除」=置 1；再次答错时恢复 0 复用本行，避免 uk 冲突）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wrong_question` (`student_id`, `question_id`),
  KEY `idx_wrong_question_student_status` (`student_id`, `status`),
  KEY `idx_wrong_question_last_wrong` (`last_wrong_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='错题本（每人每题一行；错进对出，连续答对 3 次自动掌握）';

-- ============================================================================
-- 15. interview_record 面试记录表（03 §4.4；仅已完成会话落库，D16）
-- ============================================================================
CREATE TABLE `interview_record` (
  `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id`      BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → student.id',
  `subject_id`      BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → subject.id（面试方向=学科，A3）',
  `difficulty`      TINYINT NOT NULL COMMENT '难度：1 简单 / 2 中等 / 3 困难（发起时）',
  `question_count`  INT     NOT NULL COMMENT '题数（3/5/8/10/15）',
  `overall_score`   DECIMAL(3,1) DEFAULT NULL COMMENT '综合评分（平均分 0.0-10.0，可空）',
  `total_duration`  INT     DEFAULT NULL COMMENT '累计时长（秒）',
  `started_at`      DATETIME NOT NULL COMMENT '面试开始（UTC）',
  `completed_at`    DATETIME NOT NULL COMMENT '面试完成（UTC）',
  `created_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`     TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  KEY `idx_interview_record_student_time` (`student_id`, `created_at`),
  KEY `idx_interview_record_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 面试记录（历史总次数/平均/最高/累计时长由本表聚合）';

-- ============================================================================
-- 16. interview_question_score 面试逐题评分表（03 §4.4；题干快照支撑回放）
-- ============================================================================
CREATE TABLE `interview_question_score` (
  `id`                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `interview_record_id` BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → interview_record.id',
  `question_order`     INT NOT NULL COMMENT '第 N 题（1 起）',
  `question_id`        BIGINT UNSIGNED DEFAULT NULL COMMENT '逻辑外键 → interview_question.id（可空=快照题）',
  `question_text`      TEXT NOT NULL COMMENT '题干快照（回放展示，不受原题修改影响）',
  `student_answer`     TEXT DEFAULT NULL COMMENT '学员作答',
  `score`              DECIMAL(3,1) NOT NULL COMMENT '本题得分 0.0-10.0',
  `ai_feedback`        TEXT DEFAULT NULL COMMENT 'AI 评分理由/反馈',
  `created_at`         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`        TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  KEY `idx_interview_score_record` (`interview_record_id`, `question_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试逐题评分（逐题点评+题干快照，支撑面试回放）';

-- ============================================================================
-- 17. interview_report 面试报告表（03 §4.4，与记录 1:1）
-- ============================================================================
CREATE TABLE `interview_report` (
  `id`                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `interview_record_id`   BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → interview_record.id（1:1）',
  `radar_json`            TEXT DEFAULT NULL COMMENT '6 维能力分析（JSON）',
  `strengths`             TEXT DEFAULT NULL COMMENT '优点',
  `weaknesses`            TEXT DEFAULT NULL COMMENT '待提升',
  `suggestions`           TEXT DEFAULT NULL COMMENT '改进建议',
  `improvement_cards_json` TEXT DEFAULT NULL COMMENT '3 张能力提升卡（推荐题目/课程/再次面试，JSON）',
  `created_at`            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`           TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_report_record` (`interview_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 面试报告（报告仅前端渲染，不提供下载/分享）';

-- ============================================================================
-- 18. admin_user 后台用户表（03 §4.5）
-- ============================================================================
CREATE TABLE `admin_user` (
  `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`        VARCHAR(50) NOT NULL COMMENT '用户名（登录账号，活跃行唯一，删除后占位）',
  `password_hash`   VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希',
  `mobile`          VARCHAR(11)          DEFAULT NULL COMMENT '手机号（常规用户必填由应用层校验；内置超管部署时配置；活跃行唯一）',
  `email`           VARCHAR(100)         DEFAULT NULL COMMENT '邮箱（选填）',
  `role_id`         BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → role.id（单角色，下拉单选）',
  `status`          TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 已启用 / 0 已禁用',
  `is_builtin`      TINYINT NOT NULL DEFAULT 0 COMMENT '内置账号：1 是（超级管理员，不可删除/不可改角色）/ 0 否',
  `last_login_at`   DATETIME DEFAULT NULL COMMENT '最后登录（UTC）',
  `created_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag`     TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_user_username` (`username`),
  UNIQUE KEY `uk_admin_user_mobile` (`mobile`),
  KEY `idx_admin_user_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后台用户（与学员账号体系独立，D12）';

-- ============================================================================
-- 19. role 角色表（03 §4.5；预置 3 角色，D3-5）
-- ============================================================================
CREATE TABLE `role` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        VARCHAR(50) NOT NULL COMMENT '角色名称',
  `code`        VARCHAR(50) NOT NULL COMMENT '角色编码（唯一）：super_admin / content_reviewer / operator',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '描述',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删 / 1 已删（角色下有用户时应用层禁删，需求 4.5.2）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后台角色（预置 3 类）';

-- ============================================================================
-- 20. permission 权限表（03 §4.5；权限树两层级：组节点 type=1 + 叶子 type=2）
-- ============================================================================
CREATE TABLE `permission` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id`   BIGINT UNSIGNED DEFAULT NULL COMMENT '父节点 → permission.id（NULL=组节点，两层级）',
  `name`        VARCHAR(50)  NOT NULL COMMENT '组名 / 权限点名',
  `code`        VARCHAR(100) NOT NULL COMMENT '权限编码（唯一，如 question:view；组节点为模块名如 question）',
  `type`        TINYINT NOT NULL COMMENT '类型：1 组（菜单级）/ 2 操作点',
  `sort_order`  INT NOT NULL DEFAULT 0 COMMENT '排序（组内）',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_flag` TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除（权限点无删除入口，仅结构统一保留）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_permission_code` (`code`),
  KEY `idx_permission_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限点（9 组 33 项；组节点表示该组可见，保存时按叶子派生，X5）';

-- ============================================================================
-- 21. role_permission 角色-权限关联表（03 §4.5；例外表：无 delete_flag，D3-5）
-- ============================================================================
CREATE TABLE `role_permission` (
  `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_id`       BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → role.id',
  `permission_id` BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → permission.id（含组节点与叶子）',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
  KEY `idx_role_permission_permission` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色-权限关联（编辑权限=全量覆盖：物理删旧插新，无 delete_flag）';

-- ============================================================================
-- 22. operation_log 操作日志表（03 §4.5；例外表：无 delete_flag，清空=物理删除，D3-3）
-- ============================================================================
CREATE TABLE `operation_log` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '逻辑外键 → admin_user.id（弱关联，仅追溯）',
  `username`    VARCHAR(50)  NOT NULL COMMENT '用户名快照（可追溯）',
  `action`      VARCHAR(50)  NOT NULL COMMENT '操作类型（中文枚举）：登录/登出/新增/修改/删除/禁用启用/导出/其他',
  `target_type` VARCHAR(50)  NOT NULL COMMENT '操作对象类型（中文枚举，直传前端）：后台用户/角色/权限/系统设置/操作日志/登录会话/学科/阶段/课程/学习路线/题目/面试题/学员',
  `target_name` VARCHAR(255) NOT NULL COMMENT '操作对象描述',
  `ip`          VARCHAR(64)  NOT NULL COMMENT 'IP 地址',
  `created_at`  DATETIME     NOT NULL COMMENT '操作时间（UTC）',
  PRIMARY KEY (`id`),
  KEY `idx_operation_log_user` (`user_id`),
  KEY `idx_operation_log_time` (`created_at`),
  KEY `idx_operation_log_action` (`action`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志（审计；无 delete_flag，「清空日志」=物理删除；导出 CSV 直接下载）';

-- ============================================================================
-- 23. system_setting 系统设置表（03 §4.5；例外表：无 delete_flag，key-value）
-- ============================================================================
CREATE TABLE `system_setting` (
  `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key`   VARCHAR(50) NOT NULL COMMENT '配置键（唯一）',
  `config_value` TEXT DEFAULT NULL COMMENT '配置值（文本/JSON；NULL=未设置，清空该项即存 NULL）',
  `remark`       VARCHAR(255) DEFAULT NULL COMMENT '说明',
  `created_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_system_setting_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统设置（key-value，仅基本信息 4 键，C5；无 delete_flag）';

-- ============================================================================
-- 6. 种子数据（03 §7；分节编号与 04 对 schema.sql 6.2/6.4/6.5 的引用一致）
-- ============================================================================

-- 6.1 学科（8 个 AI 学科，需求 3.8.1，AI应用与智能体开发默认第一；图标为占位值，管理端可改）
INSERT INTO `subject` (`id`, `name`, `icon`, `description`, `sort_order`) VALUES
  (1, 'AI应用与智能体开发',     '🤖', '面向业务场景的智能体设计、工具调用与多智能体系统开发', 1),
  (2, 'AI大模型开发',           '🧠', '大模型原理、微调与 RAG 应用开发', 2),
  (3, 'AI具身智能机器人开发',   '🦾', '具身智能与机器人感知、决策、控制开发', 3),
  (4, 'AI嵌入式_机器人开发',    '🔌', '嵌入式 AI 与边缘侧机器人开发', 4),
  (5, 'AI测试',                 '🧪', '智能化测试与质量保障', 5),
  (6, 'AI运维',                 '⚙️', 'AIOps 与智能运维平台实践', 6),
  (7, 'AI视觉设计',             '🎨', 'AIGC 视觉设计与工作流', 7),
  (8, 'AI视频与短剧创作',       '🎬', 'AI 视频生成与短剧创作实战', 8);

-- 6.2 角色（预置 3 类，需求 4.5.2 / 04 D4-22 ④）
INSERT INTO `role` (`id`, `name`, `code`, `description`) VALUES
  (1, '超级管理员', 'super_admin',     '全部权限（含系统管理），内置唯一账号对应角色'),
  (2, '内容审核',   'content_reviewer', '只把关不生产：查看全部内容并审核题目，无增删改权限'),
  (3, '运营人员',   'operator',         '除系统管理、用户管理外的全部操作，含内容维护与学员管理，不具备审核权限');

-- 6.3 权限（9 组节点 id 1-9 + 33 项叶子，id 取 04 附录 A 官方编号；22 号已删除不复用）
-- 6.3.1 组节点（type=1，parent_id NULL）
INSERT INTO `permission` (`id`, `parent_id`, `name`, `code`, `type`, `sort_order`) VALUES
  (1, NULL, '学科管理',   'subject',      1, 1),
  (2, NULL, '课程库',     'course',       1, 2),
  (3, NULL, '题库管理',   'question',     1, 3),
  (4, NULL, '面试题库',   'interviewbank',1, 4),
  (5, NULL, '学习路线',   'route',        1, 5),
  (6, NULL, '学员管理',   'student',      1, 6),
  (7, NULL, '用户管理',   'user',         1, 7),
  (8, NULL, '系统管理',   'system',       1, 8),
  (9, NULL, '数据看板',   'dashboard',    1, 9);

-- 6.3.2 叶子权限点（type=2；id 为 04 附录 A 官方编号，22 空缺）
INSERT INTO `permission` (`id`, `parent_id`, `name`, `code`, `type`, `sort_order`) VALUES
  (11, 3, '查看',               'question:view',        2, 1),
  (12, 3, '新增',               'question:add',         2, 2),
  (13, 3, '编辑/上下架/重新提交', 'question:edit',        2, 3),
  (14, 3, '删除',               'question:delete',      2, 4),
  (15, 3, '导入',               'question:import',      2, 5),
  (16, 3, '导出',               'question:export',      2, 6),
  (17, 3, '审核',               'question:audit',       2, 7),
  (21, 4, '查看',               'interviewbank:view',   2, 1),
  (23, 4, '编辑/导入',           'interviewbank:edit',   2, 2),
  (24, 4, '删除',               'interviewbank:delete', 2, 3),
  (25, 4, '检索测试（本轮暂缓）', 'interviewbank:search_test', 2, 4),
  (31, 7, '查看',               'user:view',            2, 1),
  (32, 7, '新增',               'user:add',             2, 2),
  (33, 7, '编辑/重置密码',       'user:edit',            2, 3),
  (34, 7, '启用/禁用',           'user:disable',         2, 4),
  (41, 5, '查看',               'route:view',           2, 1),
  (42, 5, '新增',               'route:add',            2, 2),
  (43, 5, '编辑/发布',           'route:edit',           2, 3),
  (44, 5, '删除',               'route:delete',         2, 4),
  (51, 6, '查看/导出',           'student:view',         2, 1),
  (52, 6, '编辑/禁用',           'student:edit',         2, 2),
  (53, 6, '删除',               'student:delete',       2, 3),
  (61, 8, '操作日志查看/导出/清空', 'system:log_view',    2, 1),
  (62, 8, '系统设置',           'system:setting',       2, 2),
  (71, 1, '查看（含阶段）',      'subject:view',         2, 1),
  (72, 1, '新增（含阶段）',      'subject:add',          2, 2),
  (73, 1, '编辑/排序/阶段启停',   'subject:edit',         2, 3),
  (74, 1, '删除',               'subject:delete',       2, 4),
  (75, 2, '查看',               'course:view',          2, 1),
  (76, 2, '新增/导入',           'course:add',           2, 2),
  (77, 2, '编辑',               'course:edit',          2, 3),
  (78, 2, '删除',               'course:delete',        2, 4),
  (79, 9, '查看',               'dashboard:view',       2, 1);

-- 6.4 角色授权（含组节点行：组内 ≥1 叶子被授权即授组节点，X5 种子同语义）
-- 6.4.1 超级管理员：全部 9 组 + 33 叶子（04「schema.sql 6.4 已将全部 9 组+33 项写入 super_admin」）
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES
  (1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),(1,9),
  (1,11),(1,12),(1,13),(1,14),(1,15),(1,16),(1,17),
  (1,21),(1,23),(1,24),(1,25),
  (1,31),(1,32),(1,33),(1,34),
  (1,41),(1,42),(1,43),(1,44),
  (1,51),(1,52),(1,53),
  (1,61),(1,62),
  (1,71),(1,72),(1,73),(1,74),(1,75),(1,76),(1,77),(1,78),(1,79);

-- 6.4.2 内容审核：查看内容（学科/课程/题库/面试题库/路线）+ 题目审核（03 §7 / 需求 4.5.2）
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES
  (2,1),(2,2),(2,3),(2,4),(2,5),
  (2,71),(2,75),(2,11),(2,21),(2,41),(2,17);

-- 6.4.3 运营人员：除系统管理（组 8 + 61/62）、用户管理（组 7 + 31-34）、题目审核（17）外全部（03 §7）
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES
  (3,1),(3,2),(3,3),(3,4),(3,5),(3,6),(3,9),
  (3,11),(3,12),(3,13),(3,14),(3,15),(3,16),
  (3,21),(3,23),(3,24),(3,25),
  (3,41),(3,42),(3,43),(3,44),
  (3,51),(3,52),(3,53),
  (3,71),(3,72),(3,73),(3,74),(3,75),(3,76),(3,77),(3,78),(3,79);

-- 6.5 系统设置（仅基本信息 4 键，C5；恢复默认值语义见 04 A-T03）
INSERT INTO `system_setting` (`config_key`, `config_value`, `remark`) VALUES
  ('site_name',       '云枢智学', '平台名称（浏览器标题与 Logo 旁；为空时前端兜底「云枢智学」）'),
  ('site_description', NULL,      '平台描述（多行文本）'),
  ('logo_url',        NULL,      '平台 Logo 图片 URL（NULL=未上传，前端隐藏）'),
  ('default_avatar',  NULL,      '默认头像 URL（NULL=未设置，前端用默认头像）');

-- ============================================================================
-- 6.6 内置超级管理员账号（部署时由 BuiltinAdminInitializer 初始化，03 §9-5）
--   超级管理员为系统内置唯一账号（需求 4.5.1）：不可删除、不可改角色；
--   种子密码哈希必须为「非法 BCrypt 占位值」——启动器以「哈希是否合法 BCrypt」判定是否已初始化，
--   未初始化时取配置 app.default-password（环境变量 APP_DEFAULT_PASSWORD）编码为 BCrypt 写入；
--   配置未填时跳过并告警（该账号在补齐配置前无法登录）。切勿使用占位值登录。
-- ============================================================================
-- INSERT INTO `admin_user` (`username`, `password_hash`, `mobile`, `email`, `role_id`, `status`, `is_builtin`)
-- VALUES ('admin', 'PLACEHOLDER-INVALID-BCRYPT-INIT-ON-DEPLOY', NULL, NULL, 1, 1, 1);

-- ============================================================================
-- 内容种子（阶段/课程/题目/面试题/路线等业务数据）不在本脚本范围：
-- 由运营经管理端录入，或使用 Excel 批量导入初始化（需求 4.3.1~4.3.5）。
-- ============================================================================
