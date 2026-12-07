package com.biolab.sessions;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SessionGuardingApplication {
    public static void main(String[] args) {
        SpringApplication.run(SessionGuardingApplication.class, args);
    }
}
