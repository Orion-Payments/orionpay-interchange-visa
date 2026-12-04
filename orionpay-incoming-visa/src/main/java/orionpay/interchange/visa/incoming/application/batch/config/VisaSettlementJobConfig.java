package orionpay.interchange.visa.incoming.application.batch.config;

import lombok.RequiredArgsConstructor;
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
import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.incoming.application.batch.processor.VisaSettlementItemProcessor;
import orionpay.interchange.visa.incoming.application.batch.tasklet.ReadVisaHeaderTasklet;
import orionpay.interchange.visa.incoming.application.batch.tasklet.ReconciliationTasklet;
import orionpay.interchange.visa.incoming.application.batch.writer.VisaSettlementItemWriter;
import orionpay.interchange.visa.incoming.application.dto.TC50TCR0Dto;

@Configuration
@RequiredArgsConstructor
public class VisaSettlementJobConfig {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;

    // Tasklets para os outros steps
    private final ReadVisaHeaderTasklet readVisaHeaderTasklet;
    private final ReconciliationTasklet reconciliationTasklet;

    // Componentes do nosso Step de Chunk
    private final FlatFileItemReader<TC50TCR0Dto> tc50Reader;
    private final VisaSettlementItemProcessor visaSettlementProcessor;
    private final VisaSettlementItemWriter visaSettlementWriter;

    @Bean
    public Job visaSettlementJob() {
        return new JobBuilder("visaSettlementJob", jobRepository)
                .start(readVisaHeaderStep())
                .next(visaSettlementStep()) // <--- STEP REATORADO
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
                .<TC50TCR0Dto, VisaSettlementMaster>chunk(1000, transactionManager) // Processa 1000 itens por transação
                .reader(tc50Reader)
                .processor(visaSettlementProcessor)
                .writer(visaSettlementWriter)
                .faultTolerant() // Habilita a tolerância a falhas
                .skip(FlatFileParseException.class) // Pula itens que falham no parsing do arquivo
                .skipLimit(50) // Aborta o Job se mais de 50 linhas estiverem corrompidas
                .build();
    }

    @Bean
    public Step reconciliationStep() {
        return new StepBuilder("reconciliationStep", jobRepository)
                .tasklet(reconciliationTasklet, transactionManager)
                .build();
    }
}
