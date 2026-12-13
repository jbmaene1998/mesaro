package com.mesaro.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesaro.audit.AuditService;
import com.mesaro.config.AppProperties;
import com.mesaro.outbox.OutboxService;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupportContactServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private OutboxService outboxService;
    @Mock private AuditService auditService;

    private SupportContactService service;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.setVersion("0.0.1-SNAPSHOT");
        properties.getSupport().setEmail("support@tsjap.com");
        service = new SupportContactService(userAccountRepository, outboxService, auditService, properties);
    }

    @Test
    void enqueuePayloadHasRestaurantAndVersionAndNoGuestFields() throws Exception {
        UserAccount owner = new UserAccount("owner@example.com", "hash");
        setId(owner, 8L);
        when(userAccountRepository.findById(8L)).thenReturn(Optional.of(owner));

        service.submit(8L, 15L, new SupportRequest(
                "  Widget blank  ",
                SupportCategory.BOOKING,
                "  The embed does not load.  "
        ));

        ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueue(
                eq("SUPPORT"),
                eq(15L),
                eq(SupportRequestPayload.EVENT_TYPE),
                payloadCaptor.capture(),
                any()
        );

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(payloadCaptor.getValue()));
        assertThat(json.fieldNames()).toIterable().containsExactlyInAnyOrder(
                "subject",
                "category",
                "message",
                "restaurantId",
                "appVersion",
                "accountUserId",
                "accountEmail"
        );
        assertThat(json.get("restaurantId").asLong()).isEqualTo(15L);
        assertThat(json.get("appVersion").asText()).isEqualTo("0.0.1-SNAPSHOT");
        assertThat(json.get("accountEmail").asText()).isEqualTo("owner@example.com");
        assertThat(json.get("subject").asText()).isEqualTo("Widget blank");
        assertThat(json.get("message").asText()).isEqualTo("The embed does not load.");
        assertThat(json.toString()).doesNotContain("guestName");
        assertThat(json.toString()).doesNotContain("guestEmail");
        assertThat(json.toString()).doesNotContain("confirmationCode");
    }

    private static void setId(UserAccount user, long id) throws Exception {
        var field = UserAccount.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(user, id);
    }
}
