package com.maserapos.permission.repository;

import com.maserapos.permission.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PermissionRepository extends JpaRepository<Permission, UUID> {

    List<Permission> findAllByOrderByModuleAscCodeAsc();

    List<Permission> findAllByCodeIn(Collection<String> codes);

    /**
     * Yetki kararının tek kaynağı: (rol izinleri ∪ GRANT) − DENY. Tek sorguda kullanıcı ve şirketin
     * aktifliği ile güncel token sürümü de okunur; kullanıcı token'daki şirkete ait değilse sonuç boştur.
     */
    @Query(nativeQuery = true, value = """
            SELECT u.is_active AS userActive,
                   u.token_version AS tokenVersion,
                   c.is_active AS companyActive,
                   (NOT EXISTS (SELECT 1 FROM user_permissions d
                                JOIN permissions p ON p.uuid = d.permission_id
                                WHERE d.user_id = u.uuid AND p.code = :code AND d.effect = 'DENY')
                    AND (EXISTS (SELECT 1 FROM user_permissions g
                                 JOIN permissions p ON p.uuid = g.permission_id
                                 WHERE g.user_id = u.uuid AND p.code = :code AND g.effect = 'GRANT')
                      OR EXISTS (SELECT 1 FROM role_permissions rp
                                 JOIN permissions p ON p.uuid = rp.permission_id
                                 WHERE rp.role_id = u.role_id AND p.code = :code))) AS permitted
            FROM users u
            JOIN companies c ON c.uuid = u.company_id
            WHERE u.uuid = :userUuid AND u.company_id = :companyUuid
            """)
    Optional<AccessDecision> decide(@Param("userUuid") UUID userUuid,
                                    @Param("companyUuid") UUID companyUuid,
                                    @Param("code") String code);

    /** Aynı kuralın liste hâli: kullanıcının etkin izin kodları. */
    @Query(nativeQuery = true, value = """
            SELECT p.code
            FROM permissions p
            JOIN users u ON u.uuid = :userUuid AND u.company_id = :companyUuid
            LEFT JOIN user_permissions up ON up.permission_id = p.uuid AND up.user_id = u.uuid
            LEFT JOIN role_permissions rp ON rp.permission_id = p.uuid AND rp.role_id = u.role_id
            WHERE up.effect = 'GRANT' OR (up.effect IS NULL AND rp.role_id IS NOT NULL)
            ORDER BY p.code
            """)
    List<String> findEffectiveCodes(@Param("userUuid") UUID userUuid, @Param("companyUuid") UUID companyUuid);

    /**
     * Verilen izinler rolden kaldırılırsa etkin izni azalacak kullanıcıların (pasifler dahil) şu anki etkin
     * izinlerinin birleşimi. Kaldırılan izin için kişisel kaydı (GRANT/DENY) olan kullanıcının etkin izni o kodda değişmez.
     */
    @Query(nativeQuery = true, value = """
            SELECT DISTINCT p.code
            FROM users u
            CROSS JOIN permissions p
            LEFT JOIN user_permissions up ON up.permission_id = p.uuid AND up.user_id = u.uuid
            LEFT JOIN role_permissions rp ON rp.permission_id = p.uuid AND rp.role_id = u.role_id
            WHERE u.role_id = :roleUuid AND u.company_id = :companyUuid
              AND (up.effect = 'GRANT' OR (up.effect IS NULL AND rp.role_id IS NOT NULL))
              AND EXISTS (SELECT 1 FROM permissions removed
                          WHERE removed.code IN (:removedCodes)
                            AND NOT EXISTS (SELECT 1 FROM user_permissions own
                                            WHERE own.user_id = u.uuid AND own.permission_id = removed.uuid))
            """)
    List<String> findEffectiveCodesOfUsersLosing(@Param("removedCodes") Collection<String> removedCodes,
                                                 @Param("roleUuid") UUID roleUuid,
                                                 @Param("companyUuid") UUID companyUuid);

    interface AccessDecision {
        Boolean getUserActive();

        Integer getTokenVersion();

        Boolean getCompanyActive();

        Boolean getPermitted();
    }
}
