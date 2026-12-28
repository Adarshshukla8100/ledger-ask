package io.github.adarshshukla.ledgerask.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class TimeConfig {

    /** One clock for the whole app, so "last month" means the bank's last month and tests can fix the date. */
    @Bean
    Clock clock(@Value("${ledgerask.zone}") ZoneId zone) {
        return Clock.system(zone);
    }
}
