package orionpay.interchange.visa.infrastructure.adapters.output.persistence;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.domain.ports.output.VisaSettlementRepositoryPort;
import orionpay.interchange.visa.domain.vo.ReconciliationStatus;
import orionpay.interchange.visa.infrastructure.adapters.output.persistence.entity.VisaSettlementMasterEntity;
import orionpay.interchange.visa.infrastructure.adapters.output.persistence.mapper.VisaSettlementMasterMapper;

import java.util.List;

@Component
@RequiredArgsConstructor
public class VisaSettlementRepositoryAdapter implements VisaSettlementRepositoryPort {

    private final VisaSettlementMasterJpaRepository jpaRepository;
    private final VisaSettlementMasterMapper mapper;

    @Override
    public VisaSettlementMaster save(VisaSettlementMaster settlement) {
        VisaSettlementMasterEntity entity = mapper.toEntity(settlement);
        VisaSettlementMasterEntity savedEntity = jpaRepository.save(entity);
        return mapper.toDomain(savedEntity);
    }

    @Override
    public List<VisaSettlementMaster> findPendingByFileControlId(Long fileControlId) {
        return jpaRepository.findByFileControlIdAndReconciliationStatusOrderByIdAsc(fileControlId, ReconciliationStatus.PENDING)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public boolean existsMatchedForTransaction(String transactionId, Long excludingSettlementId) {
        return jpaRepository.existsMatchedForTransaction(transactionId, excludingSettlementId == null ? -1L : excludingSettlementId);
    }
}
