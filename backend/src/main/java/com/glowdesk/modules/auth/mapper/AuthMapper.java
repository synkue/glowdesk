package com.glowdesk.modules.auth.mapper;

import com.glowdesk.modules.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AuthMapper {

    @Select("SELECT DISTINCT m.perms FROM sys_menu m " +
            "JOIN sys_role_menu rm ON rm.menu_id = m.id " +
            "JOIN sys_user_role ur ON ur.role_id = rm.role_id " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "WHERE ur.user_id = #{userId} AND r.status = 1 AND r.deleted = FALSE AND m.status = 1 " +
            "AND m.perms IS NOT NULL AND m.perms <> ''")
    List<String> selectPermissionsByUserId(@Param("userId") Long userId);

    @Select("SELECT r.* FROM sys_role r JOIN sys_user_role ur ON ur.role_id = r.id " +
            "WHERE ur.user_id = #{userId} AND r.status = 1 AND r.deleted = FALSE")
    List<SysRole> selectRolesByUserId(@Param("userId") Long userId);

    @Select("SELECT r.* FROM sys_role r JOIN sys_user_role ur ON ur.role_id = r.id " +
            "WHERE ur.user_id = #{userId}")
    List<SysRole> selectAllRolesByUserId(@Param("userId") Long userId);

    @Select("SELECT DISTINCT rm.menu_id FROM sys_role_menu rm " +
            "JOIN sys_user_role ur ON ur.role_id = rm.role_id " +
            "JOIN sys_role r ON r.id = ur.role_id " +
            "WHERE ur.user_id = #{userId} AND r.status = 1 AND r.deleted = FALSE")
    List<Long> selectMenuIdsByUserId(@Param("userId") Long userId);

    @Select("SELECT store_id FROM sys_user_store WHERE user_id = #{userId}")
    List<Long> selectStoreIdsByUserId(@Param("userId") Long userId);

    @Select("SELECT store_id FROM emp_employee WHERE id = #{employeeId} AND deleted = FALSE")
    Long selectEmployeeStoreId(@Param("employeeId") Long employeeId);

    @Select("SELECT id FROM ten_store WHERE tenant_id = #{tenantId} AND deleted = FALSE ORDER BY id")
    List<Long> selectStoreIdsByTenant(@Param("tenantId") Long tenantId);
}
