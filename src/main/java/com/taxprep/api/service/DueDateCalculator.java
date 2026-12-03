package com.taxprep.api.service;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.MonthDay;

/**
 * Federal filing deadlines for a tax year (calendar-year filers).
 * <ul>
 *   <li>S corporations (1120-S) and partnerships (1065): March 15; extension to September 15</li>
 *   <li>Individuals, C corporations and the rest: April 15; extension to October 15</li>
 *   <li>Advisory work (planning, audit support, bookkeeping): no filing deadline</li>
 * </ul>
 * A deadline on a weekend moves to the next Monday. Federal holidays are not handled.
 */
@Component
public class DueDateCalculator {

    private static final MonthDay MARCH_15 = MonthDay.of(3, 15);
    private static final MonthDay APRIL_15 = MonthDay.of(4, 15);

    public LocalDate dueDate(String serviceCode, String categoryCode, int taxYear, boolean extension) {
        if ("ADV".equals(categoryCode)) {
            return null;
        }
        MonthDay original = ("1120-S".equals(serviceCode) || "1065".equals(serviceCode)) ? MARCH_15 : APRIL_15;
        LocalDate date = original.atYear(taxYear + 1);
        if (extension) {
            date = date.plusMonths(6);
        }
        return nextBusinessDay(date);
    }

    private static LocalDate nextBusinessDay(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case SATURDAY -> date.plusDays(2);
            case SUNDAY -> date.plusDays(1);
            default -> date;
        };
    }
}
