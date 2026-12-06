package orionpay.interchange.visa.incoming.application.batch.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import orionpay.interchange.visa.incoming.application.batch.clearing.ClearingFile;
import orionpay.interchange.visa.incoming.application.batch.exception.InvalidTransactionDataException;
import orionpay.interchange.visa.incoming.application.batch.listener.CustomSkipListener;
import orionpay.interchange.visa.incoming.application.batch.listener.JobCompletionNotificationListener;
import orionpay.interchange.visa.incoming.application.batch.processor.ClearingSaleProcessor;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JdbcPagingItemReader;
import org.springframework.batch.item.support.CompositeItemWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Compensação Visa (FIN-14, ADR 0004 do merchant-service): o único gerador do arquivo que vai para a bandeira.
 * Disparo: {@code ClearingScheduler} (corte do dia) ou {@code POST /jobs/launch/outgoing-clearing}.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class VisaOutgoingClearingJobConfig {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final CustomSkipListener customSkipListener;
    private final JobCompletionNotificationListener jobCompletionNotificationListener;

    @Bean
    public Job visaOutgoingClearingJob(Step generateVisaClearingFileStep) {
        return new JobBuilder("visaOutgoingClearingJob", jobRepository)
                .listener(jobCompletionNotificationListener)
                .listener(new JobExecutionListener() {
                    @Override
                    public void afterJob(JobExecution jobExecution) {
                        // Depois do step o writer já fechou o arquivo (no Windows, aberto não se apaga). Arquivo de
                        // execução que falhou não pode ir para a bandeira: as vendas voltam na próxima execução.
                        String file = jobExecution.getExecutionContext().getString("clearingFilePath", "");
                        if (jobExecution.getStatus().isUnsuccessful() && !file.isEmpty()) {
                            try {
                                Files.deleteIfExists(Path.of(file));
                                jobExecution.getExecutionContext().putString("clearingFile", "");
                            } catch (IOException e) {
                                log.error("Compensação falhou e o arquivo {} não pôde ser apagado: remova antes do envio.", file, e);
                            }
                        }
                    }
                })
                .start(generateVisaClearingFileStep)
                .build();
    }

    @Bean
    public Step generateVisaClearingFileStep(JdbcPagingItemReader<ClearingSale> capturedVisaTransactionReader,
                                             ClearingSaleProcessor clearingSaleProcessor,
                                             CompositeItemWriter<ClearingRecord> compositeClearingWriter,
                                             ClearingFile clearingFile) {
        return new StepBuilder("generateVisaClearingFileStep", jobRepository)
                .<ClearingSale, ClearingRecord>chunk(1000, transactionManager)
                .reader(capturedVisaTransactionReader)
                .processor(clearingSaleProcessor)
                .writer(compositeClearingWriter)
                .faultTolerant()
                .skip(InvalidTransactionDataException.class)
                .skipLimit(500)
                .listener(customSkipListener)
                .listener(new StepExecutionListener() {
                    @Override
                    public ExitStatus afterStep(StepExecution stepExecution) {
                        if (!stepExecution.getStatus().isUnsuccessful()) {
                            log.info("Compensação: {} vendas, {} centavos, arquivo {}", clearingFile.getCount(),
                                    clearingFile.getTotalCents(), clearingFile.getCount().get() > 0 ? clearingFile.getPath() : "(nenhum)");
                        }
                        stepExecution.getJobExecution().getExecutionContext().putString("clearingFilePath",
                                clearingFile.getPath().toString());
                        stepExecution.getJobExecution().getExecutionContext().putString("clearingFile",
                                clearingFile.getCount().get() > 0 ? clearingFile.getPath().toString() : "");
                        stepExecution.getJobExecution().getExecutionContext().putLong("clearingCount", clearingFile.getCount().get());
                        return stepExecution.getExitStatus();
                    }
                })
                .build();
    }
}
