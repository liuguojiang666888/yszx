package com.yunshu.zhixue.modules.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.course.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    /**
     * BV 号占用校验（uk_course_bvid 不含 delete_flag：逻辑删除后仍视为已占用，03 §6），
     * 故不走逻辑删除过滤的通用查询。
     */
    @Select("SELECT COUNT(*) FROM course WHERE bvid = #{bvid}"
            + " AND (#{excludeId} IS NULL OR id != #{excludeId})")
    long countBvidIncludingDeleted(@Param("bvid") String bvid, @Param("excludeId") Long excludeId);

    /** 导入逐行校验：BV 号被已逻辑删除课程占用（唯一索引占位，无法导入也无法覆盖） */
    @Select("SELECT COUNT(*) FROM course WHERE bvid = #{bvid} AND delete_flag = 1")
    long countBvidDeleted(@Param("bvid") String bvid);

    /** 导入批次排序基数：未删除课程的最大 sortOrder + 1（A-C07） */
    @Select("SELECT COALESCE(MAX(sort_order), 0) + 1 FROM course WHERE delete_flag = 0")
    int selectNextSortOrder();
}
