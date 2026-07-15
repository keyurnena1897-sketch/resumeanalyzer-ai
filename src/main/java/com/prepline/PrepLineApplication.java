package com.prepline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class PrepLineApplication {
    public static void main(String[] args) {
        SpringApplication.run(PrepLineApplication.class, args);
    }
}
