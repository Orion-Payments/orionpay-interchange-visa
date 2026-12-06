package orionpay.interchange.visa.infrastructure.adapters.output.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import orionpay.interchange.visa.domain.vo.ReconciliationStatus;
import orionpay.interchange.visa.infrastructure.adapters.output.persistence.entity.VisaSettlementMasterEntity;

import java.util.List;

@Repository
public interface VisaSettlementMasterJpaRepository extends JpaRepository<VisaSettlementMasterEntity, Long> {

    List<VisaSettlementMasterEntity> findByFileControlIdAndReconciliationStatusOrderByIdAsc(Long fileControlId,
                                                                                         ReconciliationStatus status);

    @Query("""
            SELECT count(m) > 0 FROM VisaSettlementMasterEntity m
             WHERE m.transactionIdOrionpay = :transactionId
               AND m.reconciliationStatus = orionpay.interchange.visa.domain.vo.ReconciliationStatus.MATCHED
               AND m.id <> :excludingId""")
    boolean existsMatchedForTransaction(@Param("transactionId") String transactionId, @Param("excludingId") Long excludingId);
}
