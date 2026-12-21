package com.yunshu.zhixue.modules.stats.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 数据看板统计查询（A-D01~A-D03）。
 * 业务表尚未建 MyBatis-Plus 实体，故用自定义 SQL；各表均按 delete_flag=0 过滤。
 */
@Mapper
public interface DashboardMapper {

    /** 学科总数 */
    @Select("SELECT COUNT(*) FROM subject WHERE delete_flag = 0")
    long countSubjects();

    /** 题目总数 */
    @Select("SELECT COUNT(*) FROM question WHERE delete_flag = 0")
    long countQuestions();

    /** 注册学员总数 */
    @Select("SELECT COUNT(*) FROM student WHERE delete_flag = 0")
    long countStudents();

    /** AI 面试总次数 */
    @Select("SELECT COUNT(*) FROM interview_record WHERE delete_flag = 0")
    long countInterviews();

    /** 自某时刻起的学科新增数（UTC 时刻入参） */
    @Select("SELECT COUNT(*) FROM subject WHERE delete_flag = 0 AND created_at >= #{sinceUtc}")
    long countSubjectsSince(@Param("sinceUtc") LocalDateTime sinceUtc);

    /** 自某时刻起的题目新增数 */
    @Select("SELECT COUNT(*) FROM question WHERE delete_flag = 0 AND created_at >= #{sinceUtc}")
    long countQuestionsSince(@Param("sinceUtc") LocalDateTime sinceUtc);

    /** 自某时刻起的注册学员数（今日新增 / 较昨日增长率用） */
    @Select("SELECT COUNT(*) FROM student WHERE delete_flag = 0 AND created_at >= #{sinceUtc}")
    long countStudentsSince(@Param("sinceUtc") LocalDateTime sinceUtc);

    /** 自某时刻起的面试次数（今日场次） */
    @Select("SELECT COUNT(*) FROM interview_record WHERE delete_flag = 0 AND created_at >= #{sinceUtc}")
    long countInterviewsSince(@Param("sinceUtc") LocalDateTime sinceUtc);

    /**
     * 区间内按北京日期的每日新增注册数（A-D02）。
     * 中国无夏令时，固定 +8 小时换算北京日期；入参为 UTC 时刻。
     */
    @Select("SELECT DATE(created_at + INTERVAL 8 HOUR) AS day, COUNT(*) AS cnt"
            + " FROM student WHERE delete_flag = 0"
            + " AND created_at >= #{startUtc} AND created_at < #{endUtc}"
            + " GROUP BY day ORDER BY day")
    List<DailyCount> countStudentsByDay(@Param("startUtc") LocalDateTime startUtc,
                                        @Param("endUtc") LocalDateTime endUtc);

    /** 区间起点之前注册的学员基数（累计曲线用） */
    @Select("SELECT COUNT(*) FROM student WHERE delete_flag = 0 AND created_at < #{beforeUtc}")
    long countStudentsBefore(@Param("beforeUtc") LocalDateTime beforeUtc);

    /** 各学科题目数（A-D03，LEFT JOIN 含 0 题学科，按学科排序） */
    @Select("SELECT s.id AS subject_id, s.name AS subject_name, COUNT(q.id) AS cnt"
            + " FROM subject s"
            + " LEFT JOIN stage st ON st.subject_id = s.id AND st.delete_flag = 0"
            + " LEFT JOIN question q ON q.stage_id = st.id AND q.delete_flag = 0"
            + " WHERE s.delete_flag = 0"
            + " GROUP BY s.id, s.name, s.sort_order"
            + " ORDER BY s.sort_order, s.id")
    List<SubjectCount> countQuestionsBySubject();

    /** countStudentsByDay 投影 */
    class DailyCount {
        private java.time.LocalDate day;
        private Long cnt;

        public java.time.LocalDate getDay() {
            return day;
        }

        public void setDay(java.time.LocalDate day) {
            this.day = day;
        }

        public Long getCnt() {
            return cnt;
        }

        public void setCnt(Long cnt) {
            this.cnt = cnt;
        }
    }

    /** countQuestionsBySubject 投影 */
    class SubjectCount {
        private Long subjectId;
        private String subjectName;
        private Long cnt;

        public Long getSubjectId() {
            return subjectId;
        }

        public void setSubjectId(Long subjectId) {
            this.subjectId = subjectId;
        }

        public String getSubjectName() {
            return subjectName;
        }

        public void setSubjectName(String subjectName) {
            this.subjectName = subjectName;
        }

        public Long getCnt() {
            return cnt;
        }

        public void setCnt(Long cnt) {
            this.cnt = cnt;
        }
    }
}
