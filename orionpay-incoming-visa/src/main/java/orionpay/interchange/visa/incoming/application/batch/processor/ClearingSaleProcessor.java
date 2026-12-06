package orionpay.interchange.visa.incoming.application.batch.processor;

import orionpay.interchange.visa.incoming.application.batch.clearing.ClearingLayout;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

/** Venda → linha TC 05 da compensação (layout em {@link ClearingLayout}). */
@Component
public class ClearingSaleProcessor implements ItemProcessor<ClearingSale, ClearingRecord> {

    @Override
    public ClearingRecord process(ClearingSale sale) {
        String line = ClearingLayout.sale(sale);
        return new ClearingRecord(sale.id(), sale.rrn().trim(), sale.authorizationCode().trim(), sale.amount(),
                ClearingLayout.cents(sale.amount()), line);
    }
}
