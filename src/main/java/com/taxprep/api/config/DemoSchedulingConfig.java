package com.taxprep.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Scheduled for the public demo's hourly reset check. Nothing else in the app is scheduled. */
@Configuration
@Profile("demo")
@EnableScheduling
public class DemoSchedulingConfig {
}
