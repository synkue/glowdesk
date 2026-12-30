package com.glowdesk.modules.member.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mem_level")
public class MemLevel extends BaseEntity {
    private Long tenantId;
    private String levelName;
    private Integer rank;
    /** 会员折扣，百分比：100 表示无折扣，90 表示 9 折 */
    private BigDecimal discount;
    /** 每消费 1 元获得积分 */
    private BigDecimal pointsRate;
    private BigDecimal upgradeThreshold;
    private String color;
    private String benefits;
    private Integer status;
}
