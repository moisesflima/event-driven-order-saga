package com.example.paymentservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Payment Service Application.
 */
@SpringBootApplication
@EnableScheduling
@EntityScan(basePackages = "com.example.paymentservice.domain")
@EnableJpaRepositories(basePackages = "com.example.paymentservice.adapters.out.persistence")
public class PaymentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
    }
}