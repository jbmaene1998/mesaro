package com.mesaro.billing.vat;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VatCheckEvidenceRepository extends JpaRepository<VatCheckEvidence, Long> {

    List<VatCheckEvidence> findByUserIdOrderByCheckedAtDesc(Long userId);
}
