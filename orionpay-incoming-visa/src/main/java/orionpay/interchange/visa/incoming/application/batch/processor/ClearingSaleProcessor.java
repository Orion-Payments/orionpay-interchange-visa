package orionpay.interchange.visa.incoming.application.batch.processor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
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
        String lines = ClearingLayout.sale(sale, arn, properties.getBusinessId(), mccOf(sale), processingDate);
        return new ClearingRecord(sale.id(), arn, sale.rrn().trim(), sale.authorizationCode().trim(), sale.amount(),
                ClearingLayout.cents(sale.amount()), lines);
    }

    /** DB-19: MCC do cadastro do lojista; o da configuração só para lojista antigo, sem MCC (com alerta no log). */
    String mccOf(ClearingSale sale) {
        String mcc = sale.merchantMcc();
        if (mcc != null && mcc.trim().matches("\\d{4}")) {
            return mcc.trim();
        }
        log.warn("Venda {}: lojista sem MCC no cadastro; compensação com o MCC padrão {} (DB-19)", sale.id(),
                properties.getDefaultMcc());
        return properties.getDefaultMcc();
    }
}
