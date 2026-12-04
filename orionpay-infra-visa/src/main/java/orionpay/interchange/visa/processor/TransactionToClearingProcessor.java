package orionpay.interchange.visa.processor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import orionpay.interchange.visa.dto.BaseIIRecord;
import orionpay.interchange.visa.model.Transaction;
import orionpay.interchange.visa.properties.BaseIIProperties;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Component
@StepScope // Make the processor step-scoped to ensure thread safety for accumulation
public class TransactionToClearingProcessor implements ItemProcessor<Transaction, BaseIIRecord> {

    private static final Logger log = LoggerFactory.getLogger(TransactionToClearingProcessor.class);

    private final BaseIIProperties properties;
    private final ClearingTrailerManager clearingTrailerManager;

    public TransactionToClearingProcessor(BaseIIProperties properties, ClearingTrailerManager clearingTrailerManager) {
        this.properties = properties;
        this.clearingTrailerManager = clearingTrailerManager;
    }

    @Override
    public BaseIIRecord process(Transaction item) throws Exception {
        log.debug("Processing transaction with ID: {}", item.id());

        // --- CORREÇÃO CRÍTICA: Removendo a dupla multiplicação por 100 ---
        // Assumimos que item.amount() já está em centavos (ex: 30088.00 para R$ 300,88)
        long amountInCents = item.amount().longValue();
        // --- FIM DA CORREÇÃO CRÍTICA ---

        clearingTrailerManager.addTransactionToTotal(amountInCents);

        StringBuilder sb = new StringBuilder();

        // Example: Transaction Type (2 chars)
        sb.append("01"); // Assuming a sales transaction

        // Example: Amount (12 chars, zero-padded left)
        String formattedAmount = String.format("%012d", amountInCents);
        sb.append(formattedAmount);

        // --- Correção de Regra de Negócio: Mockup e Limpeza de IDs ---
        String rawTerminalId = item.terminalId() != null ? item.terminalId() : "";

        // Card Acceptor ID (Lojista) - 15 caracteres
        String cleanMerchantId;
        if (rawTerminalId.length() >= 3) {
            cleanMerchantId = "ORIONPAY" + rawTerminalId.substring(rawTerminalId.length() - 3);
        } else {
            cleanMerchantId = "ORIONPAY" + rawTerminalId; // Fallback se terminalId for muito curto
        }
        String visaMerchantId = String.format("%-15s", cleanMerchantId).substring(0, 15);
        sb.append(visaMerchantId);

        // Terminal ID - 8 caracteres
        String cleanTerminal;
        if (rawTerminalId.length() >= 3) {
            cleanTerminal = "ORION" + rawTerminalId.substring(rawTerminalId.length() - 3);
        } else {
            cleanTerminal = "ORION" + rawTerminalId; // Fallback se terminalId for muito curto
        }
        String visaTerminalId = String.format("%-8s", cleanTerminal).substring(0, 8);
        sb.append(visaTerminalId);
        // --- Fim da Correção de Regra de Negócio ---

        // Example: ARN (Acquirer Reference Number) - Placeholder logic
        String julianDate = LocalDate.now().format(DateTimeFormatter.ofPattern("yyDDD"));
        String nsuAdquirer = item.nsuAdquirer() != null ? item.nsuAdquirer() : "";
        String arn = String.format("%s%s", julianDate, nsuAdquirer);
        String formattedArn = String.format("%-23s", arn);
        sb.append(formattedArn.substring(0, Math.min(formattedArn.length(), 23)));

        // Fill remaining length with spaces if necessary
        int currentLength = sb.length();
        if (currentLength < properties.getLineLength()) {
            sb.append(" ".repeat(properties.getLineLength() - currentLength));
        } else if (currentLength > properties.getLineLength()) {
            sb.setLength(properties.getLineLength());
        }

        return new BaseIIRecord(sb.toString());
    }
}
