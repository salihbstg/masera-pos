package com.maserapos.permission.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

/** Sistem izin kataloğu: uygulama yalnızca okur, yeni izinler migration ile eklenir. */
@Entity
@Immutable
@Table(name = "permissions")
@Getter
public class Permission {
    @Id
    private UUID uuid;

    @Column(nullable = false, length = 60)
    private String code;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false, length = 30)
    private String module;

    @Column(nullable = false)
    private Instant createdAt;
}
