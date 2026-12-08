package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Smoke test that verifies the application context starts with the test profile.
 */
@SpringBootTest
@ActiveProfiles("test")
class DemoApplicationTests {

	/**
	 * Fails the build when the application context cannot start.
	 */
	@Test
	void contextLoads() {
	}

}
