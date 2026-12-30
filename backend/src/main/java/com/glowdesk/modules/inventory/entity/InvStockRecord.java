package com.glowdesk.modules.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.OffsetDateTime;

@Data
@TableName("inv_stock_record")
public class InvStockRecord implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long productId;
    private String recordType;
    private Integer quantityChange;
    private Integer beforeQty;
    private Integer afterQty;
    private Long bizId;
    private String bizNo;
    private String remark;
    private Long operatorId;
    private OffsetDateTime createdAt;
}
