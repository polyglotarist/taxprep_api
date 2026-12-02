package com.taxprep.api.dto.response;

import java.math.BigDecimal;

public record TaxServiceResponse(
        Long id,
        String code,
        String name,
        BigDecimal baseFee,
        BigDecimal estimatedHours,
        String description,
        boolean active,
        String categoryCode,
        String categoryName) {
}
