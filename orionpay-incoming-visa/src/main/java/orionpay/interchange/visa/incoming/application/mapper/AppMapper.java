package orionpay.interchange.visa.incoming.application.mapper;

import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.domain.vo.MoneyAmount;
import orionpay.interchange.visa.incoming.application.dto.TC50TCR0Dto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Mapper(componentModel = "spring")
public interface AppMapper {

    @Mapping(target = "cardBin", source = "destinationBin")
    @Mapping(target = "grossAmount", source = "amount", qualifiedByName = "stringToMoneyAmount")
    @Mapping(target = "settlementDate", source = "settlementDate", qualifiedByName = "stringToLocalDate")
    @Mapping(target = "id", ignore = true) // O ID será gerado pelo banco
    @Mapping(target = "fileControlId", ignore = true) // Será definido em outro momento
    @Mapping(target = "auditUuid", ignore = true) // Será enriquecido pelo processador
    @Mapping(target = "interchangeFee", ignore = true) // Não presente no TC50
    @Mapping(target = "reconciliationStatus", ignore = true) // Valor padrão no construtor do domínio
    @Mapping(target = "authCode", ignore = true)
    @Mapping(target = "rrnNumber", ignore = true)
    @Mapping(target = "transactionIdOrionpay", ignore = true)
    VisaSettlementMaster toDomain(TC50TCR0Dto dto);

    @Named("stringToMoneyAmount")
    default MoneyAmount stringToMoneyAmount(String amount) {
        if (amount == null || amount.trim().isEmpty()) {
            return MoneyAmount.of(BigDecimal.ZERO);
        }
        // O valor vem como uma string de centavos (ex: "000000015050")
        BigDecimal value = new BigDecimal(amount.trim()).divide(new BigDecimal(100));
        return MoneyAmount.of(value);
    }

    @Named("stringToLocalDate")
    default LocalDate stringToLocalDate(String mmdd) {
        if (mmdd == null || mmdd.trim().length() < 4) {
            return LocalDate.now(); // Fallback
        }
        // Formato MMDD, assume o ano corrente
        return LocalDate.parse(
                mmdd.substring(0, 2) + mmdd.substring(2, 4) + LocalDate.now().getYear(),
                DateTimeFormatter.ofPattern("MMddyyyy")
        );
    }
}
