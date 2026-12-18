package com.maserapos.permission.repository;

import com.maserapos.permission.entity.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermission.Id> {

    @Query("""
            select p.code from RolePermission rp join Permission p on p.uuid = rp.id.permissionUuid
            where rp.id.roleUuid = :roleUuid and rp.companyUuid = :companyUuid
            order by p.code
            """)
    List<String> findCodes(@Param("roleUuid") UUID roleUuid, @Param("companyUuid") UUID companyUuid);

    @Modifying
    @Query("""
            delete from RolePermission rp
            where rp.id.roleUuid = :roleUuid and rp.companyUuid = :companyUuid
              and rp.id.permissionUuid in (select p.uuid from Permission p where p.code in :codes)
            """)
    void deleteByCodes(@Param("roleUuid") UUID roleUuid, @Param("companyUuid") UUID companyUuid,
                       @Param("codes") Collection<String> codes);
}
