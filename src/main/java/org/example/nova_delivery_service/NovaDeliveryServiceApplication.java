package org.example.nova_delivery_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class NovaDeliveryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NovaDeliveryServiceApplication.class, args);
    }

}
