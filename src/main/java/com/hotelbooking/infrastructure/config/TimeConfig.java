package com.hotelbooking.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    /** All properties are in India, so "today" for check-in and cancellation rules is India's date. */
    public static final ZoneId PLATFORM_ZONE = ZoneId.of("Asia/Kolkata");

    @Bean
    public Clock clock() {
        return Clock.system(PLATFORM_ZONE);
    }
}
