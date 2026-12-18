package com.maserapos.permission.repository;

import com.maserapos.permission.entity.UserPermission;
import com.maserapos.permission.entity.PermissionEffect;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserPermissionRepository extends JpaRepository<UserPermission, UserPermission.Id> {

    @Query("""
            select p.code from UserPermission up join Permission p on p.uuid = up.id.permissionUuid
            where up.id.userUuid = :userUuid and up.companyUuid = :companyUuid and up.effect = :effect
            order by p.code
            """)
    List<String> findCodes(@Param("userUuid") UUID userUuid, @Param("companyUuid") UUID companyUuid,
                           @Param("effect") PermissionEffect effect);

    @Modifying
    @Query("delete from UserPermission up where up.id.userUuid = :userUuid and up.companyUuid = :companyUuid")
    void deleteAllOfUser(@Param("userUuid") UUID userUuid, @Param("companyUuid") UUID companyUuid);
}
