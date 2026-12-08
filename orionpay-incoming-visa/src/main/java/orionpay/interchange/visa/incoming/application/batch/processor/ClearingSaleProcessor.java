package orionpay.interchange.visa.incoming.application.batch.processor;

import lombok.RequiredArgsConstructor;
import orionpay.interchange.visa.incoming.application.batch.clearing.ClearingLayout;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;
import orionpay.interchange.visa.properties.BaseIIProperties;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Venda → TC 05 (TCR 0 + TCR 1) da compensação (layout em {@link ClearingLayout}). O ARN sai da sequência
 * visa_interchange.arn_sequence (V4): único sem depender de arquivo nem de horário.
 */
@Component
@RequiredArgsConstructor
public class ClearingSaleProcessor implements ItemProcessor<ClearingSale, ClearingRecord> {

    private final JdbcTemplate jdbc;
    private final BaseIIProperties properties;

    @Override
    public ClearingRecord process(ClearingSale sale) {
        LocalDate processingDate = LocalDate.now();
        Long sequence = jdbc.queryForObject("SELECT nextval('visa_interchange.arn_sequence')", Long.class);
        String arn = ClearingLayout.arn(properties.getAcquirerBin(), processingDate, sequence);
        String lines = ClearingLayout.sale(sale, arn, properties.getBusinessId(), properties.getDefaultMcc(), processingDate);
        return new ClearingRecord(sale.id(), arn, sale.rrn().trim(), sale.authorizationCode().trim(), sale.amount(),
                ClearingLayout.cents(sale.amount()), lines);
    }
}
