package com.taxprep.api.dto.response;

public record ServiceCategoryResponse(
        Long id,
        String code,
        String name,
        String description) {
}
