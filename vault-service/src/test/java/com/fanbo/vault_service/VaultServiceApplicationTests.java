package com.fanbo.vault_service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// stawia caly kontekst Springa - potrzebuje kontenerow z docker-compose (mvnw verify -Pintegration)
@Tag("integration")
@SpringBootTest
class VaultServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
