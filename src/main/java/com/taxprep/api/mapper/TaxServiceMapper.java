package com.taxprep.api.mapper;

import com.taxprep.api.dto.response.TaxServiceResponse;
import com.taxprep.api.entity.TaxService;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TaxServiceMapper {

    @Mapping(target = "categoryCode", source = "category.code")
    @Mapping(target = "categoryName", source = "category.name")
    TaxServiceResponse toResponse(TaxService service);
}
