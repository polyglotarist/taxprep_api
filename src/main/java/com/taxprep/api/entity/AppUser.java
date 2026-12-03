package com.taxprep.api.entity;

import com.taxprep.api.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "app_user")
public class AppUser extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;

    /** Shown instead of the email in the app. Null for client logins. */
    @Column(length = 100)
    private String fullName;

    /** Most open returns a preparer should carry; null means no limit. */
    private Integer capacity;

    /** The name if there is one, otherwise the part of the email before the @. */
    public String displayName() {
        if (fullName != null && !fullName.isBlank()) {
            return fullName;
        }
        return email == null ? "User " + getId() : email.substring(0, Math.max(0, email.indexOf('@')));
    }
}