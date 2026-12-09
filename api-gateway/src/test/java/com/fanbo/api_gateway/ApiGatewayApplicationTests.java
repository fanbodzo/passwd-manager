package com.fanbo.api_gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// gateway nie potrzebuje bazy ani RabbitMQ - sprawdza, ze konfiguracja tras sie laduje
@SpringBootTest
class ApiGatewayApplicationTests {

	@Test
	void contextLoads() {
	}

}
