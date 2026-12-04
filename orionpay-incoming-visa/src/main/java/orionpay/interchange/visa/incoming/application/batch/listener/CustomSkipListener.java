package orionpay.interchange.visa.incoming.application.batch.listener;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.SkipListener;
import org.springframework.stereotype.Component;
import orionpay.interchange.visa.domain.model.outgoing.TransactionEntity;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;

@Slf4j
@Component
public class CustomSkipListener implements SkipListener<TransactionEntity, ClearingRecord> {

    @Override
    public void onSkipInRead(Throwable t) {
        log.warn("### ERRO NA LEITURA (SKIP) ###. Causa: {}", t.getMessage());
    }

    @Override
    public void onSkipInProcess(TransactionEntity item, Throwable t) {
        // Este é o log que nos dará a resposta.
        log.warn("### ITEM PULADO NO PROCESSAMENTO (SKIP) ### ID da Transação: {}. Motivo: {}", item.getId(), t.getMessage());
    }

    @Override
    public void onSkipInWrite(ClearingRecord item, Throwable t) {
        log.warn("### ERRO NA ESCRITA (SKIP) ###. ID da Transação: {}. Causa: {}", item.transactionId(), t.getMessage());
    }
}
