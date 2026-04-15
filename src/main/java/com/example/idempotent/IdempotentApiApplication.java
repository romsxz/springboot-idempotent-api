package com.example.idempotent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class IdempotentApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdempotentApiApplication.class, args);
    }
}
