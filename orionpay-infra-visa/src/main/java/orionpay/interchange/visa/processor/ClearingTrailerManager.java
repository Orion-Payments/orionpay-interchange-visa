package orionpay.interchange.visa.processor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.file.FlatFileFooterCallback;
import org.springframework.stereotype.Component;

import orionpay.interchange.visa.properties.BaseIIProperties;

import java.io.IOException;
import java.io.Writer;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Component
@StepScope // Garante que uma nova instância seja criada para cada Step, tornando-o thread-safe
public class ClearingTrailerManager implements StepExecutionListener, FlatFileFooterCallback {

    private static final Logger log = LoggerFactory.getLogger(ClearingTrailerManager.class);

    private final BaseIIProperties properties;

    // Usamos AtomicInteger e AtomicLong para garantir thread-safety
    // caso o Step seja executado com múltiplos threads (TaskExecutor)
    private AtomicInteger recordCount;
    private AtomicLong totalAmountInCents;

    public ClearingTrailerManager(BaseIIProperties properties) {
        this.properties = properties;
    }

    @Override
    public void beforeStep(StepExecution stepExecution) {
        recordCount = new AtomicInteger(0);
        totalAmountInCents = new AtomicLong(0L);
        log.info("ClearingTrailerManager - Step '{}' started. Initializing recordCount and totalAmountInCents.", stepExecution.getStepName());
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        log.info("ClearingTrailerManager - Step '{}' finished. Final recordCount: {}, Final totalAmountInCents: {}.",
                stepExecution.getStepName(), recordCount.get(), totalAmountInCents.get());
        return null; // Não altera o ExitStatus do Step
    }

    /**
     * Adiciona o valor de uma transação (em centavos) aos totais acumulados.
     * Este método será chamado pelo ItemProcessor.
     * @param amountInCents O valor da transação em centavos.
     */
    public void addTransactionToTotal(long amountInCents) {
        recordCount.incrementAndGet();
        totalAmountInCents.addAndGet(amountInCents);
    }

    @Override
    public void writeFooter(Writer writer) throws IOException {
        String footer = String.format("TRAILER%06d%012d", recordCount.get(), totalAmountInCents.get());
        String formattedFooter = String.format("%-" + properties.getLineLength() + "s", footer);
        writer.write(formattedFooter);
        log.info("ClearingTrailerManager - Footer written: {}. Total records: {}, Total amount in cents: {}",
                formattedFooter, recordCount.get(), totalAmountInCents.get());
    }
}
