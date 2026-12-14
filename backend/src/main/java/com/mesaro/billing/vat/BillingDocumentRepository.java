package com.mesaro.billing.vat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BillingDocumentRepository extends JpaRepository<BillingDocument, Long> {

    Optional<BillingDocument> findBySeriesAndStripeInvoiceId(BillingDocumentSeries series, String stripeInvoiceId);

    List<BillingDocument> findByUserIdAndSeriesAndStatusAndPaidFalse(
            Long userId, BillingDocumentSeries series, BillingDocumentStatus status);

    List<BillingDocument> findByCorrectsDocumentId(Long correctsDocumentId);

    @Query("select coalesce(sum(d.grossCents), 0) from BillingDocument d where d.correctsDocumentId = :invoiceId")
    int sumCreditGross(@Param("invoiceId") Long invoiceId);
}
