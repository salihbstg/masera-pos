package com.maserapos.role.repository;

import com.maserapos.role.entity.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {
    // Büyük/küçük harf duyarsız karşılaştırma dil ayarından bağımsızdır: tr_TR veritabanında upper()/lower()
    // 'i'/'I' harflerini Türkçe kurallarla çevirir (I -> ı), bu da "Waiter" ile "WAITER" eşleşmesini bozar.
    // Bu yüzden iki taraf da önce I/İ -> i çevrilip sonra lower() uygulanır (ASCII kuralı).
    @Query("""
            select count(r) > 0 from Role r
            where r.company.uuid = :companyUuid
              and lower(function('translate', r.name, 'Iİ', 'ii'))
                = lower(function('translate', cast(:name as string), 'Iİ', 'ii'))
            """)
    boolean existsByCompany_UuidAndNameIgnoreCase(@Param("companyUuid") UUID companyUuid,
                                                  @Param("name") String name);

    @Query("""
            select count(r) > 0 from Role r
            where r.company.uuid = :companyUuid
              and r.uuid <> :uuid
              and lower(function('translate', r.name, 'Iİ', 'ii'))
                = lower(function('translate', cast(:name as string), 'Iİ', 'ii'))
            """)
    boolean existsByCompany_UuidAndNameIgnoreCaseAndUuidNot(@Param("companyUuid") UUID companyUuid,
                                                            @Param("name") String name,
                                                            @Param("uuid") UUID uuid);

    Optional<Role> findByUuidAndCompany_Uuid(UUID uuid, UUID companyUuid);

    Page<Role> findAllByCompany_Uuid(UUID companyUuid, Pageable pageable);
}
