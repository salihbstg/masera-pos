package com.maserapos.user.repository;

import com.maserapos.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
    // Büyük/küçük harf duyarsız karşılaştırma dil ayarından bağımsızdır: tr_TR veritabanında upper()/lower()
    // 'i'/'I' harflerini Türkçe kurallarla çevirir (I -> ı), bu da "Ali" ile "ALI" eşleşmesini bozar.
    // Bu yüzden iki taraf da önce I/İ -> i çevrilip sonra lower() uygulanır (ASCII kuralı).
    @Query("""
            select count(u) > 0 from User u
            where u.company.uuid = :companyUuid
              and lower(function('translate', u.username, 'Iİ', 'ii'))
                = lower(function('translate', cast(:username as string), 'Iİ', 'ii'))
            """)
    boolean existsByCompany_UuidAndUsernameIgnoreCase(@Param("companyUuid") UUID companyUuid,
                                                      @Param("username") String username);

    @Query("""
            select count(u) > 0 from User u
            where u.company.uuid = :companyUuid
              and u.uuid <> :uuid
              and lower(function('translate', u.username, 'Iİ', 'ii'))
                = lower(function('translate', cast(:username as string), 'Iİ', 'ii'))
            """)
    boolean existsByCompany_UuidAndUsernameIgnoreCaseAndUuidNot(@Param("companyUuid") UUID companyUuid,
                                                                @Param("username") String username,
                                                                @Param("uuid") UUID uuid);

    boolean existsByRole_Uuid(UUID roleUuid);

    Optional<User> findByUuidAndCompany_Uuid(UUID uuid, UUID companyUuid);

    // Artırma veritabanında yapılır: eşzamanlı iki şifre değişikliği aynı sürümü üretemez.
    @Modifying
    @Query("update User u set u.tokenVersion = u.tokenVersion + 1 where u.uuid = :uuid")
    void incrementTokenVersion(@Param("uuid") UUID uuid);

    @Query("""
            select u from User u
            where u.company.uuid = :companyUuid
              and lower(function('translate', u.username, 'Iİ', 'ii'))
                = lower(function('translate', cast(:username as string), 'Iİ', 'ii'))
            """)
    Optional<User> findByCompany_UuidAndUsernameIgnoreCase(@Param("companyUuid") UUID companyUuid,
                                                           @Param("username") String username);
}
