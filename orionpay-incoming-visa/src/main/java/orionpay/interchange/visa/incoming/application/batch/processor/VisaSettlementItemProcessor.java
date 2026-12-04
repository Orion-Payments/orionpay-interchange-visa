package orionpay.interchange.visa.incoming.application.batch.processor;

import lombok.RequiredArgsConstructor;
import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.incoming.application.dto.TC50TCR0Dto;
import orionpay.interchange.visa.incoming.application.mapper.AppMapper;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("visaSettlementItemProcessor") // Nome do bean explícito
@RequiredArgsConstructor
public class VisaSettlementItemProcessor implements ItemProcessor<TC50TCR0Dto, VisaSettlementMaster> {

    private final AppMapper mapper;

    @Override
    public VisaSettlementMaster process(TC50TCR0Dto item) throws Exception {
        if (!"50".equals(item.getTransactionCode())) {
            return null;
        }

        VisaSettlementMaster domainObject = mapper.toDomain(item);
        domainObject.setTransactionIdOrionpay(UUID.randomUUID().toString());

        return domainObject;
    }
}
