package com.taxprep.api.mapper;

import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.StatusChangeResponse;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.EngagementStatusChange;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface EngagementMapper {

    @Mapping(target = "clientId", source = "client.id")
    @Mapping(target = "clientName", expression = "java(engagement.getClient().displayName())")
    @Mapping(target = "serviceId", source = "service.id")
    @Mapping(target = "serviceCode", source = "service.code")
    @Mapping(target = "serviceName", source = "service.name")
    @Mapping(target = "preparerId", source = "preparer.id")
    @Mapping(target = "preparerEmail", source = "preparer.email")
    @Mapping(target = "preparerName", expression = "java(engagement.getPreparer() == null ? null : engagement.getPreparer().displayName())")
    @Mapping(target = "allowedNextStatuses", expression = "java(engagement.getStatus().next())")
    @Mapping(target = "originalDueDate", expression = "java(originalDueDate(engagement))")
    @Mapping(target = "extendsEngagementId", source = "extendsEngagement.id")
    @Mapping(target = "extendsLabel", expression = "java(label(engagement.getExtendsEngagement()))")
    @Mapping(target = "needsReturnSignature", expression = "java(engagement.getService().needsReturnSignature())")
    @Mapping(target = "extensionEngagementId", ignore = true)
    @Mapping(target = "extensionLabel", ignore = true)
    EngagementResponse toResponse(Engagement engagement);

    /** "1040 · 2026" */
    default String label(Engagement e) {
        return e == null ? null : e.getService().getCode() + " · " + e.getTaxYear();
    }

    default java.time.LocalDate originalDueDate(Engagement e) {
        return new com.taxprep.api.service.DueDateCalculator()
            .dueDate(e.getService().getCode(), e.getService().getCategory().getCode(), e.getTaxYear(), false);
    }

    StatusChangeResponse toResponse(EngagementStatusChange change);
}
