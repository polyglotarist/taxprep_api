package com.taxprep.api.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Public demo only: puts the database back to the made-up demo data once it is older than app.demo.reset-after.
 * Drops every table (Flyway clean), re-runs the migrations and the seeders; uploaded files go too, because the
 * demo keeps them in the database. Free hosts sleep when idle, so a fixed nightly time could be missed; instead
 * the age is checked at start-up (before the seeders run) and every hour.
 * The data's age is when the first migration was applied, read from Flyway's own history table.
 */
@Slf4j
@Component
@Profile("demo")
@Order(0)
@RequiredArgsConstructor
public class DemoReset implements CommandLineRunner {

    private final Flyway flyway;
    private final JdbcTemplate jdbc;
    private final DevDataSeeder users;
    private final DemoDataSeeder demoData;
    private final Clock clock;

    @Value("${app.demo.reset-after:PT24H}")
    private Duration resetAfter;

    /** At start-up only the wipe is needed: the seeders run next anyway (they have higher @Order). */
    @Override
    public void run(String... args) {
        if (isDue()) {
            wipe();
        }
    }

    @Scheduled(cron = "0 0 * * * *")
    public synchronized void hourly() throws Exception {
        if (isDue()) {
            wipe();
            users.run();
            demoData.run();
        }
    }

    /** When the current demo data started; the next reset is this plus reset-after. */
    public Instant dataSince() {
        Timestamp first = jdbc.queryForObject(
            "SELECT MIN(installed_on) FROM flyway_schema_history WHERE success", Timestamp.class);
        return first == null ? clock.instant() : first.toInstant();
    }

    public Instant nextResetAt() {
        return dataSince().plus(resetAfter);
    }

    private boolean isDue() {
        return !clock.instant().isBefore(nextResetAt());
    }

    private void wipe() {
        log.info("Resetting the demo database (data from {})", dataSince());
        flyway.clean();
        flyway.migrate();
    }
}
