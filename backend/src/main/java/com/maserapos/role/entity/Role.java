package com.maserapos.role.entity;

import com.maserapos.company.entity.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "roles")
public class Role {
    /** Şirket kaydında oluşturulan sahip rolü. Adı değiştirilemez; sahip hesabı bu rolle tanınır. */
    public static final String OWNER_NAME = "OWNER";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false,length = 50)
    private String name;

    public boolean isOwner() {
        return OWNER_NAME.equalsIgnoreCase(name);
    }
}
