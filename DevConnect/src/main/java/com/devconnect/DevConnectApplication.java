package com.devconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {"com.devconnect", "back"})
@EntityScan(basePackages = "back.model")
@EnableJpaRepositories(basePackages = "back.repository")
public class DevConnectApplication {

	public static void main(String[] args) {
		SpringApplication.run(DevConnectApplication.class, args);
	}

}
