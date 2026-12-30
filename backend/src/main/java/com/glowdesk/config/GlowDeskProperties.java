package com.glowdesk.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Data
@Component
@ConfigurationProperties(prefix = "glowdesk")
public class GlowDeskProperties {

    private Jwt jwt = new Jwt();
    private Upload upload = new Upload();
    private Cors cors = new Cors();
    private Demo demo = new Demo();
    private Scheduler scheduler = new Scheduler();
    private Ai ai = new Ai();

    @Data
    public static class Jwt {
        private String secret;
        private String issuer = "glowdesk";
        private long accessTokenMinutes = 120;
        private long refreshTokenDays = 7;
    }

    @Data
    public static class Upload {
        private String dir = "./uploads";
        private long maxSize = 5 * 1024 * 1024;
        private String allowedExtensions = "jpg,jpeg,png,gif,webp,pdf,xlsx,xls,csv,txt,docx,doc";

        public Set<String> allowedExtSet() {
            Set<String> set = new java.util.HashSet<>();
            if (allowedExtensions != null) {
                Arrays.stream(allowedExtensions.split(",")).map(String::trim).map(String::toLowerCase)
                        .filter(s -> !s.isEmpty()).forEach(set::add);
            }
            return set;
        }
    }

    @Data
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173"));
    }

    @Data
    public static class Demo {
        private boolean enabled = false;
    }

    @Data
    public static class Scheduler {
        private boolean enabled = true;
    }

    @Data
    public static class Ai {
        private String apiKey = "";
    }
}
