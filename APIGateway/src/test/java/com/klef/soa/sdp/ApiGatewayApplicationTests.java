package com.klef.soa.sdp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.CorsFilter;

@SpringBootTest
class ApiGatewayApplicationTests {

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private Environment environment;

	@Autowired
	private CorsFilter corsFilter;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.addFilters(corsFilter)
				.build();
	}

	@Test
	void contextLoads() {
		assertEquals("lb://user-service",
				environment.getProperty("spring.cloud.gateway.server.webmvc.routes[0].uri"));
		assertEquals("lb://vehicle-service",
				environment.getProperty("spring.cloud.gateway.server.webmvc.routes[1].uri"));
		assertEquals("lb://booking-service",
				environment.getProperty("spring.cloud.gateway.server.webmvc.routes[2].uri"));
	}

	@Test
	void actuatorHealthReturnsUp() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void corsPreflightAllowsConfiguredOriginAndRejectsUnknownOrigin() throws Exception {
		mockMvc.perform(options("/user/port")
						.header("Origin", "http://localhost:3000")
						.header("Access-Control-Request-Method", "GET"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));

		mockMvc.perform(options("/user/port")
						.header("Origin", "https://evil.example.com")
						.header("Access-Control-Request-Method", "GET"))
				.andExpect(status().isForbidden());
	}

}
