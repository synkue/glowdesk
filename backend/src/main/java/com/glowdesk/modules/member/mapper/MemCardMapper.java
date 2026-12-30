package com.glowdesk.modules.member.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.glowdesk.modules.member.entity.MemCard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface MemCardMapper extends BaseMapper<MemCard> {

    @Select("SELECT * FROM mem_card WHERE id = #{id} AND tenant_id = #{tenantId} FOR UPDATE")
    MemCard selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
