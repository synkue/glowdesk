package com.glowdesk.modules.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.glowdesk.modules.inventory.entity.InvStock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvStockMapper extends BaseMapper<InvStock> {

    @Select("SELECT * FROM inv_stock WHERE store_id = #{storeId} AND product_id = #{productId} AND tenant_id = #{tenantId} FOR UPDATE")
    InvStock selectForUpdate(@Param("tenantId") Long tenantId, @Param("storeId") Long storeId, @Param("productId") Long productId);
}
