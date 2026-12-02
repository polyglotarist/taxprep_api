package com.taxprep.api;

import org.springframework.boot.SpringApplication;

public class TestTaxPrepApplication {

	public static void main(String[] args) {
		SpringApplication.from(TaxPrepApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
