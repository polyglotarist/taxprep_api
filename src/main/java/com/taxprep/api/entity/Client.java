package com.taxprep.api.entity;

import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.FilingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A person or business the firm prepares returns for.
 * Only the last 4 digits of the SSN or EIN are stored, never the full number.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "client")
public class Client extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ClientType clientType;

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(length = 200)
    private String businessName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(length = 200)
    private String street;

    @Column(length = 100)
    private String city;

    @Column(length = 2)
    private String state;

    @Column(length = 10)
    private String zip;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private FilingStatus filingStatus;

    @Column(name = "tax_id_last4", length = 4)
    private String taxIdLast4;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private boolean anonymised;

    /** The client's own login for the portal, if staff have given them access. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "portal_user_id")
    private AppUser portalUser;

    /** The business name for businesses, otherwise "First Last". */
    public String displayName() {
        if (clientType == ClientType.BUSINESS && businessName != null) {
            return businessName;
        }
        return firstName + " " + lastName;
    }
}
