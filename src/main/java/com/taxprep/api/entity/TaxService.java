package com.taxprep.api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** A service the firm sells, such as a Form 1040 return. Named TaxService to avoid clashing with Spring's @Service. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tax_service")
public class TaxService extends BaseEntity {

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal baseFee;

    @Column(nullable = false, precision = 5, scale = 1)
    private BigDecimal estimatedHours;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_category_id")
    private ServiceCategory category;

    /** Forms 4868 and 7004 only exist to extend another return. */
    public boolean isExtension() {
        return "4868".equals(code) || "7004".equals(code);
    }

    /** Tax returns are approved by the client before filing; advisory work and extensions have nothing to approve. */
    public boolean needsReturnSignature() {
        return !isExtension() && !"ADV".equals(category.getCode());
    }
}
