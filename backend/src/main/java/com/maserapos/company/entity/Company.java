    package com.maserapos.company.entity;

    import jakarta.persistence.*;
    import lombok.Getter;
    import lombok.Setter;
    import org.hibernate.annotations.DynamicUpdate;

    import java.time.Instant;
    import java.util.UUID;

    @Entity
    @Table(name = "companies")
    @Getter
    @Setter
    // Yalnızca değişen kolonlar yazılır: eşzamanlı bir ad güncellemesi, sahibin yeni giriş e-postasını eskisiyle ezmez.
    @DynamicUpdate
    public class Company {
        @Id
        @GeneratedValue(strategy = GenerationType.UUID)
        private UUID uuid;

        @Column(nullable = false, length = 50)
        private String companyName;

        @Column(nullable = false, unique = true, length = 50)
        private String contactEmail;

        @Column(unique = true)
        String phone;

        @Column(nullable = false, unique = true)
        private UUID portalAddress;

        @Column(nullable = false)
        private Boolean isActive;

        @Column(nullable = false, updatable = false)
        private Instant createdAt;

        @Column(nullable = false)
        private Instant updatedAt;

        @PrePersist
        public void prePersist() {
            this.isActive = true;
            this.createdAt = Instant.now();
            this.updatedAt = Instant.now();
            this.portalAddress = UUID.randomUUID();
        }

        @PreUpdate
        public void preUpdate() {
            this.updatedAt = Instant.now();
        }

    }
