package org.example.be_porfolio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BePorfolioApplication {

    public static void main(String[] args) {
        SpringApplication.run(BePorfolioApplication.class, args);
    }

}
