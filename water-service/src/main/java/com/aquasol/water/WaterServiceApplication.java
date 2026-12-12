package com.aquasol.water;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class WaterServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(WaterServiceApplication.class, args);
    }
}
