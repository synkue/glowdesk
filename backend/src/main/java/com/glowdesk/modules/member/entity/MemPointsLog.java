package com.glowdesk.modules.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.OffsetDateTime;

@Data
@TableName("mem_points_log")
public class MemPointsLog implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long customerId;
    private Integer changeAmount;
    private Integer beforePoints;
    private Integer afterPoints;
    private String bizType;
    private Long orderId;
    private Long operatorId;
    private String remark;
    private OffsetDateTime createdAt;
}
