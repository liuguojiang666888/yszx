package com.yunshu.zhixue.modules.course.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 课程模块只读聚合查询（A-C01 统计、A-C02 列表辅助、A-C05 删除保护、A-C06 导入校验）。
 *
 * <p>02 §3.2 规则 3：对 subject / learning_route 表仅只读，不提供其实体 CRUD。</p>
 */
@Mapper
public interface CourseStatsMapper {

    /** A-C01 课程总数（未删除） */
    @Select("SELECT COUNT(*) FROM course WHERE delete_flag = 0")
    long countCourses();

    /** A-C01 总时长（分钟，未删除） */
    @Select("SELECT COALESCE(SUM(duration_minutes), 0) FROM course WHERE delete_flag = 0")
    long sumDurationMinutes();

    /** A-C01 关联学科数（主学科 + course_subject 去重，「其他学科」NULL 不计入） */
    @Select("SELECT COUNT(DISTINCT t.subject_id) FROM ("
            + " SELECT subject_id FROM course WHERE delete_flag = 0 AND subject_id IS NOT NULL"
            + " UNION ALL"
            + " SELECT cs.subject_id FROM course_subject cs"
            + " JOIN course c ON c.id = cs.course_id AND c.delete_flag = 0"
            + " WHERE cs.delete_flag = 0"
            + ") t")
    long countRelatedSubjects();

    /** A-C01 学科字典（未删除，按 sort_order 升序） */
    @Select("SELECT id, name FROM subject WHERE delete_flag = 0 ORDER BY sort_order, id")
    List<IdName> selectSubjectDict();

    /** A-C06 学科名匹配（未删除才命中，口径同题库导入阶段定位） */
    @Select("SELECT id FROM subject WHERE name = #{name} AND delete_flag = 0")
    Long selectSubjectIdByName(@Param("name") String name);

    /** 主学科/关联学科存在性校验（仅未删除） */
    @Select("SELECT COUNT(*) FROM subject WHERE id = #{id} AND delete_flag = 0")
    long countSubjectById(@Param("id") Long id);

    /** A-C05 删除保护：单课程被多少条未删除路线引用（经未删除路线课程关联） */
    @Select("SELECT COUNT(DISTINCT rc.route_id) FROM route_course rc"
            + " JOIN learning_route lr ON lr.id = rc.route_id AND lr.delete_flag = 0"
            + " WHERE rc.delete_flag = 0 AND rc.course_id = #{courseId}")
    long countRouteRefsOfCourse(@Param("courseId") Long courseId);

    /** A-C06 路线引用提示：命中课程集合中被引用的课程数与涉及路线数 */
    @Select("<script>"
            + "SELECT COUNT(DISTINCT rc.course_id) AS courseCount,"
            + " COUNT(DISTINCT rc.route_id) AS routeCount"
            + " FROM route_course rc"
            + " JOIN learning_route lr ON lr.id = rc.route_id AND lr.delete_flag = 0"
            + " WHERE rc.delete_flag = 0 AND rc.course_id IN"
            + " <foreach collection='courseIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    RouteRefStat selectRouteRefStat(@Param("courseIds") List<Long> courseIds);

    /** 路线引用统计投影 */
    class RouteRefStat {
        private Long courseCount;
        private Long routeCount;

        public Long getCourseCount() {
            return courseCount;
        }

        public void setCourseCount(Long courseCount) {
            this.courseCount = courseCount;
        }

        public Long getRouteCount() {
            return routeCount;
        }

        public void setRouteCount(Long routeCount) {
            this.routeCount = routeCount;
        }
    }

    /** 字典投影（id = subject.id） */
    class IdName {
        private Long id;
        private String name;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }
}
