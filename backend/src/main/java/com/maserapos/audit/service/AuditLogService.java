package com.maserapos.audit.service;

import com.maserapos.audit.AuditAction;
import com.maserapos.audit.AuditEntityType;
import com.maserapos.audit.dto.AuditLogResponse;
import com.maserapos.audit.entity.AuditLog;
import com.maserapos.audit.repository.AuditLogRepository;
import com.maserapos.security.authentication.CurrentUserService;
import com.maserapos.validation.AllowedSortProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Kritik işlemlerin kaydı. Kayıt, işlemle aynı transaction'da yazılır (MANDATORY): biri geri alınırsa diğeri de alınır.
 * details alanına şifre, token, e-posta, telefon gibi hassas veri yazılmaz.
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {
    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "action");

    private final AuditLogRepository auditLogRepository;
    private final CurrentUserService currentUserService;
    private final JsonMapper jsonMapper;

    /** Kimliği doğrulanmış kullanıcının kendi şirketindeki işlemi. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditAction action, AuditEntityType entityType, UUID entityUuid, Map<String, ?> details) {
        record(currentUserService.getCurrentCompanyUuid(), currentUserService.getCurrentUserUuid(),
                action, entityType, entityUuid, details);
    }

    /** Şirket kaydı gibi JWT'siz akışlar için: actorUserUuid boş olabilir. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(UUID companyUuid, UUID actorUserUuid, AuditAction action, AuditEntityType entityType,
                       UUID entityUuid, Map<String, ?> details) {
        auditLogRepository.save(AuditLog.builder()
                .companyUuid(companyUuid)
                .actorUserUuid(actorUserUuid)
                .action(action)
                .entityType(entityType)
                .entityUuid(entityUuid)
                .details(details.isEmpty() ? null : jsonMapper.writeValueAsString(details))
                .ipAddress(clientIp())
                .createdAt(Instant.now())
                .build());
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogs(Pageable pageable) {
        AllowedSortProperties.require(pageable, SORTABLE_FIELDS);
        return auditLogRepository.findAllByCompanyUuid(currentUserService.getCurrentCompanyUuid(), pageable)
                .map(a -> new AuditLogResponse(a.getUuid(), a.getActorUserUuid(), a.getAction(), a.getEntityType(),
                        a.getEntityUuid(), a.getDetails(), a.getIpAddress(), a.getCreatedAt()));
    }

    // X-Forwarded-For istemci tarafından uydurulabildiği için okunmaz; proxy arkasında server.forward-headers-strategy kullanılmalı.
    private String clientIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getRemoteAddr()
                : null;
    }
}
