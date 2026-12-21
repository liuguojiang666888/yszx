package com.yunshu.zhixue.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.auth.entity.AdminUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminUserMapper extends BaseMapper<AdminUser> {

    /**
     * 用户名占用校验（03 阶段 5 A1：逻辑删除后业务值仍视为已占用），
     * 故不走逻辑删除过滤的通用查询。
     */
    @Select("SELECT COUNT(*) FROM admin_user WHERE username = #{username}"
            + " AND (#{excludeId} IS NULL OR id != #{excludeId})")
    long countByUsernameIncludingDeleted(@Param("username") String username, @Param("excludeId") Long excludeId);

    /** 手机号占用校验（同上，含已删除行） */
    @Select("SELECT COUNT(*) FROM admin_user WHERE mobile = #{mobile}"
            + " AND (#{excludeId} IS NULL OR id != #{excludeId})")
    long countByMobileIncludingDeleted(@Param("mobile") String mobile, @Param("excludeId") Long excludeId);

    /** 各角色用户数（A-L01 单条 GROUP BY，规避 N+1） */
    @Select("SELECT role_id AS roleId, COUNT(*) AS cnt FROM admin_user"
            + " WHERE delete_flag = 0 GROUP BY role_id")
    List<RoleUserCount> countGroupByRole();

    /** countGroupByRole 投影 */
    class RoleUserCount {
        private Long roleId;
        private Long cnt;

        public Long getRoleId() {
            return roleId;
        }

        public void setRoleId(Long roleId) {
            this.roleId = roleId;
        }

        public Long getCnt() {
            return cnt;
        }

        public void setCnt(Long cnt) {
            this.cnt = cnt;
        }
    }
}
