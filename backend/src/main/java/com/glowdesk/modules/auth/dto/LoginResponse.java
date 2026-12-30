package com.glowdesk.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {
    private String accessToken;
    private String refreshToken;
    private long expiresIn;
    private UserInfo user;
    private List<String> permissions;
    private List<String> features;
    private List<MenuNode> menus;
    private List<StoreOption> stores;
    private Long defaultStoreId;
    private String dataScope;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfo {
        private Long id;
        private String username;
        private String nickname;
        private String userType;
        private Long tenantId;
        private String tenantName;
        private Long employeeId;
        private String avatar;
        private String phone;
        private String email;
        private String gender;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MenuNode {
        private Long id;
        private Long parentId;
        private String name;
        private String path;
        private String component;
        private String icon;
        private String type;
        private Integer sortOrder;
        private List<MenuNode> children;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StoreOption {
        private Long id;
        private String name;
        private Boolean headquarter;
        private String businessStatus;
    }
}
