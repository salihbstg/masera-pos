package com.maserapos.permission.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

import java.io.Serializable;
import java.util.UUID;

/** Şirket kolonu, rolle aynı şirkete ait olmayı veritabanında (bileşik FK) garanti eder. */
@Entity
@Table(name = "role_permissions")
@Getter
@NoArgsConstructor
public class RolePermission implements Persistable<RolePermission.Id> {
    @EmbeddedId
    private Id id;

    @Column(name = "company_id", nullable = false)
    private UUID companyUuid;

    public RolePermission(UUID companyUuid, UUID roleUuid, UUID permissionUuid) {
        this.id = new Id(roleUuid, permissionUuid);
        this.companyUuid = companyUuid;
    }

    // Kayıtlar güncellenmez, silinip eklenir: save() her satır için önce SELECT çalıştırmasın.
    @Override
    public boolean isNew() {
        return true;
    }

    @Embeddable
    public record Id(@Column(name = "role_id") UUID roleUuid,
                     @Column(name = "permission_id") UUID permissionUuid) implements Serializable {
    }
}
