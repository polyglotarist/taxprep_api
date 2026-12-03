package com.taxprep.api.unit;

import com.taxprep.api.service.DueDateCalculator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DueDateCalculatorTest {

    private final DueDateCalculator calculator = new DueDateCalculator();

    @ParameterizedTest(name = "{0} {2} extension={3} -> {4}")
    @CsvSource(nullValues = "null", value = {
        "1040,   IND, 2025, false, 2026-04-15",   // Wednesday
        "1040,   IND, 2025, true,  2026-10-15",
        "1120,   BUS, 2025, false, 2026-04-15",
        "1065,   BUS, 2025, false, 2026-03-16",   // March 15, 2026 is a Sunday
        "1120-S, BUS, 2025, true,  2026-09-15",
        "1040,   IND, 2026, false, 2027-04-15",
        "1040,   IND, 2027, false, 2028-04-17",   // April 15, 2028 is a Saturday
        "PLAN,   ADV, 2025, false, null",
    })
    void dueDate(String code, String category, int year, boolean extension, LocalDate expected) {
        assertThat(calculator.dueDate(code, category, year, extension)).isEqualTo(expected);
    }
}
