package com.taxprep.api.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;

/** When the firm takes appointments: weekdays, 9:00 to 17:00 in the firm's time zone (app.firm.time-zone). */
@Component
public class FirmHours {

    public static final LocalTime OPENS = LocalTime.of(9, 0);
    public static final LocalTime CLOSES = LocalTime.of(17, 0);

    private final ZoneId zone;

    public FirmHours(@Value("${app.firm.time-zone:America/New_York}") String zone) {
        this.zone = ZoneId.of(zone);
    }

    public ZoneId zone() {
        return zone;
    }

    public boolean isOpenOn(DayOfWeek day) {
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
    }
}
