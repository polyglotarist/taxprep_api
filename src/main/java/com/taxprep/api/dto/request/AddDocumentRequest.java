package com.taxprep.api.dto.request;

import com.taxprep.api.enums.DocumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddDocumentRequest(
    @NotNull @Schema(example = "OTHER") DocumentType documentType,
    @NotBlank @Size(max = 200) @Schema(example = "Closing statement for the house sold in June") String description,
    @Schema(example = "true") boolean required) {
}
