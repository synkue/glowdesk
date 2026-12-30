package com.glowdesk.modules.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.glowdesk.modules.payment.entity.PayTransactionItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PayTransactionItemMapper extends BaseMapper<PayTransactionItem> {
}
