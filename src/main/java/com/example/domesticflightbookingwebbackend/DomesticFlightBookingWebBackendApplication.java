package com.example.domesticflightbookingwebbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.ZoneId;
import java.util.TimeZone;

@SpringBootApplication
@EnableAsync
@EnableScheduling
public class DomesticFlightBookingWebBackendApplication {

    public static void main(String[] args) {
        // Toàn hệ thống dùng giờ Việt Nam; không phụ thuộc múi giờ của máy chủ/IDE.
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Ho_Chi_Minh")));
        SpringApplication.run(DomesticFlightBookingWebBackendApplication.class, args);
    }

}
