package com.yunshu.zhixue.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.auth.entity.Role;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RoleMapper extends BaseMapper<Role> {

    /** 角色编码占用校验（含已删除行，uk_role_code 不含 delete_flag） */
    @Select("SELECT COUNT(*) FROM role WHERE code = #{code}"
            + " AND (#{excludeId} IS NULL OR id != #{excludeId})")
    long countByCodeIncludingDeleted(@Param("code") String code, @Param("excludeId") Long excludeId);
}
