package com.taxprep.api.dto.response;

import java.time.Instant;

/**
 * Tells the sign-in page and the banner whether this is the public demo and when its data is reset,
 * and every page the upload limit (smaller on the demo) and whether invoices can be paid with a test card.
 */
public record DemoInfoResponse(boolean demo, Instant nextResetAt, long maxUploadMb,
                               boolean testPayments) {
}
