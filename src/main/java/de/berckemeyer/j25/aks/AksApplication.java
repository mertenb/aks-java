package de.berckemeyer.j25.aks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AksApplication {

	public static void main(String[] args) {
		SpringApplication.run(AksApplication.class, args);
	}

}
