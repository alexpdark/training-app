package com.fitness.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FitnessPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(FitnessPlatformApplication.class, args);
    }
}
