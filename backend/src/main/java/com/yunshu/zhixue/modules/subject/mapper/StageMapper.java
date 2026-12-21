package com.yunshu.zhixue.modules.subject.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StageMapper extends BaseMapper<Stage> {

    /**
     * 同学科内阶段名占用校验（含已逻辑删除行，口径同学科名，03 §6）。
     */
    @Select("SELECT COUNT(*) FROM stage WHERE subject_id = #{subjectId} AND name = #{name}"
            + " AND (#{excludeId} IS NULL OR id != #{excludeId})")
    long countNameIncludingDeleted(@Param("subjectId") Long subjectId,
                                   @Param("name") String name,
                                   @Param("excludeId") Long excludeId);

    /** 新增阶段的排序号：该学科内未删除阶段的最大 sortOrder + 1（A-S07） */
    @Select("SELECT COALESCE(MAX(sort_order), 0) + 1 FROM stage"
            + " WHERE subject_id = #{subjectId} AND delete_flag = 0")
    int selectNextSortOrder(@Param("subjectId") Long subjectId);
}
