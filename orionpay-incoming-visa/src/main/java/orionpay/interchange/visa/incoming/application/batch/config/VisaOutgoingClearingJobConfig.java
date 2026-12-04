package orionpay.interchange.visa.incoming.application.batch.config;

import lombok.RequiredArgsConstructor;
import orionpay.interchange.visa.domain.model.outgoing.TransactionEntity;
import orionpay.interchange.visa.incoming.application.batch.exception.InvalidTransactionDataException;
import orionpay.interchange.visa.incoming.application.batch.listener.CustomSkipListener;
import orionpay.interchange.visa.incoming.application.batch.listener.JobCompletionNotificationListener;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.ItemStreamWriter;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
@RequiredArgsConstructor
public class VisaOutgoingClearingJobConfig {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;

    // Injeção dos nossos componentes
    private final ItemReader<TransactionEntity> capturedVisaTransactionReader;
    
    @Qualifier("outgoingTC50ItemProcessor")
    private final ItemProcessor<TransactionEntity, ClearingRecord> visaTC50ItemProcessor;
    
    // Injetamos nosso writer principal, que agora é um ItemStreamWriter
    private final ItemStreamWriter<ClearingRecord> compositeClearingWriter;

    // Listeners
    private final CustomSkipListener customSkipListener;
    private final JobCompletionNotificationListener jobCompletionNotificationListener;

    @Bean
    public Job visaOutgoingClearingJob() {
        return new JobBuilder("visaOutgoingClearingJob", jobRepository)
                .incrementer(new RunIdIncrementer())
                .listener(jobCompletionNotificationListener)
                .start(generateVisaClearingFileStep())
                .build();
    }

    @Bean
    public Step generateVisaClearingFileStep() {
        return new StepBuilder("generateVisaClearingFileStep", jobRepository)
                .<TransactionEntity, ClearingRecord>chunk(1000, transactionManager)
                .reader(capturedVisaTransactionReader)
                .processor(visaTC50ItemProcessor)
                .writer(compositeClearingWriter) // O Spring gerenciará o open/close automaticamente
                .faultTolerant()
                .skip(InvalidTransactionDataException.class)
                .skipLimit(500)
                .listener(customSkipListener)
                .build();
    }
}
