package com.maserapos.permission.service;

import com.maserapos.audit.AuditAction;
import com.maserapos.audit.AuditEntityType;
import com.maserapos.audit.service.AuditLogService;
import com.maserapos.permission.PermissionCode;
import com.maserapos.permission.dto.PermissionResponse;
import com.maserapos.permission.dto.RolePermissionsRequest;
import com.maserapos.permission.dto.RolePermissionsResponse;
import com.maserapos.permission.dto.UserPermissionsRequest;
import com.maserapos.permission.dto.UserPermissionsResponse;
import com.maserapos.permission.entity.Permission;
import com.maserapos.permission.entity.PermissionEffect;
import com.maserapos.permission.entity.RolePermission;
import com.maserapos.permission.entity.UserPermission;
import com.maserapos.permission.exception.ConflictingPermissionException;
import com.maserapos.permission.exception.PermissionSelfLockoutException;
import com.maserapos.permission.exception.UnknownPermissionException;
import com.maserapos.permission.repository.PermissionRepository;
import com.maserapos.permission.repository.RolePermissionRepository;
import com.maserapos.permission.repository.UserPermissionRepository;
import com.maserapos.role.entity.Role;
import com.maserapos.role.exception.OwnerProtectedException;
import com.maserapos.role.exception.RoleNotFoundException;
import com.maserapos.role.repository.RoleRepository;
import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.user.entity.User;
import com.maserapos.user.exception.UserNotFoundException;
import com.maserapos.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Rol ve kullanıcı izinlerini yönetir. Hedef rol/kullanıcı her zaman JWT'deki şirkette aranır (başkası 404). */
@Service
@RequiredArgsConstructor
public class PermissionService {
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserPermissionRepository userPermissionRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public List<PermissionResponse> getCatalog() {
        return permissionRepository.findAllByOrderByModuleAscCodeAsc().stream()
                .map(p -> new PermissionResponse(p.getCode(), p.getModule(), p.getDescription()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RolePermissionsResponse getRolePermissions(UUID roleUuid) {
        UUID companyUuid = currentUserService.getCurrentCompanyUuid();
        requireRole(roleUuid, companyUuid);
        return new RolePermissionsResponse(roleUuid, rolePermissionRepository.findCodes(roleUuid, companyUuid));
    }

    @Transactional
    public RolePermissionsResponse setRolePermissions(UUID roleUuid, RolePermissionsRequest request) {
        UUID companyUuid = currentUserService.getCurrentCompanyUuid();
        // OWNER her zaman tüm izinlere sahiptir: kimse sahibin yetkisini kısamaz.
        if (requireRole(roleUuid, companyUuid).isOwner()) {
            throw OwnerProtectedException.role();
        }
        Map<String, Permission> requested = findPermissions(request.permissions());

        Set<String> current = new HashSet<>(rolePermissionRepository.findCodes(roleUuid, companyUuid));
        Set<String> added = minus(requested.keySet(), current);
        Set<String> removed = minus(current, requested.keySet());
        requireActorHolds(added, companyUuid);
        if (!removed.isEmpty()) {
            // Rolden izin kaldırmak, roldeki kullanıcıların yetkisini azaltır: hiçbiri işlemi yapandan yetkili olamaz.
            requireActorHolds(new TreeSet<>(
                    permissionRepository.findEffectiveCodesOfUsersLosing(removed, roleUuid, companyUuid)), companyUuid);
        }

        if (!added.isEmpty() || !removed.isEmpty()) {
            rolePermissionRepository.deleteByCodes(roleUuid, companyUuid, removed);
            rolePermissionRepository.saveAllAndFlush(added.stream()
                    .map(code -> new RolePermission(companyUuid, roleUuid, requested.get(code).getUuid())).toList());
            requireActorKeeps(PermissionCode.ROLE_PERMISSION_MANAGE, companyUuid);
            auditLogService.record(AuditAction.ROLE_PERMISSIONS_CHANGED, AuditEntityType.ROLE, roleUuid,
                    Map.of("added", added, "removed", removed));
        }
        return new RolePermissionsResponse(roleUuid, rolePermissionRepository.findCodes(roleUuid, companyUuid));
    }

    @Transactional(readOnly = true)
    public UserPermissionsResponse getUserPermissions(UUID userUuid) {
        UUID companyUuid = currentUserService.getCurrentCompanyUuid();
        requireUser(userUuid, companyUuid);
        return userPermissions(userUuid, companyUuid);
    }

    @Transactional
    public UserPermissionsResponse setUserPermissions(UUID userUuid, UserPermissionsRequest request) {
        UUID companyUuid = currentUserService.getCurrentCompanyUuid();
        if (requireUser(userUuid, companyUuid).getRole().isOwner()) {
            throw OwnerProtectedException.account();
        }
        Set<String> conflicts = new TreeSet<>(request.grants());
        conflicts.retainAll(request.denies());
        if (!conflicts.isEmpty()) {
            throw new ConflictingPermissionException(conflicts);
        }
        Map<String, Permission> grants = findPermissions(request.grants());
        Map<String, Permission> denies = findPermissions(request.denies());

        UserPermissionsResponse before = userPermissions(userUuid, companyUuid);
        Set<String> newGrants = minus(grants.keySet(), before.grants());
        Set<String> liftedDenies = minus(before.denies(), denies.keySet());
        // Red kaldırmak da yetki verebilir; ikisi için de işlemi yapanın o izne sahip olması gerekir.
        Set<String> widening = new TreeSet<>(newGrants);
        widening.addAll(liftedDenies);
        requireActorHolds(widening, companyUuid);
        // Yeni red veya kaldırılan ek izin yetkiyi azaltır: kendisinden yetkili birini önce zayıflatıp sonra yönetemesin.
        if (!minus(denies.keySet(), before.denies()).isEmpty() || !minus(before.grants(), grants.keySet()).isEmpty()) {
            requireActorCanManageUser(userUuid);
        }

        if (!before.grants().equals(sorted(grants)) || !before.denies().equals(sorted(denies))) {
            userPermissionRepository.deleteAllOfUser(userUuid, companyUuid);
            userPermissionRepository.saveAll(grants.values().stream()
                    .map(p -> new UserPermission(companyUuid, userUuid, p.getUuid(), PermissionEffect.GRANT)).toList());
            userPermissionRepository.saveAll(denies.values().stream()
                    .map(p -> new UserPermission(companyUuid, userUuid, p.getUuid(), PermissionEffect.DENY)).toList());
            userPermissionRepository.flush();
            requireActorKeeps(PermissionCode.USER_PERMISSION_MANAGE, companyUuid);
            auditLogService.record(AuditAction.USER_PERMISSIONS_CHANGED, AuditEntityType.USER, userUuid,
                    Map.of("grantsBefore", before.grants(), "grantsAfter", sorted(grants),
                            "deniesBefore", before.denies(), "deniesAfter", sorted(denies)));
        }
        return userPermissions(userUuid, companyUuid);
    }

    /** Yalnızca şirket kaydı içindir: ilk (OWNER) rol, şirketi yönetebilmesi için tüm katalogla başlar. */
    @Transactional
    public void grantAllToRole(UUID companyUuid, UUID roleUuid) {
        rolePermissionRepository.saveAll(permissionRepository.findAll().stream()
                .map(p -> new RolePermission(companyUuid, roleUuid, p.getUuid())).toList());
    }

    /** Rol atamak, rolün izinlerini vermek demektir: işlemi yapan bu izinlerin hepsine sahip olmalıdır. */
    @Transactional(readOnly = true)
    public void requireActorCanAssignRole(UUID roleUuid) {
        UUID companyUuid = currentUserService.getCurrentCompanyUuid();
        requireActorHolds(new TreeSet<>(rolePermissionRepository.findCodes(roleUuid, companyUuid)), companyUuid);
    }

    /**
     * Kullanıcının bilgilerini, rolünü veya şifresini değiştiren, yetkisini azaltan ya da hesabını
     * pasifleştiren/aktifleştiren, hedefin etkin izinlerinin hepsine sahip olmalıdır. Değişiklik yazılmadan önce çağrılır: hedefin o anki izinleri esas alınır.
     */
    @Transactional(readOnly = true)
    public void requireActorCanManageUser(UUID userUuid) {
        UUID companyUuid = currentUserService.getCurrentCompanyUuid();
        requireActorHolds(new TreeSet<>(permissionRepository.findEffectiveCodes(userUuid, companyUuid)), companyUuid);
    }

    /** İzinlerden bağımsızdır: yalnızca şirket sahibinin yapabileceği işlemler içindir. */
    @Transactional(readOnly = true)
    public void requireActorIsOwner() {
        if (!requireUser(currentUserService.getCurrentUserUuid(), currentUserService.getCurrentCompanyUuid())
                .getRole().isOwner()) {
            throw new AccessDeniedException("Bu işlemi yalnızca şirket sahibi yapabilir.");
        }
    }

    // Şirketin izin yönetimini kimsenin yapamadığı bir duruma düşmesini önler; exception tüm değişikliği geri alır.
    private void requireActorKeeps(PermissionCode permission, UUID companyUuid) {
        if (!permissionRepository.findEffectiveCodes(currentUserService.getCurrentUserUuid(), companyUuid)
                .contains(permission.name())) {
            throw new PermissionSelfLockoutException();
        }
    }

    // Yetki yükseltmeyi engeller: kimse kendisinde olmayan bir izni başkasına (veya kendine) veremez.
    private void requireActorHolds(Set<String> codes, UUID companyUuid) {
        if (codes.isEmpty()) {
            return;
        }
        Set<String> missing = minus(codes,
                permissionRepository.findEffectiveCodes(currentUserService.getCurrentUserUuid(), companyUuid));
        if (!missing.isEmpty()) {
            throw new AccessDeniedException("Sahip olunmayan izin verilemez: " + missing);
        }
    }

    private UserPermissionsResponse userPermissions(UUID userUuid, UUID companyUuid) {
        return new UserPermissionsResponse(userUuid,
                userPermissionRepository.findCodes(userUuid, companyUuid, PermissionEffect.GRANT),
                userPermissionRepository.findCodes(userUuid, companyUuid, PermissionEffect.DENY),
                permissionRepository.findEffectiveCodes(userUuid, companyUuid));
    }

    private Map<String, Permission> findPermissions(Collection<String> codes) {
        Map<String, Permission> found = permissionRepository.findAllByCodeIn(codes).stream()
                .collect(Collectors.toMap(Permission::getCode, Function.identity()));
        Set<String> unknown = minus(codes, found.keySet());
        if (!unknown.isEmpty()) {
            throw new UnknownPermissionException(unknown);
        }
        return found;
    }

    private Role requireRole(UUID roleUuid, UUID companyUuid) {
        return roleRepository.findByUuidAndCompany_Uuid(roleUuid, companyUuid).orElseThrow(RoleNotFoundException::new);
    }

    private User requireUser(UUID userUuid, UUID companyUuid) {
        return userRepository.findByUuidAndCompany_Uuid(userUuid, companyUuid).orElseThrow(UserNotFoundException::new);
    }

    private static List<String> sorted(Map<String, Permission> permissions) {
        return permissions.keySet().stream().sorted().toList();
    }

    private static Set<String> minus(Collection<String> left, Collection<String> right) {
        Set<String> result = new TreeSet<>(left);
        right.forEach(result::remove);
        return result;
    }
}
