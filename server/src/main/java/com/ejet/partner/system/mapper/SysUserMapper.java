package com.ejet.partner.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.system.entity.SysUser;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface SysUserMapper extends BaseMapper<SysUser> {
    @Select("SELECT r.role_key FROM sys_role r JOIN sys_user_role ur ON r.id = ur.role_id WHERE ur.user_id = #{userId}")
    List<String> findRoleKeysByUserId(@Param("userId") Long userId);

    @Select("SELECT DISTINCT m.perm_key FROM sys_menu m " +
            "JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "JOIN sys_user_role ur ON rm.role_id = ur.role_id " +
            "WHERE ur.user_id = #{userId}")
    List<String> findPermsByUserId(@Param("userId") Long userId);

    @Select("SELECT id FROM sys_role WHERE role_key = #{roleKey}")
    Long findRoleIdByKey(@Param("roleKey") String roleKey);

    @Insert("INSERT IGNORE INTO sys_user_role (user_id, role_id) VALUES (#{userId}, #{roleId})")
    void assignRole(@Param("userId") Long userId, @Param("roleId") Long roleId);
}
