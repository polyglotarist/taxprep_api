package com.taxprep.api.enums;

/** Pretend cards for test payments: one always works, one is always declined. */
public enum TestCard {
    VISA_4242("4242", true),
    VISA_0002("0002", false);

    private final String last4;
    private final boolean approved;

    TestCard(String last4, boolean approved) {
        this.last4 = last4;
        this.approved = approved;
    }

    public String last4() {
        return last4;
    }

    public boolean approved() {
        return approved;
    }
}
