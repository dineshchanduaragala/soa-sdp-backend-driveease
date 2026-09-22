package com.klef.soa.sdp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class VehicleServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(VehicleServiceApplication.class, args);
        System.out.println("=========================================================");
        System.out.println(" DriveEase Vehicle Service is Running on Port 6002");
        System.out.println(" Swagger UI: http://localhost:6002/swagger-ui/index.html");
        System.out.println("=========================================================");
    }
}
