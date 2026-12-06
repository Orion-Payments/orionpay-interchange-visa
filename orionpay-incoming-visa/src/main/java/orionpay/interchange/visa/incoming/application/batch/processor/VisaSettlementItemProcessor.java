package orionpay.interchange.visa.incoming.application.batch.processor;

import lombok.RequiredArgsConstructor;
import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.domain.vo.CorrelationId;
import orionpay.interchange.visa.domain.vo.MoneyAmount;
import orionpay.interchange.visa.incoming.application.batch.context.VisaProcessContext;
import orionpay.interchange.visa.incoming.application.dto.SettlementLine;
import orionpay.interchange.visa.incoming.application.dto.TC50TCR0Dto;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * TC 50 → liquidação PENDING do arquivo em processamento. Linhas que não são TC 50 (trailer, linha em branco) são
 * descartadas. Soma quantidade e valor para o trailer conferir (ReadVisaTrailerTasklet).
 */
@Component("visaSettlementItemProcessor")
@RequiredArgsConstructor
public class VisaSettlementItemProcessor implements ItemProcessor<TC50TCR0Dto, SettlementLine> {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final VisaProcessContext context;

    @Override
    public SettlementLine process(TC50TCR0Dto item) {
        if (!"50".equals(item.getTransactionCode())) {
            return null;
        }
        BigDecimal gross = cents(item.getGrossAmount());
        VisaSettlementMaster settlement = new VisaSettlementMaster(
                new CorrelationId(UUID.randomUUID().toString()),
                item.getCardBin(),
                MoneyAmount.of(gross),
                MoneyAmount.of(cents(item.getInterchangeAmount())),
                LocalDate.parse(item.getSettlementDate(), DATE),
                item.getUsageCode(),
                item.getReasonCode());
        settlement.setAuthCode(item.getAuthCode());
        settlement.setRrnNumber(item.getRrn());
        settlement.setTransactionDate(LocalDate.parse(item.getTransactionDate(), DATE));
        settlement.setFileControlId(context.getFileControlId());

        context.incrementTotalRecordCount();
        context.addTotalAmount(gross);
        return new SettlementLine(settlement, item.getRawLine());
    }

    private static BigDecimal cents(String value) {
        return BigDecimal.valueOf(Long.parseLong(value.trim())).movePointLeft(2);
    }
}
