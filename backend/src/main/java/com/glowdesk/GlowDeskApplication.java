package com.glowdesk;

import org.mybatis.spring.annotation.MapperScan;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableAsync
@MapperScan(basePackages = "com.glowdesk.modules", annotationClass = Mapper.class)
public class GlowDeskApplication {

    public static void main(String[] args) {
        SpringApplication.run(GlowDeskApplication.class, args);
    }
}
