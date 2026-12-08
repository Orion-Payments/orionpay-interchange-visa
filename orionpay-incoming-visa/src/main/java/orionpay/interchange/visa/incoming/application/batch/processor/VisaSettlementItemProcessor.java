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
 * TC 50 → liquidação PENDING do arquivo em processamento, com a venda achada pelo ARN da compensação. Linhas que não são TC 50 (trailer, linha em branco) são
 * descartadas. Soma quantidade e valor para o trailer conferir (ReadVisaTrailerTasklet).
 */
@Component("visaSettlementItemProcessor")
@RequiredArgsConstructor
public class VisaSettlementItemProcessor implements ItemProcessor<TC50TCR0Dto, SettlementLine> {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final VisaProcessContext context;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Override
    public SettlementLine process(TC50TCR0Dto item) {
        if (!"50".equals(item.getTransactionCode())) {
            return null; // TC 46 (resumo VSS-110) e trailer: conferidos no ReadVisaTrailerTasklet
        }
        BigDecimal gross = cents(item.getGrossAmount());
        LocalDate settlementDate = LocalDate.parse(item.getSettlementDate(), DATE);
        String account = item.getAccountNumber() == null ? "" : item.getAccountNumber().trim();
        VisaSettlementMaster settlement = new VisaSettlementMaster(
                new CorrelationId(UUID.randomUUID().toString()),
                account.length() >= 6 ? account.substring(0, 6) : account,
                MoneyAmount.of(gross),
                MoneyAmount.of(cents(item.getInterchangeAmount())),
                settlementDate,
                item.getUsageCode(),
                item.getReasonCode());
        String arn = item.getArn() == null ? null : item.getArn().trim();
        settlement.setArn(arn);
        settlement.setAuthCode(item.getAuthCode());
        // A venda é a que foi apresentada com este ARN; o RRN dela é a chave da conciliação com core.transaction.
        // ARN que a OrionPay não mandou fica sem RRN e vira UNMATCHED_VISA.
        settlement.setRrnNumber(rrnOfPresentedSale(arn));
        settlement.setTransactionDate(purchaseDate(item.getPurchaseDate(), settlementDate));
        settlement.setFileControlId(context.getFileControlId());
        context.incrementTotalRecordCount();
        context.addTotalAmount(gross);
        return new SettlementLine(settlement, item.getRawLine());
    }

    private String rrnOfPresentedSale(String arn) {
        if (arn == null || arn.isBlank()) return null;
        return jdbc.query("SELECT rrn FROM visa_interchange.visa_clearing_sent WHERE arn = ?",
                rs -> rs.next() ? rs.getString(1) : null, arn);
    }

    /** A data da compra só tem MMDD: ano da liquidação, ou o anterior se cair depois dela. */
    private static LocalDate purchaseDate(String mmdd, LocalDate settlementDate) {
        LocalDate d = LocalDate.of(settlementDate.getYear(), Integer.parseInt(mmdd.substring(0, 2)), Integer.parseInt(mmdd.substring(2, 4)));
        return d.isAfter(settlementDate) ? d.minusYears(1) : d;
    }

    private static BigDecimal cents(String value) {
        return BigDecimal.valueOf(Long.parseLong(value.trim())).movePointLeft(2);
    }
}
