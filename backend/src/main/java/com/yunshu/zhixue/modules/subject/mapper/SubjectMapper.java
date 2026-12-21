package com.yunshu.zhixue.modules.subject.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SubjectMapper extends BaseMapper<Subject> {

    /**
     * 名称占用校验（03 §6：逻辑删除后业务值仍视为已占用），
     * 故不走逻辑删除过滤的通用查询。
     */
    @Select("SELECT COUNT(*) FROM subject WHERE name = #{name}"
            + " AND (#{excludeId} IS NULL OR id != #{excludeId})")
    long countNameIncludingDeleted(@Param("name") String name, @Param("excludeId") Long excludeId);

    /** 新增学科的排序号：全部未删除学科的最大 sortOrder + 1（排末尾，A-S03） */
    @Select("SELECT COALESCE(MAX(sort_order), 0) + 1 FROM subject WHERE delete_flag = 0")
    int selectNextSortOrder();
}
