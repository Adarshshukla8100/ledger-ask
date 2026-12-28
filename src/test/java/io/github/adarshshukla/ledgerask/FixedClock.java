package io.github.adarshshukla.ledgerask;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Tests always run on 15 March 2026, so "last month" is February 2026. */
@TestConfiguration
public class FixedClock {

    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-03-15T06:00:00Z"), ZoneId.of("Asia/Kolkata"));
    }
}
