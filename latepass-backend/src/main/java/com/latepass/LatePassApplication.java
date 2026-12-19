package com.latepass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LatePassApplication {
    public static void main(String[] args) {
        SpringApplication.run(LatePassApplication.class, args);
    }
}
