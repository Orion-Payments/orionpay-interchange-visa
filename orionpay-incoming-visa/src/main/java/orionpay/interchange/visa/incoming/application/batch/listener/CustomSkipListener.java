package orionpay.interchange.visa.incoming.application.batch.listener;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.SkipListener;
import org.springframework.stereotype.Component;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;

/** Vendas puladas na compensação: ficam fora do arquivo e voltam na próxima execução, depois de corrigidas. */
@Slf4j
@Component
public class CustomSkipListener implements SkipListener<ClearingSale, ClearingRecord> {

    @Override
    public void onSkipInRead(Throwable t) {
        log.warn("Compensação: erro de leitura, registro pulado. Causa: {}", t.getMessage());
    }

    @Override
    public void onSkipInProcess(ClearingSale item, Throwable t) {
        log.warn("Compensação: venda {} fora do arquivo. Motivo: {}", item.id(), t.getMessage());
    }

    @Override
    public void onSkipInWrite(ClearingRecord item, Throwable t) {
        log.warn("Compensação: venda {} não escrita. Causa: {}", item.transactionId(), t.getMessage());
    }
}
