package com.Abhishek.voucher_engine;

import org.springframework.boot.SpringApplication;

public class TestVoucherEngineApplication {

	public static void main(String[] args) {
		SpringApplication.from(VoucherEngineApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
