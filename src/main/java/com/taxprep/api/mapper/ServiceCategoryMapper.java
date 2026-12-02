package com.taxprep.api.mapper;

import com.taxprep.api.dto.response.ServiceCategoryResponse;
import com.taxprep.api.entity.ServiceCategory;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ServiceCategoryMapper {
    ServiceCategoryResponse toResponse(ServiceCategory category);
}
