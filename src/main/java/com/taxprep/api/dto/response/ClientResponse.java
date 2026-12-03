package com.taxprep.api.dto.response;

import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.FilingStatus;

public record ClientResponse(
    Long id,
    ClientType clientType,
    String displayName,
    String firstName,
    String lastName,
    String businessName,
    String email,
    String phone,
    String street,
    String city,
    String state,
    String zip,
    FilingStatus filingStatus,
    String maskedTaxId,
    String notes,
    boolean anonymised,
    /** Login email of an enabled portal account, or null. */
    String portalEmail) {
}
