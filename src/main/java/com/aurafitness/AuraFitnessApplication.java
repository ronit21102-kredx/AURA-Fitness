package com.aurafitness;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AuraFitnessApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuraFitnessApplication.class, args);
    }
}
