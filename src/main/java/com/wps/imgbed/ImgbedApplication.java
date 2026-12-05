package com.wps.imgbed;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
@EnableConfigurationProperties(WpsProperties.class)
public class ImgbedApplication {
    public static void main(String[] args) {
        SpringApplication.run(ImgbedApplication.class, args);
    }
}