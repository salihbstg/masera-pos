package com.maserapos.user.entity;

import com.maserapos.company.entity.Company;
import com.maserapos.role.entity.Role;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(
                name = "uk_user_company_username",
                columnNames = {"company_id", "username"}
        )
})
@Getter
@Setter
// Yalnızca değişen kolonlar yazılır: eşzamanlı bir ad/rol/durum güncellemesi, yeni şifreyi ve tokenVersion'ı eskisiyle ezmez.
@DynamicUpdate
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(nullable = false, length = 100)
    private String password;

    // Şifre değişince UserRepository.incrementTokenVersion ile artar; eski JWT'ler geçersiz kalır.
    @Column(nullable = false)
    private int tokenVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(nullable = false)
    private Boolean isActive;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist(){
        this.isActive=true;
        this.createdAt=Instant.now();
        this.updatedAt=Instant.now();
    }

    @PreUpdate
    public void preUpdate(){
        this.updatedAt=Instant.now();
    }
}
