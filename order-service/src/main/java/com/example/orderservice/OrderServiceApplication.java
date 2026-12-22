package com.example.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Order Service Application.
 */
@SpringBootApplication
@EnableScheduling
@EntityScan(basePackages = "com.example.orderservice.domain")
@EnableJpaRepositories(basePackages = "com.example.orderservice.adapters.out.persistence")
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}