package com.taxprep.api.mapper;

import com.taxprep.api.dto.response.DocumentResponse;
import com.taxprep.api.entity.EngagementDocument;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DocumentMapper {

    @Mapping(target = "engagementId", source = "engagement.id")
    DocumentResponse toResponse(EngagementDocument document);
}
