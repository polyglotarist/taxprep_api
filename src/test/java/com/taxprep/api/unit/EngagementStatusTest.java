package com.taxprep.api.unit;

import com.taxprep.api.enums.EngagementStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.taxprep.api.enums.EngagementStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class EngagementStatusTest {

    @Test
    void happyPath_isAllowedStepByStep() {
        EngagementStatus[] path = {DRAFT, LETTER_SENT, SIGNED, AWAITING_DOCS, IN_PREP, IN_REVIEW, READY_TO_FILE, FILED, ACCEPTED};
        for (int i = 0; i < path.length - 1; i++) {
            assertThat(path[i].canMoveTo(path[i + 1])).as(path[i] + " -> " + path[i + 1]).isTrue();
        }
    }

    @Test
    void sendBacksAndRefiling_areAllowed() {
        assertThat(IN_REVIEW.canMoveTo(IN_PREP)).isTrue();
        assertThat(IN_PREP.canMoveTo(AWAITING_DOCS)).isTrue();
        assertThat(REJECTED.canMoveTo(IN_PREP)).isTrue();
    }

    @Test
    void skippingAhead_isNotAllowed() {
        assertThat(DRAFT.canMoveTo(FILED)).isFalse();
        assertThat(IN_PREP.canMoveTo(READY_TO_FILE)).isFalse();
    }

    @Test
    void filedReturns_cannotBeCanceled() {
        assertThat(READY_TO_FILE.canMoveTo(CANCELED)).isFalse();
        assertThat(FILED.canMoveTo(CANCELED)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(names = {"ACCEPTED", "CANCELED"})
    void terminalStatuses_haveNoNextStatus(EngagementStatus status) {
        assertThat(status.next()).isEmpty();
        assertThat(status.isClosedForFiling()).isTrue();
    }
}
