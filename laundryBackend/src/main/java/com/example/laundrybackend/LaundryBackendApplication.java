package com.example.laundrybackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EntityScan(basePackages = "com.example.laundrybackend.model")
@EnableScheduling
public class LaundryBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(LaundryBackendApplication.class, args);
	}

}
