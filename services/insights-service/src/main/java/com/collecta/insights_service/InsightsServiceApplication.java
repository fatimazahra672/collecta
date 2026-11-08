package com.collecta.insights_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class InsightsServiceApplication {
	public static void main(String[] args) {
		SpringApplication.run(InsightsServiceApplication.class, args);
	}
}