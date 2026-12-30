package com.glowdesk.modules.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

@Data
@TableName("mem_card_item")
public class MemCardItem implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long cardId;
    private Long serviceId;
    private String serviceName;
    private Integer totalTimes;
    private Integer usedTimes;

    public int remaining() {
        return (totalTimes == null ? 0 : totalTimes) - (usedTimes == null ? 0 : usedTimes);
    }
}
