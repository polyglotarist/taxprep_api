package com.taxprep.api.mapper;

import com.taxprep.api.dto.request.ClientRequest;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.ClientType;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ClientMapper {

    @Mapping(target = "displayName", expression = "java(client.displayName())")
    @Mapping(target = "maskedTaxId", expression = "java(maskTaxId(client))")
    ClientResponse toResponse(Client client);

    Client toEntity(ClientRequest request);

    void update(@MappingTarget Client client, ClientRequest request);

    /** SSN as ***-**-1234, EIN as **-***1234; null when no digits are on file. */
    default String maskTaxId(Client client) {
        String last4 = client.getTaxIdLast4();
        if (last4 == null) {
            return null;
        }
        return client.getClientType() == ClientType.BUSINESS ? "**-***" + last4 : "***-**-" + last4;
    }
}
