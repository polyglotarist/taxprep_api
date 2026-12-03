package com.taxprep.api.dto.response.portal;

/** What a client sees about themselves. No internal notes. */
public record PortalProfileResponse(
    String displayName, String firstName, String lastName, String email, String phone,
    String street, String city, String state, String zip, String maskedTaxId) {
}
