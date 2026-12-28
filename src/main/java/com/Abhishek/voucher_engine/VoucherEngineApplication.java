package com.Abhishek.voucher_engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class VoucherEngineApplication {
	public static void main(String[] args) {
		SpringApplication.run(VoucherEngineApplication.class, args);
	}
}