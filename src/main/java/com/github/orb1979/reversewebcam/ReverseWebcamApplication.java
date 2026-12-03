package com.github.orb1979.reversewebcam;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ReverseWebcamApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReverseWebcamApplication.class, args);
    }
}
