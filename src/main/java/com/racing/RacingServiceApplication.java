package com.racing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class RacingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RacingServiceApplication.class, args);
    }
}
