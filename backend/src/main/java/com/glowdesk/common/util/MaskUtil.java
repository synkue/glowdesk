package com.glowdesk.common.util;

import java.util.regex.Pattern;

public final class MaskUtil {

    private static final Pattern SENSITIVE_KEY = Pattern.compile("(?i)(password|token|secret|apiKey|api_key|authorization)");

    private MaskUtil() {
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 审计日志参数脱敏：移除密码、Token 等敏感字段
     */
    public static String sanitize(String payload) {
        if (payload == null) {
            return null;
        }
        String result = payload.length() > 2000 ? payload.substring(0, 2000) : payload;
        result = result.replaceAll("(?i)(\"(?:password|oldPassword|newPassword|refreshToken|accessToken|token|apiKey|api_key|secret)\"\\s*:\\s*)\"[^\"]*\"", "$1\"***\"");
        return result;
    }

    public static boolean isSensitiveKey(String key) {
        return key != null && SENSITIVE_KEY.matcher(key).find();
    }
}
