package com.glowdesk.modules.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("ord_order_item_staff")
public class OrdOrderItemStaff implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long orderItemId;
    private Long employeeId;
    private String employeeName;
    private BigDecimal shareRatio;
    private BigDecimal actualAmount;
}
