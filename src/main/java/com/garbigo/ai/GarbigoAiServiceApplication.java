package com.garbigo.ai;

import com.garbigo.ai.config.AiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AiProperties.class)
public class GarbigoAiServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GarbigoAiServiceApplication.class, args);
    }
}
