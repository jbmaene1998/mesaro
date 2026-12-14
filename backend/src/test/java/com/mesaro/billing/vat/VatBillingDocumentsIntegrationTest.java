package com.mesaro.billing.vat;

import com.mesaro.integration.IntegrationTestBase;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gapless invoice and credit-note numbers against Postgres.
 * VIES is disabled in the test profile, so this never calls the live service.
 */
@SpringBootTest
@ActiveProfiles("test")
class VatBillingDocumentsIntegrationTest extends IntegrationTestBase {

    @Autowired
    private BillingDocumentService documents;
    @Autowired
    private BillingDocumentRepository repository;
    @Autowired
    private UserAccountRepository users;
    @Autowired
    private VatProfileService profiles;
    @Autowired
    private VatCheckEvidenceRepository evidence;
    @Autowired
    private BillingTaxProperties properties;

    @Test
    void invoiceNumbersAreGaplessAcrossCustomers_includingVoidedAndDeletedDrafts() {
        UserAccount spanish = saveOwner("es-a@example.com", "ES", "28001", "ESA00000000", VatValidationStatus.NONE);
        UserAccount belgian = saveOwner("be-a@example.com", "BE", "1000", "BE0123456749", VatValidationStatus.VALID);
        UserAccount dutch = saveOwner("nl-a@example.com", "NL", "1012", "NL000000000B01", VatValidationStatus.VALID);

        documents.ignoreDeletedDraft("in_draft_deleted");

        BillingDocument first = documents.issueSubscriptionInvoice(spanish, "in_es_1", 1);
        BillingDocument voided = documents.markVoided(belgian, "in_be_void", 1);
        BillingDocument third = documents.issueSubscriptionInvoice(dutch, "in_nl_1", 1);

        assertThat(first.getDocumentNumber()).isEqualTo("F-000001");
        assertThat(voided.getDocumentNumber()).isEqualTo("F-000002");
        assertThat(voided.getStatus()).isEqualTo(BillingDocumentStatus.VOIDED);
        assertThat(third.getDocumentNumber()).isEqualTo("F-000003");
        assertThat(repository.findBySeriesAndStripeInvoiceId(BillingDocumentSeries.INVOICE, "in_draft_deleted")).isEmpty();

        assertThat(first.getSellerNif()).isEqualTo("ES-SYNTHETIC-NIF");
        assertThat(first.getSellerAddress()).contains("Calle Ejemplo 1");
        assertThat(first.getCustomerVatNumber()).isEqualTo("ESA00000000");
        assertThat(first.getNetCents()).isEqualTo(4999);
        assertThat(first.getVatCents()).isEqualTo(1050);
        assertThat(first.getGrossCents()).isEqualTo(6049);
        assertThat(first.getTaxTreatment()).isEqualTo(TaxTreatment.SPANISH_IVA);

        assertThat(third.getTaxTreatment()).isEqualTo(TaxTreatment.REVERSE_CHARGE);
        assertThat(third.getGrossCents()).isEqualTo(4999);
        assertThat(third.getVatCents()).isZero();
        assertThat(third.getReverseChargeMention()).contains("Inversión del sujeto pasivo");
        assertThat(third.getReverseChargeMention()).contains("Reverse charge");
    }

    @Test
    void creditNotesUseTheirOwnSeries_andFailedRenewalIsNotCreditedUntilCancellation() {
        UserAccount owner = saveOwner("refund@example.com", "ES", "28001", "ESA00000000", VatValidationStatus.NONE);
        BillingDocument paid = documents.issueSubscriptionInvoice(owner, "in_paid", 1);
        documents.markPaid("in_paid");
        BillingDocument credit = documents.creditRefund("in_paid", paid.getGrossCents(), "refund-ch_1-6049");

        assertThat(credit.getSeries()).isEqualTo(BillingDocumentSeries.CREDIT_NOTE);
        assertThat(credit.getDocumentNumber()).isEqualTo("R-000001");
        assertThat(credit.getCorrectsDocumentId()).isEqualTo(paid.getId());
        assertThat(credit.getNetCents()).isEqualTo(4999);
        assertThat(credit.getVatCents()).isEqualTo(1050);
        assertThat(credit.getGrossCents()).isEqualTo(6049);
        assertThat(documents.creditRefund("in_paid", paid.getGrossCents(), "refund-ch_1-6049")).isNull();

        BillingDocument unpaid = documents.recordFailedRenewal(owner, "in_unpaid", 1);
        assertThat(unpaid.getDocumentNumber()).isEqualTo("F-000002");
        assertThat(unpaid.isPaid()).isFalse();
        assertThat(repository.findByCorrectsDocumentId(unpaid.getId())).isEmpty();

        assertThat(documents.creditUnpaidOnCancellation(owner.getId())).isEqualTo(1);
        List<BillingDocument> notes = repository.findByCorrectsDocumentId(unpaid.getId());
        assertThat(notes).hasSize(1);
        assertThat(notes.get(0).getDocumentNumber()).isEqualTo("R-000002");
        assertThat(notes.get(0).getSeries()).isEqualTo(BillingDocumentSeries.CREDIT_NOTE);
        assertThat(documents.creditUnpaidOnCancellation(owner.getId())).isZero();
    }

    @Test
    void concurrentInvoicesAllocateAGaplessSeries() throws Exception {
        UserAccount owner = saveOwner("race@example.com", "ES", "28001", "ESA00000000", VatValidationStatus.NONE);
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            int n = i;
            futures.add(pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return documents.issueSubscriptionInvoice(owner, "in_race_" + n, 1).getDocumentNumber();
            }));
        }
        start.countDown();
        List<String> numbers = new ArrayList<>();
        for (Future<String> future : futures) {
            numbers.add(future.get(20, TimeUnit.SECONDS));
        }
        pool.shutdown();
        assertThat(numbers).containsExactlyInAnyOrder(
                "F-000001", "F-000002", "F-000003", "F-000004",
                "F-000005", "F-000006", "F-000007", "F-000008");
    }

    @Test
    void viesOutage_doesNotCreateEvidenceWhenTheCheckIsRequired() {
        properties.setRequireEuVatNumber(true);
        try {
            UserAccount owner = saveOwner("pending@example.com", "BE", "1000", null, VatValidationStatus.NONE);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> profiles.update(owner, new OwnerTaxProfileRequest(
                    "BE", "Brasserie SA", "Rue du Marché 1", "Bruxelles", "1000", "BE0123456749")))
                    .isInstanceOf(com.mesaro.common.exception.ApiException.class);
            UserAccount stored = users.findById(owner.getId()).orElseThrow();
            assertThat(stored.getVatNumber()).isNull();
            assertThat(evidence.findByUserIdOrderByCheckedAtDesc(stored.getId())).isEmpty();
        } finally {
            properties.setRequireEuVatNumber(false);
        }
    }

    private UserAccount saveOwner(String email, String country, String postal, String vat, VatValidationStatus status) {
        UserAccount owner = new UserAccount(email, "hash");
        owner.setFullName("Owner");
        owner.setBillingCountry(country);
        owner.setBillingLegalName("Owner SL");
        owner.setBillingAddressLine("Calle Mayor 1");
        owner.setBillingCity("Madrid");
        owner.setBillingPostalCode(postal);
        owner.setVatNumber(vat);
        owner.setVatValidationStatus(status);
        return users.save(owner);
    }
}
