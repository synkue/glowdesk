package com.glowdesk.modules.system.dto;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;

@Data
public class UserVO {
    private Long id;
    private Long tenantId;
    private String username;
    private String nickname;
    private String phone;
    private String email;
    private String avatar;
    private String gender;
    private String userType;
    private Long employeeId;
    private Integer status;
    private OffsetDateTime lastLoginAt;
    private OffsetDateTime createdAt;
    private List<Long> roleIds;
    private List<String> roleNames;
    private List<Long> postIds;
    private List<Long> storeIds;
}
