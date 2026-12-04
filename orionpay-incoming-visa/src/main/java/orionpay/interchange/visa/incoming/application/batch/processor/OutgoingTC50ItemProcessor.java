package orionpay.interchange.visa.incoming.application.batch.processor;

import lombok.extern.slf4j.Slf4j;
import orionpay.interchange.visa.domain.model.outgoing.TransactionEntity;
import orionpay.interchange.visa.incoming.application.batch.exception.InvalidTransactionDataException;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Slf4j
@Component("outgoingTC50ItemProcessor")
public class OutgoingTC50ItemProcessor implements ItemProcessor<TransactionEntity, ClearingRecord> {

    @Override
    public ClearingRecord process(TransactionEntity item) {
        log.debug("Processando transação ID: {}", item.getId());
        
        String formattedLine = buildFixedLengthLine(item);
        return new ClearingRecord(item.getId().toString(), formattedLine);
    }

    private String buildFixedLengthLine(TransactionEntity item) {
        // 1. Valida e formata o valor (Amount)
        if (item.getAmount() == null) {
            throw new InvalidTransactionDataException("Transação ID " + item.getId() + " com valor (amount) nulo.");
        }
        long amountInCents = item.getAmount().multiply(new BigDecimal("100")).setScale(0, RoundingMode.HALF_UP).longValue();
        String formattedAmount = String.format("%012d", amountInCents);

        // 2. Valida e constrói o PAN
        if (item.getCardBin() == null || item.getCardLastFour() == null) {
            throw new InvalidTransactionDataException("Transação ID " + item.getId() + " com BIN ou LAST FOUR nulos.");
        }
        String pan = item.getCardBin() + "000000" + item.getCardLastFour();

        // 3. Valida o Código de Autorização
        if (item.getAuthCode() == null) {
            throw new InvalidTransactionDataException("Transação ID " + item.getId() + " com código de autorização (auth_code) nulo.");
        }
        
        // 4. Valida o Merchant ID
        if (item.getMerchantId() == null) {
            throw new InvalidTransactionDataException("Transação ID " + item.getId() + " com ID do lojista (merchant_id) nulo.");
        }

        // ** CORREÇÃO APLICADA: Formatação rigorosa de tamanho **
        String fixedPan = String.format("%-16.16s", pan);
        String fixedAuthCode = String.format("%-6.6s", item.getAuthCode());
        String fixedMerchantId = String.format("%-36.36s", item.getMerchantId().toString());

        // 5. Monta a linha final com segurança
        return new StringBuilder()
                .append(String.format("%-2s", "50"))
                .append(fixedPan)
                .append(formattedAmount)
                .append(fixedAuthCode)
                .append(fixedMerchantId)
                .toString();
    }
}
