package com.yunshu.zhixue.modules.subject.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 学科模块只读聚合查询（A-S01/A-S02 统计卡与学科卡片、A-S06/A-S11 删除保护计数）。
 *
 * <p><b>过渡聚合查询</b>：course / question / learning_route 模块 Service 就绪后
 * 迁移为跨模块调用（02 §3.2 规则 2）；本类只读，不为这三张表提供实体 CRUD。</p>
 *
 * <p>统计一律为宽口径：只排除 delete_flag=1，不按 status 过滤（04 §5.3）。</p>
 */
@Mapper
public interface SubjectStatsMapper {

    /** A-S01 总学科数（未删除） */
    @Select("SELECT COUNT(*) FROM subject WHERE delete_flag = 0")
    long countSubjects();

    /** A-S01 有阶段学科数（存在 ≥1 未删除阶段的未删除学科数） */
    @Select("SELECT COUNT(DISTINCT st.subject_id) FROM stage st"
            + " JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0"
            + " WHERE st.delete_flag = 0")
    long countHasStageSubjects();

    /** A-S01 阶段总数（未删除，含禁用） */
    @Select("SELECT COUNT(*) FROM stage WHERE delete_flag = 0")
    long countStages();

    /** A-S01 题目总数（未删除，含禁用/下架/草稿） */
    @Select("SELECT COUNT(*) FROM question WHERE delete_flag = 0")
    long countQuestions();

    /** 各学科题目数（A-S02 单条 GROUP BY，规避 N+1；经未删除阶段挂载） */
    @Select("SELECT st.subject_id AS id, COUNT(q.id) AS cnt FROM stage st"
            + " JOIN question q ON q.stage_id = st.id AND q.delete_flag = 0"
            + " WHERE st.delete_flag = 0 GROUP BY st.subject_id")
    List<IdCount> countQuestionsBySubject();

    /** 各阶段题目数（A-S02 阶段项 questionCount，单条 GROUP BY） */
    @Select("SELECT stage_id AS id, COUNT(*) AS cnt FROM question"
            + " WHERE delete_flag = 0 GROUP BY stage_id")
    List<IdCount> countQuestionsByStage();

    /**
     * 各学科课程数（A-S02 courseCount 宽口径）：
     * 主学科 course.subject_id + course_subject 额外关联，两侧均未删除的课程去重计数；
     * course.subject_id IS NULL（其他学科）不计入任何学科。
     */
    @Select("SELECT t.subject_id AS id, COUNT(DISTINCT t.course_id) AS cnt FROM ("
            + " SELECT c.id AS course_id, c.subject_id FROM course c"
            + " WHERE c.delete_flag = 0 AND c.subject_id IS NOT NULL"
            + " UNION ALL"
            + " SELECT cs.course_id, cs.subject_id FROM course_subject cs"
            + " JOIN course c ON c.id = cs.course_id AND c.delete_flag = 0"
            + " WHERE cs.delete_flag = 0"
            + ") t GROUP BY t.subject_id")
    List<IdCount> countCoursesBySubject();

    /** 各学科路线数（A-S02 routeCount：learning_route.subject_id 且未删除） */
    @Select("SELECT subject_id AS id, COUNT(*) AS cnt FROM learning_route"
            + " WHERE delete_flag = 0 GROUP BY subject_id")
    List<IdCount> countRoutesBySubject();

    /** 单学科删除保护：其下未删除题目数（经未删除阶段挂载） */
    @Select("SELECT COUNT(*) FROM question q"
            + " JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0"
            + " WHERE st.subject_id = #{subjectId} AND q.delete_flag = 0")
    long countQuestionsOfSubject(@Param("subjectId") Long subjectId);

    /** 单学科删除保护：关联课程数（口径同 countCoursesBySubject） */
    @Select("SELECT COUNT(DISTINCT t.course_id) FROM ("
            + " SELECT c.id AS course_id FROM course c"
            + " WHERE c.delete_flag = 0 AND c.subject_id = #{subjectId}"
            + " UNION ALL"
            + " SELECT cs.course_id FROM course_subject cs"
            + " JOIN course c ON c.id = cs.course_id AND c.delete_flag = 0"
            + " WHERE cs.delete_flag = 0 AND cs.subject_id = #{subjectId}"
            + ") t")
    long countCoursesOfSubject(@Param("subjectId") Long subjectId);

    /** 单学科删除保护：其下未删除路线数 */
    @Select("SELECT COUNT(*) FROM learning_route"
            + " WHERE subject_id = #{subjectId} AND delete_flag = 0")
    long countRoutesOfSubject(@Param("subjectId") Long subjectId);

    /** 单阶段删除保护（A-S11）：其下未删除题目数 */
    @Select("SELECT COUNT(*) FROM question WHERE stage_id = #{stageId} AND delete_flag = 0")
    long countQuestionsOfStage(@Param("stageId") Long stageId);

    /** 分组计数投影（id = subject_id 或 stage_id） */
    class IdCount {
        private Long id;
        private Long cnt;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getCnt() {
            return cnt;
        }

        public void setCnt(Long cnt) {
            this.cnt = cnt;
        }
    }
}
