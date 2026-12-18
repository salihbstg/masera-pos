package com.maserapos.permission.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

import java.io.Serializable;
import java.util.UUID;

/** Kullanıcıya özel izin. Anahtar (kullanıcı, izin) olduğundan GRANT ve DENY birlikte bulunamaz. */
@Entity
@Table(name = "user_permissions")
@Getter
@NoArgsConstructor
public class UserPermission implements Persistable<UserPermission.Id> {
    @EmbeddedId
    private Id id;

    @Column(name = "company_id", nullable = false)
    private UUID companyUuid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private PermissionEffect effect;

    public UserPermission(UUID companyUuid, UUID userUuid, UUID permissionUuid, PermissionEffect effect) {
        this.id = new Id(userUuid, permissionUuid);
        this.companyUuid = companyUuid;
        this.effect = effect;
    }

    // Kayıtlar güncellenmez, silinip eklenir: save() her satır için önce SELECT çalıştırmasın.
    @Override
    public boolean isNew() {
        return true;
    }

    @Embeddable
    public record Id(@Column(name = "user_id") UUID userUuid,
                     @Column(name = "permission_id") UUID permissionUuid) implements Serializable {
    }
}
