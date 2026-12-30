package com.glowdesk.modules.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.glowdesk.modules.order.entity.OrdOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OrdOrderMapper extends BaseMapper<OrdOrder> {

    @Select("SELECT * FROM ord_order WHERE id = #{id} AND tenant_id = #{tenantId} FOR UPDATE")
    OrdOrder selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
