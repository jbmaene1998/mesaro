package com.mesaro.support;

import com.mesaro.audit.AuditEventType;
import com.mesaro.audit.AuditService;
import com.mesaro.common.exception.NotFoundException;
import com.mesaro.config.AppProperties;
import com.mesaro.outbox.OutboxService;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class SupportContactService {

    private final UserAccountRepository userAccountRepository;
    private final OutboxService outboxService;
    private final AuditService auditService;
    private final AppProperties appProperties;

    public SupportContactService(UserAccountRepository userAccountRepository,
                                 OutboxService outboxService,
                                 AuditService auditService,
                                 AppProperties appProperties) {
        this.userAccountRepository = userAccountRepository;
        this.outboxService = outboxService;
        this.auditService = auditService;
        this.appProperties = appProperties;
    }

    @Transactional
    public void submit(Long userId, Long restaurantId, SupportRequest request) {
        if (supportEmail() == null) {
            throw new IllegalStateException("SUPPORT_EMAIL is not configured");
        }
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        SupportRequestPayload payload = new SupportRequestPayload(
                request.subject().trim(),
                request.category().name(),
                request.message().trim(),
                restaurantId,
                appProperties.getVersion(),
                user.getId(),
                user.getEmail()
        );
        outboxService.enqueue(
                "SUPPORT",
                restaurantId,
                SupportRequestPayload.EVENT_TYPE,
                payload,
                "support:" + UUID.randomUUID()
        );

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("category", payload.category());
        details.put("appVersion", payload.appVersion());
        details.put("restaurantId", restaurantId);
        auditService.record(
                AuditEventType.SUPPORT_REQUEST_SUBMITTED,
                restaurantId,
                userId,
                null,
                "SUPPORT",
                details
        );
    }

    private String supportEmail() {
        String configured = appProperties.getSupport().getEmail();
        if (configured == null || configured.isBlank()) {
            return null;
        }
        return configured.trim();
    }
}
