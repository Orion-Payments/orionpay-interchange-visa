package orionpay.interchange.visa.incoming.application.batch.config;

import lombok.RequiredArgsConstructor;
import orionpay.interchange.visa.incoming.application.batch.listener.VisaJobListener;
import orionpay.interchange.visa.incoming.application.batch.processor.VisaSettlementItemProcessor;
import orionpay.interchange.visa.incoming.application.batch.tasklet.ReadVisaHeaderTasklet;
import orionpay.interchange.visa.incoming.application.batch.tasklet.ReadVisaTrailerTasklet;
import orionpay.interchange.visa.incoming.application.batch.tasklet.ReconciliationTasklet;
import orionpay.interchange.visa.incoming.application.batch.writer.VisaSettlementItemWriter;
import orionpay.interchange.visa.incoming.application.dto.SettlementLine;
import orionpay.interchange.visa.incoming.application.dto.TC50TCR0Dto;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Liquidação Visa (FIN-15, ADR 0004 do merchant-service). Disparado pelo Camel quando um arquivo chega na pasta de
 * entrada (VisaFilePollingRoute), com o parâmetro fileName.
 * <ol>
 *   <li>cabeçalho (TCR 90);</li>
 *   <li>liquidações (TC 50) gravadas como PENDING;</li>
 *   <li>trailer (TCR 92): quantidade e total precisam conferir, senão o job falha e nada é conciliado;</li>
 *   <li>conciliação com as vendas reais (MATCHED / DISPUTED / UNMATCHED_VISA).</li>
 * </ol>
 */
@Configuration
@RequiredArgsConstructor
public class VisaSettlementJobConfig {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final VisaJobListener visaJobListener;
    private final ReadVisaHeaderTasklet readVisaHeaderTasklet;
    private final ReadVisaTrailerTasklet readVisaTrailerTasklet;
    private final ReconciliationTasklet reconciliationTasklet;
    private final FlatFileItemReader<TC50TCR0Dto> tc50Reader;
    private final VisaSettlementItemProcessor visaSettlementProcessor;
    private final VisaSettlementItemWriter visaSettlementWriter;

    @Bean
    public Job visaSettlementJob() {
        return new JobBuilder("visaSettlementJob", jobRepository)
                .listener(visaJobListener)
                .start(readVisaHeaderStep())
                .next(visaSettlementStep())
                .next(readVisaTrailerStep())
                .next(reconciliationStep())
                .build();
    }

    @Bean
    public Step readVisaHeaderStep() {
        return new StepBuilder("readVisaHeaderStep", jobRepository)
                .tasklet(readVisaHeaderTasklet, transactionManager)
                .build();
    }

    @Bean
    public Step visaSettlementStep() {
        return new StepBuilder("visaSettlementStep", jobRepository)
                .<TC50TCR0Dto, SettlementLine>chunk(1000, transactionManager)
                .reader(tc50Reader)
                .processor(visaSettlementProcessor)
                .writer(visaSettlementWriter)
                .faultTolerant()
                .skip(FlatFileParseException.class)
                .skipLimit(50)
                .build();
    }

    @Bean
    public Step readVisaTrailerStep() {
        return new StepBuilder("readVisaTrailerStep", jobRepository)
                .tasklet(readVisaTrailerTasklet, transactionManager)
                .build();
    }

    @Bean
    public Step reconciliationStep() {
        return new StepBuilder("reconciliationStep", jobRepository)
                .tasklet(reconciliationTasklet, transactionManager)
                .build();
    }
}
