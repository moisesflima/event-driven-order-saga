package com.example.inventoryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Inventory Service Application.
 */
@SpringBootApplication
@EnableScheduling
@EntityScan(basePackages = "com.example.inventoryservice.domain")
@EnableJpaRepositories(basePackages = "com.example.inventoryservice.adapters.out.persistence")
public class InventoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }
}