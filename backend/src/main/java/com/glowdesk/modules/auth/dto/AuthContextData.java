package com.glowdesk.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthContextData {
    private Long userId;
    private String username;
    private String nickname;
    private String userType;
    private Long tenantId;
    private String tenantName;
    private Long employeeId;
    private String dataScope;
    private Set<Long> storeIds;
    private Set<String> permissions;
    private Set<String> features;
}
