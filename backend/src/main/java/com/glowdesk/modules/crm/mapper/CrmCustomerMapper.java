package com.glowdesk.modules.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CrmCustomerMapper extends BaseMapper<CrmCustomer> {

    @Select("SELECT * FROM crm_customer WHERE id = #{id} AND tenant_id = #{tenantId} AND deleted = FALSE FOR UPDATE")
    CrmCustomer selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
