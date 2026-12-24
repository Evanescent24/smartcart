package com.smartcart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class SmartCartApplication {
    public static void main(String[] args) {
        SpringApplication.run(SmartCartApplication.class, args);
    }
}
